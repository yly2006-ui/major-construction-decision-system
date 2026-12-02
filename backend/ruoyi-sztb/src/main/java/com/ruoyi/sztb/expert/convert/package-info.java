/**
 * 05 专家与评审（B 线）· 转换层
 *
 * <p>一个聚合（实体）一个映射接口，接口名 = 实体名 + {@code Convert}：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalExpertConvert} —— eval_expert 专家库</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalExpertRelationConvert} —— eval_expert_relation 专家关联</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalExpertAccountConvert} —— eval_expert_account 专家账号（含批量建号）</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalReviewAssignConvert} —— eval_review_assign 专家分配</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalCoiSurveyConvert} —— eval_coi_survey 回避问卷</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalCoiHitConvert} —— eval_coi_hit 比对命中（只读）</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalConflictLogConvert} —— eval_conflict_log 冲突留痕</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalScoreConvert} —— eval_score 专家评分</li>
 *   <li>{@link com.ruoyi.sztb.expert.convert.EvalScoreDimConvert} —— eval_score_dim 维度明细（只读）</li>
 * </ul>
 *
 * <p>{@code CoiMatchVo}（比对结果聚合视图）由 {@code EvalCoiMatchServiceImpl} 组装，
 * 不属「单实体字段搬运」，故不设映射接口。
 *
 * @author yly
 */
package com.ruoyi.sztb.expert.convert;
