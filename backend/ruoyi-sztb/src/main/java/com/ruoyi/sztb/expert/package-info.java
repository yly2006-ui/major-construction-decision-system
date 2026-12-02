/**
 * 05 专家与评审（B 线，9 张表）
 *
 * eval_expert / eval_expert_relation / eval_expert_account / eval_review_assign
 * eval_coi_survey / eval_coi_hit / eval_conflict_log / eval_score / eval_score_dim
 *
 * 核心规则：COI 双防线（问卷四项强制申报 + 自动比对预检：同一家企业 ent_id 相等 > 名称完全相同 >
 * 曾用名完全相同，三档均为精确比对；1.0 命中只做人工预检、不落锁，自动落锁属 2.0 预留，见 a378eaf）；
 * 五维锚点评分（评语 >= 50 字、依据佐证材料填写并引用页码；材料不完整仅页面提醒，不限制结论类别）。
 *
 * @author yly
 */
package com.ruoyi.sztb.expert;
