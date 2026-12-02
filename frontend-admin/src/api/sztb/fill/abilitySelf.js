import request from '@/utils/request'

/**
 * 能力表五维自评（模块 04 · T04-4 · BR-FILL-04 / BR-DICT-05）
 *
 * 「学校能力表」判断的是「能不能做成」：师资 / 课程 / 实训 / 企业合作 / 成本 五维，
 * 每维按锚点量表选 1-5 档并附结构化说明与佐证；系统按量表把档位翻译成差距诊断文案，
 * 由专业负责人确认（BR-FILL-04）。
 *
 * ★ **五维一次保存，没有单维接口**：能力表是一个整体结论，用户在同一屏里对着五个维度
 *   互相比较着打分，单维保存会让「保存到一半」的中间态暴露给后端。页面也按整表提交。
 * ★ **量表版本必须随保存上送**（BR-DICT-05）：自评与校评共用量表但版本可以不同，
 *   不存版本的话事后换量表就无法复算当时的档位意味着什么。
 *   版本号来源：已自评行用 `AbilitySelfVo.scaleVersion`；新建行需要页面自己取「当前生效版本」。
 *   后端取版本的规则是 `max(scale_version) where status='0'`（FillAbilitySelfMapper.selectLatestScaleVersion），
 *   前端用 A 线量表接口 `org/anchorScale/list` 的返回按同一规则取最大版本号即可对齐。
 * ★ 写权限**只授给专业负责人**（`sztb:abilitySelf:edit` 批量保存、`sztb:abilitySelf:confirm` 确认诊断）；
 *   读接口（list / bySubmission / diagnosis / options）五个业务角色都有。
 * ★ 分页信封：Controller 继承若依 BaseController，`/list` 是**平铺** `{code,msg,rows,total}` → 取 `res.rows`；
 *   其余接口返回 `R<T>` → 取 `res.data`（`/bySubmission`、`/diagnosis`、`/options` 的 `res.data` 是**数组**）。
 */

/**
 * 查询五维自评列表（分页）
 *
 * ★ 填报页一次渲染请优先用 listAbilitySelfBySubmission，本接口留给需要分页/按维度单独取数的场景。
 *
 * @param {Object} query 查询参数
 * @param {number} query.submissionId 册子ID（隔离键，必带）
 * @param {string} [query.dimCode] 维度，字典 eval_ability_dim
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listAbilitySelf(query) {
  return request({
    url: '/sztb/fill/abilitySelf/list',
    method: 'get',
    params: query
  })
}

/**
 * 按册子查询五维自评（**填报页一次渲染用**，不分页）
 *
 * ★ **尚未自评的维度不会凭空造行**，返回条数可能少于 5 —— 前端按「未填」渲染，
 *   不要按 0 档渲染（0 档不是合法档位，1-5 才是）。
 * ★ 已提交锁定的册子照常返回内容，编辑入口应置灰。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 AbilitySelfVo 数组：{ id, submissionId, dimCode, dimLabel,
 *          anchorLevel, scaleVersion, descText, evidenceFileId, sysTipFlag, sysTipText, confirmFlag }
 */
export function listAbilitySelfBySubmission(submissionId) {
  return request({
    url: '/sztb/fill/abilitySelf/bySubmission/' + submissionId,
    method: 'get'
  })
}

/**
 * 批量保存五维自评（新增或覆盖）
 *
 * ★ 服务层按 (submissionId, dimCode) **upsert**，同册子同维度已存在则更新、不存在则插入。
 * ★ 校验：维度须命中字典、档位 1-5、**量表版本非空**、说明非空。
 * ★ 保存后服务层回填低星提醒（sysTipFlag）与诊断文案（sysTipText），**只提醒不拦截**。
 * ★ 册子非 draft / rejected 状态时拒绝写入。
 *
 * @param {Object} data 批量保存参数（AbilitySelfBatchUpdate）
 * @param {number} data.submissionId 册子ID（必填，服务层统一回填到每一维）
 * @param {Array<Object>} data.dims 自评条目列表（**非空**）；每项为 AbilitySelfItem：
 *        { dimCode 必填, anchorLevel 1-5 必填, scaleVersion 必填 ≤24, descText ≤2000, evidenceFileId }
 * @returns {Promise}
 */
export function saveAbilitySelfBatch(data) {
  return request({
    url: '/sztb/fill/abilitySelf/batch',
    method: 'put',
    data: data
  })
}

/**
 * 确认系统差距诊断（BR-FILL-04 的「系统初拟、负责人确认」）
 *
 * ★ 确认只表示「负责人看过并认可这段表述」，**不改任何档位**；要改档位请重新走 saveAbilitySelfBatch。
 * ★ **重复确认会被拒**（不是幂等放过）；册子提交锁定后不可再确认。
 * ★ 仅专业负责人有该权限（`sztb:abilitySelf:confirm`）。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise}
 */
export function confirmAbilityDiagnosis(submissionId) {
  return request({
    url: '/sztb/fill/abilitySelf/confirm/' + submissionId,
    method: 'post'
  })
}

/**
 * 锚点量表下拉选项（某维度的 5 个档位）
 *
 * ★ `dimCode` 必填；`scaleVersion` 可空 —— 空则服务端取当前最新版本。
 *   ⚠ 但本 Vo **不下发版本号**，无法据此回填保存所需的 scaleVersion，
 *   要版本号请用 A 线 `org/anchorScale/list`（见文件头说明）。
 *
 * @param {string} dimCode 维度编码（必填），字典 eval_ability_dim
 * @param {string} [scaleVersion] 量表版本号（可选，不传取最新）
 * @returns {Promise} data 为 AnchorScaleOptionVo 数组：{ anchorLevel, levelLabel, descriptor, rangeHint }
 */
export function listAnchorScaleOptions(dimCode, scaleVersion) {
  const params = { dimCode: dimCode }
  if (scaleVersion) params.scaleVersion = scaleVersion
  return request({
    url: '/sztb/fill/abilitySelf/options/anchorScale',
    method: 'get',
    params: params
  })
}

/**
 * 差距诊断预览（**不落库**）
 *
 * ★ 按锚点量表把该册子当前五维档位翻译成诊断文案，供填报页在保存前预览。
 * ★ 返回条数与**已自评维度数**一致；尚未自评的维度不出诊断，前端不要用空文案兜底。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 AbilityDiagnosisVo 数组：{ dimCode, dimLabel, anchorLevel, levelLabel, descriptor, tipText }
 */
export function getAbilityDiagnosis(submissionId) {
  return request({
    url: '/sztb/fill/abilitySelf/diagnosis/' + submissionId,
    method: 'get'
  })
}
