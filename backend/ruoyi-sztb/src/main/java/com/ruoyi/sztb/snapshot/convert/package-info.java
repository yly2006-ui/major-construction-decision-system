/**
 * 06 快照与审定（B 线）· 转换层
 *
 * <p>一个聚合（实体）一个映射接口，接口名 = 实体名 + {@code Convert}：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.snapshot.convert.EvalSnapshotConvert} —— eval_snapshot 填报快照</li>
 *   <li>{@link com.ruoyi.sztb.snapshot.convert.EvalVerdictConvert} —— eval_verdict 审定结论</li>
 *   <li>{@link com.ruoyi.sztb.snapshot.convert.EvalRuleScoreConvert} —— eval_rule_score 规则分留痕（只读）</li>
 *   <li>{@link com.ruoyi.sztb.snapshot.convert.WfVerdictAuditConvert} —— wf_verdict_audit 闸门审核留痕</li>
 * </ul>
 *
 * <p>本模块未纳入映射接口的实体：{@code eval_evidence_check}（举证核查）与
 * {@code eval_sla_task}（时限任务）只由服务端写留痕，不对外出 Vo；{@code eval_submission}
 * （被评对象）由 A 线维护，B 线只回填 {@code snapshot_id} 单字段、也不出 Vo。
 * 三者都没有「入参 → 实体」或「实体 → 响应」的映射需求，故不设接口；
 * 后续启用 SLA / 抽验 / 滞回等逻辑时，按同一约定补 {@code XxxConvert} 即可。
 *
 * @author yly
 */
package com.ruoyi.sztb.snapshot.convert;
