/**
 * 06 快照与审定（B 线，6 张表）
 *
 * eval_snapshot / eval_rule_score / eval_verdict / wf_verdict_audit
 * eval_evidence_check / eval_sla_task
 *
 * 核心规则：快照只 INSERT + SHA-256 永不 UPDATE（两阶段写入后只读快照）；
 * 规则分引擎权重全走 eval_param_*；判定树 L1 > L2 > L3 短路求值只落一个 hit_level；
 * 滞回带双阈值防抖（带内维持上学年类别）。
 *
 * @author yly
 */
package com.ruoyi.sztb.snapshot;
