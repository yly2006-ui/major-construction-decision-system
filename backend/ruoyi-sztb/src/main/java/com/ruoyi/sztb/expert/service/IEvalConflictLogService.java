package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.vo.EvalConflictLogVo;

/**
 * 冲突匹配与处置日志服务（模块 05，D3 ）
 *
 * 记录利益冲突的发现与处置。本表为**只追加**的证据表：
 * 只提供查询与新增，不提供修改与删除，写错了只能再追加一条更正记录。
 *
 * 一致性约定：新增方法为事务方法，会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalConflictLogService
{
    /**
     * 查询冲突处置日志列表
     *
     * @param query 查询条件（batchId / assignId / expertId / majorId / matchSource / actionTaken 精确）
     * @return 日志列表
     */
    List<EvalConflictLog> selectConflictLogList(EvalConflictLog query);

    /**
     * 按ID查询冲突处置日志
     *
     * @param id 日志ID
     * @return 日志，不存在返回 null
     */
    EvalConflictLog selectConflictLogById(Long id);

    /**
     * 新增冲突处置记录
     *
     * 传了 assignId 时，批次/专家/专业一律从分配单带出；
     * actionTaken=exempted 时必须填 exemptReason；
     * 处置动作会联动分配单状态（locked → 冲突锁定；re_assigned → 已重派；exempted → COI 状态置无冲突）。
     *
     * @param conflictLog 处置记录
     * @return 影响行数
     */
    int insertConflictLog(EvalConflictLog conflictLog);

    /**
     * 为冲突留痕响应补齐展示用名称（专家 / 批次 / 专业）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} /
     * {@code org_major}。本方法把本页所有 ID 去重后一次性取回名称再回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的冲突留痕响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalConflictLogVo> rows);
}
