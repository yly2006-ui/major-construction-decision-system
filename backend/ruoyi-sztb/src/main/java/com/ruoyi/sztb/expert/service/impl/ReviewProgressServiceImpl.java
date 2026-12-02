package com.ruoyi.sztb.expert.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.sztb.expert.domain.vo.BatchReviewProgressVo;
import com.ruoyi.sztb.expert.mapper.EvalReviewAssignMapper;
import com.ruoyi.sztb.expert.service.IReviewProgressService;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import com.ruoyi.sztb.support.util.MapRowUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 批次评审进度服务实现（模块 05 · 页面 P11a）
 *
 * <p><b>名称回填</b>：SQL 只取外键 ID，专家姓名 / 专业名称在这里用 {@code OrgNameMapper}
 * 整页批量补齐（每类 ID 只发一次 IN 查询），不做逐行查、也不在 SQL 里 JOIN，
 * 避免「一页 500 行 = 500 次查询」。
 *
 * @author yly
 */
@Service
@Slf4j
public class ReviewProgressServiceImpl implements IReviewProgressService
{
    /** 已提交的状态值（dict: eval_assign_status） */
    private static final String ASSIGN_STATUS_SUBMITTED = "submitted";

    @Autowired
    private EvalReviewAssignMapper assignMapper;

    @Autowired
    private OrgNameMapper orgNameMapper;

    @Override
    public BatchReviewProgressVo selectByBatch(Long batchId)
    {
        Map<String, Object> brief = assignMapper.selectBatchBrief(batchId);
        if (brief == null || brief.isEmpty())
        {
            throw new ServiceException("批次不存在");
        }

        // 行级数据范围（2026-09-27）：登录人绑定了学院（sys_user_ext.college_id，院长/学院管理员）→ 只看本院；
        // 教务处 / 校领导 / 超管该列为 null → 全校视角。与 A 线台账的行级口径同源（OrgNameMapper.selectCollegeIdByUserId）。
        Long viewerCollegeId = currentViewerCollegeId();

        BatchReviewProgressVo vo = new BatchReviewProgressVo();
        vo.setBatchId(MapRowUtils.asLong(brief.get("batchId")));
        vo.setBatchCode(MapRowUtils.asString(brief.get("batchCode")));
        vo.setBatchName(MapRowUtils.asString(brief.get("batchName")));
        vo.setStage(MapRowUtils.asString(brief.get("stage")));

        int total = assignMapper.countByBatch(batchId, viewerCollegeId);
        int done = assignMapper.countSubmittedByBatch(batchId, viewerCollegeId);
        // 冲突锁定的任务不能评分、也不属于「待评」，须从待评里剔除
        int blocked = assignMapper.countCoiLockedByBatch(batchId, viewerCollegeId);
        BatchReviewProgressVo.Overall overall = new BatchReviewProgressVo.Overall();
        overall.setTotal(total);
        overall.setDone(done);
        overall.setPending(Math.max(total - done - blocked, 0));
        overall.setBlocked(blocked);
        overall.setOverdue(assignMapper.countOverdueByBatch(batchId, viewerCollegeId));
        vo.setOverall(overall);

        vo.setOverdueExperts(toOverdueExperts(assignMapper.selectOverdueByBatch(batchId, viewerCollegeId)));
        vo.setPerTask(toTaskItems(assignMapper.selectTasksByBatch(batchId, viewerCollegeId)));
        log.debug("批次评审进度：batchId={}，viewerCollegeId={}，已提交 {}/{}，冲突锁定 {}，逾期 {}", batchId,
                viewerCollegeId, done, total, blocked, overall.getOverdue());
        return vo;
    }

    /**
     * 当前登录人绑定的学院 ID（行级数据范围用）
     *
     * <p>取不到登录上下文（定时任务/系统调用）或未绑定学院（教务处/校领导/超管）返回 null，
     * 上层按「不过滤 = 全校视角」处理。取用户单独 try-catch 的原因同
     * {@code FillPermissionSupport.currentUserId()}：SecurityUtils 在无认证上下文会抛。
     */
    private Long currentViewerCollegeId()
    {
        Long userId;
        try
        {
            userId = com.ruoyi.common.utils.SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            return null;
        }
        return orgNameMapper.selectCollegeIdByUserId(userId);
    }

    /**
     * 逾期清单转 VO（批量回填专家姓名）
     *
     * @param rows SQL 行
     * @return 逾期清单
     */
    private List<BatchReviewProgressVo.OverdueExpert> toOverdueExperts(List<Map<String, Object>> rows)
    {
        List<BatchReviewProgressVo.OverdueExpert> list = new ArrayList<BatchReviewProgressVo.OverdueExpert>();
        if (rows == null || rows.isEmpty())
        {
            return list;
        }
        Map<Long, String> expertNames = expertNamesOf(collectIds(rows, "expertId"));
        for (Map<String, Object> row : rows)
        {
            BatchReviewProgressVo.OverdueExpert v = new BatchReviewProgressVo.OverdueExpert();
            Long expertId = MapRowUtils.asLong(row.get("expertId"));
            v.setAssignId(MapRowUtils.asLong(row.get("assignId")));
            v.setAssignCode(MapRowUtils.asString(row.get("assignCode")));
            v.setExpertId(expertId);
            v.setExpertName(expertNames.get(expertId));
            v.setDeadlineAt(MapRowUtils.asDate(row.get("deadlineAt")));
            list.add(v);
        }
        return list;
    }

    /**
     * 任务明细转 VO（批量回填专家姓名 + 专业名称）
     *
     * @param rows SQL 行
     * @return 明细列表
     */
    private List<BatchReviewProgressVo.TaskItem> toTaskItems(List<Map<String, Object>> rows)
    {
        List<BatchReviewProgressVo.TaskItem> list = new ArrayList<BatchReviewProgressVo.TaskItem>();
        if (rows == null || rows.isEmpty())
        {
            return list;
        }
        Map<Long, String> expertNames = expertNamesOf(collectIds(rows, "expertId"));
        Map<Long, String> majorNames = majorNamesOf(collectIds(rows, "majorId"));
        for (Map<String, Object> row : rows)
        {
            BatchReviewProgressVo.TaskItem v = new BatchReviewProgressVo.TaskItem();
            Long expertId = MapRowUtils.asLong(row.get("expertId"));
            Long majorId = MapRowUtils.asLong(row.get("majorId"));
            String assignStatus = MapRowUtils.asString(row.get("assignStatus"));
            v.setAssignId(MapRowUtils.asLong(row.get("assignId")));
            v.setAssignCode(MapRowUtils.asString(row.get("assignCode")));
            v.setExpertId(expertId);
            v.setExpertName(expertNames.get(expertId));
            v.setMajorId(majorId);
            v.setMajorName(majorNames.get(majorId));
            v.setCoiStatus(MapRowUtils.asString(row.get("coiStatus")));
            v.setAssignStatus(assignStatus);
            // 布尔冗余：前端画「已提交/未提交」勾叉不用再比对字符串
            v.setSubmitted(ASSIGN_STATUS_SUBMITTED.equals(assignStatus));
            v.setDeadlineAt(MapRowUtils.asDate(row.get("deadlineAt")));
            list.add(v);
        }
        return list;
    }

    /**
     * 从行集里收集某列的非空 ID 集合（用于批量回填取名）
     *
     * @param rows SQL 行
     * @param key  列别名
     * @return ID 集合
     */
    private Set<Long> collectIds(List<Map<String, Object>> rows, String key)
    {
        Set<Long> ids = new HashSet<Long>();
        for (Map<String, Object> row : rows)
        {
            Long id = MapRowUtils.asLong(row.get(key));
            if (id != null)
            {
                ids.add(id);
            }
        }
        return ids;
    }

    /**
     * 批量取专家姓名
     *
     * @param ids 专家ID集合
     * @return ID → 姓名
     */
    private Map<Long, String> expertNamesOf(Collection<Long> ids)
    {
        Map<Long, String> map = new HashMap<Long, String>();
        if (ids.isEmpty())
        {
            return map;
        }
        for (Map<String, Object> row : orgNameMapper.selectExpertNames(ids))
        {
            map.put(MapRowUtils.asLong(row.get("id")), MapRowUtils.asString(row.get("name")));
        }
        return map;
    }

    /**
     * 批量取专业名称
     *
     * @param ids 专业ID集合
     * @return ID → 名称
     */
    private Map<Long, String> majorNamesOf(Collection<Long> ids)
    {
        Map<Long, String> map = new HashMap<Long, String>();
        if (ids.isEmpty())
        {
            return map;
        }
        for (Map<String, Object> row : orgNameMapper.selectMajorNames(ids))
        {
            map.put(MapRowUtils.asLong(row.get("id")), MapRowUtils.asString(row.get("name")));
        }
        return map;
    }
}
