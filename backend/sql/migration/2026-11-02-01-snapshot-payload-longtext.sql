-- =============================================================================
-- 2026-11-02  eval_snapshot.payload_json：json → longtext
-- =============================================================================
-- 背景
--   freeze() 按 LinkedHashMap 固定键序序列化载荷，对该字符串算 SHA-256 后同时写入
--   payload_json 与 payload_hash。校验收到的前提是「算 hash 的字节 == 入库的字节」。
--   但 json 列类型在 INSERT 时会把文本解析成树再重新输出：键按长度重排、加空格、
--   数字规范化。入库字节已不是被哈希的那一份，事后任何重算都不可能对上
--   （线上 33 条实测：0 条一致）。
--
--   longtext 是二进制透明的字符串列，写入什么就存什么，不做 JSON 语义处理。
--   同等载荷在项目内另有先例：fill_chart_sheet.payload_json 一直是 longtext。
--
-- 影响
--   仅影响 eval_snapshot 一张表的一列，不改数据内容。ALTER 后已有行的文本保持
--   MySQL 此前规范化后的样子（即历史 hash 仍然对不上，这是既成事实，不做回填——
--   用当前文本重算再写回等于把「已被改写的字节」认证为原件）。
--   历史快照在新校验接口中返回 LEGACY 状态，与新冻结的数据区分开。
--
-- 执行顺序（重要）
--   必须先执行本脚本，再部署新版后端。新版冻结在写库后会读回重算自检，
--   若列仍是 json 会直接抛异常并提示本脚本未执行（宁可定不了格，也不产坏存证）。
--
-- 幂等性
--   重复执行安全：MODIFY 到相同类型不会报错，也不会改写已有文本。
-- =============================================================================

ALTER TABLE `eval_snapshot`
  MODIFY COLUMN `payload_json` LONGTEXT DEFAULT NULL
  COMMENT '定格载荷整包 JSON 原文（册子+四图+能力表+佐证清单）。BR-ACAD-05 不可变：只 INSERT 不 UPDATE，读取方整包反序列化。2026-09-13 由分组件表 eval_snapshot_payload 合并（60→59）。2026-11-02 由 json 改 longtext：json 类型会在入库时重排键序、压缩空白，导致 payload_hash 与原文脱钩，SHA-256 校验全部失效';

-- -----------------------------------------------------------------------------
-- 验证 1：列类型应为 longtext
-- -----------------------------------------------------------------------------
-- SELECT column_type FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'eval_snapshot'
--    AND column_name = 'payload_json';

-- -----------------------------------------------------------------------------
-- 验证 2：存量快照的一致性分布（预期：新冻结的 MATCH，历史数据 LEGACY/MISMATCH）
-- 说明：MySQL 侧只能核对长度与 JSON 合法性；SHA-256 需由后端 /sztb/snapshot/verify 复核。
-- -----------------------------------------------------------------------------
-- SELECT COUNT(*) AS total,
--        SUM(CASE WHEN payload_hash IS NULL OR payload_hash = '' THEN 1 ELSE 0 END) AS no_hash,
--        SUM(CASE WHEN json_extract(payload_json, '$.schemaVersion') IS NULL THEN 1 ELSE 0 END) AS legacy
--   FROM eval_snapshot;

-- -----------------------------------------------------------------------------
-- 回滚（仅在确认新版本完全不可用时执行；回滚后 hash 校验会再次失效）
-- -----------------------------------------------------------------------------
-- ALTER TABLE `eval_snapshot`
--   MODIFY COLUMN `payload_json` JSON DEFAULT NULL;
