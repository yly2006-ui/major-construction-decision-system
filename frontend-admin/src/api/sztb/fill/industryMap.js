import request from '@/utils/request'

/**
 * 产业图（模块 04 · T04-2 · BR-FILL-01 / BR-FILL-02）
 *
 * 产业图回答「这个专业对接什么产业、切在哪一环」：
 * 一份册子下**至少挂 2 条产业链、不设上限**（BR-FILL-01，2026-10-12 口径变更），每条链要有 **≥3 家证据企业**
 * 且其中含龙头或龙头配套 ≥1 家才算达标（BR-FILL-02，软提醒不阻断提交）。
 *
 * ★ 证据企业**没有独立 Controller**：它与挂接行同处一个服务、共用一个事务边界
 *   （挂证据必然要回填父链的 evidence_count / evidence_ok_flag），走子路径 /evidence/*。
 * ★ 写操作（新增/修改/删除）第一行都是编辑守卫：册子提交锁定后内容只读，
 *   改必须先走学院退回或教务处解锁（BR-FILL-05）。仅专业负责人有写权限
 *   （sztb:industryMap:add|edit|remove、sztb:industryEvidence:add|edit|remove 只授给了 major_leader）。
 * ★ 删除接口收**逗号分隔的 ID 集合**（`/1,2,3`），与全仓其余模块的单 ID 删除刻意不一致：
 *   页面上挂接行是多选表格，且服务层要校验「一次删的多条同属一份册子」。
 * ★ 分页信封：IndustryMapController 直接返回 TableDataInfo，平铺 `{code,msg,rows,total}` → 取 `res.rows`。
 *   但下拉与明细接口返回 `R<T>` → 取 `res.data`（`/options/*` 的 `res.data` 是**数组**）。
 */

/**
 * 查询产业图挂接列表
 *
 * ★ 列表接口**不回填 evidences**（避免 N+1），要看证据企业请调 getIndustryMap(mapId)。
 *
 * @param {Object} query 查询参数
 * @param {number} query.submissionId 册子ID（隔离键，**必带**，否则跨册子串数据）
 * @param {number} [query.chainId] 产业链ID
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10（条数不设上限，页面传大值一次取全）
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listIndustryMap(query) {
  return request({
    url: '/sztb/fill/industryMap/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询产业图挂接明细（**同时返回该链下的证据企业清单**）
 *
 * @param {number} mapId 挂接行ID
 * @returns {Promise} data 为 IndustryMapVo（含 evidences / chainName / linkName / schoolPositionList / schoolPositionLabel / evidenceOkFlag）
 */
export function getIndustryMap(mapId) {
  return request({
    url: '/sztb/fill/industryMap/' + mapId,
    method: 'get'
  })
}

/**
 * 新增产业图挂接
 *
 * ★ seqNo 由服务层按「当前册子已有几条链」顺序分配，**不接受前端传入**。
 * ★ 链必须来自产业库且生效；切入环节必须属于所选链（BR-CHAIN-02）；六分类与信息来源须命中字典。
 * ★ 条数不设上限（2026-10-12 起）、同一条链不能重复挂；册子非 draft/rejected 状态时拒绝写入。
 * ★ 返回体是 `R<?>`（不返回新建行），要拿 mapId 请重新 list 一次。
 *
 * @param {Object} data 新增参数（IndustryMapCreate）
 * @param {number} data.submissionId 册子ID（必填）
 * @param {number} data.chainId 产业链ID（必填）
 * @param {number} [data.linkId] 切入环节ID（须属于所选链）
 * @param {string} data.schoolPosition 学校切入位置（必填），字典 eval_school_position，多个用英文逗号分隔
 * @param {number} [data.growthLinkId] 增长环节ID（0=未选）
 * @param {string} [data.techScenario] 技术场景判断（≤300 字）
 * @param {string} [data.trendText] 三年产业趋势研判（≤500 字）
 * @param {string} [data.trendSource] 趋势研判信息来源，字典 eval_trend_source
 * @returns {Promise}
 */
export function addIndustryMap(data) {
  return request({
    url: '/sztb/fill/industryMap',
    method: 'post',
    data: data
  })
}

/**
 * 产业图挂接**同步保存**（挂接行 + 链上证据企业一次落库）
 *
 * ★ 2026-10-29 新增（后端 `d8b14f4`）。旧接口把「挂接行」与「证据企业」切成两套路径，
 *   而证据表 `map_id` 是 NOT NULL —— 挂接行没落库就拿不到 ID，证据企业根本挂不上，
 *   用户被迫「先保存、再回来选企业」。本接口在同一事务里**先落挂接行拿 mapId、再同步证据**。
 *
 * ★ `mapId` 为空 = 新增，有值 = 修改（**修改不许换链**，传了 `chainId` 必须与库中一致）。
 *
 * ★ `evidences` 是**整体声明**，不是增量：
 *   · 不传 / null → 本次不动证据企业；
 *   · `[]`        → 清空该链全部证据企业；
 *   · 有元素       → 以它为准：交集保留（角色不同则改）、新增插入、不在声明里的删除。
 *   服务端刻意不「删了重建」—— 证据行上挂着佐证附件，删重会让已上传的材料全部丢失。
 *
 * ★ 已存在的证据行**只更新角色**，不动 `fileId`：所以回传时不带 `fileId` 也不会清掉已上传的附件。
 *
 * ★ 返回体是 `R<IndustryMapVo>`（含 `mapId` / `evidenceCount` / `evidenceOkFlag` / `evidences`，
 *   证据元素带 `evidenceId`）—— 前端据此**原地覆盖**该行，不必整表重拉（重拉会丢滚动位置与别的行的草稿）。
 *
 * @param {Object} data 同步保存参数（IndustryMapSyncSave）
 * @param {number} [data.mapId] 挂接行ID（空=新增）
 * @param {number} [data.submissionId] 册子ID（新增必填；修改可省，服务端按 mapId 反查并校验一致）
 * @param {number} [data.chainId] 产业链ID（新增必填；修改时传了必须与原值一致）
 * @param {number} [data.linkId] 切入环节ID
 * @param {string} [data.schoolPosition] 学校切入位置，字典 eval_school_position，多个用英文逗号分隔
 * @param {number} [data.growthLinkId] 增长环节ID（0=未选）
 * @param {string} [data.techScenario] 技术场景判断（≤300 字）
 * @param {string} [data.trendText] 三年趋势研判（≤500 字，新增必填）
 * @param {string} [data.trendSource] 趋势研判信息来源，字典 eval_trend_source（新增必填）
 * @param {Array<Object>} [data.evidences] 证据企业整体声明 `{ entId, entRole, fileId, fileUrl }`
 * @returns {Promise} data 为保存后的整行 IndustryMapVo
 */
export function syncSaveIndustryMap(data) {
  return request({
    url: '/sztb/fill/industryMap/save',
    method: 'post',
    data: data
  })
}

/**
 * 修改产业图挂接
 *
 * ★ **不允许换链**——换链等于删一条再建一条，会连带使已挂的证据企业与岗位失效，要换请删掉重建。
 *   submissionId / chainId / seqNo 因此都不在参数里。
 * ★ 只传需要变更的字段，未传字段保持原值。册子提交锁定后不可改。
 *
 * @param {Object} data 更新参数（IndustryMapUpdate）
 * @param {number} data.mapId 挂接行ID（必填）
 * @param {number} [data.linkId] 切入环节ID
 * @param {string} [data.schoolPosition] 学校切入位置，字典 eval_school_position，多个用英文逗号分隔
 * @param {number} [data.growthLinkId] 增长环节ID（0=未选）
 * @param {string} [data.techScenario] 技术场景判断（≤300 字）
 * @param {string} [data.trendText] 三年产业趋势研判（≤500 字）
 * @param {string} [data.trendSource] 趋势研判信息来源，字典 eval_trend_source
 * @returns {Promise}
 */
export function updateIndustryMap(data) {
  return request({
    url: '/sztb/fill/industryMap',
    method: 'put',
    data: data
  })
}

/**
 * 删除产业图挂接（支持批量，逗号分隔）
 *
 * ★ **连带删除链上证据企业**（证据表没有 submission_id，父行一删就找不回）。
 * ★ 但**链下若已挂岗位则拒绝删除**，回显「已挂 N 个岗位，请先移除岗位」。
 * ★ 册子提交锁定后不可删。
 *
 * @param {number|Array<number>} mapIds 挂接行ID，多选时传数组
 * @returns {Promise}
 */
export function delIndustryMap(mapIds) {
  const ids = Array.isArray(mapIds) ? mapIds.join(',') : mapIds
  return request({
    url: '/sztb/fill/industryMap/' + ids,
    method: 'delete'
  })
}

/**
 * 查询链上证据企业列表
 *
 * ★ 本表没有 submission_id，隔离靠 mapId；服务层按父链反查册子做可见性复核。
 * ★ 页面通常直接从 getIndustryMap(mapId) 的 evidences 里取，本接口用于单独筛选/核对。
 *
 * @param {Object} query 查询参数
 * @param {number} query.mapId 挂接行ID（隔离键，必带）
 * @param {number} [query.entId] 证据企业ID
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listIndustryEvidence(query) {
  return request({
    url: '/sztb/fill/industryMap/evidence/list',
    method: 'get',
    params: query
  })
}

/**
 * 新增链上证据企业（单条）
 *
 * 落库后回填父链的 evidence_count / evidence_ok_flag。
 *
 * @param {Object} data 新增参数（IndustryEvidenceCreate）
 * @param {number} data.mapId 挂接行ID（必填，须属于当前册子）
 * @param {number} data.entId 证据企业ID（必填，须从企业库选）
 * @param {string} [data.entRole] 企业在本链中的角色，字典 eval_ent_attr
 * @param {number} [data.fileId] 佐证附件ID（biz_file.file_id）
 * @param {string} [data.fileUrl] 佐证访问地址（冗余）
 * @returns {Promise}
 */
export function addIndustryEvidence(data) {
  return request({
    url: '/sztb/fill/industryMap/evidence',
    method: 'post',
    data: data
  })
}

/**
 * 批量新增链上证据企业（前端「多选企业后一次保存」）
 *
 * ★ **整体语义**：任一条不合法（企业不存在 / 同链重复挂）**整批拒绝**，不做部分成功。
 * ★ 同一链下不能重复挂同一家；企业必须来自企业库。
 *
 * @param {Array<Object>} creates IndustryEvidenceCreate 数组
 * @returns {Promise}
 */
export function addIndustryEvidenceBatch(creates) {
  return request({
    url: '/sztb/fill/industryMap/evidence/batch',
    method: 'post',
    data: creates
  })
}

/**
 * 修改链上证据企业
 *
 * ★ **只改企业角色与佐证附件**，企业与所属链不可换（(map_id, ent_id) 唯一，换企业等于删旧增新）。
 * ★ 改完 entRole 后父行 evidence_ok_flag（含龙头/配套 ≥1）由服务层重算。
 *
 * @param {Object} data 更新参数（IndustryEvidenceUpdate）
 * @param {number} data.evidenceId 证据行ID（必填）
 * @param {string} [data.entRole] 企业在本链中的角色，字典 eval_ent_attr
 * @param {number} [data.fileId] 佐证附件ID
 * @param {string} [data.fileUrl] 佐证访问地址
 * @returns {Promise}
 */
export function updateIndustryEvidence(data) {
  return request({
    url: '/sztb/fill/industryMap/evidence',
    method: 'put',
    data: data
  })
}

/**
 * 删除链上证据企业（支持批量，逗号分隔）
 *
 * ★ 删完回写父链的 evidence_count / evidence_ok_flag，把原本达标的链打回未达标 —— 这是正常联动。
 *
 * @param {number|Array<number>} evidenceIds 证据行ID，多选时传数组
 * @returns {Promise}
 */
export function delIndustryEvidence(evidenceIds) {
  const ids = Array.isArray(evidenceIds) ? evidenceIds.join(',') : evidenceIds
  return request({
    url: '/sztb/fill/industryMap/evidence/' + ids,
    method: 'delete'
  })
}

/**
 * 产业链下拉选项（产业图与岗位图的「所属链」共用）
 *
 * ★ 只返回 `chain_status='active'` 的链（BR-CHAIN-01）；停用链不出现在下拉里，
 *   但已挂接的历史行仍能通过明细接口查到链名。
 * ★ 产业链是全校公用主数据，**不按册子过滤**。
 * ★ 除下拉选值外，还被 `utils/industryNames.js` 用来**补名称**：聚合接口
 *   `submission/detail` 不回填岗位图的 chainName / linkName，只能拿 id 反查。
 *
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方自行降级
 *        （专家端评分页用它补链名，`review_expert` 未授 `sztb:industryMap:query`，
 *         取不到时应静默降级而非弹错）
 * @returns {Promise} data 为 ChainOptionVo 数组：{ chainId, chainName, chainCode, chainAttr, linkCount }
 */
export function listChainOptions(silent = false) {
  return request({
    url: '/sztb/fill/industryMap/options/chain',
    method: 'get',
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 产业链环节下拉选项（按链过滤，按 link_order 升序）
 *
 * ★ chainId **必填**：环节脱离链没有意义，切入环节与岗位的所属环节都必须在这份清单里选。
 * ★ 前端按 linkOrder 排，不要自己按 linkId 排（主键顺序与业务顺序无关）。
 *
 * @param {number} chainId 产业链ID
 * @param {boolean} [silent] 同 `listChainOptions`（补环节名称时用，无权则静默降级）
 * @returns {Promise} data 为 ChainLinkOptionVo 数组：{ linkId, chainId, linkName, linkCode, linkOrder }
 */
export function listChainLinkOptions(chainId, silent = false) {
  return request({
    url: '/sztb/fill/industryMap/options/link',
    method: 'get',
    params: { chainId: chainId },
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 企业下拉选项（证据企业与岗位样本企业共用）
 *
 * ★ chainId **可空**：传了只出挂在该链上的企业，不传返回全部可挂企业
 *   （先选链再选企业的路径传 chainId；链上还没挂够企业时用不传的兜底口径）。
 * ★ 返回 uscc 是刻意的：重名企业靠统一社会信用代码区分。
 *
 * @param {number} [chainId] 产业链ID（可选）
 * @returns {Promise} data 为 EnterpriseOptionVo 数组：{ entId, entName, uscc, entAttr }
 */
export function listEnterpriseOptions(chainId) {
  return request({
    url: '/sztb/fill/industryMap/options/enterprise',
    method: 'get',
    params: chainId ? { chainId: chainId } : {}
  })
}
