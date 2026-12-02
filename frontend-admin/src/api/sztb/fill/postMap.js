import request from '@/utils/request'

/**
 * 岗位图 + 岗位→能力点→课程三级映射（模块 04 · T04-3 / T04-5）
 *
 * 岗位图回答「对接的产业环节上有什么岗位、岗位要什么人」：
 * 核心岗位清单（每岗样本企业 ≥3 家为达标，不足只黄标不阻断，BR-FILL-03），
 * 以及岗位→能力点→课程的三级映射（支撑程度三级 强/中/缺，缺口动作在「缺」时必填）。
 *
 * ★ 写权限**只授给专业负责人**（sztb:postMap:add|edit|remove、sztb:postEnterprise:add|remove、
 *   sztb:postCourseMap:add|edit|remove 全部只挂在 major_leader 上），
 *   读权限（list / query）五个业务角色都有。册子非 draft / rejected 时一律拒绝写入（BR-FILL-05 提交即锁）。
 * ★ **样本企业刻意没有 edit 接口**：一行只有「企业 + 佐证」两个可变内容，改就是删了重挂；
 *   页面用它就调 replacePostSamples（整体替换）。
 * ★ **「暂无对应课程」用 courseId = 0 这个哨兵值表达，不能用 null**
 *   （库里该列 NOT NULL DEFAULT 0，可空会让唯一键 (post_id, cap_id, course_id) 对 NULL 行失效）。
 *   ⚠ `/options/course` 返回的数据里**不含** courseId=0，需要前端自己在下拉头部补这一项。
 * ★ 分页信封：两个 Controller 都继承若依 BaseController 直接返回 TableDataInfo，
 *   响应是**平铺**形态 `{code,msg,rows,total}` → 取 `res.rows` / `res.total`；
 *   明细与下拉接口返回 `R<T>` → 取 `res.data`（`/options/*` 的 `res.data` 是**数组**）。
 * ★ 链 / 环节 / 企业三个下拉**不在本文件**：fill 模块只在产业图那边实现了一份
 *   （`/sztb/fill/industryMap/options/*`，权限串是 `sztb:industryMap:query`，
 *   实测五个业务角色都有），岗位图直接复用，见 industryMap.js 的 listChainOptions /
 *   listChainLinkOptions / listEnterpriseOptions。
 */

/* ============================== 核心岗位清单 ============================== */

/**
 * 查询岗位清单
 *
 * ★ 列表接口**不回填 enterprises**（避免 N+1），要样本企业明细请调 getPostMap(postId)。
 *
 * @param {Object} query 查询参数
 * @param {number} query.submissionId 册子ID（隔离键，**必带**，否则跨册子串数据）
 * @param {number} [query.chainId] 所属产业链ID
 * @param {number} [query.linkId] 所属环节ID
 * @param {string} [query.eduReq] 学历需求，字典 eval_post_edu_req
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10（页面传大值一次取全）
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listPostMap(query) {
  return request({
    url: '/sztb/fill/postMap/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询岗位详情（**含该岗位的样本企业清单**）
 *
 * @param {number} postId 岗位行ID
 * @returns {Promise} data 为 PostMapVo（含 enterprises / chainName / linkName / eduReqLabel /
 *          sourceFlagList / sampleCount / sampleOkFlag / eduWarnFlag / biasWarnFlag）
 */
export function getPostMap(postId) {
  return request({
    url: '/sztb/fill/postMap/' + postId,
    method: 'get'
  })
}

/**
 * 新增岗位
 *
 * ★ chainId / linkId / eduReq 在库里可空，BR-FILL-03 的「必须有归属」放在**提交校验**里判，
 *   所以草稿阶段允许先建一个只有名字的空岗位，边填边看红标。
 * ★ 所属链必须是**本册子已挂接的链**；同一册子内岗位名不能重复（uk_fpm_sub_post）。
 * ★ 返回体是 `R<?>`（不返回新建行），要拿 postId 请重新 list 一次。
 *
 * @param {Object} data 新增参数（PostMapCreate）
 * @param {number} data.submissionId 册子ID（必填）
 * @param {string} data.postName 岗位名称（必填，≤150，同册子唯一）
 * @param {number} [data.chainId] 所属产业链ID（须是本册子已挂接的链）
 * @param {number} [data.linkId] 所属环节ID（须属于该链）
 * @param {string} [data.eduReq] 学历需求，字典 eval_post_edu_req
 * @param {string} [data.postTaskDesc] 典型工作任务（≤1000，BR-FILL-03 必填）
 * @param {string} [data.trendText] 岗位需求趋势（≤600）
 * @param {string} [data.sourceFlags] 数据来源多选，**逗号分隔**，字典 eval_post_source
 * @returns {Promise}
 */
export function addPostMap(data) {
  return request({
    url: '/sztb/fill/postMap',
    method: 'post',
    data: data
  })
}

/**
 * 修改岗位
 *
 * ★ **岗位名不可改**（postName 不在参数里）：(submission_id, post_name) 是唯一键，
 *   库里建了 uk_fpm_sub_post 但原型没有改名入口 → 要改名请删旧增新。
 * ★ submissionId 同样不可改（换册子等于换归属）。
 * ★ 改 chainId / linkId / eduReq 后 eduWarnFlag / biasWarnFlag 会由服务层**全册子级联**重算。
 * ★ 学历需求偏离只置软提醒，**不拦截**保存。
 *
 * @param {Object} data 更新参数（PostMapUpdate）
 * @param {number} data.postId 岗位行ID（必填）
 * @param {number} [data.chainId] 所属产业链ID
 * @param {number} [data.linkId] 所属环节ID
 * @param {string} [data.eduReq] 学历需求
 * @param {string} [data.postTaskDesc] 典型工作任务（≤1000）
 * @param {string} [data.trendText] 岗位需求趋势（≤600）
 * @param {string} [data.sourceFlags] 数据来源多选，逗号分隔，字典 eval_post_source
 * @returns {Promise}
 */
export function updatePostMap(data) {
  return request({
    url: '/sztb/fill/postMap',
    method: 'put',
    data: data
  })
}

/**
 * 删除岗位（支持批量，逗号分隔）
 *
 * ★ **连带删除该岗位的样本企业与三级映射**，是级联动作。
 * ★ 册子提交锁定后不可删。
 *
 * @param {number|Array<number>} postIds 岗位行ID，多选时传数组
 * @returns {Promise}
 */
export function delPostMap(postIds) {
  const ids = Array.isArray(postIds) ? postIds.join(',') : postIds
  return request({
    url: '/sztb/fill/postMap/' + ids,
    method: 'delete'
  })
}

/* ============================== 岗位样本企业 ============================== */

/**
 * 查询岗位样本企业列表
 *
 * ★ 本表没有 submission_id，隔离靠 postId；服务层按父岗位反查册子做可见性复核。
 * ★ 页面通常直接从 getPostMap(postId) 的 enterprises 里取，本接口用于单独核对。
 *
 * @param {Object} query 查询参数
 * @param {number} query.postId 岗位行ID（隔离键，必带）
 * @param {number} [query.entId] 样本企业ID
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listPostSample(query) {
  return request({
    url: '/sztb/fill/postMap/sample/list',
    method: 'get',
    params: query
  })
}

/**
 * 整体替换岗位样本企业
 *
 * ★ **语义是「这就是该岗位当前的样本企业全集」**：服务层先清空再按传入顺序重挂，
 *   比逐个增删更贴合「多选企业后一次保存」的交互，也天然处理了取消勾选。
 * ★ ⚠ `entIds` 有 `@NotEmpty` 校验 —— **本接口不能用来清空**（后端文档里「传空列表即清空」
 *   与入参校验矛盾，以校验为准）。要清空请改用 removePostSample 传现存样本行 ID。
 * ★ 重复企业会被去重；企业必须来自企业库。
 *
 * @param {Object} data 替换参数（PostEnterpriseBatchCreate）
 * @param {number} data.postId 岗位行ID（必填，须属于当前册子）
 * @param {Array<number>} data.entIds 样本企业ID列表（**至少一家**）
 * @returns {Promise}
 */
export function replacePostSamples(data) {
  return request({
    url: '/sztb/fill/postMap/sample',
    method: 'put',
    data: data
  })
}

/**
 * 删除样本企业（支持批量，逗号分隔）
 *
 * ★ 路径变量传的是**样本行 ID**（PostEnterpriseVo.id），不是企业ID、也不是岗位ID。
 * ★ 删完服务层回写父岗位的 sampleCount / sampleOkFlag，把原本达标的岗位打回未达标 —— 正常联动。
 *
 * @param {number|Array<number>} ids 样本行ID，多选时传数组
 * @returns {Promise}
 */
export function delPostSample(ids) {
  const list = Array.isArray(ids) ? ids.join(',') : ids
  return request({
    url: '/sztb/fill/postMap/sample/' + list,
    method: 'delete'
  })
}

/* ============================== 三级映射 ============================== */

/**
 * 查询三级映射列表
 *
 * ★ `isGapFlag` 由服务层按支撑程度回填，**不接受查询方指定**（可当只读筛选用）。
 *
 * @param {Object} query 查询参数
 * @param {number} query.submissionId 册子ID（隔离键，必带）
 * @param {number} [query.postId] 岗位行ID（**按岗位分组渲染时必带**）
 * @param {string} [query.supportLevel] 支撑程度，字典 fill_support_level：strong强 / medium中 / gap缺
 * @param {string} [query.isGapFlag] 是否缺口（1是），筛选「只看缺口」用
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listPostCourseMap(query) {
  return request({
    url: '/sztb/fill/postCourseMap/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询三级映射详情
 *
 * @param {number} mapId 映射行ID
 * @returns {Promise} data 为 PostCourseMapVo（courseId 可能为 0 = 暂无对应课程）
 */
export function getPostCourseMap(mapId) {
  return request({
    url: '/sztb/fill/postCourseMap/' + mapId,
    method: 'get'
  })
}

/**
 * 新增三级映射
 *
 * ★ 岗位必须属于该册子；能力点必须存在；课程必须存在（**courseId=0 除外**）；
 *   同一岗位下 (capId, courseId) 组合不能重复。
 * ★ **支撑程度为 gap 时缺口动作必填**。
 * ★ `isGapFlag` 是派生列（supportLevel=gap 时置 1），不在此参数中，前端传了也不生效。
 *
 * @param {Object} data 新增参数（PostCourseMapCreate）
 * @param {number} data.submissionId 册子ID（必填）
 * @param {number} data.postId 岗位行ID（必填）
 * @param {number} data.capId 能力点ID（必填）
 * @param {string} [data.capNameSnap] 能力点名称快照（专业自填时留痕）
 * @param {number} data.courseId 课程ID（必填；**0 = 暂无对应课程**）
 * @param {string} [data.courseNameSnap] 课程名称快照
 * @param {string} data.supportLevel 支撑程度（必填），字典 fill_support_level
 * @param {string} [data.gapAction] 缺口动作（supportLevel=gap 时必填，≤500）
 * @param {number} [data.seqNo] 排序号
 * @returns {Promise}
 */
export function addPostCourseMap(data) {
  return request({
    url: '/sztb/fill/postCourseMap',
    method: 'post',
    data: data
  })
}

/**
 * 修改三级映射
 *
 * ★ submissionId / postId 不在参数中：(post_id, cap_id, course_id) 是唯一键，
 *   换岗位或换册子应删旧增新。
 * ★ 支撑程度改成 gap 时缺口动作必填；`isGapFlag` 不可直改，服务层按支撑程度重算。
 *
 * @param {Object} data 更新参数（PostCourseMapUpdate）
 * @param {number} data.mapId 映射行ID（必填）
 * @param {number} [data.capId] 能力点ID
 * @param {string} [data.capNameSnap] 能力点名称快照
 * @param {number} [data.courseId] 课程ID（0=暂无对应课程）
 * @param {string} [data.courseNameSnap] 课程名称快照
 * @param {string} [data.supportLevel] 支撑程度
 * @param {string} [data.gapAction] 缺口动作（≤500）
 * @param {number} [data.seqNo] 排序号
 * @returns {Promise}
 */
export function updatePostCourseMap(data) {
  return request({
    url: '/sztb/fill/postCourseMap',
    method: 'put',
    data: data
  })
}

/**
 * 删除三级映射（支持批量，逗号分隔）
 *
 * ★ 删完服务层刷新 isGapFlag 与能力表课程维度缺口汇总。
 *
 * @param {number|Array<number>} mapIds 映射行ID，多选时传数组
 * @returns {Promise}
 */
export function delPostCourseMap(mapIds) {
  const ids = Array.isArray(mapIds) ? mapIds.join(',') : mapIds
  return request({
    url: '/sztb/fill/postCourseMap/' + ids,
    method: 'delete'
  })
}

/* ============================== 下拉选项 ============================== */

/**
 * 能力点下拉选项
 *
 * ★ 1.0 的能力点库**不做校级预置**，由专业负责人在填报时自主新增（sourceType=manual），
 *   所以这是「本专业已有的能力点」而不是全校统一受控词表 → 页面要给新增入口而非纯选择。
 * ★ 权限串是 `sztb:postCourseMap:list`（本资源的下拉走 list，不是 query）。
 *
 * @param {number} majorId 专业ID（必填）
 * @returns {Promise} data 为 CapabilityPointOptionVo 数组：{ capId, capName, capType }
 */
export function listCapabilityPointOptions(majorId) {
  return request({
    url: '/sztb/fill/postCourseMap/options/capabilityPoint',
    method: 'get',
    params: { majorId: majorId }
  })
}

/**
 * 课程下拉选项
 *
 * ★ **返回值里不含 courseId=0**（哨兵值由前端在下拉头部自行追加「暂无对应课程」）。
 * ★ courseCode 可能是空串（导入时未带编码）——判空请以 courseId 为准，不要把空串当「未选择」。
 *
 * @param {number} majorId 专业ID（必填）
 * @returns {Promise} data 为 CourseOptionVo 数组：{ courseId, courseName, courseCode, courseType }
 */
export function listCourseOptions(majorId) {
  return request({
    url: '/sztb/fill/postCourseMap/options/course',
    method: 'get',
    params: { majorId: majorId }
  })
}
