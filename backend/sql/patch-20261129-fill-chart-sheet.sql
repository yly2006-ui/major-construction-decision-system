-- =============================================================================
-- 补建 fill_chart_sheet（产业图 / 岗位图表格填报）
-- 2026-11-29 · 杨礼跃
--
-- 【为什么需要这个补丁】
--   `2916bcd`(2026-11-01 22:14)「产业图/岗位图改表格填报」新增了本表，
--   但当时是直接在服务器上手建的表，DDL 从未落进 sql/schema.sql。
--   后果：任何按 schema.sql 重建的库都缺这张表，
--        /sztb/fill/chartSheet 的列表、保存、渲染接口全部报「表不存在」，
--        专业画像里的产业图、岗位图页面直接打不开。
--   .workbuddy/memory/2026-11-02.md 当时就记过这笔账（「重建库会缺表 —— A 线补」），
--   一直没补，2026-11-29 远程库失联、改用备份重建时才暴露。
--
-- 【字段依据】
--   com.ruoyi.sztb.fill.domain.entity.FillChartSheet（字段 + 类注释里的五条约束）
--
-- 【设计要点】
--   · uk_fcs_sub_type (submission_id, sheet_type)：一册一类型只有一行，保存即整表覆盖
--   · version 是乐观锁，两人同时改时后提交的被拒绝，而不是静默覆盖
--     （服务层用 where sheet_id=? and version=? 条件更新兜底，不依赖 @Version 注解）
--   · payload_hash = sha256(payload_json)，内容未变时短路返回，避免「没改也报冲突」
--   · row_count 是冗余列，从 payload.rows 长度数出来，仅供列表/统计，不参与校验
--   · 无 del_flag —— 表格是册子的从属内容，册子删了自然该没，不做软删
--
-- 【幂等】IF NOT EXISTS，重复执行安全
-- 【回滚】DROP TABLE fill_chart_sheet;（会丢已填报的产业图/岗位图数据）
-- =============================================================================

CREATE TABLE IF NOT EXISTS `fill_chart_sheet` (
  `sheet_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '表格ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID（隔离键，册子本身即「批次 × 专业」）',
  `sheet_type` varchar(16) NOT NULL COMMENT '表格类型：industry=产业图 / post=岗位图',
  `payload_json` longtext COMMENT '整张表 JSON：{columns:[],rows:[{rowId,stage,name,cells:{...}}]}',
  `row_count` int(11) NOT NULL DEFAULT '0' COMMENT '行数（从 payload.rows 长度冗余，仅供列表/统计，不参与校验）',
  `payload_hash` varchar(64) DEFAULT NULL COMMENT 'sha256(payload_json)，内容未变时短路返回、不推进版本号',
  `version` int(11) NOT NULL DEFAULT '1' COMMENT '乐观锁版本（首次保存为 1，每成功保存 +1）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`sheet_id`),
  UNIQUE KEY `uk_fcs_sub_type` (`submission_id`,`sheet_type`),
  KEY `idx_fcs_type` (`sheet_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业图/岗位图表格填报（JSON 整表存储 + 乐观锁，一册一类型一行）';
