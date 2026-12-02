import request from '@/utils/request'

/**
 * 学院组织（模块 01 · T01-1）
 *
 * 学院主数据：增删改查（删除为逻辑删除，学院下有专业时拒绝）。
 * `deptId` 映射若依 `sys_dept.dept_id`（行级权限挂接点）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询学院列表
 *
 * 按编码/名称模糊、状态精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.collegeCode] 学院编码（模糊），如 C-CS
 * @param {string} [query.collegeName] 学院名称（模糊）
 * @param {number} [query.deptId] 若依部门ID（sys_dept.dept_id）
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listCollege(query) {
  return request({
    url: '/sztb/org/college/list',
    method: 'get',
    params: query
  })
}

/**
 * 学院管理员下拉候选（按学院收窄）
 *
 * ★ 2026-10-11 新增，对齐后端真实契约（OrgCollegeController#deanOptions）。
 *   候选口径 = 已授 `college_admin` 角色、未删除、且属于该学院的 sys_user；
 *   「属于」= `sys_user_ext.college_id` 等于该学院 **或为空**（尚未绑定任何学院，
 *   保证新学院初期有人可选）；另外服务层会把该学院当前已填的 `dean_user_id`
 *   兜底补进列表末尾（否则下拉会对着一个裸 ID 显示空白）。
 *
 * 与 `/sztb/support/user-role/bindings` 的分工（两条不要互换）：
 *   · 本接口 = **筛选候选**（按学院收窄，带登录名 username，门禁 `sztb:college:edit`）；
 *   · bindings = **名称字典 + 归属映射**（全量，带 collegeId，用于把 user_id 翻成姓名、
 *     以及判断「谁已经绑在本学院」，全域展示别院人名靠它）。
 *
 * @param {number} collegeId 学院ID（**必传**；缺了服务端 400 —— 它无法判断「本学院」）
 * @returns {Promise} B 线 `R<List<CollegeDeanOptionVo>>` → 取 res.data
 *   CollegeDeanOptionVo { userId, nickName, userName, status }
 */
export function listCollegeDeanOptions(collegeId) {
  return request({
    url: '/sztb/org/college/options/dean',
    method: 'get',
    params: { collegeId }
  })
}

/**
 * 查询学院详情
 *
 * @param {number} collegeId 学院ID
 * @returns {Promise} data 为 OrgCollegeVo
 */
export function getCollege(collegeId) {
  return request({
    url: '/sztb/org/college/' + collegeId,
    method: 'get'
  })
}

/**
 * 新增学院
 *
 * 学院编码全局唯一；deptId 映射若依部门。
 *
 * @param {Object} data 学院数据（OrgCollegeCreate）
 * @returns {Promise}
 */
export function addCollege(data) {
  return request({
    url: '/sztb/org/college',
    method: 'post',
    data: data
  })
}

/**
 * 修改学院
 *
 * 学院编码不可修改；删除标志不可通过本接口改动。
 *
 * @param {Object} data 学院数据（OrgCollegeUpdate）
 * @returns {Promise}
 */
export function updateCollege(data) {
  return request({
    url: '/sztb/org/college',
    method: 'put',
    data: data
  })
}

/**
 * 删除学院
 *
 * 逻辑删除（del_flag=2）；学院下有专业时拒绝删除。
 *
 * @param {number} collegeId 学院ID
 * @returns {Promise}
 */
export function delCollege(collegeId) {
  return request({
    url: '/sztb/org/college/' + collegeId,
    method: 'delete'
  })
}
