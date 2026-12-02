-- =============================================================================
-- 专家评语字数下限归零（取消「必须多于 50 字」）
-- 2026-11-16 · 杨礼跃
--
-- 【背景】2026-11 四图一表测试问题记录清单第 7 条（甲方新需求）：
--   「评审结论是否取消限定 50 个字数以上？同时右下角的取消建议改为返回。」
--   按钮文案已在前端改为「返回」；本次把字数下限一并取消。
--
-- 【口径】取消的是**字数下限**，不是「评语可以空着」：
--   EvalScoreServiceImpl#submitScore 仍要求评语非空，只是不再校验长度。
--   参数取 0 即不设下限；前端评分页通过 GET /sztb/expert/score/commentRule
--   读取该值（返回 unlimited=true），提示与拦截自动跟随，无需发版。
--
-- 【实现】参数是版本化的：旧行置 is_current='0' 并补 effective_to，
--   新插一行 param_value='0' 且 is_current='1'。不原地改值。
--   本脚本幂等：已存在 value='0' 的当前行时不再插入。
--
-- 【回滚】把 param_value 改回 '50' 再走一次同样的流程（或参数管理页提交一次变更）。
--
-- 【执行前自检】
--   SELECT id, param_key, param_value, param_version, is_current
--     FROM eval_param_value WHERE param_key = 'score.commentMinLength'
--    ORDER BY id DESC;
-- =============================================================================

-- 1) 退役当前生效版本
UPDATE `eval_param_value`
   SET `is_current` = '0',
       `effective_to` = NOW(),
       `update_by` = 'admin',
       `update_time` = NOW()
 WHERE `param_key` = 'score.commentMinLength'
   AND `year_id` = 0
   AND `batch_id` = 0
   AND `is_current` = '1'
   AND `param_value` <> '0';

-- 2) 插入新版本（幂等：已经是 0 就不再插）
INSERT INTO `eval_param_value`
  (`param_id`, `param_key`, `year_id`, `batch_id`, `param_value`, `param_version`,
   `effective_from`, `effective_to`, `is_current`, `change_reason`, `change_user_id`,
   `change_time`, `create_by`, `create_time`, `remark`)
SELECT 34, 'score.commentMinLength', 0, 0, '0',
       CONCAT('v', DATE_FORMAT(NOW(), '%Y%m%d%H%i%s')),
       NOW(), NULL, '1',
       '甲方 2026-11 测试问题清单第 7 条：评审结论取消限定 50 个字数以上',
       NULL, NOW(), 'admin', NOW(),
       '值为 0 表示不设字数下限，仅要求评语非空；改回 50 即恢复原口径'
  FROM DUAL
 WHERE NOT EXISTS (
        SELECT 1 FROM (SELECT * FROM `eval_param_value`) t
         WHERE t.`param_key` = 'score.commentMinLength'
           AND t.`year_id` = 0
           AND t.`batch_id` = 0
           AND t.`is_current` = '1'
           AND t.`param_value` = '0'
       );
