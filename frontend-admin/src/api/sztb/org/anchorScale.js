import request from '@/utils/request'

/**
 * 锚点评级量表（模块 01 · T01-7 · BR-DICT-05）
 *
 * 五维×五档**版本化**量表：条目内容不可修改（历史评分引旧版本），仅可停用。
 * **不提供删除接口**；修改接口只收 scaleId + status。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询量表条目列表
 *
 * 按版本/维度/档位/状态精确查询，按版本倒序、维度与档位升序返回。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.scaleVersion] 量表版本号，如 AS-1.0
 * @param {string} [query.dimCode] 维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本
 * @param {number} [query.anchorLevel] 档位 1-5
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方自行降级
 *        （专家端评分页用它取「当前生效量表版本 + 五维锚点文案」，
 *         review_expert 未授 `sztb:anchorScale:list`，取不到时应静默降级而非报错）
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listAnchorScale(query, silent = false) {
  return request({
    url: '/sztb/org/anchorScale/list',
    method: 'get',
    params: query,
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 查询量表条目详情
 *
 * @param {number} scaleId 量表条目ID
 * @returns {Promise} data 为 DimAnchorScaleVo
 */
export function getAnchorScale(scaleId) {
  return request({
    url: '/sztb/org/anchorScale/' + scaleId,
    method: 'get'
  })
}

/**
 * 新增量表条目
 *
 * 版本+维度+档位三元组唯一；**新增档位应使用新版本号**（T01-7，不改旧行）。
 *
 * @param {Object} data 量表条目数据（DimAnchorScaleCreate）
 * @returns {Promise}
 */
export function addAnchorScale(data) {
  return request({
    url: '/sztb/org/anchorScale',
    method: 'post',
    data: data
  })
}

/**
 * 停用/启用量表条目
 *
 * **条目内容不可修改**（T01-7），仅可变更 status（0正常 1停用）。
 *
 * @param {Object} data 量表条目数据（DimAnchorScaleUpdate，仅 scaleId + status）
 * @returns {Promise}
 */
export function updateAnchorScale(data) {
  return request({
    url: '/sztb/org/anchorScale',
    method: 'put',
    data: data
  })
}
