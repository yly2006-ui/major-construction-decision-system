import request from '@/utils/request'

/**
 * 国标行业分类（模块 01 · BR-DICT-04）
 *
 * GB/T 4754 门类/大类两级字典：增删改查（逻辑删除，三级引用守卫）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询行业分类列表
 *
 * 按代码/名称模糊、层级/父级/状态精确查询。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.gbCode] GB/T 4754 行业代码（模糊），如 C3962
 * @param {string} [query.gbName] 行业名称（模糊）
 * @param {string} [query.gbLevel] 层级，字典 eval_gb_level：section门类 / division大类
 * @param {number} [query.parentId] 父级ID（大类挂门类）
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listGbIndustry(query) {
  return request({
    url: '/sztb/org/gbIndustry/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询行业分类详情
 *
 * @param {number} gbId 行业分类ID
 * @returns {Promise} data 为 DimGbIndustryVo
 */
export function getGbIndustry(gbId) {
  return request({
    url: '/sztb/org/gbIndustry/' + gbId,
    method: 'get'
  })
}

/**
 * 新增行业分类
 *
 * 行业代码全局唯一；层级须在字典 eval_gb_level 内。
 *
 * @param {Object} data 行业分类数据（DimGbIndustryCreate）
 * @returns {Promise}
 */
export function addGbIndustry(data) {
  return request({
    url: '/sztb/org/gbIndustry',
    method: 'post',
    data: data
  })
}

/**
 * 修改行业分类
 *
 * 行业代码不可修改，如需变更请新建行业分类。
 *
 * @param {Object} data 行业分类数据（DimGbIndustryUpdate）
 * @returns {Promise}
 */
export function updateGbIndustry(data) {
  return request({
    url: '/sztb/org/gbIndustry',
    method: 'put',
    data: data
  })
}

/**
 * 删除行业分类
 *
 * 逻辑删除（del_flag=2）；有下级大类、被产业链或企业引用时拒绝删除。
 *
 * @param {number} gbId 行业分类ID
 * @returns {Promise}
 */
export function delGbIndustry(gbId) {
  return request({
    url: '/sztb/org/gbIndustry/' + gbId,
    method: 'delete'
  })
}
