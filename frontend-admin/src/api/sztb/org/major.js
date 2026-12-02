import request from '@/utils/request'

/**
 * 专业档案（模块 01 · T01-2）
 *
 * 专业主数据：增删改查（暂停招生 ≠ 不建档；已入批次参评范围的拒绝删除）。
 *
 * 分页信封：本模块 Controller 直接返回 TableDataInfo，响应**平铺** `{code,msg,rows,total}`
 * —— 取 `res.rows` / `res.total`（不是 B 线的 `res.data.rows`）。
 */

/**
 * 查询专业列表
 *
 * 按编码/名称模糊、学院/状态/参评标记精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.majorCode] 国家专业目录编码（模糊）
 * @param {string} [query.majorName] 专业名称（模糊）
 * @param {number} [query.collegeId] 所属学院ID
 * @param {string} [query.majorStatus] 专业状态，字典 eval_major_status：active在招 / paused暂停 / revoked撤销
 * @param {string} [query.evalFlag] 是否参与本学年评审（1是 0否）
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listMajor(query) {
  return request({
    url: '/sztb/org/major/list',
    method: 'get',
    params: query
  })
}

/**
 * 专业下拉选项（按当前用户可见范围收窄）
 *
 * ★ 与 `listMajor()` 用途不同，**不要互换**（后端在 `OrgPermissionSupport` 的类注释里
 *   明确写了这条口径）：
 *   - `listMajor()`（`/sztb/org/major/list`）＝ **专业名称字典**，全校全量、刻意不收窄。
 *     全仓约 16 处调用点靠它把 `majorId` 翻成专业名，能力点页 / 课程页对学院管理员
 *     本就是全校共享口径，一收那些页面别院专业的名称就退化成裸数字。
 *   - 本接口（`/sztb/org/major/options/major`）＝ **筛选下拉 / 表单候选**。
 *     服务端按 `sys_user_ext` 收窄：专业负责人＝本专业、学院管理员＝本院、
 *     教务处 / 校领导 / 超管＝全校；不分页，按 `sortNo` 升序。
 *   一句话：「这个 ID 叫什么」走 `listMajor`，「我应该选哪个」走本接口。
 *
 * ★ 信封与同文件其它接口**不一样**：本接口返回 `R<List<MajorOptionVo>>`
 *   ⇒ 取 `res.data` 本体（**数组**），不是 `res.rows`。
 *
 * ★ 服务端收窄只认 `sys_user_ext`，两个绑定都为空时按「不受限」放行全校 ——
 *   对「只绑了 sys_dept、没绑 sys_user_ext.college_id」的学院管理员账号，
 *   本接口会给全校。所以调用方仍需与本地 `deptId → org_college` 反查取**交集**。
 *
 * @returns {Promise} data 为 MajorOptionVo 数组：{ majorId, majorCode, majorName, collegeId }
 */
export function listMajorOptions() {
  return request({
    url: '/sztb/org/major/options/major',
    method: 'get'
  })
}

/**
 * 查询专业详情
 *
 * @param {number} majorId 专业ID
 * @returns {Promise} data 为 OrgMajorVo
 */
export function getMajor(majorId) {
  return request({
    url: '/sztb/org/major/' + majorId,
    method: 'get'
  })
}

/**
 * 新增专业
 *
 * 专业编码全局唯一；默认在招/参评；暂停招生专业可建档不参评（T01-2）。
 *
 * @param {Object} data 专业数据（OrgMajorCreate）
 * @returns {Promise}
 */
export function addMajor(data) {
  return request({
    url: '/sztb/org/major',
    method: 'post',
    data: data
  })
}

/**
 * 修改专业
 *
 * 国家专业目录编码不可修改；删除标志不可通过本接口改动。
 *
 * @param {Object} data 专业数据（OrgMajorUpdate）
 * @returns {Promise}
 */
export function updateMajor(data) {
  return request({
    url: '/sztb/org/major',
    method: 'put',
    data: data
  })
}

/**
 * 删除专业
 *
 * 逻辑删除（del_flag=2）；已进入批次参评范围的专业拒绝删除。
 *
 * @param {number} majorId 专业ID
 * @returns {Promise}
 */
export function delMajor(majorId) {
  return request({
    url: '/sztb/org/major/' + majorId,
    method: 'delete'
  })
}
