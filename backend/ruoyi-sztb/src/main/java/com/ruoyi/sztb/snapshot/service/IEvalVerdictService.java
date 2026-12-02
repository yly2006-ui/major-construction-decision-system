package com.ruoyi.sztb.snapshot.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBatchBo;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.snapshot.domain.vo.EvalRuleScoreVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditBatchResultVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictOptionVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditVo;

/**
 * 规则分与审定服务（模块 06）
 *
 * 职责链：
 * <ol>
 *   <li>{@link #calcRuleScore} —— 以快照为输入算规则分（五维自评加权 + 红线预扫描）；</li>
 *   <li>{@link #generateVerdict} —— 加权汇总 + 判定树 L1&gt;L2&gt;L3 短路 + 滞回带 → 系统建议类别；</li>
 *   <li>{@link #submitGateAudit} —— 双闸门逐级推进（学院初审 → 交叉审核 → 教务处审定）；</li>
 * </ol>
 * 审定通过即更新最终类别；三张清单与决策单的生成由模块 07 侧消费审定结果。
 *
 * @author yly
 */
public interface IEvalVerdictService
{
    /**
     * 计算规则分（以最新快照为输入）
     *
     * 五维档位 = 专业负责人能力表自评（fill_ability_self）的锚点档位直取（2026-09-26 会议拍板），
     * 五维必须齐全；专家评分只进 expert_avg（selectFinalScores，终评任务口径），两路输入分离，
     * 因此规则分计算不再依赖专家是否已评分。同时执行红线预扫描
     * （指标明细来自 A 线 imp_row_data，当前为空则不命中）。
     *
     * @param submissionId 提报册ID
     * @return 规则分记录
     */
    EvalRuleScore calcRuleScore(Long submissionId);

    /**
     * 生成审定记录（判定树 + 滞回带 → 系统建议类别）
     *
     * L1 红线命中强制「结构调整」；L2 战略需求命中候选「重点强化」；
     * L3 按加权分对照分界线。滞回带内维持上学年类别（连续越出才迁移）。
     *
     * @param submissionId 提报册ID
     * @return 审定记录
     */
    EvalVerdict generateVerdict(Long submissionId);

    /**
     * 查询审定记录列表
     *
     * @param query 查询条件（batchId / majorId / verdictStatus 精确）
     * @return 审定列表，最新在前
     */
    List<EvalVerdict> selectVerdictList(EvalVerdict query);

    /**
     * 查询审定详情（含闸门留痕之外的审定本体）
     *
     * @param verdictId 审定记录ID
     * @return 审定记录，不存在返回 null
     */
    EvalVerdict selectVerdictById(Long verdictId);

    /**
     * 审定记录对当前登录人是否可见
     *
     * <p>供「按 ID 直取」的详情 / 闸门留痕接口做行级复核：列表能靠条件过滤，
     * 详情只有 ID，取到对象后须再校验一次，否则学院管理员改 URL 里的 ID 就能读走别院审定。
     *
     * @param verdict 审定记录
     * @return 不可见时返回中文原因；可见返回 null（入参为 null 视为「不存在」）
     */
    String verdictVisibleError(EvalVerdict verdict);

    /**
     * 查询审定记录的闸门留痕
     *
     * @param verdictId 审定记录ID
     * @return 留痕列表，最新在前
     */
    List<WfVerdictAudit> selectGateAudits(Long verdictId);

    /**
     * 查询可生成决策单的审定记录下拉候选（「生成决策单」表单的「审定记录ID」选择器用）
     *
     * <p>候选 = 审定已通过（approved）且最终类别非空的审定记录，与写路径
     * {@code DecisionOrderServiceImpl#generateByVerdict} 的前置校验严格对齐：候选里选得到的，
     * 提交就必须能成功。不做类别过滤——培育观察（incubating）同样能生成决策单，只是不进三张清单。
     *
     * <p>默认只出<b>还没生成过决策单</b>的审定：生成接口对同一审定记录是幂等的，
     * 已生成的行留在候选里只会让用户以为「点了没反应」。传 {@code includeGenerated=true} 时全量返回，
     * 那些项带非空 {@code orderId} / {@code orderCode}，前端置灰即可。
     *
     * <p>响应带四个名称（批次 / 学年 / 专业 / 学院）与服务端拼好的 {@code label}，
     * 前端选完就能回显「这张决策单会落到哪个专业 / 学院」——生成时这几项不必回传，
     * 服务端一律从审定记录带出。
     *
     * @param batchId          批次ID，null 表示不过滤
     * @param majorId          专业ID，null 表示不过滤
     * @param collegeId        学院ID，null 表示不过滤
     * @param includeGenerated 是否包含已生成过决策单的审定
     * @return 候选列表（名称与 label 已回填），最多 500 条
     */
    List<EvalVerdictOptionVo> selectOrderCandidates(Long batchId, Long majorId, Long collegeId,
                                                    boolean includeGenerated);

    /**
     * 为审定响应补齐展示用名称（批次 / 专业 / 学院）
     *
     * <p>B 线业务表只存外键 ID，名称在 A 线 {@code org_major} / {@code org_college} / {@code eval_batch}。
     * 本方法把本页所有 ID 去重后一次性取回名称再回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的审定响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalVerdictVo> rows);

    /**
     * 为规则分响应补齐展示用名称（批次 / 专业）
     *
     * <p>按去重 ID 批量取名后原地回填，单条详情传单元素列表。
     * 名称在 A 线 {@code eval_batch} / {@code org_major}，本方法不是逐行查库。
     *
     * @param rows 已由 Convert 转换完成的规则分响应列表（原地回填，不返回新集合）
     */
    void fillRuleScoreNames(List<EvalRuleScoreVo> rows);

    /**
     * 为闸门留痕响应补齐展示用名称（批次 / 专业）
     *
     * <p>按去重 ID 批量取名后原地回填，单条详情传单元素列表。
     * 名称在 A 线 {@code eval_batch} / {@code org_major}，本方法不是逐行查库。
     *
     * @param rows 已由 Convert 转换完成的闸门留痕响应列表（原地回填，不返回新集合）
     */
    void fillGateAuditNames(List<WfVerdictAuditVo> rows);

    /**
     * 提交一次闸门审核
     *
     * college 通过后进教务处审定（不做交叉审核，只接受 college / office 两种闸门）；
     * office 通过即审定完成（可携带调整后类别）。
     * 教务处审定调整类别必须填写理由。
     *
     * @param audit 审核留痕（verdictId / gateType / auditResult 必填）
     * @return 影响行数
     */
    int submitGateAudit(WfVerdictAudit audit);

    /**
     * 批量提交闸门审核（逐单独立事务、允许部分成功）
     *
     * <p>逐单复用 {@link #submitGateAudit} 的全套校验与留痕：闸门顺序、学院初审行级收窄、
     * 并发幂等（{@code updateStatusIfMatch}）一个不少。某单失败只记该单原因，不影响其余单。
     *
     * <p><b>整批一个事务会把「部分成功」变成「一损俱损」</b>，所以批量入口自身不加事务，
     * 靠自代理调用让单条上的 {@code @Transactional} 各自生效。
     *
     * <p>入参 {@code verdictIds} 先去重保序再处理；批量只走「按系统建议通过」，
     * 携带 {@code finalCategory} 的调整请求直接报错（改判须逐条填理由，请走单条接口）。
     *
     * @param bo 批量提交入参（gateType / auditResult 必填，verdictIds 上限 50）
     * @return 逐单结果明细与成功 / 失败计数
     */
    R<WfVerdictAuditBatchResultVo> submitGateAuditBatch(WfVerdictAuditBatchBo bo);

    /**
     * 查询规则分列表
     *
     * @param query 查询条件（batchId / majorId / submissionId 精确）
     * @return 规则分列表
     */
    List<EvalRuleScore> selectRuleScoreList(EvalRuleScore query);

    /**
     * 按ID查询规则分
     *
     * @param id 主键
     * @return 规则分记录
     */
    EvalRuleScore selectRuleScoreById(Long id);
}
