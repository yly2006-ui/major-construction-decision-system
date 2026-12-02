import request from '@/utils/request'

/**
 * 冻结快照
 *
 * 把册子当时的评分摘要与参数值打包为 payload_json 并算 SHA-256；
 * 版本号取参数 snapshot.date（同日同册只能冻结一次）；冻结后回填册子的 snapshot_id。
 * 快照只 INSERT 永不 UPDATE，因此本模块没有修改接口，也不提供删除。
 *
 * @param {number} submissionId 提报册ID
 * @returns {Promise} data 为新建的 EvalSnapshotVo
 */
export function freezeSnapshot(submissionId) {
  return request({
    url: '/sztb/snapshot/freeze/' + submissionId,
    method: 'post'
  })
}

/**
 * 解除冻结（教务回退）
 *
 * 删除最新快照并清空册子 snapshot_id，恢复册子可修改状态；回退后可重新冻结。
 * 高危回退操作，审计记敏感。
 * 注意：与 freezeSnapshot 同路径，靠 DELETE 方法区分。
 *
 * @param {number} submissionId 提报册ID
 * @returns {Promise} data 为被删除的 EvalSnapshotVo
 */
export function unfreezeSnapshot(submissionId) {
  return request({
    url: '/sztb/snapshot/freeze/' + submissionId,
    method: 'delete'
  })
}

/**
 * 查询快照列表
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID
 * @param {number} [query.majorId] 专业ID
 * @param {string} [query.snapshotVersion] 快照版本号，如 v20261130（快照定格日）
 * @param {number} [query.submissionId] 提报册ID
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total；最新在前
 */
export function listSnapshot(query) {
  return request({
    url: '/sztb/snapshot/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询快照详情
 *
 * 含 payload_json 整包与 SHA-256 校验值，冻结后不可改。
 *
 * @param {number} snapshotId 快照ID
 * @returns {Promise} data 为 EvalSnapshotVo
 */
export function getSnapshot(snapshotId) {
  return request({
    url: '/sztb/snapshot/' + snapshotId,
    method: 'get'
  })
}

/**
 * 校验单条快照的完整性
 *
 * 后端把库里 `payload_json` 的**原文**取出来，用冻结时同一算法重算 SHA-256，
 * 与登记的 `payload_hash` 逐位比对。只读操作，不落审计。
 *
 * 状态语义（前端展示要分开，别一律当成功/失败）：
 *   · MATCH       重算值与登记值一致，存证未被改动
 *   · MISMATCH    不一致 —— 可能被改，也可能是 2026-11-02 之前 json 列类型导致的字节重排
 *   · LEGACY      早期格式（载荷无 schemaVersion），不做真伪判定，需重新冻结才有可信存证
 *   · NO_HASH     有载荷但没登记 hash，无法比对
 *   · NO_PAYLOAD  载荷为空，快照形同虚设
 *
 * @param {number} snapshotId 快照ID
 * @returns {Promise} data 为 SnapshotIntegrityVo
 *   { snapshotId, snapshotVersion, schemaVersion, storedHash, computedHash,
 *     payloadBytes, status, message }
 */
export function verifySnapshot(snapshotId) {
  return request({
    url: '/sztb/snapshot/verify/' + snapshotId,
    method: 'get'
  })
}

/**
 * 批量校验快照完整性
 *
 * 只回「不一致」的明细（`mismatches`），一致的只给计数 —— 审计关心异常项，
 * 列表很长不等于问题很多。全量超过 2000 条时后端会要求按批次校验，不做静默截断。
 *
 * @param {number} [batchId] 批次ID；不传表示全量校验
 * @returns {Promise} data 为 SnapshotIntegritySummaryVo
 *   { scope, total, match, mismatch, legacy, noHash, noPayload, mismatches[] }
 */
export function verifySnapshots(batchId) {
  return request({
    url: '/sztb/snapshot/verify',
    method: 'get',
    params: batchId != null ? { batchId } : {}
  })
}
