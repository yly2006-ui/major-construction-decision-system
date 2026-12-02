import request from '@/utils/request'

// 口径异议（模块 09 数据质量）
// 后端：ruoyi-sztb/.../imp/controller/DqObjectionController.java  @RequestMapping("/sztb/imp/objection")
// 信封：A 线 —— 列表直接返回 TableDataInfo，取 res.rows；详情为 R<DqObjectionVo>，取 res.data
//
// 权限串：list / query（三个角色都有）· add（发起：教务处 + 专业负责人）· reply（核复：仅教务处）
// ⚠ 核复只登记结论，**不修改任何已定格数据**（BR-DQ-05）

/** 查询口径异议列表（overdueFlag=1 只看已超时未核复的） */
export function listDqObjection(query) {
  return request({
    url: '/sztb/imp/objection/list',
    method: 'get',
    params: query
  })
}

/**
 * 「指标编码」下拉数据源（异议专用）
 *
 * ★ 与列表同一权限串 `sztb:dqObjection:list`（教务处 / 学院管理员 / 专业负责人都有）
 *   —— 因此**不能**拿「指标字典管理」的 `GET /sztb/org/indicator/list` 代替：
 *   那个受 `sztb:indicator:list` 保护，学院管理员打它直接 403，下拉会整片空白。
 *
 * 返回已按归属图分组并排好序的选项（招生图 P07 / 就业图 P08 置顶），前端用
 * `el-option-group` 直接渲染即可，**不要再自行排序**（会打乱后端的分组次序）。
 *
 * 信封：`R<List<DqObjectionIndicatorOptionVo>>` ⇒ 取 **`res.data`**（不是 res.rows）。
 *
 * @returns {Promise} data = [{ indicatorCode, indicatorName, groupName }]
 */
export function listObjectionIndicatorOptions() {
  return request({
    url: '/sztb/imp/objection/options/indicator',
    method: 'get'
  })
}

/** 查询异议详情（含专业名称、发起人/核复人姓名、是否超时未核复） */
export function getDqObjection(objectionId) {
  return request({
    url: '/sztb/imp/objection/' + objectionId,
    method: 'get'
  })
}

/**
 * 发起异议（专业提报，无需审核即生效）
 * ⚠ 同一批次同一专业同一指标只能有一条待核复的异议，重复发起会被拦下
 * @param {Object} data { batchId(必填), majorId(必填), submissionId?, indicatorCode?, content(必填), fileId?, remark? }
 */
export function addDqObjection(data) {
  return request({
    url: '/sztb/imp/objection',
    method: 'post',
    data: data
  })
}

/**
 * 核复异议（仅待核复 pending 可核复，不接受改回 pending）
 * @param {number} objectionId 异议ID
 * @param {Object} data { replyStatus(必填 accepted/rejected), replyContent(必填) }
 */
export function replyDqObjection(objectionId, data) {
  return request({
    url: '/sztb/imp/objection/reply/' + objectionId,
    method: 'post',
    data: data
  })
}
