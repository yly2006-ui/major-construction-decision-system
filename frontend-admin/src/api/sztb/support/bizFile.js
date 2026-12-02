import request from '@/utils/request'

/**
 * 上传附件
 *
 * 统一附件接口，7 类业务共用（产业证据/岗位佐证/能力表佐证/产业图佐证/异议附件/导入源文件/决策任务佐证/清单导出），
 * 通过 bizType + bizId 关联业务对象。
 * 校验大小/扩展名/字典后落盘并写台账；同一业务对象下内容相同（SHA-256）的附件幂等复用。
 * 必须关闭防重复提交校验：FormData 序列化后恒为 {}，否则 1 秒内第二次上传会被误判为重复提交。
 *
 * ★ 必须显式声明 `Content-Type: multipart/form-data`，否则上传必失败：
 *   1. `utils/request.js` 第 27 行设了全局默认头 `application/json;charset=utf-8`；
 *   2. axios 1.x 的 transformRequest 见到「FormData + JSON 头」会把 FormData 直接
 *      序列化成 JSON 字符串（`{"file":{},"bizType":"import_src"}`，文件字段丢成 {}）；
 *   3. 后端 `/sztb/file/upload` 是 `consumes = MediaType.MULTIPART_FORM_DATA_VALUE`
 *      （BizFileController:74），非 multipart 一律被 Spring 拒为 415：
 *      `Content-Type 'application/json;charset=UTF-8' is not supported`。
 *   写在 headers 里的字面量不会造成 boundary 缺失：浏览器环境下 axios 会把该头清空
 *   （lib/helpers/resolveConfig.js:26-28 `headers.setContentType(undefined)`），
 *   交给浏览器自动补 `; boundary=...`。
 *   写法与 `components/Editor/index.vue`、`views/system/user/profile/userAvatar.vue` 的上传一致。
 *
 * @param {File} file 文件本体
 * @param {string} bizType 业务类型，字典 eval_file_biz_type（必填）
 * @param {string} [bizPrefix] 业务前缀，字典 eval_file_prefix
 * @param {number} [bizId] 业务对象ID；业务单据尚未生成时可先不传，保存时回填
 * @returns {Promise} data 为附件台账记录，含 fileId 与受控下载地址 fileUrl
 */
export function uploadBizFile(file, bizType, bizPrefix, bizId) {
  const data = new FormData()
  data.append('file', file)
  data.append('bizType', bizType)
  if (bizPrefix !== undefined && bizPrefix !== null) {
    data.append('bizPrefix', bizPrefix)
  }
  if (bizId !== undefined && bizId !== null) {
    data.append('bizId', bizId)
  }
  return request({
    url: '/sztb/file/upload',
    method: 'post',
    // multipart 必填，原因见上方注释；repeatSubmit 必关，FormData 无法做防重签名
    headers: { 'Content-Type': 'multipart/form-data', repeatSubmit: false },
    timeout: 60000,
    data: data
  })
}

/**
 * 查询附件列表
 *
 * 只返回未删除的附件。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.bizId] 业务对象ID，业务单据未生成时可空
 * @param {string} [query.bizPrefix] 业务前缀，字典 eval_file_prefix
 * @param {string} [query.bizType] 业务类型，字典 eval_file_biz_type
 * @param {string} [query.fileName] 逻辑文件名（模糊）
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listBizFile(query) {
  return request({
    url: '/sztb/file/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询附件详情
 *
 * @param {number} fileId 附件ID
 * @returns {Promise} data 为 BizFileVo；含 fileName，下载时用它命名
 */
export function getBizFile(fileId) {
  return request({
    url: '/sztb/file/' + fileId,
    method: 'get'
  })
}

/**
 * 受控下载附件（返回二进制流）
 *
 * 需登录携带令牌，不要用 /profile/** 直链（该路径匿名可访问）。
 * 拦截器对 responseType=blob 直接返回 res.data，响应头里的文件名会丢失，
 * 因此保存文件时请用 getBizFile(fileId) 拿到的 fileName。
 * 不要用全局 proxy.download：它是 POST + x-www-form-urlencoded，与本接口不匹配。
 *
 * @param {number} fileId 附件ID
 * @returns {Promise<Blob>} 文件二进制流
 */
export function downloadBizFile(fileId) {
  return request({
    url: '/sztb/file/download/' + fileId,
    method: 'get',
    responseType: 'blob',
    timeout: 60000
  })
}

/**
 * 删除附件（逻辑删除）
 *
 * 已进入快照的附件拒绝删除；只改台账，不删物理文件。
 * 「是否已进入快照」由服务端按附件所属提报册是否已定格实时判定后下发 snapFlag，
 * 前端据此置灰删除按钮，不要用库内 snap_flag 自行判断。
 *
 * 另：后端 2026-09-19 起 BizFileVo 收敛字段，不再下发
 * filePath / fileHash / virusScanFlag / delFlag，页面一律用 fileUrl 下载。
 *
 * @param {number|Array} fileId 附件ID，批量删除时传数组
 * @returns {Promise}
 */
export function delBizFile(fileId) {
  return request({
    url: '/sztb/file/' + fileId,
    method: 'delete'
  })
}
