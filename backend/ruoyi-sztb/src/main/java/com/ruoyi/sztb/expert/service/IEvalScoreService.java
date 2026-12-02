package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreVo;

/**
 * 专家评分服务（模块 05 / T05-6）
 *
 * 业务主线：COI 申报 → 评分暂存 → 提交锁定 → 计入汇总。
 * 主要约束：
 * <ul>
 *   <li>一份评审任务只能有一条评分（uk_score_assign）；</li>
 *   <li>COI 问卷未提交、或任务处于冲突锁定态时，不允许评分；</li>
 *   <li>总分由五维按 weights.* 参数加权得出，前端传值无效；</li>
 *   <li>提交时评语不得少于 score.commentMinLength 个字；材料引用 comment_ref 依据佐证材料填写，非必填（3dc361f 解除）；</li>
 *   <li>材料不完整仅置 materialIncompleteFlag 供页面提醒，不限制结论类别（3dc361f 解除）；</li>
 *   <li>提交后锁定，只能由后续审定环节处理。</li>
 * </ul>
 *
 * 一致性约定：所有写方法都是事务方法并写审计
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalScoreService
{
    /**
     * 查询评分列表
     *
     * @param query 查询条件（batchId/majorId/expertId/scoreStatus 精确，assignId 精确）
     * @return 评分列表（不含五维明细）
     */
    List<EvalScore> selectScoreList(EvalScore query);

    /**
     * 按ID查询评分详情（含五维明细）
     *
     * @param scoreId 评分ID
     * @return 评分，不存在返回 null
     */
    EvalScore selectScoreById(Long scoreId);

    /**
     * 按评审任务查询评分（专家端进入评分页时判定是否已评）
     *
     * @param assignId 评审任务ID
     * @return 评分，不存在返回 null
     */
    EvalScore selectScoreByAssignId(Long assignId);

    /**
     * 新增评分（存为暂存态，可反复修改后再提交）
     *
     * 校验：任务存在且未被 COI 锁定；该任务尚未评分；已提交 COI 问卷；
     * 五维明细齐全且档位 1-5；总分由服务端按参数权重计算。
     *
     * @param score 评分（含 dims 五维明细）
     * @return 影响行数
     */
    int insertScore(EvalScore score);

    /**
     * 修改评分（仅暂存态可改，五维明细整体重建）
     *
     * @param score 评分（scoreId 必填，可只传要改的字段）
     * @return 影响行数
     */
    int updateScore(EvalScore score);

    /**
     * 提交评分（提交后锁定，并联动分配单状态为已提交）
     *
     * 提交前的硬校验：评语字数、材料引用、材料不完整时的结论限制。
     *
     * @param scoreId 评分ID
     * @return 影响行数
     */
    int submitScore(Long scoreId);

    /**
     * 删除评分（连同五维明细一起删，仅暂存态可删）
     *
     * @param scoreId 评分ID
     * @return 影响行数
     */
    int deleteScoreById(Long scoreId);

    /**
     * 为评分响应补齐展示用名称（专家 / 批次 / 专业）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} /
     * {@code org_major}。本方法把本页所有 ID 去重后一次性取回名称再回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的评分响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalScoreVo> rows);

    /**
     * 查询当前生效的评语字数下限（参数 score.commentMinLength）
     *
     * <p>给专家端评分页取口径用：下限写在前端等于把参数变成摆设，
     * 改成「后端给值、前端照着提示」后，调整（含取消）下限只需要改参数，不用发版。
     *
     * @return 字数下限；0 表示不设下限（仅要求评语非空）
     */
    int getCommentMinLength();
}
