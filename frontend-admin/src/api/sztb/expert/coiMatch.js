import request from '@/utils/request'

/**
 * COI 冲突自动匹配预检
 *
 * 教务处在组建评审组时先查一次，避免把有冲突的专家分下去之后才发现。
 * 比对专家企业关系与该专业产业图链上证据企业，命中优先级：
 * 统一社会信用代码精确 > 企业名称精确 > 曾用名模糊。
 *
 * @param {number} expertId 专家ID
 * @param {number} submissionId 提报册ID
 * @returns {Promise} data 为 CoiMatchVo；hit=true 时带 matchType / 企业名 / 统一社会信用代码 / 说明
 */
export function matchCoiConflict(expertId, submissionId) {
  return request({
    url: '/sztb/expert/coi/match/' + expertId + '/' + submissionId,
    method: 'get'
  })
}
