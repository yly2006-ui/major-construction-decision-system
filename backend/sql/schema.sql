-- =====================================================================
-- 四图一表 · 专业建设决策支持系统 —— 表结构
-- 版本：2026-11-29
-- 内容：92 张表的建表语句 + 索引 + 注释 + 触发器/存储过程（**不含任何数据**）
-- 来源：127.0.0.1:3306/ms_stu_pro409（MySQL 8.0.18）
-- =====================================================================
--
-- 【导入顺序 —— 必须按这个来】
--   1) 建库：
--        mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS ms_stu_pro409 \
--          DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
--   2) 建表（本文件）：
--        mysql -uroot -p --default-character-set=utf8mb4 ms_stu_pro409 < schema.sql
--   3) 灌配置种子：
--        mysql -uroot -p --default-character-set=utf8mb4 ms_stu_pro409 < seed-config.sql
--
-- 【说明】
--   · 只建结构，跑完是空库；菜单、字典、参数、角色授权在 seed-config.sql 里
--   · 历史增量补丁已全部收敛到本文件（2026-11-01 前的 28 个 patch 全删），
--     结构即最终态，不需要也不应该再逐个执行旧补丁
--   · 不含 EVENT（导出账号无 EVENT 权限）；触发器与存储过程已包含
--   · 2026-11-29 补入 `fill_chart_sheet`：11-01 建表时是服务器手建、DDL 未入库，
--     导致重建库缺表。补丁与说明见 sql/patch-20261129-fill-chart-sheet.sql
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

USE `ms_stu_pro409`;

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `QRTZ_BLOB_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_BLOB_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_BLOB_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_name` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_name的外键',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  `blob_data` blob COMMENT '存放持久化Trigger对象',
  PRIMARY KEY (`sched_name`,`trigger_name`,`trigger_group`),
  CONSTRAINT `QRTZ_BLOB_TRIGGERS_ibfk_1` FOREIGN KEY (`sched_name`, `trigger_name`, `trigger_group`) REFERENCES `QRTZ_TRIGGERS` (`sched_name`, `trigger_name`, `trigger_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Blob类型的触发器表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_CALENDARS`
--

DROP TABLE IF EXISTS `QRTZ_CALENDARS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_CALENDARS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `calendar_name` varchar(200) NOT NULL COMMENT '日历名称',
  `calendar` blob NOT NULL COMMENT '存放持久化calendar对象',
  PRIMARY KEY (`sched_name`,`calendar_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='日历信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_CRON_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_CRON_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_CRON_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_name` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_name的外键',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  `cron_expression` varchar(200) NOT NULL COMMENT 'cron表达式',
  `time_zone_id` varchar(80) DEFAULT NULL COMMENT '时区',
  PRIMARY KEY (`sched_name`,`trigger_name`,`trigger_group`),
  CONSTRAINT `QRTZ_CRON_TRIGGERS_ibfk_1` FOREIGN KEY (`sched_name`, `trigger_name`, `trigger_group`) REFERENCES `QRTZ_TRIGGERS` (`sched_name`, `trigger_name`, `trigger_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Cron类型的触发器表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_FIRED_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_FIRED_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_FIRED_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `entry_id` varchar(95) NOT NULL COMMENT '调度器实例id',
  `trigger_name` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_name的外键',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  `instance_name` varchar(200) NOT NULL COMMENT '调度器实例名',
  `fired_time` bigint(13) NOT NULL COMMENT '触发的时间',
  `sched_time` bigint(13) NOT NULL COMMENT '定时器制定的时间',
  `priority` int(11) NOT NULL COMMENT '优先级',
  `state` varchar(16) NOT NULL COMMENT '状态',
  `job_name` varchar(200) DEFAULT NULL COMMENT '任务名称',
  `job_group` varchar(200) DEFAULT NULL COMMENT '任务组名',
  `is_nonconcurrent` varchar(1) DEFAULT NULL COMMENT '是否并发',
  `requests_recovery` varchar(1) DEFAULT NULL COMMENT '是否接受恢复执行',
  PRIMARY KEY (`sched_name`,`entry_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='已触发的触发器表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_JOB_DETAILS`
--

DROP TABLE IF EXISTS `QRTZ_JOB_DETAILS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_JOB_DETAILS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `job_name` varchar(200) NOT NULL COMMENT '任务名称',
  `job_group` varchar(200) NOT NULL COMMENT '任务组名',
  `description` varchar(250) DEFAULT NULL COMMENT '相关介绍',
  `job_class_name` varchar(250) NOT NULL COMMENT '执行任务类名称',
  `is_durable` varchar(1) NOT NULL COMMENT '是否持久化',
  `is_nonconcurrent` varchar(1) NOT NULL COMMENT '是否并发',
  `is_update_data` varchar(1) NOT NULL COMMENT '是否更新数据',
  `requests_recovery` varchar(1) NOT NULL COMMENT '是否接受恢复执行',
  `job_data` blob COMMENT '存放持久化job对象',
  PRIMARY KEY (`sched_name`,`job_name`,`job_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='任务详细信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_LOCKS`
--

DROP TABLE IF EXISTS `QRTZ_LOCKS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_LOCKS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `lock_name` varchar(40) NOT NULL COMMENT '悲观锁名称',
  PRIMARY KEY (`sched_name`,`lock_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='存储的悲观锁信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_PAUSED_TRIGGER_GRPS`
--

DROP TABLE IF EXISTS `QRTZ_PAUSED_TRIGGER_GRPS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_PAUSED_TRIGGER_GRPS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  PRIMARY KEY (`sched_name`,`trigger_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='暂停的触发器表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_SCHEDULER_STATE`
--

DROP TABLE IF EXISTS `QRTZ_SCHEDULER_STATE`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_SCHEDULER_STATE` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `instance_name` varchar(200) NOT NULL COMMENT '实例名称',
  `last_checkin_time` bigint(13) NOT NULL COMMENT '上次检查时间',
  `checkin_interval` bigint(13) NOT NULL COMMENT '检查间隔时间',
  PRIMARY KEY (`sched_name`,`instance_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='调度器状态表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_SIMPLE_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_SIMPLE_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_SIMPLE_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_name` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_name的外键',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  `repeat_count` bigint(7) NOT NULL COMMENT '重复的次数统计',
  `repeat_interval` bigint(12) NOT NULL COMMENT '重复的间隔时间',
  `times_triggered` bigint(10) NOT NULL COMMENT '已经触发的次数',
  PRIMARY KEY (`sched_name`,`trigger_name`,`trigger_group`),
  CONSTRAINT `QRTZ_SIMPLE_TRIGGERS_ibfk_1` FOREIGN KEY (`sched_name`, `trigger_name`, `trigger_group`) REFERENCES `QRTZ_TRIGGERS` (`sched_name`, `trigger_name`, `trigger_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='简单触发器的信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_SIMPROP_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_SIMPROP_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_SIMPROP_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_name` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_name的外键',
  `trigger_group` varchar(200) NOT NULL COMMENT 'qrtz_triggers表trigger_group的外键',
  `str_prop_1` varchar(512) DEFAULT NULL COMMENT 'String类型的trigger的第一个参数',
  `str_prop_2` varchar(512) DEFAULT NULL COMMENT 'String类型的trigger的第二个参数',
  `str_prop_3` varchar(512) DEFAULT NULL COMMENT 'String类型的trigger的第三个参数',
  `int_prop_1` int(11) DEFAULT NULL COMMENT 'int类型的trigger的第一个参数',
  `int_prop_2` int(11) DEFAULT NULL COMMENT 'int类型的trigger的第二个参数',
  `long_prop_1` bigint(20) DEFAULT NULL COMMENT 'long类型的trigger的第一个参数',
  `long_prop_2` bigint(20) DEFAULT NULL COMMENT 'long类型的trigger的第二个参数',
  `dec_prop_1` decimal(13,4) DEFAULT NULL COMMENT 'decimal类型的trigger的第一个参数',
  `dec_prop_2` decimal(13,4) DEFAULT NULL COMMENT 'decimal类型的trigger的第二个参数',
  `bool_prop_1` varchar(1) DEFAULT NULL COMMENT 'Boolean类型的trigger的第一个参数',
  `bool_prop_2` varchar(1) DEFAULT NULL COMMENT 'Boolean类型的trigger的第二个参数',
  PRIMARY KEY (`sched_name`,`trigger_name`,`trigger_group`),
  CONSTRAINT `QRTZ_SIMPROP_TRIGGERS_ibfk_1` FOREIGN KEY (`sched_name`, `trigger_name`, `trigger_group`) REFERENCES `QRTZ_TRIGGERS` (`sched_name`, `trigger_name`, `trigger_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='同步机制的行锁表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `QRTZ_TRIGGERS`
--

DROP TABLE IF EXISTS `QRTZ_TRIGGERS`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `QRTZ_TRIGGERS` (
  `sched_name` varchar(120) NOT NULL COMMENT '调度名称',
  `trigger_name` varchar(200) NOT NULL COMMENT '触发器的名字',
  `trigger_group` varchar(200) NOT NULL COMMENT '触发器所属组的名字',
  `job_name` varchar(200) NOT NULL COMMENT 'qrtz_job_details表job_name的外键',
  `job_group` varchar(200) NOT NULL COMMENT 'qrtz_job_details表job_group的外键',
  `description` varchar(250) DEFAULT NULL COMMENT '相关介绍',
  `next_fire_time` bigint(13) DEFAULT NULL COMMENT '上一次触发时间（毫秒）',
  `prev_fire_time` bigint(13) DEFAULT NULL COMMENT '下一次触发时间（默认为-1表示不触发）',
  `priority` int(11) DEFAULT NULL COMMENT '优先级',
  `trigger_state` varchar(16) NOT NULL COMMENT '触发器状态',
  `trigger_type` varchar(8) NOT NULL COMMENT '触发器的类型',
  `start_time` bigint(13) NOT NULL COMMENT '开始时间',
  `end_time` bigint(13) DEFAULT NULL COMMENT '结束时间',
  `calendar_name` varchar(200) DEFAULT NULL COMMENT '日程表名称',
  `misfire_instr` smallint(2) DEFAULT NULL COMMENT '补偿执行的策略',
  `job_data` blob COMMENT '存放持久化job对象',
  PRIMARY KEY (`sched_name`,`trigger_name`,`trigger_group`),
  KEY `sched_name` (`sched_name`,`job_name`,`job_group`),
  CONSTRAINT `QRTZ_TRIGGERS_ibfk_1` FOREIGN KEY (`sched_name`, `job_name`, `job_group`) REFERENCES `QRTZ_JOB_DETAILS` (`sched_name`, `job_name`, `job_group`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='触发器详细信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `biz_audit_log`
--

DROP TABLE IF EXISTS `biz_audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `biz_audit_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `biz_module` varchar(32) NOT NULL COMMENT '业务模块 dict: eval_biz_module（fill填报 review评审 verdict审定 list清单 decision决策单 import导入 param参数 auth权限）',
  `action` varchar(48) NOT NULL COMMENT '动作（如 batch.reverse_migrate / list.lock / param.change / data.reimport）',
  `biz_type` varchar(32) DEFAULT NULL COMMENT '业务对象类型',
  `biz_id` bigint(20) DEFAULT NULL COMMENT '业务对象ID',
  `biz_code` varchar(64) DEFAULT NULL COMMENT '业务对象编码（可读）',
  `before_json` json DEFAULT NULL COMMENT '变更前值',
  `after_json` json DEFAULT NULL COMMENT '变更后值',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人',
  `operator_name` varchar(50) DEFAULT NULL COMMENT '操作人姓名',
  `operator_role` varchar(24) DEFAULT NULL COMMENT '操作角色',
  `operator_ip` varchar(64) DEFAULT NULL COMMENT '操作 IP',
  `sensitive_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否敏感操作（清单锁定/参数变更/数据重导/逆迁移，BR-SYS-04）',
  `approve_result` varchar(200) DEFAULT NULL COMMENT '二级审批结果摘要',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_bal_module` (`biz_module`,`operate_time`),
  KEY `idx_bal_biz` (`biz_type`,`biz_id`),
  KEY `idx_bal_operator` (`operator_user_id`,`operate_time`),
  KEY `idx_bal_sensitive` (`sensitive_flag`,`operate_time`)
) ENGINE=InnoDB AUTO_INCREMENT=3210 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务审计日志（仅追加；应用层无 update/delete 入口，数据库账号只授 INSERT+SELECT）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `biz_file`
--

DROP TABLE IF EXISTS `biz_file`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `biz_file` (
  `file_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '附件ID（统一附件元数据，RuoYi-Vue 单体版没有 sys_file/sys_oss，见审校意见 A-11）',
  `file_name` varchar(255) NOT NULL COMMENT '原始文件名（自动加前缀，如 产业图_调研纪要_202610.pdf）',
  `file_path` varchar(500) DEFAULT NULL COMMENT '存储路径（NAS/MinIO 相对路径）',
  `file_url` varchar(500) DEFAULT NULL COMMENT '访问地址（建议存受控下载接口相对路径 /api/file/download/{file_id}；不要存 /profile/** 直链，该路径在 SecurityConfig 中匿名可访问）',
  `file_ext` varchar(16) DEFAULT NULL COMMENT '扩展名（只允许 pdf/jpg/xlsx，参数化）',
  `file_size` bigint(20) DEFAULT NULL COMMENT '文件大小（字节，≤20MB 参数化）',
  `mime_type` varchar(128) DEFAULT NULL COMMENT 'MIME 类型',
  `file_hash` varchar(64) DEFAULT NULL COMMENT '内容校验值（SHA-256，防重复与防篡改）',
  `biz_prefix` varchar(32) DEFAULT NULL COMMENT '业务前缀 dict: eval_file_prefix（产业图/岗位图/能力表/佐证/决策单佐证等）',
  `biz_type` varchar(32) NOT NULL COMMENT '业务类型 dict: eval_file_biz_type（多态引用：industry_evidence产业证据 post_evidence岗位佐证 ability_evidence能力佐证 objection异议附件 import源文件 decision_evidence任务佐证 list_export清单导出）',
  `biz_id` bigint(20) DEFAULT NULL COMMENT '业务对象ID',
  `snap_flag` char(1) NOT NULL DEFAULT '0' COMMENT '快照冗余缓存位（1.0 无业务写入点，后端不读本列）；禁删判定以 eval_submission.status=snapshot 或 snapshot_id 非空为准，见 BizFileServiceImpl#isSnapshotLocked',
  `virus_scan_flag` char(1) NOT NULL DEFAULT '0' COMMENT '防病毒扫描结果（1通过 0未扫 2异常）',
  `uploader_user_id` bigint(20) DEFAULT NULL COMMENT '上传人',
  `upload_time` datetime DEFAULT NULL COMMENT '上传时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`file_id`),
  UNIQUE KEY `uk_bf_hash_biz` (`file_hash`,`biz_type`,`biz_id`),
  KEY `idx_bf_biz` (`biz_type`,`biz_id`) COMMENT '多态附件聚合查询',
  KEY `idx_bf_hash` (`file_hash`),
  KEY `idx_bf_uploader` (`uploader_user_id`,`upload_time`)
) ENGINE=InnoDB AUTO_INCREMENT=121 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一附件元数据（多态引用，替代 briefing 的 sys_file 假设）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `decision_order`
--

DROP TABLE IF EXISTS `decision_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `decision_order` (
  `order_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '决策单ID',
  `order_code` varchar(40) NOT NULL COMMENT '决策单编号',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) DEFAULT NULL COMMENT '学院ID',
  `verdict_id` bigint(20) DEFAULT NULL COMMENT '来源审定记录ID',
  `category` varchar(24) NOT NULL COMMENT '分类结论 dict: eval_verdict_category',
  `conclusion` varchar(1000) DEFAULT NULL COMMENT '结论摘要（依据摘要）',
  `resource_policy` varchar(500) DEFAULT NULL COMMENT '资源政策提示（如重点强化型生均资源系数 1.2）',
  `score` decimal(6,4) DEFAULT NULL COMMENT '加权分',
  `last_year_category` varchar(24) DEFAULT NULL COMMENT '上学年类别',
  `prev_order_id` bigint(20) DEFAULT NULL COMMENT '上学年决策单ID（跨学年滚动链路，BR-ACAD-07）',
  `order_status` varchar(24) NOT NULL DEFAULT 'active' COMMENT '状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环 archived已归档）',
  `adjust_flag` char(1) NOT NULL DEFAULT '0' COMMENT '教务处是否调整过（1是）',
  `adjust_reason` varchar(1000) DEFAULT NULL COMMENT '调整理由（留痕）',
  `review_freq` varchar(20) DEFAULT NULL COMMENT '复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`order_id`),
  UNIQUE KEY `uk_do_batch_major` (`batch_id`,`major_id`) COMMENT '每专业每批次一张决策单（原 briefing decision_order 未设唯一键）',
  UNIQUE KEY `uk_do_code` (`order_code`),
  KEY `idx_do_year` (`year_id`) COMMENT '学年决策单',
  KEY `idx_do_verdict` (`verdict_id`) COMMENT '审定 → 决策单核对',
  KEY `idx_do_major_year` (`major_id`,`year_id`) COMMENT '跨学年参考上年决策单完成度',
  KEY `idx_do_status` (`order_status`),
  KEY `idx_do_college` (`college_id`,`order_status`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='决策单（静态结论 + 动态台账头）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `decision_task`
--

DROP TABLE IF EXISTS `decision_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `decision_task` (
  `task_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `task_code` varchar(40) NOT NULL COMMENT '任务编码，如 DT-001',
  `order_id` bigint(20) NOT NULL COMMENT '决策单ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID（冗余，跨学年滚动查询）',
  `college_id` bigint(20) DEFAULT NULL COMMENT '学院ID（冗余）',
  `title` varchar(200) NOT NULL COMMENT '任务标题',
  `content` varchar(1500) DEFAULT NULL COMMENT '任务内容',
  `task_category` varchar(24) DEFAULT NULL COMMENT '任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 enterprise企业合作 other其他）',
  `owner_type` varchar(20) NOT NULL DEFAULT 'major' COMMENT '责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处 leader校领导）',
  `owner_user_id` bigint(20) DEFAULT NULL COMMENT '责任人用户ID',
  `resource_source` varchar(200) DEFAULT NULL COMMENT '资源来源',
  `due_at` datetime DEFAULT NULL COMMENT '时间节点（到期未完成按参数升级）',
  `progress` tinyint(4) NOT NULL DEFAULT '0' COMMENT '进度百分比 0-100',
  `task_status` varchar(20) NOT NULL DEFAULT 'pending' COMMENT '状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档）',
  `gen_year_id` bigint(20) NOT NULL COMMENT '生成学年（BR-TASK-03 跨学年双属性）',
  `continue_year_id` bigint(20) DEFAULT NULL COMMENT '续办学年',
  `origin_task_id` bigint(20) DEFAULT NULL COMMENT '原始任务ID（续办链路，保留原描述与历史进度）',
  `round_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '续办轮次（1=首次生成）',
  `escalate_level` tinyint(4) NOT NULL DEFAULT '0' COMMENT '升级层级（0正常 1提醒院级 2升级校级，参数化 15/30 天）',
  `last_escalate_at` datetime DEFAULT NULL COMMENT '最近升级时间',
  `self_confirm` char(1) NOT NULL DEFAULT '0' COMMENT '专业自查确认（1已确认）',
  `lock_version` int(11) NOT NULL DEFAULT '0' COMMENT '乐观锁版本号（专业负责人/学院/教务处都会更新进度，并发覆盖风险真实存在：UPDATE ... WHERE task_id=? AND lock_version=?，影响行数为 0 即提示刷新重试；三级复核时补的缺口）',
  `evidence_file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID',
  `finish_time` datetime DEFAULT NULL COMMENT '完成时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`task_id`),
  UNIQUE KEY `uk_dt_code` (`task_code`),
  KEY `idx_dt_college` (`college_id`) COMMENT '学院任务台账',
  KEY `idx_dt_continue_year` (`continue_year_id`) COMMENT '跨学年结转扫描',
  KEY `idx_dt_order` (`order_id`,`task_status`),
  KEY `idx_dt_owner` (`owner_user_id`,`task_status`) COMMENT '待办列表',
  KEY `idx_dt_gen_year` (`gen_year_id`,`task_status`) COMMENT '跨学年结转扫描',
  KEY `idx_dt_due` (`task_status`,`due_at`) COMMENT '逾期扫描（15/30 天升级）',
  KEY `idx_dt_major` (`major_id`)
) ENGINE=InnoDB AUTO_INCREMENT=24 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='决策单行动任务（跨学年滚动）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `decision_task_log`
--

DROP TABLE IF EXISTS `decision_task_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `decision_task_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `task_id` bigint(20) NOT NULL COMMENT '任务ID',
  `action` varchar(24) NOT NULL COMMENT '动作 dict: eval_task_action（create新增 update编辑 progress进度更新 escalate升级 review复盘 confirm确认 finish完成 archive归档）',
  `progress_from` tinyint(4) DEFAULT NULL COMMENT '原进度',
  `progress_to` tinyint(4) DEFAULT NULL COMMENT '新进度',
  `content` varchar(1500) DEFAULT NULL COMMENT '说明/复盘内容',
  `evidence_file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人',
  `operator_role` varchar(24) DEFAULT NULL COMMENT '操作角色',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_dtl_task` (`task_id`,`operate_time`),
  KEY `idx_dtl_action` (`action`,`operate_time`)
) ENGINE=InnoDB AUTO_INCREMENT=61 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='决策单任务进度与复盘留痕';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_anchor_scale`
--

DROP TABLE IF EXISTS `dim_anchor_scale`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_anchor_scale` (
  `scale_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `scale_version` varchar(24) NOT NULL COMMENT '量表版本号，如 AS-1.0（BR-DICT-05 版本化，历史评分引旧版本）',
  `dim_code` varchar(24) NOT NULL COMMENT '维度 dict: eval_ability_dim（faculty师资 course课程 training实训 enterprise企业合作 cost成本）',
  `anchor_level` tinyint(4) NOT NULL COMMENT '档位 1-5',
  `level_label` varchar(50) NOT NULL COMMENT '档位标签，如「国家级团队」',
  `descriptor` varchar(1000) DEFAULT NULL COMMENT '行为化描述',
  `range_hint` varchar(200) DEFAULT NULL COMMENT '数据区间提示，如「≥2 名国家级人才」',
  `effective_from` date DEFAULT NULL COMMENT '生效日期',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`scale_id`),
  UNIQUE KEY `uk_scale_ver_dim_level` (`scale_version`,`dim_code`,`anchor_level`),
  KEY `idx_scale_dim` (`dim_code`,`scale_version`,`anchor_level`)
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='锚点评级量表（五维×五档，版本化）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_capability_point`
--

DROP TABLE IF EXISTS `dim_capability_point`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_capability_point` (
  `cap_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '能力点ID',
  `cap_code` varchar(32) DEFAULT NULL COMMENT '能力点编码',
  `cap_name` varchar(150) NOT NULL COMMENT '能力点名称',
  `cap_type` varchar(20) DEFAULT NULL COMMENT '能力类型 dict: eval_cap_type（知识/技能/素养）',
  `major_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '归属专业（1.0 由专业负责人在填报时自主新增，不做校级预置；0=暂未归属）',
  `source_type` varchar(20) NOT NULL DEFAULT 'manual' COMMENT '来源 dict: eval_data_source',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`cap_id`),
  UNIQUE KEY `uk_cap_major_name` (`major_id`,`cap_name`),
  KEY `idx_cap_major` (`major_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=3048 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='能力点主数据（三维映射的中间级）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_chain_apply`
--

DROP TABLE IF EXISTS `dim_chain_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_chain_apply` (
  `apply_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '申请ID（新增链申请单，briefing 把审批状态混在链表上，建议拆出，见审校意见 A-05）',
  `chain_name` varchar(100) NOT NULL COMMENT '申请链名',
  `gb_id` bigint(20) DEFAULT NULL COMMENT '拟挂行业分类ID',
  `gb_code` varchar(16) DEFAULT NULL COMMENT '拟挂行业代码',
  `links_json` json DEFAULT NULL COMMENT '拟建环节序列 [{link_code,link_name,link_order,stage_level?}]，stage_level 可选（up上游 mid中游 down下游）',
  `apply_major_id` bigint(20) NOT NULL COMMENT '发起专业ID（产业图挂接时发起，BR-CHAIN-03）',
  `apply_user_id` bigint(20) NOT NULL COMMENT '发起人',
  `apply_status` varchar(20) NOT NULL DEFAULT 'pending' COMMENT '审批状态 dict: eval_apply_status（pending待审 approved已入库 rejected已驳回）',
  `audit_user_id` bigint(20) DEFAULT NULL COMMENT '审批人（教务处）',
  `audit_time` datetime DEFAULT NULL COMMENT '审批时间',
  `audit_reason` varchar(500) DEFAULT NULL COMMENT '审批意见/驳回理由',
  `created_chain_id` bigint(20) DEFAULT NULL COMMENT '审批通过后生成的 chain_id',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`apply_id`),
  KEY `idx_chainapply_status` (`apply_status`,`create_time`),
  KEY `idx_chainapply_major` (`apply_major_id`)
) ENGINE=InnoDB AUTO_INCREMENT=5034 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业链新增申请单（专业提报→教务处审批）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_chain_link`
--

DROP TABLE IF EXISTS `dim_chain_link`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_chain_link` (
  `link_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '环节ID',
  `chain_id` bigint(20) NOT NULL COMMENT '产业链ID',
  `link_code` varchar(24) NOT NULL COMMENT '环节编码（链内位置码 L-01/L-02…，非受控节点码）',
  `link_name` varchar(50) NOT NULL COMMENT '环节名称（同链内唯一 uk_link_chain_name，由所属链自定义）',
  `link_order` smallint(6) NOT NULL DEFAULT '0' COMMENT '环节序号（链路条展示顺序）',
  `stage_level` varchar(20) DEFAULT NULL COMMENT '链段层级 dict: eval_chain_stage（up上游 mid中游 down下游），空=未配置',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`link_id`),
  UNIQUE KEY `uk_link_chain_name` (`chain_id`,`link_name`),
  UNIQUE KEY `uk_link_chain_link` (`chain_id`,`link_id`) COMMENT '供复合外键使用：保证「环节属于所选链」',
  KEY `idx_link_chain_order` (`chain_id`,`link_order`)
) ENGINE=InnoDB AUTO_INCREMENT=6261 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业链环节序列（BR-CHAIN-02）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_course`
--

DROP TABLE IF EXISTS `dim_course`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_course` (
  `course_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '课程ID',
  `course_code` varchar(32) NOT NULL DEFAULT '' COMMENT '课程编码（''=导入时未带编码；复核：原可空会让唯一键对 NULL 行失效，导入模板建议强制带编码）',
  `course_name` varchar(150) NOT NULL COMMENT '课程名称',
  `major_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '所属专业（0=校级公共课；复核：原可空会让唯一键对 NULL 行失效）',
  `course_type` varchar(20) DEFAULT NULL COMMENT '课程类型 dict: eval_course_type（通识/学科基础/专业核心/实践）',
  `credit` decimal(4,1) DEFAULT NULL COMMENT '学分',
  `course_level` varchar(20) DEFAULT NULL COMMENT '课程级别 dict: eval_course_level（国家级一流/省级一流/校级）',
  `source_type` varchar(20) NOT NULL DEFAULT 'import' COMMENT '来源 dict: eval_data_source（import导入 manual人工）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`course_id`),
  UNIQUE KEY `uk_course_major_code` (`major_id`,`course_code`),
  KEY `idx_course_major` (`major_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=125 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='课程主数据（三维映射的第三级）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_enterprise_chain`
--

DROP TABLE IF EXISTS `dim_enterprise_chain`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_enterprise_chain` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `ent_id` bigint(20) NOT NULL COMMENT '企业ID',
  `chain_id` bigint(20) NOT NULL COMMENT '产业链ID',
  `link_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '所在环节ID（0=仅到链、未指定环节；复核：原可空会让唯一键对 NULL 行失效）',
  `ent_role` varchar(20) DEFAULT NULL COMMENT '在本链环节中的角色 dict: eval_ent_attr',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ec_ent_chain_link` (`ent_id`,`chain_id`,`link_id`),
  KEY `idx_ec_chain` (`chain_id`,`link_id`)
) ENGINE=InnoDB AUTO_INCREMENT=7069 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='企业-产业链-环节关联（BR-CHAIN-04 证据企业数实时统计依据）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_gb_industry`
--

DROP TABLE IF EXISTS `dim_gb_industry`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_gb_industry` (
  `gb_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `gb_code` varchar(16) NOT NULL COMMENT 'GB/T 4754 行业代码，如 C3962',
  `gb_name` varchar(100) NOT NULL COMMENT '行业名称',
  `gb_level` varchar(12) NOT NULL COMMENT '层级 dict: eval_gb_level（section门类 division大类）',
  `parent_id` bigint(20) DEFAULT NULL COMMENT '父级ID（大类挂门类）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`gb_id`),
  UNIQUE KEY `uk_gb_code` (`gb_code`),
  KEY `idx_gb_parent` (`parent_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4031 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='GB/T 4754 行业分类（门类/大类两级，BR-DICT-04）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_indicator`
--

DROP TABLE IF EXISTS `dim_indicator`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_indicator` (
  `indicator_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '指标ID',
  `indicator_code` varchar(48) NOT NULL COMMENT '指标编码，如 enroll.complete_rate',
  `indicator_name` varchar(100) NOT NULL COMMENT '指标名称',
  `page_code` varchar(16) DEFAULT NULL COMMENT '所属页面/组件 dict: eval_comp_code（P05产业图 P06岗位图 P07招生图 P08就业图 P09能力表）',
  `component_code` varchar(24) DEFAULT NULL COMMENT '所属组件 dict: eval_comp_code',
  `caliber` varchar(500) DEFAULT NULL COMMENT '口径定义（BR-DICT-02 同一指标口径唯一）',
  `unit` varchar(20) DEFAULT NULL COMMENT '单位',
  `data_source` varchar(20) NOT NULL DEFAULT 'import' COMMENT '数据来源 dict: eval_data_source（auto系统直取 import导入 manual人工填报）',
  `direction` varchar(12) DEFAULT NULL COMMENT '正向/逆向 dict: eval_direction（up越大越好 down越小越好）',
  `trend_years` tinyint(4) NOT NULL DEFAULT '1' COMMENT '趋势年数（招生5年/就业3年）',
  `ref_param_key` varchar(64) DEFAULT NULL COMMENT '关联阈值参数键（指向 eval_param_def.param_key，如 redLine.employmentMatchRate）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`indicator_id`),
  UNIQUE KEY `uk_indicator_code` (`indicator_code`),
  KEY `idx_indicator_comp` (`component_code`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=8109 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='指标字典（BR-DICT-02）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_industry_chain`
--

DROP TABLE IF EXISTS `dim_industry_chain`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_industry_chain` (
  `chain_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '产业链ID',
  `chain_code` varchar(32) NOT NULL COMMENT '链编码，如 IC-001',
  `chain_name` varchar(100) NOT NULL COMMENT '链名',
  `gb_id` bigint(20) NOT NULL COMMENT '行业分类ID（强制外键，BR-CHAIN-01）',
  `gb_code` varchar(16) NOT NULL COMMENT '行业代码（冗余，联合唯一用）',
  `chain_attr` varchar(20) NOT NULL DEFAULT 'normal' COMMENT '属性标签 dict: eval_chain_attr（pillar支柱 emerging新兴 normal一般）',
  `chain_status` varchar(20) NOT NULL DEFAULT 'active' COMMENT '链状态 dict: eval_chain_status（active生效 inactive停用）',
  `source_type` varchar(20) NOT NULL DEFAULT 'office' COMMENT '来源 dict: eval_chain_source（office教务处建 major_apply专业提报）',
  `link_count` tinyint(4) NOT NULL DEFAULT '0' COMMENT '环节数（冗余，列表展示用）',
  `major_count` int(11) NOT NULL DEFAULT '0' COMMENT '关联专业数（BR-CHAIN-02 属性标签附带）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  PRIMARY KEY (`chain_id`),
  UNIQUE KEY `uk_chain_name_gb` (`chain_name`,`gb_code`) COMMENT '链名+行业代码联合唯一，从数据层杜绝同链多名（BR-CHAIN-01）',
  UNIQUE KEY `uk_chain_code` (`chain_code`),
  KEY `idx_chain_gb` (`gb_id`),
  KEY `idx_chain_attr` (`chain_attr`,`chain_status`)
) ENGINE=InnoDB AUTO_INCREMENT=6025 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业链库（主数据）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dim_sample_enterprise`
--

DROP TABLE IF EXISTS `dim_sample_enterprise`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dim_sample_enterprise` (
  `ent_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '企业ID',
  `ent_code` varchar(32) NOT NULL COMMENT '企业编码，如 E-001',
  `ent_name` varchar(200) NOT NULL COMMENT '企业名称',
  `uscc` varchar(32) NOT NULL COMMENT '统一社会信用代码（唯一键，BR-ENT-01）',
  `alias_names` json DEFAULT NULL COMMENT '曾用名/别名数组（COI 模糊匹配用）',
  `gb_id` bigint(20) DEFAULT NULL COMMENT '所属行业分类ID',
  `gb_code` varchar(16) DEFAULT NULL COMMENT '行业代码',
  `ent_attr` varchar(20) NOT NULL DEFAULT 'normal' COMMENT '企业属性 dict: eval_ent_attr（dragon链上龙头 dragon_support龙头配套 normal一般）',
  `ent_scale` varchar(20) DEFAULT NULL COMMENT '规模 dict: eval_ent_scale',
  `source_type` varchar(20) NOT NULL DEFAULT 'office' COMMENT '来源 dict: eval_ent_source（office教务处维护 import导入 apply专业申报）；全校共享一份库，专业可直接申报入库',
  `ent_status` varchar(20) NOT NULL DEFAULT 'active' COMMENT '状态 dict: eval_ent_status（active正常 inactive注销 pending待核验）',
  `check_flag` char(1) NOT NULL DEFAULT '0' COMMENT '工商核验标记（1已核验 0未核验，2.0 接第三方 API）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`ent_id`),
  UNIQUE KEY `uk_ent_uscc` (`uscc`),
  UNIQUE KEY `uk_ent_code` (`ent_code`),
  KEY `idx_ent_name` (`ent_name`),
  KEY `idx_ent_attr` (`ent_attr`,`ent_status`)
) ENGINE=InnoDB AUTO_INCREMENT=49 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='样本企业库（全校共享单库：教务处维护 + 专业申报入库；三方复用：岗位样本/产业证据/专家冲突）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dq_objection`
--

DROP TABLE IF EXISTS `dq_objection`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dq_objection` (
  `objection_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '异议ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `submission_id` bigint(20) DEFAULT NULL COMMENT '册子ID',
  `indicator_code` varchar(48) DEFAULT NULL COMMENT '异议指标编码',
  `content` varchar(1000) NOT NULL COMMENT '异议内容',
  `file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID',
  `apply_user_id` bigint(20) DEFAULT NULL COMMENT '发起人',
  `apply_time` datetime DEFAULT NULL COMMENT '发起时间',
  `sla_due_at` datetime DEFAULT NULL COMMENT '核复时限（5 个工作日）',
  `reply_status` varchar(20) NOT NULL DEFAULT 'pending' COMMENT '状态 dict: eval_objection_status（pending待核复 accepted采纳 rejected不采纳）',
  `reply_content` varchar(1000) DEFAULT NULL COMMENT '核复结论',
  `reply_user_id` bigint(20) DEFAULT NULL COMMENT '核复人（教务处）',
  `reply_time` datetime DEFAULT NULL COMMENT '核复时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`objection_id`),
  KEY `idx_obj_submission` (`submission_id`) COMMENT '异议挂回册子',
  KEY `idx_obj_batch_status` (`batch_id`,`reply_status`),
  KEY `idx_obj_major` (`major_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='口径异议（BR-DQ-05，异议不改动已定格快照）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `dq_ticket`
--

DROP TABLE IF EXISTS `dq_ticket`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `dq_ticket` (
  `ticket_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '工单ID',
  `ticket_code` varchar(40) NOT NULL COMMENT '工单编号',
  `import_id` bigint(20) DEFAULT NULL COMMENT '来源导入批次ID',
  `major_id` bigint(20) DEFAULT NULL COMMENT '涉及专业ID',
  `rule_code` varchar(32) DEFAULT NULL COMMENT '命中规则 dict: eval_dq_rule',
  `title` varchar(200) NOT NULL COMMENT '工单标题',
  `content` varchar(1000) DEFAULT NULL COMMENT '问题描述',
  `owner_dept` varchar(100) DEFAULT NULL COMMENT '责任部门（招就处/人事处等源头）',
  `owner_user_id` bigint(20) DEFAULT NULL COMMENT '责任人',
  `priority` varchar(12) NOT NULL DEFAULT 'normal' COMMENT '优先级 dict: eval_priority',
  `sla_due_at` datetime DEFAULT NULL COMMENT '时限',
  `ticket_status` varchar(20) NOT NULL DEFAULT 'open' COMMENT '状态 dict: eval_ticket_status（open待处理 processing处理中 closed已闭环 escalated已升级）',
  `escalate_level` tinyint(4) NOT NULL DEFAULT '0' COMMENT '升级层级（0正常 1提醒上级）',
  `close_time` datetime DEFAULT NULL COMMENT '闭环时间',
  `close_evidence_file_id` bigint(20) DEFAULT NULL COMMENT '闭环佐证附件ID',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`ticket_id`),
  UNIQUE KEY `uk_ticket_code` (`ticket_code`),
  KEY `idx_ticket_major` (`major_id`) COMMENT '按专业汇总工单',
  KEY `idx_ticket_status` (`ticket_status`,`sla_due_at`),
  KEY `idx_ticket_import` (`import_id`),
  KEY `idx_ticket_owner` (`owner_user_id`,`ticket_status`)
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='脏数据工单（BR-DQ-03 源头部门限时闭环）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_batch`
--

DROP TABLE IF EXISTS `eval_batch`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_batch` (
  `batch_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '批次ID（原 briefing 的 eval_task，建议更名，见审校意见 A-02）',
  `batch_code` varchar(40) NOT NULL COMMENT '批次号，如 B-2026-2027',
  `batch_name` varchar(100) NOT NULL COMMENT '批次规范名，「2026-2027 学年·年度评审批次」（BR-ACAD-02）',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID',
  `batch_type` varchar(20) NOT NULL DEFAULT 'annual' COMMENT '批次类型 dict: eval_batch_type（annual年度评审 special专项）',
  `stage` varchar(24) NOT NULL DEFAULT 'prepare' COMMENT '阶段 dict: eval_batch_stage（prepare筹备 filling填报期 snapshot快照定格 reviewing评审期 verdict审定 list_lock清单锁定 archived归档）',
  `stage_entered_at` datetime DEFAULT NULL COMMENT '进入当前阶段时间（BR-ACAD-04）',
  `fill_deadline` datetime DEFAULT NULL COMMENT '填报截止时间',
  `snapshot_date` date DEFAULT NULL COMMENT '快照定格日（默认 11-30，参数化）',
  `frozen_at` datetime DEFAULT NULL COMMENT '实际定格时间',
  `review_start_at` datetime DEFAULT NULL COMMENT '评审期开始',
  `review_end_at` datetime DEFAULT NULL COMMENT '评审期结束（专家端入口开关依据）',
  `planned_lock_at` datetime DEFAULT NULL COMMENT '计划清单锁定时间',
  `locked_at` datetime DEFAULT NULL COMMENT '实际清单锁定时间',
  `snapshot_version` varchar(24) DEFAULT NULL COMMENT '本批次快照版本号，如 v20261130',
  `expert_quota` tinyint(4) NOT NULL DEFAULT '3' COMMENT '每专业评委数（BR-REV-01，默认3）',
  `industry_expert_ratio` decimal(5,4) DEFAULT NULL COMMENT '产业专家占比下限（默认 0.3333，BR-REV-01）',
  `verdict_batch_no` varchar(24) DEFAULT NULL COMMENT '批次版本号（审定输出用，如 v20261220）',
  `creator_user_id` bigint(20) DEFAULT NULL COMMENT '发起人（教务处）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`batch_id`),
  UNIQUE KEY `uk_batch_code` (`batch_code`),
  KEY `idx_batch_year_stage` (`year_id`,`stage`),
  KEY `idx_batch_stage` (`stage`,`review_start_at`,`review_end_at`)
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评审批次（含阶段状态机与快照开关）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_batch_major`
--

DROP TABLE IF EXISTS `eval_batch_major`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_batch_major` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID（冗余，便于台账过滤）',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) NOT NULL COMMENT '学院ID（冗余，学院台账过滤）',
  `in_scope_flag` char(1) NOT NULL DEFAULT '1' COMMENT '是否纳入本批次评审（1是 0否）',
  `prev_category` varchar(24) DEFAULT NULL COMMENT '上学年五类结论 dict: eval_verdict_category（滞回带输入，BR-VERDICT-03）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bm_batch_major` (`batch_id`,`major_id`),
  KEY `idx_bm_year` (`year_id`) COMMENT '按学年横向统计',
  KEY `idx_bm_major` (`major_id`) COMMENT '专业跨批次回溯',
  KEY `idx_bm_college_only` (`college_id`) COMMENT '本院专业范围查询',
  KEY `idx_bm_college` (`batch_id`,`college_id`),
  KEY `idx_bm_scope` (`batch_id`,`in_scope_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=53 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='批次-专业范围（台账与进度基数，briefing 缺失，见审校意见 A-07）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_batch_stage_apply`
--

DROP TABLE IF EXISTS `eval_batch_stage_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_batch_stage_apply` (
  `apply_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '鐢宠鍗旾D',
  `batch_id` bigint(20) NOT NULL COMMENT '鎵规ID锛坋val_batch.batch_id锛�',
  `from_stage` varchar(24) DEFAULT NULL COMMENT '鍘熼樁娈碉紝瀛楀吀 eval_batch_stage',
  `to_stage` varchar(24) NOT NULL COMMENT '鐩爣闃舵锛屽瓧鍏� eval_batch_stage',
  `reason` varchar(500) DEFAULT NULL COMMENT '杩佺Щ鐞嗙敱锛堥�嗗悜蹇呭～锛�',
  `apply_user_id` bigint(20) NOT NULL COMMENT '鐢宠浜猴紙鎿嶄綔浜猴級鐢ㄦ埛ID',
  `approve_user_id` bigint(20) NOT NULL COMMENT '浜岀骇瀹℃壒浜虹敤鎴稩D',
  `status` varchar(16) NOT NULL DEFAULT 'pending' COMMENT '鐘舵�侊細pending寰呭鎵� / approved宸查�氳繃 / rejected宸查┏鍥� / invalidated宸插け鏁�',
  `approve_remark` varchar(500) DEFAULT NULL COMMENT '瀹℃壒鎰忚锛堥┏鍥炴椂蹇呭～锛涘け鏁堟椂璁颁笟鍔℃牎楠屽師鍥狅級',
  `apply_time` datetime NOT NULL COMMENT '鐢宠鏃堕棿',
  `approve_time` datetime DEFAULT NULL COMMENT '瀹℃壒鏃堕棿',
  PRIMARY KEY (`apply_id`),
  KEY `idx_bsa_approver` (`approve_user_id`,`status`),
  KEY `idx_bsa_batch` (`batch_id`)
) ENGINE=InnoDB AUTO_INCREMENT=29 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='鎵规闃舵閫嗗悜杩佺Щ鐢宠鍗曪紙瀹℃壒娴佸埗锛孊R-ACAD-04锛�';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_batch_stage_log`
--

DROP TABLE IF EXISTS `eval_batch_stage_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_batch_stage_log` (
  `log_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `from_stage` varchar(24) DEFAULT NULL COMMENT '原阶段',
  `to_stage` varchar(24) NOT NULL COMMENT '新阶段',
  `forward_flag` char(1) NOT NULL DEFAULT '1' COMMENT '是否顺向迁移（1顺向 0逆向）',
  `second_approve_by` bigint(20) DEFAULT NULL COMMENT '逆向迁移二级审批人（BR-ACAD-04 要求，缺此人则拒绝）',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  `reason` varchar(500) DEFAULT NULL COMMENT '迁移理由',
  PRIMARY KEY (`log_id`),
  KEY `idx_bsl_batch` (`batch_id`,`operate_time`)
) ENGINE=InnoDB AUTO_INCREMENT=215 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='批次阶段迁移留痕（逆向迁移必须带二级审批人）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_coi_hit`
--

DROP TABLE IF EXISTS `eval_coi_hit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_coi_hit` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `survey_id` bigint(20) NOT NULL COMMENT '问卷ID',
  `item_code` varchar(32) NOT NULL COMMENT '命中项 dict: eval_coi_item（graduate/enterprise/project/student）',
  `detail_text` varchar(1000) DEFAULT NULL COMMENT '命中说明（关系描述）',
  `matched_ent_id` bigint(20) DEFAULT NULL COMMENT '命中企业ID（企业任职项）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_coihit_survey` (`survey_id`),
  KEY `idx_coihit_ent` (`matched_ent_id`)
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='COI 命中明细（briefing 缺失，见审校意见 A-08）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_coi_survey`
--

DROP TABLE IF EXISTS `eval_coi_survey`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_coi_survey` (
  `survey_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '问卷ID',
  `assign_id` bigint(20) NOT NULL COMMENT '评审任务ID',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `major_id` bigint(20) NOT NULL COMMENT '被评专业ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `q_graduate` char(1) NOT NULL DEFAULT '0' COMMENT '本校任职（1是 0否）——会议 L68 原文「是否本校任职」；字段名沿用设计稿 q_graduate，仅语义订正（2026-09-19）',
  `q_enterprise` char(1) NOT NULL DEFAULT '0' COMMENT '合作企业任职（1是 0否）',
  `q_project` char(1) NOT NULL DEFAULT '0' COMMENT '近三年横向课题（1是 0否）',
  `q_student` char(1) NOT NULL DEFAULT '0' COMMENT '师生关系（1是 0否）',
  `hit_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否任一项命中（1是，BR-REV-03 命中即申请回避）',
  `declare_avoid` char(1) NOT NULL DEFAULT '0' COMMENT '是否主动申报回避（1是）',
  `submit_time` datetime DEFAULT NULL COMMENT '提交时间（未提交不可进入评分界面，BR-REV-03）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(1000) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`survey_id`),
  UNIQUE KEY `uk_coi_assign` (`assign_id`),
  KEY `idx_coi_major` (`major_id`) COMMENT '按专业查 COI 申报',
  KEY `idx_coi_expert` (`expert_id`),
  KEY `idx_coi_hit` (`batch_id`,`hit_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=80 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='COI 利益冲突申报问卷（四项强制）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_conflict_log`
--

DROP TABLE IF EXISTS `eval_conflict_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_conflict_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `assign_id` bigint(20) DEFAULT NULL COMMENT '评审任务ID',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `major_id` bigint(20) NOT NULL COMMENT '被评专业ID',
  `match_source` varchar(24) NOT NULL COMMENT '命中来源 dict: eval_coi_source（auto_assign分配自动匹配 coi_survey问卷申报 manual人工发现）',
  `match_type` varchar(24) DEFAULT NULL COMMENT '匹配方式 dict: eval_match_type（uscc统一代码精确 alias别名模糊）',
  `matched_ent_id` bigint(20) DEFAULT NULL COMMENT '匹配命中的企业ID',
  `conflict_ent_name` varchar(200) DEFAULT NULL COMMENT '命中企业名称（快照，便于回查）',
  `action_taken` varchar(24) NOT NULL COMMENT '处置动作 dict: eval_conflict_action（locked锁定 re_assigned重派 exempted人工豁免）',
  `exempt_reason` varchar(1000) DEFAULT NULL COMMENT '人工豁免理由（必须填写留痕，BR-REV-04）',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人（教务处）',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_cl_major` (`major_id`) COMMENT '按专业回检冲突与豁免',
  KEY `idx_cl_assign` (`assign_id`),
  KEY `idx_cl_expert` (`expert_id`),
  KEY `idx_cl_batch` (`batch_id`,`action_taken`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='冲突匹配与处置日志（D3，命中/豁免入年度回检）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_evidence_check`
--

DROP TABLE IF EXISTS `eval_evidence_check`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_evidence_check` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `file_id` bigint(20) NOT NULL COMMENT '抽验佐证附件ID',
  `sample_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '抽验序号（每专业抽 2 份，C1）',
  `checker1_user_id` bigint(20) DEFAULT NULL COMMENT '核验人1（教务人员）',
  `checker1_result` varchar(20) DEFAULT NULL COMMENT '核验结论1 dict: eval_audit_result',
  `checker1_time` datetime DEFAULT NULL COMMENT '核验人1核验时间',
  `checker2_user_id` bigint(20) DEFAULT NULL COMMENT '核验人2（独立核验）',
  `checker2_result` varchar(20) DEFAULT NULL COMMENT '核验结论2',
  `checker2_time` datetime DEFAULT NULL COMMENT '核验人2核验时间',
  `final_result` varchar(20) DEFAULT NULL COMMENT '最终结论（两人一致通过）',
  `need_full_check` char(1) NOT NULL DEFAULT '0' COMMENT '是否触发全量复核（不合格率>50%）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ec_batch_major_no` (`batch_id`,`major_id`,`sample_no`),
  KEY `idx_ec_major` (`major_id`) COMMENT '按专业查抽验',
  KEY `idx_ec_result` (`batch_id`,`final_result`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='佐证抽验（C1，审定环节每专业抽 2 份双人核验）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_expert`
--

DROP TABLE IF EXISTS `eval_expert`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_expert` (
  `expert_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '专家ID',
  `expert_code` varchar(32) NOT NULL COMMENT '专家编码，如 EXP-001',
  `expert_name` varchar(50) NOT NULL COMMENT '姓名',
  `org_name` varchar(150) DEFAULT NULL COMMENT '所在单位/学校',
  `expert_type` varchar(24) NOT NULL COMMENT '专家类型 dict: eval_expert_type（academic校内学术 industry产业 expert_peer兄弟院校）',
  `title_name` varchar(50) DEFAULT NULL COMMENT '职称',
  `specialty` varchar(200) DEFAULT NULL COMMENT '专业领域',
  `phone` varchar(32) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `source_type` varchar(20) NOT NULL DEFAULT 'manual' COMMENT '来源 dict: eval_data_source（manual建库 import名单导入）',
  `expert_status` varchar(20) NOT NULL DEFAULT 'active' COMMENT '状态 dict: eval_expert_status（active启用 inactive停用 blacklist黑名单）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`expert_id`),
  UNIQUE KEY `uk_expert_code` (`expert_code`),
  KEY `idx_expert_type` (`expert_type`,`expert_status`),
  KEY `idx_expert_name` (`expert_name`)
) ENGINE=InnoDB AUTO_INCREMENT=68 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专家档案（BR-REV-02）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_expert_account`
--

DROP TABLE IF EXISTS `eval_expert_account`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_expert_account` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `user_id` bigint(20) DEFAULT NULL COMMENT '若依用户ID（批量建号后回填）',
  `batch_id` bigint(20) NOT NULL COMMENT '评审批次ID',
  `login_name` varchar(64) NOT NULL COMMENT '登录名（批次内唯一，手机号或编码）',
  `login_mode` varchar(20) NOT NULL DEFAULT 'sms_code' COMMENT '登录方式 dict: eval_login_mode（sms_code验证码 password密码）',
  `account_status` varchar(20) NOT NULL DEFAULT 'created' COMMENT '账号状态 dict: eval_expert_account_status（created已建 enabled启用 disabled已停用 expired已过期）',
  `enable_at` datetime DEFAULT NULL COMMENT '启用时间（评审期开始）',
  `expire_at` datetime DEFAULT NULL COMMENT '失效时间（评审期结束）',
  `disabled_at` datetime DEFAULT NULL COMMENT '实际停用时间（定时任务写入）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ea_batch_login` (`batch_id`,`login_name`),
  UNIQUE KEY `uk_ea_batch_expert` (`batch_id`,`expert_id`),
  KEY `idx_ea_expire` (`account_status`,`expire_at`) COMMENT '定时停用扫描（account_status + expire_at）',
  KEY `idx_ea_user` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专家账号生命周期（随批次建号，到期自动停用，BR-REV-02/BR-SYS-02）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_expert_relation`
--

DROP TABLE IF EXISTS `eval_expert_relation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_expert_relation` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `ent_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '关联企业ID（0=企业未入库，仅用 ent_name_text 做别名模糊匹配；复核：原可空会让唯一键对 NULL 行失效）',
  `ent_name_text` varchar(200) DEFAULT NULL COMMENT '企业名称文本（未入库企业，别名模糊匹配用）',
  `relation_type` varchar(24) NOT NULL COMMENT '关系类型 dict: eval_expert_ent_rel（employment任职 parttime兼职 shareholding持股 cooperation合作）',
  `begin_date` date DEFAULT NULL COMMENT '起始日期',
  `end_date` date DEFAULT NULL COMMENT '结束日期（NULL=至今）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_eer_expert_ent_type` (`expert_id`,`ent_id`,`relation_type`),
  KEY `idx_eer_ent` (`ent_id`) COMMENT 'D3 冲突匹配：企业关联企业集 × 专家企业关系',
  KEY `idx_eer_expert` (`expert_id`)
) ENGINE=InnoDB AUTO_INCREMENT=9030 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专家企业关系登记（D3 冲突匹配输入）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_gap_task`
--

DROP TABLE IF EXISTS `eval_gap_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_gap_task` (
  `gap_task_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键（刻意不叫 task_id：decision_task 已占用该名，同名会让「*_task_id」类外键的归属产生歧义）',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID eval_submission.submission_id',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '学院ID（冗余，学院待办过滤）',
  `dim_code` varchar(24) NOT NULL COMMENT '维度 dict: eval_ability_dim（师资/课程/实训/企业合作/成本）',
  `self_level` tinyint(4) DEFAULT NULL COMMENT '专业自评档位 1-5',
  `expert_avg_level` decimal(4,2) DEFAULT NULL COMMENT '专家校评均分档位（由 eval_score_dim 汇总）',
  `gap_value` tinyint(4) DEFAULT NULL COMMENT '档位差（自评与校评之差的绝对值）',
  `push_target` varchar(20) NOT NULL DEFAULT 'both' COMMENT '推送对象 dict: eval_gap_push（prof专业负责人 expert专家组 both双方）',
  `verify_status` varchar(20) NOT NULL DEFAULT 'pending' COMMENT '状态 dict: eval_gap_status（pending待说明 responded已说明 accepted采纳 rejected不采纳 closed已关闭）',
  `response_text` varchar(1500) DEFAULT NULL COMMENT '差异说明正文（被推送方填写）',
  `response_file_id` bigint(20) DEFAULT NULL COMMENT '说明佐证附件ID biz_file.file_id',
  `respond_time` datetime DEFAULT NULL COMMENT '说明提交时间',
  `due_at` datetime DEFAULT NULL COMMENT '说明时限（按 slaHours 参数派生）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`gap_task_id`),
  UNIQUE KEY `uk_gap_sub_dim` (`submission_id`,`dim_code`) COMMENT '同册子同维度只生成一条差异说明任务',
  KEY `idx_gap_college` (`college_id`) COMMENT '学院待办聚合',
  KEY `idx_gap_status` (`batch_id`,`verify_status`) COMMENT '批次内差异说明完成情况',
  KEY `idx_gap_major` (`major_id`) COMMENT '专业跨批次查看',
  KEY `idx_gap_sub` (`submission_id`) COMMENT '册子聚合',
  KEY `idx_gap_due` (`verify_status`,`due_at`) COMMENT '超时提醒扫描'
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='差异说明任务（自评与校评档位差 ≥2 自动生成，BR-FILL-06）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_param_def`
--

DROP TABLE IF EXISTS `eval_param_def`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_param_def` (
  `param_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '参数ID',
  `param_group` varchar(32) NOT NULL COMMENT '参数组 dict: eval_param_group（redLine红线 weights权重 categoryThreshold类别分界 evidenceFloor证据下限 taskEscalate任务升级 slaHours时限 snapshot快照 file附件 ability能力表）',
  `param_key` varchar(64) NOT NULL COMMENT '参数键，如 redLine.employmentMatchRate',
  `param_name` varchar(100) NOT NULL COMMENT '参数名称',
  `value_type` varchar(16) NOT NULL DEFAULT 'decimal' COMMENT '值类型 dict: eval_param_value_type（decimal整数/小数 ratio比率 text文本 date日期 bool布尔 json）',
  `default_value` varchar(200) DEFAULT NULL COMMENT '默认值',
  `unit` varchar(20) DEFAULT NULL COMMENT '单位（比率/天/小时/家/字/星/个）',
  `description` varchar(300) DEFAULT NULL COMMENT '口径说明',
  `change_level` tinyint(4) NOT NULL DEFAULT '1' COMMENT '变更敏感级别（1普通 2需二级审批，BR-SYS-04）',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`param_id`),
  UNIQUE KEY `uk_pd_key` (`param_key`),
  KEY `idx_pd_group` (`param_group`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=50 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='参数字典定义（参数化配置总表，BR-DICT-03）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_param_log`
--

DROP TABLE IF EXISTS `eval_param_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_param_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `param_id` bigint(20) NOT NULL COMMENT '参数ID',
  `param_key` varchar(64) NOT NULL COMMENT '参数键',
  `year_id` bigint(20) DEFAULT NULL COMMENT '学年ID',
  `batch_id` bigint(20) DEFAULT NULL COMMENT '批次ID',
  `old_value` varchar(200) DEFAULT NULL COMMENT '旧值',
  `new_value` varchar(200) DEFAULT NULL COMMENT '新值',
  `unit` varchar(20) DEFAULT NULL COMMENT '单位',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更理由',
  `approve1_user_id` bigint(20) DEFAULT NULL COMMENT '二级审批人1（敏感参数）',
  `approve2_user_id` bigint(20) DEFAULT NULL COMMENT '二级审批人2（敏感参数）',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人',
  `change_time` datetime NOT NULL COMMENT '变更时间',
  PRIMARY KEY (`id`),
  KEY `idx_pl_param` (`param_id`) COMMENT '按参数查变更历史',
  KEY `idx_pl_year` (`year_id`) COMMENT '学年参数变更',
  KEY `idx_pl_batch` (`batch_id`) COMMENT '批次参数变更',
  KEY `idx_pl_key` (`param_key`,`change_time`),
  KEY `idx_pl_time` (`change_time`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='参数变更历史（变更人/时间/旧值→新值，BR-DICT-03 证据中心对象）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_param_value`
--

DROP TABLE IF EXISTS `eval_param_value`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_param_value` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `param_id` bigint(20) NOT NULL COMMENT '参数ID',
  `param_key` varchar(64) NOT NULL COMMENT '参数键（冗余，便于查询）',
  `year_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '生效学年ID（0=全局默认，用 0 而非 NULL 以保证唯一键生效）',
  `batch_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '生效批次ID（0=全学年通用）',
  `param_value` varchar(200) NOT NULL COMMENT '参数值',
  `param_version` varchar(24) NOT NULL COMMENT '参数版本号（计算留痕引用，可复算）',
  `effective_from` datetime DEFAULT NULL COMMENT '生效时间',
  `effective_to` datetime DEFAULT NULL COMMENT '失效时间',
  `is_current` char(1) NOT NULL DEFAULT '1' COMMENT '是否当前生效（1是）',
  `change_reason` varchar(500) DEFAULT NULL COMMENT '变更理由',
  `change_user_id` bigint(20) DEFAULT NULL COMMENT '变更人',
  `change_time` datetime DEFAULT NULL COMMENT '变更时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pv_scope` (`param_key`,`year_id`,`batch_id`,`param_version`),
  KEY `idx_pv_param` (`param_id`) COMMENT '按参数查历史值',
  KEY `idx_pv_year` (`year_id`) COMMENT '学年参数快照',
  KEY `idx_pv_batch` (`batch_id`) COMMENT '批次参数快照',
  KEY `idx_pv_current` (`param_key`,`year_id`,`batch_id`,`is_current`) COMMENT '取当前生效值',
  KEY `idx_pv_version` (`param_version`)
) ENGINE=InnoDB AUTO_INCREMENT=76 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='参数值（按学年/批次覆盖，版本化，支持复算）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_review_assign`
--

DROP TABLE IF EXISTS `eval_review_assign`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_review_assign` (
  `assign_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '评审任务ID',
  `assign_code` varchar(40) NOT NULL COMMENT '任务编码，如 T-001',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID（评审对象）',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) DEFAULT NULL COMMENT '学院ID（冗余）',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `round_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '分配轮次（COI 命中重派后 +1）',
  `assign_status` varchar(24) NOT NULL DEFAULT 'assigned' COMMENT '任务状态 dict: eval_assign_status（assigned待接收 accepted已接收 scoring评分中 submitted已提交 coi_locked冲突锁定 exempted人工豁免 re_assigned已重派 timeout逾期）',
  `coi_status` varchar(20) NOT NULL DEFAULT 'unfilled' COMMENT 'COI 状态 dict: eval_coi_status（unfilled未申报 cleared无冲突 hit命中回避）',
  `assign_user_id` bigint(20) DEFAULT NULL COMMENT '分配人（教务处）',
  `assign_time` datetime DEFAULT NULL COMMENT '分配时间',
  `accept_time` datetime DEFAULT NULL COMMENT '接收时间',
  `deadline_at` datetime DEFAULT NULL COMMENT '评分截止时间',
  `submit_time` datetime DEFAULT NULL COMMENT '提交时间',
  `is_final_flag` char(1) NOT NULL DEFAULT '1' COMMENT '是否计入汇总（重派/锁定后旧任务置0）',
  `anonymous_no` varchar(16) DEFAULT NULL COMMENT '匿名编号（对被评专业匿名呈现用）',
  `material_incomplete_flag` char(1) NOT NULL DEFAULT '0' COMMENT '材料是否不全（1是：快照佐证不足/证据企业不达标）——BR-REV-05「材料不全专业仅可评维持原类」，分配时计算、评分界面据此限定可选结论',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`assign_id`),
  UNIQUE KEY `uk_ra_code` (`assign_code`),
  UNIQUE KEY `uk_ra_batch_major_expert_round` (`batch_id`,`major_id`,`expert_id`,`round_no`),
  KEY `idx_ra_submission` (`submission_id`) COMMENT '某专业全部评审任务',
  KEY `idx_ra_major_only` (`major_id`) COMMENT '跨批次专业评审史',
  KEY `idx_ra_college` (`college_id`) COMMENT '学院维度评审统计',
  KEY `idx_ra_expert_status` (`expert_id`,`assign_status`) COMMENT '专家「我的评审任务」列表',
  KEY `idx_ra_batch_status` (`batch_id`,`assign_status`) COMMENT '批次进度监控（完成率/逾期清单）',
  KEY `idx_ra_major` (`batch_id`,`major_id`,`is_final_flag`) COMMENT '按专业汇总专家均分'
) ENGINE=InnoDB AUTO_INCREMENT=180 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评审任务分配（专家×专业×轮次）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_rule_score`
--

DROP TABLE IF EXISTS `eval_rule_score`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_rule_score` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `snapshot_id` bigint(20) DEFAULT NULL COMMENT '引用的快照ID（快照后计算必须以快照为输入，BR-ACAD-05）',
  `faculty_level` tinyint(4) DEFAULT NULL COMMENT '师资维度档位 1-5（客观数据映射）',
  `course_level` tinyint(4) DEFAULT NULL COMMENT '课程维度档位 1-5',
  `training_level` tinyint(4) DEFAULT NULL COMMENT '实训维度档位 1-5',
  `enterprise_level` tinyint(4) DEFAULT NULL COMMENT '企业合作维度档位 1-5',
  `cost_level` tinyint(4) DEFAULT NULL COMMENT '成本维度档位 1-5',
  `enroll_level` tinyint(4) DEFAULT NULL COMMENT '招生图综合档位 1-5（BR-GEN-01）',
  `employ_level` tinyint(4) DEFAULT NULL COMMENT '就业图综合档位 1-5（BR-GEN-02）',
  `rule_level` decimal(4,2) DEFAULT NULL COMMENT '规则分档位值（五维加权，权重取 eval_param_value）',
  `anomaly_json` json DEFAULT NULL COMMENT '组合异常提示明细（招生强×就业弱 / 招生弱×产业强 / 连续下滑通道）',
  `red_line_hit` char(1) NOT NULL DEFAULT '0' COMMENT '红线预扫描是否命中（1是，BR-DQ-04）',
  `red_line_items` varchar(300) DEFAULT NULL COMMENT '命中红线项（逗号分隔，如 employ.match_rate,employ.destination_rate）',
  `scale_version` varchar(24) DEFAULT NULL COMMENT '量表版本号',
  `param_version` varchar(24) DEFAULT NULL COMMENT '参数版本号（可复算依据，BR-DICT-03）',
  `calc_time` datetime DEFAULT NULL COMMENT '计算时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_rs_sub` (`submission_id`),
  KEY `idx_rs_major` (`major_id`) COMMENT '跨批次专业规则分趋势',
  KEY `idx_rs_snapshot` (`snapshot_id`) COMMENT '规则分与快照对应关系核对',
  KEY `idx_rs_batch_major` (`batch_id`,`major_id`),
  KEY `idx_rs_red` (`batch_id`,`red_line_hit`)
) ENGINE=InnoDB AUTO_INCREMENT=49 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='规则分计算留痕（档位化，不存裸小数）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_school_year`
--

DROP TABLE IF EXISTS `eval_school_year`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_school_year` (
  `year_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '学年ID',
  `year_code` varchar(16) NOT NULL COMMENT '学年号，如 2026-2027',
  `year_name` varchar(50) NOT NULL COMMENT '学年显示名，如 2026-2027 学年',
  `start_date` date DEFAULT NULL COMMENT '学年开始日期（9月1日）',
  `end_date` date DEFAULT NULL COMMENT '学年结束日期（次年8月31日）',
  `is_current` char(1) NOT NULL DEFAULT '0' COMMENT '是否当前学年（1是 0否），全局唯一一个为1',
  `year_status` varchar(20) NOT NULL DEFAULT 'plan' COMMENT '学年状态 dict: eval_year_status（plan规划 running进行 closed已归档）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`year_id`),
  UNIQUE KEY `uk_year_code` (`year_code`),
  KEY `idx_year_current` (`is_current`)
) ENGINE=InnoDB AUTO_INCREMENT=3004 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学年主时钟（BR-ACAD-01）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_score`
--

DROP TABLE IF EXISTS `eval_score`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_score` (
  `score_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '评分ID',
  `assign_id` bigint(20) NOT NULL COMMENT '评审任务ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `expert_id` bigint(20) NOT NULL COMMENT '专家ID',
  `scale_version` varchar(24) NOT NULL COMMENT '本次评分使用的量表版本号（BR-DICT-05）',
  `total_level` decimal(4,2) DEFAULT NULL COMMENT '五维加权档位（1-5，展示用；不是裸小数分）',
  `overall_judge` varchar(200) DEFAULT NULL COMMENT '总体判断（维持原类/升级/调整等）',
  `comment_text` varchar(2000) DEFAULT NULL COMMENT '评语（必填且 ≥50 字，BR-REV-05）',
  `comment_ref` varchar(500) DEFAULT NULL COMMENT '评语引用材料页码/附件名（BR-REV-05 要求）',
  `material_full_flag` char(1) NOT NULL DEFAULT '1' COMMENT '材料是否完整（0不全，则仅可评维持原类）',
  `sign_name` varchar(50) DEFAULT NULL COMMENT '署名姓名（对教务处/校领导实名，BR-REV-06）',
  `sign_org` varchar(150) DEFAULT NULL COMMENT '署名单位',
  `sign_time` datetime DEFAULT NULL COMMENT '署名时间',
  `score_status` varchar(20) NOT NULL DEFAULT 'draft' COMMENT '状态 dict: eval_score_status（draft暂存 submitted已提交 withdrawn已撤回 locked已锁定）',
  `submit_time` datetime DEFAULT NULL COMMENT '提交时间',
  `is_outlier_flag` char(1) NOT NULL DEFAULT '0' COMMENT '离群标记（偏离均值 >1.5 档，加权汇总时提示；2.0 用于降权）',
  `outlier_z` decimal(5,3) DEFAULT NULL COMMENT 'z 偏移值（2.0 B2 校准会使用，1.0 预留）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`score_id`),
  UNIQUE KEY `uk_score_assign` (`assign_id`) COMMENT '一条评审任务一份评分',
  KEY `idx_score_submission` (`submission_id`) COMMENT '某专业的专家评分集合',
  KEY `idx_score_major` (`major_id`) COMMENT '跨批次专业评分趋势',
  KEY `idx_score_batch_major` (`batch_id`,`major_id`,`is_outlier_flag`) COMMENT '按专业汇总专家均分',
  KEY `idx_score_expert` (`expert_id`,`batch_id`) COMMENT '专家评审质量回检',
  KEY `idx_score_status` (`batch_id`,`score_status`)
) ENGINE=InnoDB AUTO_INCREMENT=77 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专家评分主表（总分+评语+署名；维度明细见 eval_score_dim）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_score_dim`
--

DROP TABLE IF EXISTS `eval_score_dim`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_score_dim` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `score_id` bigint(20) NOT NULL COMMENT '评分主表ID',
  `dim_code` varchar(24) NOT NULL COMMENT '维度 dict: eval_ability_dim（师资/课程/实训/企业合作/成本）',
  `anchor_level` tinyint(4) NOT NULL COMMENT '专家打分档位 1-5',
  `scale_version` varchar(24) NOT NULL COMMENT '量表版本号',
  `reason_text` varchar(1000) DEFAULT NULL COMMENT '该维度评分理由（可选）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sd_score_dim` (`score_id`,`dim_code`),
  KEY `idx_sd_dim` (`dim_code`,`anchor_level`)
) ENGINE=InnoDB AUTO_INCREMENT=496 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专家评分-维度明细（拆表理由见审校意见 A-03）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_sla_task`
--

DROP TABLE IF EXISTS `eval_sla_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_sla_task` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) DEFAULT NULL COMMENT '批次ID',
  `biz_type` varchar(24) NOT NULL COMMENT '业务类型 dict: eval_sla_biz_type（review_task评审任务 college_audit学院审核 office_verdict教务处审定 coi_survey_COI申报 dq_ticket脏数据工单 objection口径异议）',
  `biz_id` bigint(20) NOT NULL COMMENT '业务对象ID（多态引用）',
  `title` varchar(200) DEFAULT NULL COMMENT '待办标题',
  `owner_user_id` bigint(20) DEFAULT NULL COMMENT '责任人',
  `owner_role` varchar(24) DEFAULT NULL COMMENT '责任角色',
  `owner_college_id` bigint(20) DEFAULT NULL COMMENT '责任学院',
  `start_at` datetime DEFAULT NULL COMMENT '起算时间',
  `due_at` datetime DEFAULT NULL COMMENT '到期时间（工作日口径，参数化）',
  `sla_workdays` smallint(6) DEFAULT NULL COMMENT '时限（工作日）',
  `warn_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否已提醒（1是）',
  `escalate_level` tinyint(4) NOT NULL DEFAULT '0' COMMENT '升级层级（0正常 1提醒上级 2升级分管校领导）',
  `escalate_to_user_id` bigint(20) DEFAULT NULL COMMENT '升级接收人',
  `task_status` varchar(20) NOT NULL DEFAULT 'running' COMMENT '状态 dict: eval_sla_status（running进行中 done已完成 timeout已超时 closed已关闭）',
  `closed_at` datetime DEFAULT NULL COMMENT '关闭时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_sla_batch` (`batch_id`) COMMENT '批次 SLA 达成率统计',
  KEY `idx_sla_college` (`owner_college_id`) COMMENT '学院待办聚合',
  KEY `idx_sla_biz` (`biz_type`,`biz_id`),
  KEY `idx_sla_owner` (`owner_user_id`,`task_status`),
  KEY `idx_sla_due` (`task_status`,`due_at`) COMMENT '逾期扫描 + SLA 达成率统计'
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='SLA 流转待办与升级（D1，学院15工作日/教务处10工作日）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_snapshot`
--

DROP TABLE IF EXISTS `eval_snapshot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_snapshot` (
  `snapshot_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '快照ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `snapshot_version` varchar(24) NOT NULL COMMENT '快照版本号，如 v20261130（BR-ACAD-05）',
  `content_version` int(11) NOT NULL DEFAULT '1' COMMENT '当时册子内容版本号',
  `frozen_at` datetime NOT NULL COMMENT '定格时间',
  `rule_level` decimal(4,2) DEFAULT NULL COMMENT '定格时规则分档位',
  `payload_hash` varchar(64) DEFAULT NULL COMMENT '载荷校验值：对 payload_json 整包做 SHA-256（证据链防篡改）',
  `payload_json` longtext DEFAULT NULL COMMENT '定格载荷整包 JSON 原文（册子+四图+能力表+佐证清单）。BR-ACAD-05 不可变：只 INSERT 不 UPDATE，读取方整包反序列化。2026-09-13 由分组件表 eval_snapshot_payload 合并（60→59）。2026-11-02 由 json 改 longtext：json 类型会在入库时重排键序、压缩空白，导致 payload_hash 与原文脱钩，SHA-256 校验全部失效',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`snapshot_id`),
  UNIQUE KEY `uk_snap_batch_major_ver` (`batch_id`,`major_id`,`snapshot_version`),
  KEY `idx_snap_year` (`year_id`) COMMENT '学年归档',
  KEY `idx_snap_submission` (`submission_id`) COMMENT '册子 → 快照反查',
  KEY `idx_snap_major_year` (`major_id`,`year_id`) COMMENT '跨学年参考上年结果',
  KEY `idx_snap_version` (`snapshot_version`)
) ENGINE=InnoDB AUTO_INCREMENT=49 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='年度数据快照主表（不可变，禁止 UPDATE 原始填报记录做快照副本）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_submission`
--

DROP TABLE IF EXISTS `eval_submission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_submission` (
  `submission_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '册子ID（专业+批次唯一，四图一表的容器）',
  `submission_code` varchar(40) NOT NULL COMMENT '业务编码，如 FILL-M-CS-001-2026',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID（BR-ACAD-01 强制携带）',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) NOT NULL COMMENT '学院ID（冗余，学院台账过滤/行级权限）',
  `owner_user_id` bigint(20) DEFAULT NULL COMMENT '专业负责人（填报责任人）',
  `status` varchar(24) NOT NULL DEFAULT 'draft' COMMENT '状态 dict: eval_submission_status（draft草稿 submitted已提交 college_audit学院审核中 rejected已驳回 locked已锁定 snapshot已快照）',
  `submit_time` datetime DEFAULT NULL COMMENT '首次提交时间',
  `last_submit_time` datetime DEFAULT NULL COMMENT '最近一次提交时间（驳回重提会变）',
  `lock_time` datetime DEFAULT NULL COMMENT '锁定时间（提交即锁，BR-FILL-05）',
  `reject_count` int(11) NOT NULL DEFAULT '0' COMMENT '被驳回次数',
  `elapsed_minutes` int(11) NOT NULL DEFAULT '0' COMMENT '净编辑耗时（分钟，埋点汇总，BR-FILL-07）',
  `help_flag` char(1) NOT NULL DEFAULT '0' COMMENT '超基准线派帮扶工单标记（1是，BR-FILL-08）',
  `snapshot_id` bigint(20) DEFAULT NULL COMMENT '定格后指向的快照ID',
  `content_version` int(11) NOT NULL DEFAULT '1' COMMENT '内容版本号（每次提交+1，便于证据链回溯）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`submission_id`),
  UNIQUE KEY `uk_sub_batch_major` (`batch_id`,`major_id`) COMMENT '每专业每批次一份册子',
  UNIQUE KEY `uk_sub_code` (`submission_code`),
  KEY `idx_sub_year` (`year_id`) COMMENT '按学年统计填报进度',
  KEY `idx_sub_college_only` (`college_id`) COMMENT '学院台账（不带批次条件时）',
  KEY `idx_sub_snapshot` (`snapshot_id`) COMMENT '由快照反查册子（证据链回溯）',
  KEY `idx_sub_status` (`batch_id`,`status`) COMMENT '批次进度统计/待办列表',
  KEY `idx_sub_major_year` (`major_id`,`year_id`) COMMENT '专业台账跨学年',
  KEY `idx_sub_college` (`batch_id`,`college_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=945 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业年度提报册子（隔离单位）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_submission_log`
--

DROP TABLE IF EXISTS `eval_submission_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_submission_log` (
  `log_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `action` varchar(24) NOT NULL COMMENT '动作 dict: eval_submission_action（save草稿 submit提交 college_pass初审通过 college_reject初审驳回 lock锁定 snapshot快照 unlock解锁）',
  `from_status` varchar(24) DEFAULT NULL COMMENT '原状态',
  `to_status` varchar(24) DEFAULT NULL COMMENT '新状态',
  `operator_user_id` bigint(20) DEFAULT NULL COMMENT '操作人',
  `operator_role` varchar(24) DEFAULT NULL COMMENT '操作人角色',
  `reason` varchar(1000) DEFAULT NULL COMMENT '理由（驳回必填，BR-FILL-05）',
  `field_path` varchar(200) DEFAULT NULL COMMENT '定位字段（学院驳回定位到具体字段）',
  `operate_time` datetime NOT NULL COMMENT '操作时间',
  PRIMARY KEY (`log_id`),
  KEY `idx_sublog_sub` (`submission_id`,`operate_time`),
  KEY `idx_sublog_action` (`action`,`operate_time`)
) ENGINE=InnoDB AUTO_INCREMENT=105 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='提报流转留痕（原 briefing wf_submit_log，补 field_path 与角色）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_time_cost`
--

DROP TABLE IF EXISTS `eval_time_cost`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_time_cost` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `module_code` varchar(24) NOT NULL COMMENT '模块 dict: eval_comp_code（P05产业图 P06岗位图 P09能力表）',
  `open_at` datetime DEFAULT NULL COMMENT '首次打开时间',
  `first_save_at` datetime DEFAULT NULL COMMENT '首次暂存时间',
  `submit_at` datetime DEFAULT NULL COMMENT '提交时间',
  `save_count` int(11) NOT NULL DEFAULT '0' COMMENT '暂存次数（疑难度代理指标）',
  `net_minutes` int(11) NOT NULL DEFAULT '0' COMMENT '净编辑时长（剔除 >10 分钟无操作挂起，BR-FILL-07）',
  `idle_minutes` int(11) NOT NULL DEFAULT '0' COMMENT '挂起剔除时长',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tc_sub_module` (`submission_id`,`module_code`),
  KEY `idx_tc_major` (`major_id`),
  KEY `idx_tc_minutes` (`net_minutes`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='填报耗时埋点（BR-FILL-07，仅用于模板优化与帮扶派单）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `eval_verdict`
--

DROP TABLE IF EXISTS `eval_verdict`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `eval_verdict` (
  `verdict_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '审定记录ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) DEFAULT NULL COMMENT '学院ID（冗余，台账过滤）',
  `snapshot_id` bigint(20) DEFAULT NULL COMMENT '评审所用快照ID（证据链第一层）',
  `rule_level` decimal(4,2) DEFAULT NULL COMMENT '规则分档位',
  `expert_avg_level` decimal(4,2) DEFAULT NULL COMMENT '专家均分档位（仅计 is_final_flag=1 的任务）',
  `weighted_score` decimal(6,4) DEFAULT NULL COMMENT '加权分计算值',
  `score_scale` varchar(16) NOT NULL DEFAULT 'level_1_5' COMMENT '加权分量纲 dict: eval_score_scale（level_1_5 档位制 ratio_0_1 归一制）——两套阈值口径必须二选一，见 Q-02',
  `expert_count` tinyint(4) NOT NULL DEFAULT '0' COMMENT '有效专家数',
  `expert_outlier_json` json DEFAULT NULL COMMENT '离群专家提示（偏离均值>1.5 档）',
  `l1_hit` char(1) NOT NULL DEFAULT '0' COMMENT 'L1 红线命中（1是）',
  `l1_detail` varchar(500) DEFAULT NULL COMMENT 'L1 判定依据摘要（哪条红线+连续年数）',
  `l2_hit` char(1) NOT NULL DEFAULT '0' COMMENT 'L2 战略需求清单命中（1是）',
  `l2_detail` varchar(500) DEFAULT NULL COMMENT 'L2 依据（战略需求清单命中项）——briefing 缺失，见审校意见 A-09',
  `l3_category` varchar(24) DEFAULT NULL COMMENT 'L3 按加权分划类 dict: eval_verdict_category',
  `hit_level` varchar(8) DEFAULT NULL COMMENT '最终命中层级 dict: eval_verdict_level（L1红线/L2战略需求/L3加权分）。BR-VERDICT-02 明文要求判定摘要含「命中层级」，且驾驶舱红线触发数、清单分类处置、决策单行动任务都要按层级区分；判定树为短路求值，最终只落一个值，故独立成列而不靠 l1_hit/l2_hit 现场推导（补齐前该 dict 在库中无任何列引用，属悬空字典）',
  `prev_category` varchar(24) DEFAULT NULL COMMENT '上学年类别（滞回带输入）',
  `hysteresis_note` varchar(500) DEFAULT NULL COMMENT '滞回带说明（缓冲带内维持上年类别）',
  `sys_suggest` varchar(24) DEFAULT NULL COMMENT '系统建议类别 dict: eval_verdict_category',
  `sys_suggest_reason` varchar(1000) DEFAULT NULL COMMENT '判定依据摘要（自动生成：命中层级+关键数据）',
  `final_category` varchar(24) DEFAULT NULL COMMENT '教务处审定类别 dict: eval_verdict_category（可调整）',
  `list_type` varchar(24) DEFAULT NULL COMMENT '映射的三张清单类型 dict: eval_list_type',
  `observation_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否附整改观察期（1是）——BR-VERDICT-02 判定树 L1 红线命中后可附观察期选项；BR-ACAD-08 要求新学年结转「观察期状态」',
  `observation_years` tinyint(4) DEFAULT NULL COMMENT '整改观察期年数（如 1 年）；首年无历史数据时为空',
  `adjust_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否人工调整（1是，必须填理由，BR-VERDICT-06）',
  `adjust_reason` varchar(1000) DEFAULT NULL COMMENT '调整理由（留痕）',
  `decision_user_id` bigint(20) DEFAULT NULL COMMENT '审定人（教务处）',
  `decision_time` datetime DEFAULT NULL COMMENT '审定时间',
  `verdict_status` varchar(24) NOT NULL DEFAULT 'draft' COMMENT '状态 dict: eval_verdict_status（draft待审 college_audit学院审核中 cross_audit交叉审核中 office_audit教务处审定中 approved已审定 published已发布）',
  `scale_version` varchar(24) DEFAULT NULL COMMENT '量表版本号',
  `param_version` varchar(24) DEFAULT NULL COMMENT '参数版本号（阈值/权重/判定树版本）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`verdict_id`),
  UNIQUE KEY `uk_verdict_batch_major` (`batch_id`,`major_id`) COMMENT '每专业每批次一条审定记录',
  KEY `idx_verdict_year` (`year_id`) COMMENT '学年统计',
  KEY `idx_verdict_submission` (`submission_id`) COMMENT '由册子反查审定',
  KEY `idx_verdict_major_year` (`major_id`,`year_id`) COMMENT '滞回带/三年趋势（按专业跨学年）',
  KEY `idx_verdict_college` (`college_id`) COMMENT '本院审定结果',
  KEY `idx_verdict_snapshot` (`snapshot_id`) COMMENT '审定引用快照核查',
  KEY `idx_verdict_level` (`batch_id`,`hit_level`) COMMENT '按命中层级统计（驾驶舱「红线预警专业数」等 KPI）',
  KEY `idx_verdict_status` (`batch_id`,`verdict_status`) COMMENT '审定工作台待办',
  KEY `idx_verdict_category` (`batch_id`,`final_category`),
  KEY `idx_verdict_list` (`batch_id`,`list_type`)
) ENGINE=InnoDB AUTO_INCREMENT=49 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审定记录（系统建议+双闸门+最终结论+量纲标记）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_ability_self`
--

DROP TABLE IF EXISTS `fill_ability_self`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_ability_self` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID',
  `dim_code` varchar(24) NOT NULL COMMENT '维度 dict: eval_ability_dim（faculty师资 course课程 training实训 enterprise企业合作 cost成本）',
  `anchor_level` tinyint(4) NOT NULL COMMENT '自评档位 1-5',
  `scale_version` varchar(24) NOT NULL COMMENT '量表版本号（BR-DICT-05 必须存版本，可与校评版本不同）',
  `desc_text` varchar(2000) DEFAULT NULL COMMENT '结构化说明',
  `evidence_file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID',
  `sys_tip_flag` char(1) NOT NULL DEFAULT '0' COMMENT '系统提醒标记（低于提醒星数置1，只提醒不拦截）',
  `sys_tip_text` varchar(500) DEFAULT NULL COMMENT '系统差距诊断初拟文本（专业负责人确认，BR-FILL-04）',
  `confirm_flag` char(1) NOT NULL DEFAULT '0' COMMENT '专业负责人是否已确认诊断（1是）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fas_sub_dim` (`submission_id`,`dim_code`),
  KEY `idx_fas_tip` (`submission_id`,`sys_tip_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=9185 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='能力表五维自评（档位+量表版本）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_ability_self_evidence`
--

DROP TABLE IF EXISTS `fill_ability_self_evidence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_ability_self_evidence` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `self_id` bigint(20) NOT NULL COMMENT '能力表自评行ID（fill_ability_self.id）',
  `file_id` bigint(20) NOT NULL COMMENT '佐证附件ID（biz_file.file_id）',
  `sort_no` int(11) NOT NULL DEFAULT '0' COMMENT '同维内展示顺序',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fase_self_file` (`self_id`,`file_id`),
  KEY `idx_fase_file` (`file_id`)
) ENGINE=InnoDB AUTO_INCREMENT=26 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='能力表五维自评佐证附件（一维多份）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_chart_sheet`
--

DROP TABLE IF EXISTS `fill_chart_sheet`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_chart_sheet` (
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
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_industry_evidence`
--

DROP TABLE IF EXISTS `fill_industry_evidence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_industry_evidence` (
  `evidence_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `map_id` bigint(20) NOT NULL COMMENT '产业图挂接行ID',
  `ent_id` bigint(20) NOT NULL COMMENT '证据企业ID（briefing 原设计只有 file_id，缺企业指向，见审校意见 A-06）',
  `ent_role` varchar(20) DEFAULT NULL COMMENT '企业在本链中的角色 dict: eval_ent_attr（龙头/龙头配套/一般）',
  `file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID biz_file.file_id',
  `file_url` varchar(500) DEFAULT NULL COMMENT '佐证访问地址（冗余，便于只读预览）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`evidence_id`),
  UNIQUE KEY `uk_fie_map_ent` (`map_id`,`ent_id`),
  KEY `idx_fie_ent` (`ent_id`),
  KEY `idx_fie_file` (`file_id`)
) ENGINE=InnoDB AUTO_INCREMENT=9353 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业图链上证据企业（≥3 家且龙头/配套≥1）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_industry_map`
--

DROP TABLE IF EXISTS `fill_industry_map`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_industry_map` (
  `map_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '产业图挂接行ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID（隔离键）',
  `seq_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '序号 1-2（专业最多挂 2 条链，BR-FILL-01）',
  `chain_id` bigint(20) NOT NULL COMMENT '产业链ID（必须来自产业库）',
  `chain_code` varchar(32) DEFAULT NULL COMMENT '链编码（冗余）',
  `link_id` bigint(20) DEFAULT NULL COMMENT '切入环节ID（必须属于所选链，BR-FILL-01）',
  `school_position` varchar(128) NOT NULL COMMENT '学校切入位置（六分类多选，英文逗号分隔）dict: eval_school_position',
  `growth_link_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '增长环节ID（BR-FILL-01「增长环节与技术场景判断」中的增长环节，0=未选；允许与切入环节不同）',
  `tech_scenario` varchar(300) DEFAULT NULL COMMENT '技术场景判断（BR-FILL-01 产业图必填项）',
  `trend_text` varchar(500) DEFAULT NULL COMMENT '三年产业趋势研判（BR-FILL-01 要求 ≤500 字，字段长度与之对齐）',
  `trend_source` varchar(24) DEFAULT NULL COMMENT '信息来源类型 dict: eval_trend_source（industry_report产业报告 policy政策文件 enterprise_survey企业调研 other）',
  `evidence_count` tinyint(4) NOT NULL DEFAULT '0' COMMENT '链上证据企业数（实时统计写入，≥3 达标，BR-FILL-02）',
  `evidence_ok_flag` char(1) NOT NULL DEFAULT '0' COMMENT '证据是否达标（1达标 含龙头或配套≥1）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`map_id`),
  UNIQUE KEY `uk_fim_sub_chain_link` (`submission_id`,`chain_id`,`link_id`),
  KEY `idx_fim_chain` (`chain_id`,`link_id`),
  KEY `idx_fim_sub` (`submission_id`,`seq_no`)
) ENGINE=InnoDB AUTO_INCREMENT=9144 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='产业图挂接（≤2 条链 + 切入环节 + 切入点 + 趋势研判）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_post_course_map`
--

DROP TABLE IF EXISTS `fill_post_course_map`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_post_course_map` (
  `map_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT 'ID（三维映射独立中间表，见待确认清单 Q-21）',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID（冗余，便于按专业整体查询/导出）',
  `post_id` bigint(20) NOT NULL COMMENT '岗位行ID',
  `cap_id` bigint(20) NOT NULL COMMENT '能力点ID dim_capability_point.cap_id',
  `cap_name_snap` varchar(150) DEFAULT NULL COMMENT '能力点名称快照（专业自填时留痕）',
  `course_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '课程ID dim_course.course_id（0=暂无对应课程，支撑程度=缺 时允许填 0；复核：原可空会让唯一键对 NULL 行失效）',
  `course_name_snap` varchar(150) DEFAULT NULL COMMENT '课程名称快照',
  `support_level` varchar(8) NOT NULL COMMENT '支撑程度 dict: fill_support_level（strong强 medium中 gap缺）',
  `gap_action` varchar(500) DEFAULT NULL COMMENT '缺口动作（主观填，支撑程度=缺时必填）',
  `is_gap_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否缺口（1是，汇总入能力表课程维度）',
  `seq_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '排序号',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`map_id`),
  UNIQUE KEY `uk_fpcm_post_cap_course` (`post_id`,`cap_id`,`course_id`) COMMENT '同一岗位下能力点-课程组合唯一',
  KEY `idx_fpcm_sub` (`submission_id`,`is_gap_flag`) COMMENT '缺口课程汇总（能力表课程维度）',
  KEY `idx_fpcm_course` (`course_id`),
  KEY `idx_fpcm_cap` (`cap_id`),
  KEY `idx_fpcm_support` (`submission_id`,`support_level`)
) ENGINE=InnoDB AUTO_INCREMENT=9326 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位→能力点→课程三级映射（支撑强/中/缺）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_post_enterprise`
--

DROP TABLE IF EXISTS `fill_post_enterprise`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_post_enterprise` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `post_id` bigint(20) NOT NULL COMMENT '岗位行ID',
  `ent_id` bigint(20) NOT NULL COMMENT '样本企业ID（必须从企业库选择，BR-ENT-04）',
  `seq_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '序号',
  `file_id` bigint(20) DEFAULT NULL COMMENT '佐证附件ID',
  `file_url` varchar(500) DEFAULT NULL COMMENT '佐证访问地址',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fpe_post_ent` (`post_id`,`ent_id`),
  KEY `idx_fpe_ent` (`ent_id`)
) ENGINE=InnoDB AUTO_INCREMENT=9412 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位-样本企业（每岗样本≥3 家达标）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `fill_post_map`
--

DROP TABLE IF EXISTS `fill_post_map`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `fill_post_map` (
  `post_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '岗位行ID',
  `submission_id` bigint(20) NOT NULL COMMENT '册子ID（隔离键）',
  `post_name` varchar(150) NOT NULL COMMENT '核心岗位名称',
  `chain_id` bigint(20) DEFAULT NULL COMMENT '所属产业链ID（必须为已选链，BR-FILL-03）',
  `link_id` bigint(20) DEFAULT NULL COMMENT '所属环节ID',
  `edu_req` varchar(20) DEFAULT NULL COMMENT '学历需求 dict: eval_post_edu_req（high_school高中及以下 college专科 bachelor本科 master硕士+）',
  `post_task_desc` varchar(1000) DEFAULT NULL COMMENT '典型工作任务',
  `trend_text` varchar(600) DEFAULT NULL COMMENT '岗位需求趋势',
  `source_flags` varchar(128) DEFAULT NULL COMMENT '数据来源多选（逗号分隔）dict: eval_post_source（enterprise_survey企业调研 job_platform招聘平台 alumni校友访谈）',
  `source_enough_flag` char(1) NOT NULL DEFAULT '0' COMMENT '证据是否充分（来源≥2 类，1是）',
  `sample_count` tinyint(4) NOT NULL DEFAULT '0' COMMENT '岗位样本企业数（≥3 达标，不足黄标）',
  `sample_ok_flag` char(1) NOT NULL DEFAULT '0' COMMENT '样本企业是否达标（1是）',
  `edu_warn_flag` char(1) NOT NULL DEFAULT '0' COMMENT '本科定位偏差复核提示（学历全为专科为主时置1，软提醒不拦截）',
  `bias_warn_flag` char(1) NOT NULL DEFAULT '0' COMMENT '岗位与切入环节偏离提示（软提醒，不卡提交）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`post_id`),
  UNIQUE KEY `uk_fpm_sub_post` (`submission_id`,`post_name`),
  KEY `idx_fpm_sub` (`submission_id`),
  KEY `idx_fpm_chain_link` (`chain_id`,`link_id`),
  KEY `idx_fpm_edu_warn` (`submission_id`,`edu_warn_flag`)
) ENGINE=InnoDB AUTO_INCREMENT=9163 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位图核心岗位清单';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gen_table`
--

DROP TABLE IF EXISTS `gen_table`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `gen_table` (
  `table_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '编号',
  `table_name` varchar(200) DEFAULT '' COMMENT '表名称',
  `table_comment` varchar(500) DEFAULT '' COMMENT '表描述',
  `sub_table_name` varchar(64) DEFAULT NULL COMMENT '关联子表的表名',
  `sub_table_fk_name` varchar(64) DEFAULT NULL COMMENT '子表关联的外键名',
  `class_name` varchar(100) DEFAULT '' COMMENT '实体类名称',
  `tpl_category` varchar(200) DEFAULT 'crud' COMMENT '使用的模板（crud单表操作 tree树表操作）',
  `tpl_web_type` varchar(30) DEFAULT '' COMMENT '前端模板类型（element-ui模版 element-plus模版）',
  `package_name` varchar(100) DEFAULT NULL COMMENT '生成包路径',
  `module_name` varchar(30) DEFAULT NULL COMMENT '生成模块名',
  `business_name` varchar(30) DEFAULT NULL COMMENT '生成业务名',
  `function_name` varchar(50) DEFAULT NULL COMMENT '生成功能名',
  `function_author` varchar(50) DEFAULT NULL COMMENT '生成功能作者',
  `form_col_num` int(1) DEFAULT '1' COMMENT '表单布局（单列 双列 三列）',
  `gen_type` char(1) DEFAULT '0' COMMENT '生成代码方式（0zip压缩包 1自定义路径）',
  `gen_path` varchar(200) DEFAULT '/' COMMENT '生成路径（不填默认项目路径）',
  `options` varchar(1000) DEFAULT NULL COMMENT '其它生成选项',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`table_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='代码生成业务表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `gen_table_column`
--

DROP TABLE IF EXISTS `gen_table_column`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `gen_table_column` (
  `column_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '编号',
  `table_id` bigint(20) DEFAULT NULL COMMENT '归属表编号',
  `column_name` varchar(200) DEFAULT NULL COMMENT '列名称',
  `column_comment` varchar(500) DEFAULT NULL COMMENT '列描述',
  `column_type` varchar(100) DEFAULT NULL COMMENT '列类型',
  `java_type` varchar(500) DEFAULT NULL COMMENT 'JAVA类型',
  `java_field` varchar(200) DEFAULT NULL COMMENT 'JAVA字段名',
  `is_pk` char(1) DEFAULT NULL COMMENT '是否主键（1是）',
  `is_increment` char(1) DEFAULT NULL COMMENT '是否自增（1是）',
  `is_required` char(1) DEFAULT NULL COMMENT '是否必填（1是）',
  `is_insert` char(1) DEFAULT NULL COMMENT '是否为插入字段（1是）',
  `is_edit` char(1) DEFAULT NULL COMMENT '是否编辑字段（1是）',
  `is_list` char(1) DEFAULT NULL COMMENT '是否列表字段（1是）',
  `is_query` char(1) DEFAULT NULL COMMENT '是否查询字段（1是）',
  `query_type` varchar(200) DEFAULT 'EQ' COMMENT '查询方式（等于、不等于、大于、小于、范围）',
  `html_type` varchar(200) DEFAULT NULL COMMENT '显示类型（文本框、文本域、下拉框、复选框、单选框、日期控件）',
  `dict_type` varchar(200) DEFAULT '' COMMENT '字典类型',
  `sort` int(11) DEFAULT NULL COMMENT '排序',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`column_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='代码生成业务表字段';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `imp_batch`
--

DROP TABLE IF EXISTS `imp_batch`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `imp_batch` (
  `import_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '导入批次ID',
  `batch_id` bigint(20) DEFAULT NULL COMMENT '评审批次ID',
  `year_id` bigint(20) DEFAULT NULL COMMENT '学年ID',
  `data_type` varchar(24) NOT NULL COMMENT '数据类型 dict: eval_imp_data_type（enroll招生 employ就业 third_party三方评价 hr人事基础 course课程 faculty师资）',
  `file_id` bigint(20) DEFAULT NULL COMMENT '源文件 biz_file.file_id',
  `file_name` varchar(255) DEFAULT NULL COMMENT '源文件名',
  `template_ver` varchar(24) DEFAULT NULL COMMENT '模板版本号',
  `total_rows` int(11) NOT NULL DEFAULT '0' COMMENT '总行数',
  `ok_rows` int(11) NOT NULL DEFAULT '0' COMMENT '通过行数',
  `fail_rows` int(11) NOT NULL DEFAULT '0' COMMENT '失败行数',
  `status` varchar(20) NOT NULL DEFAULT 'uploaded' COMMENT '状态 dict: eval_imp_status（uploaded已上传 validating校验中 diff_confirm待差异确认 stored已入库 rejected已驳回）',
  `step` tinyint(4) NOT NULL DEFAULT '1' COMMENT '四步流程进度（1上传 2校验 3差异确认 4入库）',
  `diff_json` json DEFAULT NULL COMMENT '差异报告摘要（校验统计）',
  `uploader_user_id` bigint(20) DEFAULT NULL COMMENT '上传人',
  `upload_time` datetime DEFAULT NULL COMMENT '上传时间',
  `confirm_user_id` bigint(20) DEFAULT NULL COMMENT '差异确认人（教务处）',
  `confirm_time` datetime DEFAULT NULL COMMENT '确认时间',
  `store_time` datetime DEFAULT NULL COMMENT '入库时间',
  `reimport_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否重新导入覆盖（1是）——BR-SYS-04 把「数据重导」列为敏感操作',
  `second_approve_by` bigint(20) DEFAULT NULL COMMENT '数据重导的二级审批人（BR-SYS-04 要求二级审批留痕）',
  `second_approve_time` datetime DEFAULT NULL COMMENT '数据重导二级审批时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`import_id`),
  KEY `idx_imp_year_type` (`year_id`,`data_type`,`status`),
  KEY `idx_imp_batch` (`batch_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=9106 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='导入批次（BR-DQ-01/02 四步流程）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `imp_error_row`
--

DROP TABLE IF EXISTS `imp_error_row`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `imp_error_row` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `import_id` bigint(20) NOT NULL COMMENT '导入批次ID',
  `source_row_no` int(11) NOT NULL COMMENT '源文件行号',
  `raw_json` json DEFAULT NULL COMMENT '原始行内容（原样留存，便于回看）',
  `rule_code` varchar(32) DEFAULT NULL COMMENT '命中规则 dict: eval_dq_rule（format格式 required必填 enum枚举 range区间 cross_table跨表一致 duplicate重复 timeliness时效）',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '错误说明',
  `ticket_id` bigint(20) DEFAULT NULL COMMENT '生成的脏数据工单ID',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_imperr_import` (`import_id`,`rule_code`)
) ENGINE=InnoDB AUTO_INCREMENT=9157 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='导入失败行（差异报告明细，失败行不出库）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `imp_row_data`
--

DROP TABLE IF EXISTS `imp_row_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `imp_row_data` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `import_id` bigint(20) NOT NULL COMMENT '导入批次ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `indicator_id` bigint(20) NOT NULL DEFAULT '0' COMMENT '指标ID dim_indicator.indicator_id（0=未识别指标，导入校验应拦截；复核：原可空会让唯一键对 NULL 行失效）',
  `indicator_code` varchar(48) DEFAULT NULL COMMENT '指标编码（冗余，便于离线核对）',
  `data_year` smallint(6) NOT NULL COMMENT '数据年份（招生为自然年/就业为毕业年）',
  `dim_key` varchar(64) NOT NULL DEFAULT '' COMMENT '维度细分键（如就业去向结构中的单位类型），无则空串',
  `value_num` decimal(18,6) DEFAULT NULL COMMENT '数值',
  `value_text` varchar(200) DEFAULT NULL COMMENT '文本值（口径备注等非数值场景）',
  `compare_value` decimal(18,6) DEFAULT NULL COMMENT '对标值（省均等）',
  `compare_year` smallint(6) DEFAULT NULL COMMENT '对标值来源年份（BR-GEN-02 须注明）',
  `quality_tag` varchar(20) NOT NULL DEFAULT 'auto_verified' COMMENT '数据质量标签 dict: eval_quality_tag（auto_verified系统直取已校验 manual人工填报 suspect存疑待核）',
  `row_status` varchar(12) NOT NULL DEFAULT 'ok' COMMENT '行状态 dict: eval_row_status（ok通过 fail失败）',
  `fail_reason` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `source_row_no` int(11) DEFAULT NULL COMMENT '源文件行号（溯源）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_imp_row` (`import_id`,`major_id`,`indicator_id`,`data_year`,`dim_key`),
  KEY `idx_improw_major_year` (`major_id`,`data_year`,`indicator_code`) COMMENT '生成招生图/就业图趋势',
  KEY `idx_improw_indicator` (`indicator_id`,`data_year`),
  KEY `idx_improw_status` (`import_id`,`row_status`),
  KEY `idx_improw_tag` (`quality_tag`)
) ENGINE=InnoDB AUTO_INCREMENT=910150 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='导入指标明细（长表：指标×年份×维度，支撑招生5年/就业3年趋势）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `org_college`
--

DROP TABLE IF EXISTS `org_college`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_college` (
  `college_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '学院ID',
  `college_code` varchar(32) NOT NULL COMMENT '学院编码，如 C-CS',
  `college_name` varchar(100) NOT NULL COMMENT '学院名称',
  `dept_id` bigint(20) DEFAULT NULL COMMENT '映射若依 sys_dept.dept_id（复用 @DataScope 行级权限，见审校意见 A-04）',
  `dean_user_id` bigint(20) DEFAULT NULL COMMENT '院长用户ID sys_user.user_id（学院管理员角色）',
  `short_name` varchar(50) DEFAULT NULL COMMENT '简称',
  `sort_no` int(11) NOT NULL DEFAULT '0' COMMENT '排序号',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`college_id`),
  UNIQUE KEY `uk_college_code` (`college_code`),
  KEY `idx_college_dept` (`dept_id`),
  KEY `idx_college_dean` (`dean_user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院组织（组织绑定域）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `org_major`
--

DROP TABLE IF EXISTS `org_major`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_major` (
  `major_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '专业ID',
  `major_code` varchar(32) NOT NULL COMMENT '国家专业目录编码，如 080901',
  `major_name` varchar(100) NOT NULL COMMENT '专业名称',
  `college_id` bigint(20) NOT NULL COMMENT '所属学院 org_college.college_id',
  `schooling_year` tinyint(4) DEFAULT NULL COMMENT '学制（年），本科 4',
  `setup_year` smallint(6) DEFAULT NULL COMMENT '设立年份',
  `major_status` varchar(20) NOT NULL DEFAULT 'active' COMMENT '专业状态 dict: eval_major_status（active在招 paused暂停 revoked撤销）',
  `eval_flag` char(1) NOT NULL DEFAULT '1' COMMENT '是否参与本学年评审（1是 0否）；暂停招生专业可建档不参评',
  `degree_type` varchar(20) DEFAULT NULL COMMENT '授予学位 dict: eval_degree_type',
  `is_new_flag` char(1) NOT NULL DEFAULT '0' COMMENT '是否新设专业（1是）——分层抽评风险分输入',
  `sort_no` int(11) NOT NULL DEFAULT '0' COMMENT '排序号',
  `status` char(1) NOT NULL DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `del_flag` char(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0存在 2删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`major_id`),
  UNIQUE KEY `uk_major_code` (`major_code`),
  KEY `idx_major_college` (`college_id`,`major_status`),
  KEY `idx_major_eval` (`eval_flag`,`major_status`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业档案（全校 46 个建档 / 41 个参评）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `out_list_unlock_log`
--

DROP TABLE IF EXISTS `out_list_unlock_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `out_list_unlock_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `list_id` bigint(20) NOT NULL COMMENT '清单ID',
  `apply_reason` varchar(1000) NOT NULL COMMENT '解锁申请理由',
  `apply_user_id` bigint(20) DEFAULT NULL COMMENT '申请人',
  `approve1_user_id` bigint(20) DEFAULT NULL COMMENT '二级审批人1（分管校领导）',
  `approve1_time` datetime DEFAULT NULL COMMENT '审批人1（分管校领导）审批时间',
  `approve2_user_id` bigint(20) DEFAULT NULL COMMENT '二级审批人2（教务处）',
  `approve2_time` datetime DEFAULT NULL COMMENT '审批人2（教务处）审批时间',
  `approve_status` varchar(20) NOT NULL DEFAULT 'pending' COMMENT '状态 dict: eval_apply_status',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_lul_list` (`list_id`,`approve_status`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='清单解锁二级审批留痕（BR-VERDICT-09 / BR-SYS-04）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `out_three_list`
--

DROP TABLE IF EXISTS `out_three_list`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `out_three_list` (
  `list_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID（也可挂 year_id，取舍见 Q-22）',
  `year_id` bigint(20) NOT NULL COMMENT '学年ID',
  `list_type` varchar(24) NOT NULL COMMENT '清单类型 dict: eval_list_type（key_build重点建设 upgrade升级改造 restrict限制撤销）',
  `list_version` varchar(24) NOT NULL COMMENT '清单版本号（报送版本带版本号+水印，BR-VERDICT-09）',
  `list_status` varchar(24) NOT NULL DEFAULT 'draft' COMMENT '状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）',
  `item_count` int(11) NOT NULL DEFAULT '0' COMMENT '条目数',
  `publish_at` datetime DEFAULT NULL COMMENT '公示时间（1.0 功能清单要求清单支持「公示与归档」，公示后进入归档）',
  `locked_at` datetime DEFAULT NULL COMMENT '锁定时间',
  `locked_by` bigint(20) DEFAULT NULL COMMENT '锁成人（教务处）',
  `watermark_text` varchar(100) DEFAULT NULL COMMENT '报送水印文本',
  `export_file_id` bigint(20) DEFAULT NULL COMMENT '导出文件（Excel/PDF 报送格式）',
  `generated_at` datetime DEFAULT NULL COMMENT '生成时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`list_id`),
  UNIQUE KEY `uk_list_batch_type_ver` (`batch_id`,`list_type`,`list_version`) COMMENT '同年同类型多版本共存，锁定后新增版本',
  KEY `idx_list_year_type` (`year_id`,`list_type`,`list_status`),
  KEY `idx_list_status` (`list_status`)
) ENGINE=InnoDB AUTO_INCREMENT=22 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='三张清单（清单头，锁定后不可改，解锁需二级审批）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `out_three_list_item`
--

DROP TABLE IF EXISTS `out_three_list_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `out_three_list_item` (
  `item_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '条目ID',
  `list_id` bigint(20) NOT NULL COMMENT '清单ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `college_id` bigint(20) DEFAULT NULL COMMENT '学院ID（冗余）',
  `category` varchar(24) NOT NULL COMMENT '五类结论 dict: eval_verdict_category（briefing 把五类与三张清单混为一列 tag，见审校意见 A-10）',
  `score` decimal(6,4) DEFAULT NULL COMMENT '加权分',
  `rank_no` smallint(6) DEFAULT NULL COMMENT '清单内排序（避开 MySQL 8 保留字 rank）',
  `reason` varchar(1000) DEFAULT NULL COMMENT '入清单理由（自动生成，可人工补充）',
  `direction` varchar(500) DEFAULT NULL COMMENT '建设/升级方向（重点建设与升级改造清单用）',
  `support_measure` varchar(500) DEFAULT NULL COMMENT '拟支持措施（重点建设清单用）',
  `disposal_type` varchar(200) DEFAULT NULL COMMENT '处置方式与依据（限制撤销清单用，如「暂停招生（2027）：红线触发+两轮整改未达效」）',
  `pause_enroll_year` varchar(16) DEFAULT NULL COMMENT '暂停招生命令年份（限制撤销清单用）',
  `decision_order_id` bigint(20) DEFAULT NULL COMMENT '关联决策单ID',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uk_listitem_list_major` (`list_id`,`major_id`),
  KEY `idx_listitem_college` (`college_id`) COMMENT '按学院看清单条目',
  KEY `idx_listitem_order` (`decision_order_id`) COMMENT '决策单反查清单条目',
  KEY `idx_listitem_major` (`major_id`),
  KEY `idx_listitem_category` (`list_id`,`category`)
) ENGINE=InnoDB AUTO_INCREMENT=22 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='三张清单条目';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_config`
--

DROP TABLE IF EXISTS `sys_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_config` (
  `config_id` int(5) NOT NULL AUTO_INCREMENT COMMENT '参数主键',
  `config_name` varchar(100) DEFAULT '' COMMENT '参数名称',
  `config_key` varchar(100) DEFAULT '' COMMENT '参数键名',
  `config_value` varchar(500) DEFAULT '' COMMENT '参数键值',
  `config_type` char(1) DEFAULT 'N' COMMENT '系统内置（Y是 N否）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`config_id`)
) ENGINE=InnoDB AUTO_INCREMENT=106 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='参数配置表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_dept`
--

DROP TABLE IF EXISTS `sys_dept`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dept` (
  `dept_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '部门id',
  `parent_id` bigint(20) DEFAULT '0' COMMENT '父部门id',
  `ancestors` varchar(50) DEFAULT '' COMMENT '祖级列表',
  `dept_name` varchar(30) DEFAULT '' COMMENT '部门名称',
  `order_num` int(4) DEFAULT '0' COMMENT '显示顺序',
  `leader` varchar(20) DEFAULT NULL COMMENT '负责人',
  `phone` varchar(11) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(50) DEFAULT NULL COMMENT '邮箱',
  `status` char(1) DEFAULT '0' COMMENT '部门状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`dept_id`)
) ENGINE=InnoDB AUTO_INCREMENT=223 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='部门表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_dict_data`
--

DROP TABLE IF EXISTS `sys_dict_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_data` (
  `dict_code` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '字典编码',
  `dict_sort` int(4) DEFAULT '0' COMMENT '字典排序',
  `dict_label` varchar(100) DEFAULT '' COMMENT '字典标签',
  `dict_value` varchar(100) DEFAULT '' COMMENT '字典键值',
  `dict_type` varchar(100) DEFAULT '' COMMENT '字典类型',
  `css_class` varchar(100) DEFAULT NULL COMMENT '样式属性（其他样式扩展）',
  `list_class` varchar(100) DEFAULT NULL COMMENT '表格回显样式',
  `is_default` char(1) DEFAULT 'N' COMMENT '是否默认（Y是 N否）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_code`)
) ENGINE=InnoDB AUTO_INCREMENT=425 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典数据表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_dict_type`
--

DROP TABLE IF EXISTS `sys_dict_type`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_type` (
  `dict_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '字典主键',
  `dict_name` varchar(100) DEFAULT '' COMMENT '字典名称',
  `dict_type` varchar(100) DEFAULT '' COMMENT '字典类型',
  `status` char(1) DEFAULT '0' COMMENT '状态（0正常 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`dict_id`),
  UNIQUE KEY `dict_type` (`dict_type`)
) ENGINE=InnoDB AUTO_INCREMENT=174 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_job`
--

DROP TABLE IF EXISTS `sys_job`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_job` (
  `job_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '任务ID',
  `job_name` varchar(64) NOT NULL DEFAULT '' COMMENT '任务名称',
  `job_group` varchar(64) NOT NULL DEFAULT 'DEFAULT' COMMENT '任务组名',
  `invoke_target` varchar(500) NOT NULL COMMENT '调用目标字符串',
  `cron_expression` varchar(255) DEFAULT '' COMMENT 'cron执行表达式',
  `misfire_policy` varchar(20) DEFAULT '3' COMMENT '计划执行错误策略（1立即执行 2执行一次 3放弃执行）',
  `concurrent` char(1) DEFAULT '1' COMMENT '是否并发执行（0允许 1禁止）',
  `status` char(1) DEFAULT '0' COMMENT '状态（0正常 1暂停）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT '' COMMENT '备注信息',
  PRIMARY KEY (`job_id`,`job_name`,`job_group`)
) ENGINE=InnoDB AUTO_INCREMENT=102 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定时任务调度表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_job_log`
--

DROP TABLE IF EXISTS `sys_job_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_job_log` (
  `job_log_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '任务日志ID',
  `job_name` varchar(64) NOT NULL COMMENT '任务名称',
  `job_group` varchar(64) NOT NULL COMMENT '任务组名',
  `invoke_target` varchar(500) NOT NULL COMMENT '调用目标字符串',
  `job_message` varchar(500) DEFAULT NULL COMMENT '日志信息',
  `status` char(1) DEFAULT '0' COMMENT '执行状态（0正常 1失败）',
  `exception_info` varchar(2000) DEFAULT '' COMMENT '异常信息',
  `start_time` datetime DEFAULT NULL COMMENT '执行开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '执行结束时间',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`job_log_id`)
) ENGINE=InnoDB AUTO_INCREMENT=37 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='定时任务调度日志表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_logininfor`
--

DROP TABLE IF EXISTS `sys_logininfor`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_logininfor` (
  `info_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '访问ID',
  `user_name` varchar(50) DEFAULT '' COMMENT '用户账号',
  `ipaddr` varchar(128) DEFAULT '' COMMENT '登录IP地址',
  `login_location` varchar(255) DEFAULT '' COMMENT '登录地点',
  `browser` varchar(50) DEFAULT '' COMMENT '浏览器类型',
  `os` varchar(50) DEFAULT '' COMMENT '操作系统',
  `status` char(1) DEFAULT '0' COMMENT '登录状态（0成功 1失败）',
  `msg` varchar(255) DEFAULT '' COMMENT '提示消息',
  `login_time` datetime DEFAULT NULL COMMENT '访问时间',
  PRIMARY KEY (`info_id`),
  KEY `idx_sys_logininfor_s` (`status`),
  KEY `idx_sys_logininfor_lt` (`login_time`)
) ENGINE=InnoDB AUTO_INCREMENT=2033 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统访问记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_menu`
--

DROP TABLE IF EXISTS `sys_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_menu` (
  `menu_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '菜单ID',
  `menu_name` varchar(50) NOT NULL COMMENT '菜单名称',
  `parent_id` bigint(20) DEFAULT '0' COMMENT '父菜单ID',
  `order_num` int(4) DEFAULT '0' COMMENT '显示顺序',
  `path` varchar(200) DEFAULT '' COMMENT '路由地址',
  `component` varchar(255) DEFAULT NULL COMMENT '组件路径',
  `query` varchar(255) DEFAULT NULL COMMENT '路由参数',
  `route_name` varchar(50) DEFAULT '' COMMENT '路由名称',
  `is_frame` int(1) DEFAULT '1' COMMENT '是否为外链（0是 1否）',
  `is_cache` int(1) DEFAULT '0' COMMENT '是否缓存（0缓存 1不缓存）',
  `menu_type` char(1) DEFAULT '' COMMENT '菜单类型（M目录 C菜单 F按钮）',
  `visible` char(1) DEFAULT '0' COMMENT '菜单状态（0显示 1隐藏）',
  `status` char(1) DEFAULT '0' COMMENT '菜单状态（0正常 1停用）',
  `perms` varchar(100) DEFAULT NULL COMMENT '权限标识',
  `icon` varchar(100) DEFAULT '#' COMMENT '菜单图标',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT '' COMMENT '备注',
  PRIMARY KEY (`menu_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2365 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单权限表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_notice`
--

DROP TABLE IF EXISTS `sys_notice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_notice` (
  `notice_id` int(4) NOT NULL AUTO_INCREMENT COMMENT '公告ID',
  `notice_title` varchar(50) NOT NULL COMMENT '公告标题',
  `notice_type` char(1) NOT NULL COMMENT '公告类型（1通知 2公告）',
  `notice_content` longblob COMMENT '公告内容',
  `status` char(1) DEFAULT '0' COMMENT '公告状态（0正常 1关闭）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`notice_id`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='通知公告表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_notice_read`
--

DROP TABLE IF EXISTS `sys_notice_read`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_notice_read` (
  `read_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '已读主键',
  `notice_id` int(4) NOT NULL COMMENT '公告id',
  `user_id` bigint(20) NOT NULL COMMENT '用户id',
  `read_time` datetime NOT NULL COMMENT '阅读时间',
  PRIMARY KEY (`read_id`),
  UNIQUE KEY `uk_user_notice` (`user_id`,`notice_id`) COMMENT '同一用户同一公告只记录一次'
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公告已读记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oper_log`
--

DROP TABLE IF EXISTS `sys_oper_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oper_log` (
  `oper_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '日志主键',
  `title` varchar(50) DEFAULT '' COMMENT '模块标题',
  `business_type` int(2) DEFAULT '0' COMMENT '业务类型（0其它 1新增 2修改 3删除）',
  `method` varchar(200) DEFAULT '' COMMENT '方法名称',
  `request_method` varchar(10) DEFAULT '' COMMENT '请求方式',
  `operator_type` int(1) DEFAULT '0' COMMENT '操作类别（0其它 1后台用户 2手机端用户）',
  `oper_name` varchar(50) DEFAULT '' COMMENT '操作人员',
  `dept_name` varchar(50) DEFAULT '' COMMENT '部门名称',
  `oper_url` varchar(255) DEFAULT '' COMMENT '请求URL',
  `oper_ip` varchar(128) DEFAULT '' COMMENT '主机地址',
  `oper_location` varchar(255) DEFAULT '' COMMENT '操作地点',
  `oper_param` varchar(2000) DEFAULT '' COMMENT '请求参数',
  `json_result` varchar(2000) DEFAULT '' COMMENT '返回参数',
  `status` int(1) DEFAULT '0' COMMENT '操作状态（0正常 1异常）',
  `error_msg` varchar(2000) DEFAULT '' COMMENT '错误消息',
  `oper_time` datetime DEFAULT NULL COMMENT '操作时间',
  `cost_time` bigint(20) DEFAULT '0' COMMENT '消耗时间',
  PRIMARY KEY (`oper_id`),
  KEY `idx_sys_oper_log_bt` (`business_type`),
  KEY `idx_sys_oper_log_s` (`status`),
  KEY `idx_sys_oper_log_ot` (`oper_time`)
) ENGINE=InnoDB AUTO_INCREMENT=2217 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_post`
--

DROP TABLE IF EXISTS `sys_post`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_post` (
  `post_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '岗位ID',
  `post_code` varchar(64) NOT NULL COMMENT '岗位编码',
  `post_name` varchar(50) NOT NULL COMMENT '岗位名称',
  `post_sort` int(4) NOT NULL COMMENT '显示顺序',
  `status` char(1) NOT NULL COMMENT '状态（0正常 1停用）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`post_id`)
) ENGINE=InnoDB AUTO_INCREMENT=105 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='岗位信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role`
--

DROP TABLE IF EXISTS `sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role` (
  `role_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `role_name` varchar(30) NOT NULL COMMENT '角色名称',
  `role_key` varchar(100) NOT NULL COMMENT '角色权限字符串',
  `role_sort` int(4) NOT NULL COMMENT '显示顺序',
  `data_scope` char(1) DEFAULT '1' COMMENT '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限）',
  `menu_check_strictly` tinyint(1) DEFAULT '1' COMMENT '菜单树选择项是否关联显示',
  `dept_check_strictly` tinyint(1) DEFAULT '1' COMMENT '部门树选择项是否关联显示',
  `status` char(1) NOT NULL COMMENT '角色状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=109 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role_dept`
--

DROP TABLE IF EXISTS `sys_role_dept`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_dept` (
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `dept_id` bigint(20) NOT NULL COMMENT '部门ID',
  PRIMARY KEY (`role_id`,`dept_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色和部门关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role_menu`
--

DROP TABLE IF EXISTS `sys_role_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_menu` (
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  `menu_id` bigint(20) NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`,`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色和菜单关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user`
--

DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `user_id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `dept_id` bigint(20) DEFAULT NULL COMMENT '部门ID',
  `user_name` varchar(30) NOT NULL COMMENT '用户账号',
  `nick_name` varchar(30) NOT NULL COMMENT '用户昵称',
  `user_type` varchar(2) DEFAULT '00' COMMENT '用户类型（00系统用户）',
  `email` varchar(50) DEFAULT '' COMMENT '用户邮箱',
  `phonenumber` varchar(11) DEFAULT '' COMMENT '手机号码',
  `sex` char(1) DEFAULT '0' COMMENT '用户性别（0男 1女 2未知）',
  `avatar` varchar(100) DEFAULT '' COMMENT '头像地址',
  `password` varchar(100) DEFAULT '' COMMENT '密码',
  `status` char(1) DEFAULT '0' COMMENT '账号状态（0正常 1停用）',
  `del_flag` char(1) DEFAULT '0' COMMENT '删除标志（0代表存在 2代表删除）',
  `login_ip` varchar(128) DEFAULT '' COMMENT '最后登录IP',
  `login_date` datetime DEFAULT NULL COMMENT '最后登录时间',
  `pwd_update_date` datetime DEFAULT NULL COMMENT '密码最后更新时间',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=262 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_ext`
--

DROP TABLE IF EXISTS `sys_user_ext`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_ext` (
  `user_id` bigint(20) NOT NULL COMMENT '用户ID，与 sys_user.user_id 一对一',
  `user_type` varchar(24) NOT NULL DEFAULT 'staff' COMMENT '业务身份 dict: eval_user_type（leader校领导 office教务处 college_admin学院管理员 prof专业负责人 expert评审专家 sysadmin超管）',
  `college_id` bigint(20) DEFAULT NULL COMMENT '绑定学院（学院管理员/prof 归属）',
  `major_id` bigint(20) DEFAULT NULL COMMENT '绑定专业（专业负责人行级权限依据）',
  `expert_id` bigint(20) DEFAULT NULL COMMENT '专家档案ID eval_expert.expert_id（专家账号专用）',
  `bind_batch_id` bigint(20) DEFAULT NULL COMMENT '专家账号绑定的评审批次 eval_batch.batch_id',
  `account_source` varchar(20) NOT NULL DEFAULT 'manual' COMMENT '账号来源 dict: eval_account_source（manual手工 batch_auto批次自动建）',
  `expire_at` datetime DEFAULT NULL COMMENT '账号失效时间；专家账号=评审期结束日，到期自动停用',
  `disabled_at` datetime DEFAULT NULL COMMENT '实际停用时间（停用脚本写入）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者（存登录名 user_name）',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`user_id`),
  KEY `idx_uexp_college` (`college_id`) COMMENT '学院维度的账号筛选',
  KEY `idx_uexp_expert` (`expert_id`) COMMENT '专家档案反查账号',
  KEY `idx_uexp_batch` (`bind_batch_id`) COMMENT '按批次查专家账号（批量停用/统计）',
  KEY `idx_uexp_type` (`user_type`),
  KEY `idx_uexp_major` (`major_id`),
  KEY `idx_uexp_expire` (`expire_at`,`user_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户业务扩展（替代直接改 sys_user，见审校意见 A-01）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_post`
--

DROP TABLE IF EXISTS `sys_user_post`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_post` (
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `post_id` bigint(20) NOT NULL COMMENT '岗位ID',
  PRIMARY KEY (`user_id`,`post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户与岗位关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_role`
--

DROP TABLE IF EXISTS `sys_user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_role` (
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `role_id` bigint(20) NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`user_id`,`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户和角色关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `wf_verdict_audit`
--

DROP TABLE IF EXISTS `wf_verdict_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `wf_verdict_audit` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '自增主键',
  `verdict_id` bigint(20) NOT NULL COMMENT '审定记录ID',
  `batch_id` bigint(20) NOT NULL COMMENT '批次ID',
  `major_id` bigint(20) NOT NULL COMMENT '专业ID',
  `gate_type` varchar(24) NOT NULL COMMENT '闸门 dict: eval_gate_type（college学院初审 college_cross兄弟学院交叉审核 office教务处审定）',
  `auditor_user_id` bigint(20) DEFAULT NULL COMMENT '审核人',
  `auditor_dept` varchar(150) DEFAULT NULL COMMENT '审核人所属（交叉审核时记录兄弟学院）',
  `audit_result` varchar(20) NOT NULL COMMENT '结果 dict: eval_audit_result（pass通过 reject退回）',
  `reason` varchar(1000) DEFAULT NULL COMMENT '退回/审核意见（退回必填）',
  `formal_check_json` json DEFAULT NULL COMMENT '形式审查勾选项（交叉审核只审程序合规与数据真实性，D2）',
  `sla_due_at` datetime DEFAULT NULL COMMENT '时限（学院 15 工作日 / 教务处 10 工作日，D1）',
  `audit_time` datetime DEFAULT NULL COMMENT '审核时间',
  `round_no` tinyint(4) NOT NULL DEFAULT '1' COMMENT '第几轮（多次往返有记录）',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者（存登录名 user_name，不是 user_id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_wfa_major` (`major_id`) COMMENT '按专业查审核往来',
  KEY `idx_wfa_verdict` (`verdict_id`,`gate_type`),
  KEY `idx_wfa_batch_result` (`batch_id`,`audit_result`)
) ENGINE=InnoDB AUTO_INCREMENT=94 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='双闸门审核留痕（含兄弟学院交叉审核，D2）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping routines for database 'ms_stu_pro409'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-01 20:21:50
