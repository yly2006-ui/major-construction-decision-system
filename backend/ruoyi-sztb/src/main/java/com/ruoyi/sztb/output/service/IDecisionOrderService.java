package com.ruoyi.sztb.output.service;

import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderVo;
import java.util.List;

/**
 * 决策单服务（模块 07）
 *
 * <p>每个专业一张决策单：本年结论 + 得分 + 与上年对比 + 行动任务头。
 *
 * <p>教务处只能「采纳原类别」或「调整为新类别」，不记录调整后的分数值（库设计里也没有该字段），
 * 调整必须填写理由；任务进度由专业负责人自填，不做「是否真完成」的硬校验。
 *
 * @author yly
 */
public interface IDecisionOrderService
{

    /**
     * 查询决策单列表（批次/学年/专业/学院/状态精确）
     *
     * @param query
     * @return 结果
     */
    List<DecisionOrder> selectList(DecisionOrder query);

    /**
     * 按决策单ID查询
     *
     * @param orderId
     * @return 结果
     */
    DecisionOrder selectById(Long orderId);

    /**
     * 按决策单ID查询，并复核当前登录人的行级可见范围
     *
     * <p>与 {@link #selectList} 同一套口径（学院管理员＝本院、专业负责人＝本专业，
     * 教务处 / 校领导 / 超管不受限）。供详情这类「按 ID 直取」的接口使用 ——
     * 不复核的话改一下 URL 里的 orderId 就能看到别学院的决策单。
     *
     * <p>查不到、或当前用户不可见时都抛 {@code ServiceException}，不返回 null。
     *
     * @param orderId 决策单ID
     * @return 决策单实体（已确认当前用户可见）
     */
    DecisionOrder selectVisibleById(Long orderId);

    /**
     * 查询决策单下拉候选（新增行动任务表单的「决策单ID」下拉，台账筛选栏亦可复用）
     *
     * <p>候选默认<b>只出未闭环</b>的决策单：已闭环（closed）的单子不再作为执行中的单子跟踪，
     * 往里挂新任务只会挂出孤儿行。要看历史闭环单时把 {@code includeClosed} 传 true。
     *
     * <p>响应带四个名称（批次 / 学年 / 专业 / 学院）与服务端拼好的 {@code label}，
     * 前端选完单子即可直接回显专业 / 学院 / 学年。
     *
     * @param majorId       专业ID，null 表示不过滤
     * @param collegeId     学院ID，null 表示不过滤
     * @param includeClosed 是否包含已闭环的决策单
     * @return 候选列表（名称已回填，label 已拼好）
     */
    List<DecisionOrderOptionVo> orderOptions(Long majorId, Long collegeId, boolean includeClosed);

    /**
     * 按专业查历史决策单（跨学年滚动链路，按学年倒序）
     *
     * @param majorId
     * @return 结果
     */
    List<DecisionOrder> selectByMajor(Long majorId);

    /**
     * 按专业查历史决策单，并复核当前登录人的行级可见范围
     *
     * <p>{@code majorId} 是路径参数，不复核的话拿任意专业ID就能读出它逐年的决策类别与分数。
     * 不可见时抛 {@code ServiceException}。
     *
     * @param majorId 专业ID
     * @return 该专业的历年决策单（按学年倒序）
     */
    List<DecisionOrder> selectByMajorVisible(Long majorId);

    /**
     * 按审定记录生成决策单（已生成则返回既有记录，不重复建单）
     *
     * @param verdictId
     * @return 结果
     */
    DecisionOrder generateByVerdict(Long verdictId);

    /**
     * 教务处调整结论类别（理由必填，留痕）
     *
     * @param orderId
     * @param category
     * @param adjustReason
     * @return 影响条数
     */
    int adjust(Long orderId, String category, String adjustReason);

    /**
     * 决策单闭环
     *
     * @param orderId
     * @return 影响条数
     */
    int close(Long orderId);

    /**
     * 为决策单响应补齐展示用名称（批次 / 学年 / 专业 / 学院）
     *
     * <p>B 线业务表只存外键 ID，名称在 A 线 {@code eval_batch} / {@code eval_school_year} /
     * {@code org_major} / {@code org_college}。本方法把本页所有 ID 去重后一次性取回名称再原地回填，
     * <b>不是逐行查库</b>。单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的决策单响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<DecisionOrderVo> rows);
}
