-- =============================================================================
-- 四图一表 · 用 2026-11-01 全量备份重建库后的「缺口补齐」脚本
-- 2026-11-29 · 杨礼跃
-- =============================================================================
--
-- 【这是什么】
--   2026-11-01 20:10 导出的全量备份（91 表 + 业务数据）是远程库失联后唯一可用的还原源。
--   但 11-01 之后代码与库又有 5 处变更，备份里没有。本脚本把这 5 处一次补齐，
--   使「备份还原出来的库」与当前代码（main @ ddfb981）完全匹配。
--
-- 【执行前提】
--   库已用 ms_stu_pro409-backup-20261101.sql（或 git 历史里的 sztb-full-20261101.sql）还原完成，
--   即已有 91 张表和数据。
--
-- 【执行方式】
--   mysql -h127.0.0.1 -P3307 -uroot -p --default-character-set=utf8mb4 ms_stu_pro409 < 本文件
--
-- 【幂等性】
--   全部语句可重复执行，不会产生重复数据、不会报错。
--
-- 【与其它补丁的关系】
--   缺口 2 的建表语句与 sql/patch-20261129-fill-chart-sheet.sql 等效（都带 IF NOT EXISTS），
--   缺口 1/3 也有各自的历史文件（migration/2026-11-02-01、patch-20261116）。
--   本文件是这些散装补丁的**合并版**，目的只有一个：让「用 11-01 备份重建的库」
--   一条命令补齐。已有独立补丁执行过也没关系，重复执行无副作用。
--
-- 【执行顺序 —— 不要调换】
--   1) 改列类型：必须在新版后端启动前执行，否则 freeze() 会抛异常
--   2) 建表：fill_chart_sheet
--   3) 参数：评语字数下限
--   4) 权限：chartSheet 三串 + 授权（4 之前要先有 2，否则菜单挂在空表上）
--   5) 菜单：隐藏两个指向已删除页面的旧菜单
-- =============================================================================

SET NAMES utf8mb4;

-- =============================================================================
-- 缺口 1：eval_snapshot.payload_json  json → longtext   （2026-11-02）
-- -----------------------------------------------------------------------------
-- 为什么：json 列在 INSERT 时会把文本解析成树再重新输出（键序重排、压空白、
--   数字规范化），入库字节已不是被 SHA-256 的那一份，payload_hash 永远对不上。
--   新版后端 freeze() 写库后会读回重算自检，遇到 json 列直接抛异常并提示执行本脚本
--   —— 宁可定不了格，也不产坏存证。
-- 影响：只改列类型，不改数据。历史快照的 hash 仍然对不上（既成事实，不回填）。
-- =============================================================================

ALTER TABLE `eval_snapshot`
  MODIFY COLUMN `payload_json` LONGTEXT DEFAULT NULL
  COMMENT '定格载荷整包 JSON 原文（册子+四图+能力表+佐证清单）。BR-ACAD-05 不可变：只 INSERT 不 UPDATE，读取方整包反序列化。2026-09-13 由分组件表 eval_snapshot_payload 合并（60→59）。2026-11-02 由 json 改 longtext：json 类型会在入库时重排键序、压缩空白，导致 payload_hash 与原文脱钩，SHA-256 校验全部失效';


-- =============================================================================
-- 缺口 2：fill_chart_sheet 建表   （2026-11-01 22:14 建表，DDL 从未入库）
-- -----------------------------------------------------------------------------
-- 为什么：2916bcd 新增「产业图/岗位图改表格填报」时是服务器手建表，DDL 没落进
--   sql/schema.sql。缺这张表则 /sztb/fill/chartSheet 的 list/save/query 全部报表不存在。
-- 设计：uk_fcs_sub_type 一册一类型一行（保存即整表覆盖）；version 乐观锁；
--   payload_hash 内容未变时短路；row_count 冗余仅供统计；无 del_flag（随册子走）。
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


-- =============================================================================
-- 缺口 3：专家评语字数下限 50 → 0   （2026-11-16，甲方测试清单第 7 条）
-- -----------------------------------------------------------------------------
-- 为什么：甲方要求取消「评审结论必须超过 50 字」。取消的是字数下限，不是允许空评语
--   —— EvalScoreServiceImpl#submitScore 仍要求评语非空。
-- 口径：参数版本化，旧行置 is_current='0' 并补 effective_to，新插一行 param_value='0'。
--   不原地改值，保证可追溯、可回滚（改回 '50' 再走一次变更即可）。
-- =============================================================================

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


-- =============================================================================
-- 缺口 4：chartSheet 三个按钮权限 + 角色授权   （2026-11-02 只加在服务器库，未入库）
-- -----------------------------------------------------------------------------
-- 为什么：ChartSheetController 三个接口分别要求 list / edit / query；菜单权限当时直接
--   加在服务器上，备份早一天，所以重建的库缺这三行。表现形式很有迷惑性：
--   页面能打开（/atlas/* 是前端静态路由），但拉数据一律
--   {"msg":"没有权限，请联系管理员授权","code":403}，页面显示「加载失败」。
-- 依据：ChartSheetController 第 69/91/112 行 @PreAuthorize；
--       src/api/sztb/fill/chartSheet.js 注释（list=打开自己的表、edit=保存、query=只读）；
--       src/views/major/atlas/useAtlasBoard.js 第 81-82 行按 edit/query 决定模式。
-- 授权：103 专业负责人 → list + edit（填报端）；
--       100 校领导 / 102 学院管理员 / 104 评审专家 / 107 教务处 → query（只读）。
-- =============================================================================

INSERT INTO `sys_menu`
  (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`,
   `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`,
   `icon`, `create_by`, `create_time`, `remark`)
SELECT 2365, '填报表格-打开', 2295, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0',
       'sztb:chartSheet:list', '#', 'admin', NOW(),
       '产业图/岗位图表格：专业负责人打开自己的表'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_menu`) t WHERE t.`perms` = 'sztb:chartSheet:list');

INSERT INTO `sys_menu`
  (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`,
   `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`,
   `icon`, `create_by`, `create_time`, `remark`)
SELECT 2366, '填报表格-保存', 2295, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0',
       'sztb:chartSheet:edit', '#', 'admin', NOW(),
       '产业图/岗位图表格：专业负责人保存整表'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_menu`) t WHERE t.`perms` = 'sztb:chartSheet:edit');

INSERT INTO `sys_menu`
  (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`,
   `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`,
   `icon`, `create_by`, `create_time`, `remark`)
SELECT 2367, '填报表格-只读', 2295, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0',
       'sztb:chartSheet:query', '#', 'admin', NOW(),
       '产业图/岗位图表格：学院管理员/校领导/教务处/评审专家只读查看'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_menu`) t WHERE t.`perms` = 'sztb:chartSheet:query');

-- 授权：103 打开 + 保存
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT 103, 2365 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_role_menu`) t WHERE t.role_id=103 AND t.menu_id=2365);
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT 103, 2366 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_role_menu`) t WHERE t.role_id=103 AND t.menu_id=2366);

-- 授权：100 / 102 / 104 / 107 只读
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, 2367
  FROM (SELECT 100 AS role_id UNION ALL SELECT 102 UNION ALL SELECT 104 UNION ALL SELECT 107) r
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT * FROM `sys_role_menu`) t WHERE t.role_id=r.role_id AND t.menu_id=2367);


-- =============================================================================
-- 缺口 5：两条菜单指向已删除的页面文件   （前端 2026-11-02 换页时未同步菜单）
-- -----------------------------------------------------------------------------
-- 现状：sys_menu 2298「产业图」component=fill/industry/index、2299「岗位图」
--   component=fill/post/index；但这两个 .vue 文件已不存在（换成 major/atlasIndustry.vue
--   与 major/atlasPost.vue），且新页面走的是前端静态路由 /atlas/industry、/atlas/post。
--   结果：侧边栏点「产业图/岗位图」→ 前端 404 页（页面文件找不到）。
-- 处理：置为隐藏（visible='1'），保留菜单行与权限串 sztb:industryMap:list /
--   sztb:postMap:list 不动（旧接口仍在，可能有历史引用）。
--   ── 这是**最小改动**：不删菜单、不动权限、不改路由，只让它不在侧边栏出现；
--      入口由「专业画像」页进入 /atlas/*。
--   ── 若后续决定由 sys_menu 驱动这两个页面（router/index.js 注释里的方案），
--      再把 component 改成 major/atlasIndustry、major/atlasPost 并恢复 visible='0'。
-- =============================================================================

UPDATE `sys_menu`
   SET `visible` = '1',
       `update_by` = 'admin',
       `update_time` = NOW(),
       `remark` = CONCAT(IFNULL(`remark`,''),
         ' [2026-11-29 隐藏：component 指向的 fill/industry/index 已删除，新页面为 /atlas/industry]')
 WHERE `menu_id` = 2298 AND `visible` = '0';

UPDATE `sys_menu`
   SET `visible` = '1',
       `update_by` = 'admin',
       `update_time` = NOW(),
       `remark` = CONCAT(IFNULL(`remark`,''),
         ' [2026-11-29 隐藏：component 指向的 fill/post/index 已删除，新页面为 /atlas/post]')
 WHERE `menu_id` = 2299 AND `visible` = '0';


-- =============================================================================
-- 执行后自检
-- =============================================================================
-- 1) 列类型应为 longtext
--    SELECT column_type FROM information_schema.columns
--     WHERE table_schema=DATABASE() AND table_name='eval_snapshot' AND column_name='payload_json';
-- 2) 表应存在
--    SHOW TABLES LIKE 'fill_chart_sheet';
-- 3) 参数当前生效值应为 0
--    SELECT param_value, param_version FROM eval_param_value
--     WHERE param_key='score.commentMinLength' AND is_current='1';
-- 4) 三串权限应齐、授权应为 103→list/edit、100/102/104/107→query
--    SELECT m.perms, GROUP_CONCAT(rm.role_id ORDER BY rm.role_id) roles
--      FROM sys_menu m LEFT JOIN sys_role_menu rm ON rm.menu_id=m.menu_id
--     WHERE m.perms LIKE 'sztb:chartSheet:%' GROUP BY m.perms;
-- 5) 2298/2299 应为 visible='1'
--    SELECT menu_id, menu_name, visible FROM sys_menu WHERE menu_id IN (2298,2299);
-- =============================================================================
