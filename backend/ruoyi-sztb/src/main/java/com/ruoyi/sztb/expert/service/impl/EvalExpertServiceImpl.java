package com.ruoyi.sztb.expert.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertVo;
import com.ruoyi.sztb.expert.mapper.EvalExpertAccountMapper;
import com.ruoyi.sztb.expert.mapper.EvalExpertMapper;
import com.ruoyi.sztb.expert.mapper.EvalExpertRelationMapper;
import com.ruoyi.sztb.expert.mapper.EvalReviewAssignMapper;
import com.ruoyi.sztb.expert.service.IEvalExpertService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家档案服务实现
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalExpertServiceImpl implements IEvalExpertService
{

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认来源：人工填报 */
    private static final String SOURCE_MANUAL = "manual";

    /** 默认状态：启用 */
    private static final String STATUS_ACTIVE = "active";

    /** 专家编码前缀 */
    private static final String CODE_PREFIX = "EXP-";

    /** 自动生成编码时的最大尝试次数 */
    private static final int CODE_GENERATE_MAX_TRY = 1000;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_EXPERT = "eval_expert";

    /** 姓名列长度上限 */
    private static final int NAME_MAX_LENGTH = 50;

    @Autowired
    private EvalExpertMapper expertMapper;

    @Autowired
    private EvalExpertAccountMapper accountMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private EvalExpertRelationMapper relationMapper;

    @Autowired
    private EvalReviewAssignMapper reviewAssignMapper;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public List<EvalExpert> selectExpertList(EvalExpert query)
    {
        EvalExpert condition = query == null ? new EvalExpert() : query;
        return expertMapper.selectList(Wrappers.<EvalExpert>lambdaQuery()
                .eq(EvalExpert::getDelFlag, DEL_FLAG_NORMAL)
                .like(StringUtils.isNotEmpty(condition.getExpertCode()), EvalExpert::getExpertCode,
                        condition.getExpertCode())
                .like(StringUtils.isNotEmpty(condition.getExpertName()), EvalExpert::getExpertName,
                        condition.getExpertName())
                .like(StringUtils.isNotEmpty(condition.getOrgName()), EvalExpert::getOrgName, condition.getOrgName())
                .eq(StringUtils.isNotEmpty(condition.getExpertType()), EvalExpert::getExpertType,
                        condition.getExpertType())
                .eq(StringUtils.isNotEmpty(condition.getExpertStatus()), EvalExpert::getExpertStatus,
                        condition.getExpertStatus())
                .eq(StringUtils.isNotEmpty(condition.getSourceType()), EvalExpert::getSourceType,
                        condition.getSourceType())
                .orderByDesc(EvalExpert::getExpertId));
    }

    @Override
    public EvalExpert selectExpertById(Long expertId)
    {
        if (expertId == null)
        {
            return null;
        }
        return expertMapper.selectOne(Wrappers.<EvalExpert>lambdaQuery()
                .eq(EvalExpert::getExpertId, expertId)
                .eq(EvalExpert::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    @Override
    public Set<Long> selectExistingExpertIds(Collection<Long> expertIds)
    {
        if (expertIds == null || expertIds.isEmpty())
        {
            return Collections.emptySet();
        }
        List<EvalExpert> experts = expertMapper.selectList(Wrappers.<EvalExpert>lambdaQuery()
                .select(EvalExpert::getExpertId)
                .in(EvalExpert::getExpertId, expertIds)
                .eq(EvalExpert::getDelFlag, DEL_FLAG_NORMAL));
        Set<Long> existingIds = new HashSet<Long>();
        for (EvalExpert expert : experts)
        {
            existingIds.add(expert.getExpertId());
        }
        return existingIds;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertExpert(EvalExpert expert)
    {
        validateExpert(expert);

        // 编码留空则自动生成；填了则必须唯一
        String expertCode = StringUtils.trim(expert.getExpertCode());
        if (StringUtils.isEmpty(expertCode))
        {
            expertCode = generateExpertCode();
        }
        else if (expertMapper.countByCode(expertCode) > 0)
        {
            throw new ServiceException(StringUtils.format("专家编码已存在：{}", expertCode));
        }
        expert.setExpertCode(expertCode);

        expert.setExpertId(null);
        if (StringUtils.isEmpty(expert.getSourceType()))
        {
            expert.setSourceType(SOURCE_MANUAL);
        }
        if (StringUtils.isEmpty(expert.getExpertStatus()))
        {
            expert.setExpertStatus(STATUS_ACTIVE);
        }
        expert.setDelFlag(DEL_FLAG_NORMAL);

        int rows = expertMapper.insert(expert);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ADD, BIZ_TYPE_EXPERT,
                expert.getExpertId(), expert.getExpertCode(), null, expert, false);
        log.info("专家档案已新增：expertId={}, expertCode={}", expert.getExpertId(), expert.getExpertCode());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateExpert(EvalExpert expert)
    {
        if (expert == null || expert.getExpertId() == null)
        {
            throw new ServiceException("专家ID不能为空");
        }
        EvalExpert existing = selectExpertById(expert.getExpertId());
        if (existing == null)
        {
            throw new ServiceException("专家不存在或已删除");
        }
        if (StringUtils.isNotEmpty(expert.getExpertCode())
                && !expert.getExpertCode().equals(existing.getExpertCode()))
        {
            throw new ServiceException("专家编码不允许修改，如需变更请新建专家");
        }
        // 部分更新：把校验必需字段按原值补齐后再校验，
        // 否则「只改职称」这种请求会被误判为「专家姓名不能为空」
        expert.setExpertCode(existing.getExpertCode());
        if (StringUtils.isEmpty(expert.getExpertName()))
        {
            expert.setExpertName(existing.getExpertName());
        }
        if (StringUtils.isEmpty(expert.getExpertType()))
        {
            expert.setExpertType(existing.getExpertType());
        }
        // 删除标志不允许通过修改接口改动
        expert.setDelFlag(null);
        validateExpert(expert);

        int rows = expertMapper.updateById(expert);
        EvalExpert updated = selectExpertById(expert.getExpertId());
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_EDIT, BIZ_TYPE_EXPERT,
                expert.getExpertId(), existing.getExpertCode(), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteExpertById(Long expertId)
    {
        EvalExpert existing = selectExpertById(expertId);
        if (existing == null)
        {
            throw new ServiceException("专家不存在或已删除");
        }

        // 防孤儿：已参与评审的专家不允许删除，否则任务分配/评分会指向一个已删专家
        long assignCount = expertMapper.countReviewAssign(expertId);
        long scoreCount = expertMapper.countScore(expertId);
        if (assignCount > 0 || scoreCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该专家已参与评审（任务分配 {} 条、评分 {} 条），不允许删除；如需退出评审请把状态改为停用或黑名单",
                    assignCount, scoreCount));
        }

        long relationCount = expertMapper.countRelation(expertId);
        if (relationCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该专家已登记 {} 条企业关系，删除前请先清理这些关系记录（它们用于 COI 冲突比对）", relationCount));
        }

        // 账号是后来才加的功能（建号同步建 sys_user），删除校验漏了它：
        // 不拦的话会留下指向已删专家的账号 + 仍可登录的 sys_user，成为悬空引用。
        long accountCount = accountMapper.selectCount(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(EvalExpertAccount::getExpertId, expertId));
        if (accountCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该专家已存在 {} 个专家账号，删除后账号会指向已删专家；请先删除账号（删除账号会同步停用其系统用户）",
                    accountCount));
        }

        EvalExpert update = new EvalExpert();
        update.setExpertId(expertId);
        update.setDelFlag(DEL_FLAG_DELETED);
        int rows = expertMapper.updateById(update);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_DELETE, BIZ_TYPE_EXPERT,
                expertId, existing.getExpertCode(), existing, null, false);
        log.info("专家档案已逻辑删除：expertId={}, expertCode={}", expertId, existing.getExpertCode());
        return rows;
    }

    // ==================== 内部方法 ====================

    /**
     * 专家档案字段校验
     *
     * @param expert 专家档案
     */
    private void validateExpert(EvalExpert expert)
    {
        if (expert == null)
        {
            throw new ServiceException("专家档案不能为空");
        }
        if (StringUtils.isEmpty(expert.getExpertName()))
        {
            throw new ServiceException("专家姓名不能为空");
        }
        if (expert.getExpertName().length() > NAME_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("专家姓名长度不能超过 {} 个字符", NAME_MAX_LENGTH));
        }
        if (StringUtils.isEmpty(expert.getExpertType())
                || sztbDictMapper.existsDictValue(SztbDictTypes.EXPERT_TYPE, expert.getExpertType()) == null)
        {
            throw new ServiceException(StringUtils.format("专家类型非法：{}", expert.getExpertType()));
        }
        if (StringUtils.isNotEmpty(expert.getExpertStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.EXPERT_STATUS, expert.getExpertStatus()) == null)
        {
            throw new ServiceException(StringUtils.format("专家状态非法：{}", expert.getExpertStatus()));
        }
        if (StringUtils.isNotEmpty(expert.getSourceType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DATA_SOURCE, expert.getSourceType()) == null)
        {
            throw new ServiceException(StringUtils.format("来源类型非法：{}", expert.getSourceType()));
        }
        if (StringUtils.isNotEmpty(expert.getPhone())
                && !expert.getPhone().matches("^[0-9+\\-() ]{5,32}$"))
        {
            throw new ServiceException(StringUtils.format("联系电话格式非法：{}", expert.getPhone()));
        }
        if (StringUtils.isNotEmpty(expert.getEmail())
                && !expert.getEmail().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
        {
            throw new ServiceException(StringUtils.format("邮箱格式非法：{}", expert.getEmail()));
        }
    }

    /**
     * 生成下一个可用的专家编码（EXP-001 起，跳过已占用的）
     *
     * 注意：唯一键 uk_expert_code 不区分 del_flag，所以这里按"全表已占用"判断，
     * 已逻辑删除的编码不会被复用。
     *
     * @return 可用编码
     */
    private String generateExpertCode()
    {
        for (int i = 1; i <= CODE_GENERATE_MAX_TRY; i++)
        {
            String candidate = CODE_PREFIX + String.format("%03d", i);
            if (expertMapper.countByCode(candidate) == 0)
            {
                return candidate;
            }
        }
        throw new ServiceException("专家编码已用尽，请手工指定编码");
    }

    /**
     * 专家列表/详情富化：补 COI 关系数 / 挂靠企业名称 / COI 状态三个派生列
     *
     * COI 状态取该专家名下全部分配单的最坏 coi_status：hit > cleared > unfilled；
     * 无分配单为 null。整页两次批量查询，无 N+1。
     */
    @Override
    public void fillExpertListExtras(List<EvalExpertVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        for (EvalExpertVo row : rows)
        {
            if (row.getExpertId() != null)
            {
                expertIds.add(row.getExpertId());
            }
        }
        if (expertIds.isEmpty())
        {
            return;
        }

        // 1) 企业关系：条数 + 企业名称（entId>0 查企业表取名称，entId=0 用手填名称）
        Map<Long, List<EvalExpertRelation>> relationsByExpert = new LinkedHashMap<>();
        List<EvalExpertRelation> relations = relationMapper.selectList(Wrappers.<EvalExpertRelation>lambdaQuery()
                .in(EvalExpertRelation::getExpertId, expertIds));
        Set<Long> entIds = new HashSet<>();
        for (EvalExpertRelation r : relations)
        {
            relationsByExpert.computeIfAbsent(r.getExpertId(), k -> new ArrayList<>()).add(r);
            if (r.getEntId() != null && r.getEntId() > 0)
            {
                entIds.add(r.getEntId());
            }
        }
        Map<Long, String> entNames = entIds.isEmpty()
                ? Collections.emptyMap() : orgNameService.enterpriseNames(entIds);

        // 2) COI 状态：该专家名下全部分配单的最坏 coi_status（hit > cleared > unfilled）
        Map<Long, String> worstCoi = new LinkedHashMap<>();
        List<EvalReviewAssign> assigns = reviewAssignMapper.selectList(Wrappers.<EvalReviewAssign>lambdaQuery()
                .select(EvalReviewAssign::getExpertId, EvalReviewAssign::getCoiStatus)
                .in(EvalReviewAssign::getExpertId, expertIds));
        for (EvalReviewAssign a : assigns)
        {
            if (a.getExpertId() == null || StringUtils.isEmpty(a.getCoiStatus()))
            {
                continue;
            }
            String worst = worstCoi.get(a.getExpertId());
            if (worst == null || rankCoi(a.getCoiStatus()) > rankCoi(worst))
            {
                worstCoi.put(a.getExpertId(), a.getCoiStatus());
            }
        }

        for (EvalExpertVo row : rows)
        {
            List<EvalExpertRelation> rs = relationsByExpert.get(row.getExpertId());
            if (rs != null && !rs.isEmpty())
            {
                row.setRelationCount(rs.size());
                List<String> names = new ArrayList<>();
                for (EvalExpertRelation r : rs)
                {
                    if (r.getEntId() != null && r.getEntId() > 0)
                    {
                        String name = entNames.get(r.getEntId());
                        names.add(StringUtils.isNotEmpty(name) ? name : ("企业#" + r.getEntId()));
                    }
                    else if (StringUtils.isNotEmpty(r.getEntNameText()))
                    {
                        names.add(r.getEntNameText());
                    }
                }
                row.setEnterpriseNames(String.join("、", names));
            }
            row.setCoiStatus(worstCoi.get(row.getExpertId()));
        }
    }

    /** COI 状态恶劣程度：hit(2) > cleared(1) > unfilled/其他(0) */
    private int rankCoi(String coiStatus)
    {
        if ("hit".equals(coiStatus))
        {
            return 2;
        }
        if ("cleared".equals(coiStatus))
        {
            return 1;
        }
        return 0;
    }
}
