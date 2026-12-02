import request from '@/utils/request'

/**
 * 课程主数据（模块 01 · T01-1）
 *
 * 三维映射第三级：增删改查（专业+课程编码联合唯一；被映射引用时拒绝删除）。
 * `majorId=0` 表示校级公共课。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询课程列表
 *
 * 按编码/名称模糊、专业/类型/级别/来源/状态精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.courseCode] 课程编码（模糊），如 CO-001
 * @param {string} [query.courseName] 课程名称（模糊）
 * @param {number} [query.majorId] 所属专业ID（0=校级公共课）
 * @param {string} [query.courseType] 课程类型，字典 eval_course_type：通识/学科基础/专业核心/实践
 * @param {string} [query.courseLevel] 课程级别，字典 eval_course_level：国家级一流/省级一流/校级
 * @param {string} [query.sourceType] 来源，字典 eval_data_source：import导入 / manual人工
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listCourse(query) {
  return request({
    url: '/sztb/org/course/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询课程详情
 *
 * @param {number} courseId 课程ID
 * @returns {Promise} data 为 DimCourseVo
 */
export function getCourse(courseId) {
  return request({
    url: '/sztb/org/course/' + courseId,
    method: 'get'
  })
}

/**
 * 新增课程
 *
 * majorId=0 表示校级公共课；专业+课程编码联合唯一；**学分 0.5~20**。
 *
 * @param {Object} data 课程数据（DimCourseCreate）
 * @returns {Promise}
 */
export function addCourse(data) {
  return request({
    url: '/sztb/org/course',
    method: 'post',
    data: data
  })
}

/**
 * 修改课程
 *
 * 课程编码不可修改（被三维映射引用）。
 *
 * @param {Object} data 课程数据（DimCourseUpdate）
 * @returns {Promise}
 */
export function updateCourse(data) {
  return request({
    url: '/sztb/org/course',
    method: 'put',
    data: data
  })
}

/**
 * 删除课程
 *
 * 逻辑删除（del_flag=2）；被三维映射引用时拒绝删除。
 *
 * @param {number} courseId 课程ID
 * @returns {Promise}
 */
export function delCourse(courseId) {
  return request({
    url: '/sztb/org/course/' + courseId,
    method: 'delete'
  })
}
