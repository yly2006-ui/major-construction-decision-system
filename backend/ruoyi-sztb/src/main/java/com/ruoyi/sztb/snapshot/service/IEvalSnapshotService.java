package com.ruoyi.sztb.snapshot.service;

import java.util.List;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.vo.EvalSnapshotVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegritySummaryVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegrityVo;

/**
 * 年度数据快照服务（模块 06）
 *
 * 快照是把册子当时的全部数据（含评分、参数版本）打包冻结的证据，
 * 冻结后一切后续计算（规则分、判定）都以快照为输入，保证结论可复算。
 *
 * <b>两条铁律</b>：
 * <ol>
 *   <li>只 INSERT，永不 UPDATE——本服务与 Mapper 都没有 update 方法；</li>
 *   <li>冻结即回填 {@code eval_submission.snapshot_id}（两阶段写入的第二次写入，
 *       这是 B 线唯一允许写 A 线表的字段）。</li>
 * </ol>
 *
 * @author yly
 */
public interface IEvalSnapshotService
{
    /**
     * 冻结快照
     *
     * 收集册子基础信息、已提交评分摘要、当前参数值，打包为 payload_json
     * 并算 SHA-256；版本号取参数 snapshot.date（同日同册只能冻结一次）。
     *
     * @param submissionId 提报册ID
     * @return 新建的快照
     */
    EvalSnapshot freeze(Long submissionId);

    /**
     * 解除冻结（教务可回退，会议七-7）
     *
     * 删除最新一条快照记录（回退语义用 DELETE，仍不违反"永不 UPDATE"）、
     * 清空册子的 snapshot_id，恢复册子可修改状态。
     *
     * 高危操作：审计 sensitive=true。
     *
     * @param submissionId 提报册ID
     * @return 被删除的快照
     */
    EvalSnapshot unfreeze(Long submissionId);

    /**
     * 查询快照列表
     *
     * @param query 查询条件（batchId / majorId / submissionId / snapshotVersion）
     * @return 快照列表，最新在前
     */
    List<EvalSnapshot> selectSnapshotList(EvalSnapshot query);

    /**
     * 按ID查询快照
     *
     * @param snapshotId 快照ID
     * @return 快照，不存在返回 null
     */
    EvalSnapshot selectSnapshotById(Long snapshotId);

    /**
     * 为快照响应补齐展示用名称（批次 / 学年 / 专业）
     *
     * <p>按去重 ID 批量取名后原地回填，单条详情传单元素列表。
     * 名称在 A 线 {@code eval_batch} / {@code eval_school_year} / {@code org_major}，
     * 本方法不是逐行查库。
     *
     * @param rows 已由 Convert 转换完成的快照响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalSnapshotVo> rows);

    /**
     * 为快照响应补齐规则分档位（按 snapshot_id 从 {@code eval_rule_score} 批量取）
     *
     * <p><b>为什么要在这里补</b>：快照表自己的 {@code rule_level} 列在真实流程下恒为空
     * ——定格（第 4 步）发生在计算规则分（第 5 步）之前，那一刻根本没有规则分可填，
     * 而「快照只 INSERT 不 UPDATE」的铁律又堵死了事后回填。规则分实际落在
     * {@code eval_rule_score}，并通过 {@code snapshot_id} 回指快照（证据链）。
     * 列表/详情接口在展示层补值，表结构不动、铁律不破。
     *
     * <p>按 {@code snapshot_id}（而非 {@code submission_id}）关联：同一册子解冻重冻后
     * 规则分会被级联删除再重算，只有快照 ID 是一一对应的。
     *
     * @param rows 已由 Convert 转换完成的快照响应列表（原地回填，不返回新集合）
     */
    void fillRuleLevels(List<EvalSnapshotVo> rows);

    /**
     * 校验单条快照的完整性（读回原文 → 重算 SHA-256 → 与登记值比对）
     *
     * <p>这是「存原文 + 存指纹」这套机制唯一的对账入口。冻结时写下 hash，如果不校验，
     * 机制就只有记账没有对账，防篡改形同虚设。
     *
     * <p>早期快照（载荷无 {@code schemaVersion}）返回 {@code LEGACY}，不做真伪判定：
     * 它们产生于 {@code payload_json} 还是 json 类型的时期，字节已被数据库重排，
     * 用现在的文本重算必然不等，但这不代表内容被篡改。历史 hash 不回填——回填等于
     * 把已经变形的字节认证成原件。
     *
     * @param snapshotId 快照ID
     * @return 校验结果（含状态与双方 hash）
     */
    SnapshotIntegrityVo verifyIntegrity(Long snapshotId);

    /**
     * 批量校验快照完整性
     *
     * <p>只返回不一致的明细；一致的只计数，避免响应被几十条正常记录撑爆。
     *
     * @param batchId 批次ID，为空表示全量（全量有条数上限，防止一次性把大载荷全读进内存）
     * @return 汇总结果
     */
    SnapshotIntegritySummaryVo verifyIntegrityBatch(Long batchId);
}
