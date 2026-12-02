import request from '@/utils/request'

/**
 * 查询三张清单列表
 *
 * 三张清单：重点强化 / 升级培育 / 限制撤销。
 *
 * ★ 学年作用域（yearScope）：未显式传 `yearId` 时自动跟随顶部学年切换器；
 *   要全部学年请显式传 `yearId: null`。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID
 * @param {string} [query.listStatus] 状态，字典 eval_list_status：draft待党委会审议 / approved已审定 / locked已锁定 / unlocked已解锁
 * @param {string} [query.listType] 清单类型，字典 eval_list_type：key_build重点强化 / upgrade升级培育 / restrict限制撤销
 * @param {number} [query.yearId] 学年ID（不传=跟随顶部切换器，null=全部学年）
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listOutThreeList(query) {
  return request({
    url: '/sztb/output/lists/list',
    method: 'get',
    params: query,
    yearScope: true,
    // ★ 2026-10-05：本页对失败有**专门的降级 UI**（区分超时 / 无权限 / 未生成 / 其它，
    //   并把后端原始 msg 回显进描述里）。再叠一层全局浮层提示只会「两处报同一件事」，
    //   且 403 时全局文案（通用「没有权限，请联系管理员授权」）比页内提示更含糊。
    //   ⇒ 关闭全局提示，由页面统一承担。401 仍走重新登录框，不受 silent 影响。
    headers: { silent: true }
  })
}

/**
 * 查询三张清单详情（含条目列表）
 *
 * @param {number} listId 清单ID
 * @returns {Promise} data 为对象，结构 { list: OutThreeListVo, items: OutThreeListItemVo[] }；
 *                   页面取 res.data.list 与 res.data.items
 */
export function getOutThreeList(listId) {
  return request({
    url: '/sztb/output/lists/' + listId,
    method: 'get'
  })
}

/**
 * 按批次生成三张清单
 *
 * 取已审定结论；重复生成会报错而不是覆盖。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 直接是数组（OutThreeListVo[]），没有分页，不要取 res.data.rows
 */
export function generateOutThreeList(batchId) {
  return request({
    url: '/sztb/output/lists/generate/' + batchId,
    method: 'post'
  })
}

/**
 * 补录 / 修改清单条目（锁定前）
 *
 * 生成清单时后端按产业图带出「建设/升级方向」、按结论类别带出「拟支持措施」，
 * 但**限制撤销清单的「处置方式与依据」故意留空**（系统判不了该专业该限制招生、
 * 暂停招生还是撤销，必须教务处人工选）。该字段为空时锁定会被后端拒绝并报
 * 「清单还有 N 项必填内容未填写（处置方式与依据 N 项）」——本接口就是补这个的口子。
 *
 * 传 null 的字段不改，传空串清空；清单锁定后再改会被后端拒绝。
 *
 * @param {number} listId 清单ID
 * @param {number} itemId 条目ID
 * @param {Object} data 只传要改的字段
 * @param {string} [data.reason] 入清单理由
 * @param {string} [data.direction] 建设/升级方向（重点强化、升级培育清单用）
 * @param {string} [data.supportMeasure] 拟支持措施（重点强化清单用）
 * @param {string} [data.disposalType] 处置方式与依据（限制撤销清单用）
 * @param {string} [data.pauseEnrollYear] 暂停招生年份，处置方式含「暂停招生」时必填
 * @returns {Promise}
 */
export function updateOutThreeListItem(listId, itemId, data) {
  return request({
    url: '/sztb/output/lists/' + listId + '/items/' + itemId,
    method: 'put',
    data
  })
}

/**
 * 锁定清单
 *
 * 锁定后条目不可改。
 *
 * @param {number} listId 清单ID
 * @returns {Promise}
 */
export function lockOutThreeList(listId) {
  return request({
    url: '/sztb/output/lists/' + listId + '/lock',
    method: 'put'
  })
}

/**
 * 登记报送导出文件
 *
 * 注意：这不是下载接口。文件本体要先走附件上传（uploadBizFile），
 * 再把拿到的 fileId 登记到这里；本接口只是把清单标记为已报送。
 *
 * ⚠ 与 `exportOutThreeListExcel` 不是一回事：
 *   - 本接口 `PUT /{listId}/export` —— 登记「已报送」台账（自己传 fileId）
 *   - 那个 `GET /{listId}/export` —— 后端**直出 xlsx 文件**（2026-09-21 新增）
 *
 * @param {number} listId 清单ID
 * @param {number} fileId 附件ID（由 uploadBizFile 返回）
 * @returns {Promise}
 */
export function markOutThreeListExported(listId, fileId) {
  return request({
    url: '/sztb/output/lists/' + listId + '/export',
    method: 'put',
    params: { fileId: fileId }
  })
}

/**
 * 导出清单 Excel（后端直出，返回二进制流）
 *
 * 返回带**版本号与水印**的 .xlsx：大标题 / 报送信息行（版本号·状态·生成时间·锁定时间·锁定人）
 * / 水印行 / 条目明细。水印与版本号取自清单头（watermark_text / list_version），
 * **不由前端拼** —— 报送件是给党委会看的，标识必须来自库。
 *
 * 任何状态都可导出（草稿态导出即「待审议版」），每次导出写一条审计留痕。
 *
 * ⚠️ 两条使用纪律：
 * 1. **失败时后端返回的是 JSON 不是文件**（`{code:404|500, msg}`）。
 *    调用方必须按 `blob.type` 判断：若是 JSON 则读出来 toast 报错，
 *    **绝不能直接存成 .xlsx**（否则用户下到一个打不开的假 Excel）。
 * 2. 拦截器对 responseType=blob 直接返回 `res.data`，**响应头里的文件名会丢失**，
 *    所以文件名由前端按 `{清单类型中文}清单_{版本号}.xlsx` 自行拼（与后端 exportFileName 一致）。
 *
 * 不要用全局 `proxy.download`：它是 POST + x-www-form-urlencoded，与本 GET 接口不匹配。
 *
 * @param {number} listId 清单ID
 * @returns {Promise<Blob>} xlsx 二进制流（失败时是 JSON Blob，需调用方判别）
 */
export function exportOutThreeListExcel(listId) {
  return request({
    url: '/sztb/output/lists/' + listId + '/export',
    method: 'get',
    responseType: 'blob',
    timeout: 60000
  })
}
