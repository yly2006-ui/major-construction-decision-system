import { listMajor, listMajorOptions } from '@/api/sztb/org/major'
import { listCollege } from '@/api/sztb/org/college'
import { listEnterprise } from '@/api/sztb/org/enterprise'
import { listBatch } from '@/api/sztb/batch/batch'
import { listUserRoleBindings } from '@/api/sztb/support/userRole'
import { listBizFile } from '@/api/sztb/support/bizFile'
import { listExpert } from '@/api/sztb/expert/expert'
import { listReviewAssign } from '@/api/sztb/expert/reviewAssign'
import { listVerdict } from '@/api/sztb/snapshot/verdict'
import { listSubmission } from '@/api/sztb/fill/submission'
import { listDecisionOrder } from '@/api/sztb/output/decisionOrder'
import request from '@/utils/request'

/**
 * 下拉选项数据源（全局共享单例）
 *
 * 背景：多处表单此前用裸 ID 输入框 / 数字上下选（el-input-number）让用户手填
 * 「专业ID / 学院ID / 批次ID / 用户ID」，无法使用。本模块把「ID → 人类可读名称」
 * 的选项列表集中到一处，各页直接用 `useXxxOptions()` 拿，组件卸载不销毁缓存，
 * 同一次会话内所有页面共用同一份数据，避免每个弹窗都重新拉一遍。
 *
 * 约定：
 *  - 所有加载函数**静默降级**：失败/无权限时返回空数组，不抛错、不弹全局红条
 *    （否则低权限角色一进页面就满屏报错）。
 *  - 返回值均以 `{ value, label }` 结构给出，可直接喂给 el-select。
 *  - 学院/专业自动带出：`label` 用名称，`raw` 保留整行便于级联（如按学院筛专业）。
 */

/* ------------------------------------------------------------------ *
 * 缓存容器
 * ------------------------------------------------------------------ */
const cache = {
  majors: null,
  majorScope: null,
  colleges: null,
  batches: null,
  users: null,
  experts: null,
  assigns: null,
  enterprises: null,
  verdicts: null,
  submissions: null,
  orders: null
}
const inflight = {}

/** 通用：带缓存 + 并发合并的加载器 */
function loadOnce(key, loader) {
  if (cache[key]) return Promise.resolve(cache[key])
  if (inflight[key]) return inflight[key]
  inflight[key] = loader()
    .then(list => {
      cache[key] = Array.isArray(list) ? list : []
      return cache[key]
    })
    .catch(() => {
      cache[key] = []
      return cache[key]
    })
    .finally(() => {
      delete inflight[key]
    })
  return inflight[key]
}

/** 手动失效某类缓存（增删改学院/专业/批次后调用） */
export function invalidateOptionCache(key) {
  if (key) {
    cache[key] = null
  } else {
    Object.keys(cache).forEach(k => { cache[k] = null })
  }
}

/* ------------------------------------------------------------------ *
 * 专业
 * ------------------------------------------------------------------ */
export function loadMajorOptions() {
  return loadOnce('majors', () =>
    listMajor({ pageNum: 1, pageSize: 999, status: '0' }).then(res => {
      const rows = res.rows || []
      return rows.map(m => ({
        value: m.majorId,
        label: m.majorName,
        code: m.majorCode,
        collegeId: m.collegeId,
        raw: m
      }))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 专业「筛选候选」范围（服务端收窄版，与上面的全量名称字典**用途不同，不要互换**）
 *
 *   loadMajorOptions()      → /sztb/org/major/list           全量，作「专业ID → 名称」字典
 *   loadMajorScopeOptions() → /sztb/org/major/options/major  收窄，作筛选 / 表单候选
 *
 * ★ 返回值语义（**故意与其它加载函数不同**）：
 *   - `Array`（含 `[]`）= 服务端成功应答。`[]` 表示服务端判定当前用户没有可见专业
 *     （受限但归属解析不出来，`OrgPermissionSupport` 的 fail-closed 分支）——
 *     调用方应当据此把候选收窄为**空**。
 *   - `null` = 没取到（接口失败 / 无权限 / 网络抖动）。调用方应当**不额外收窄**，
 *     退回本地口径而不是把下拉搞空。
 *   套 `loadOnce()` 会把失败也缓存成 `[]`，两者就分不开了，所以这里手写缓存。
 *
 * ★ 收窄口径只认 `sys_user_ext`：两个绑定都为空时服务端按「不受限」放行全校，
 *   对「只绑了 sys_dept、没绑 college_id」的学院管理员账号会给全量 ——
 *   所以调用方要与本地 `deptId → org_college` 反查取**交集**（更严的一边生效）。
 * ------------------------------------------------------------------ */
export function loadMajorScopeOptions() {
  if (cache.majorScope) return Promise.resolve(cache.majorScope)
  if (inflight.majorScope) return inflight.majorScope
  inflight.majorScope = listMajorOptions()
    .then(res => {
      const rows = Array.isArray(res && res.data) ? res.data : []
      cache.majorScope = rows.map(m => ({
        value: m.majorId,
        label: m.majorName,
        code: m.majorCode,
        collegeId: m.collegeId,
        raw: m
      }))
      return cache.majorScope
    })
    .catch(() => null)
    .finally(() => {
      delete inflight.majorScope
    })
  return inflight.majorScope
}

/**
 * 判据：`loadMajorScopeOptions()` 拿回来的那份范围**是否没做行级收窄**。
 *
 * 服务端只按 `sys_user_ext` 收窄 —— 两项绑定都为空时按「不受限」放行全校
 * （教务处与「只绑了 sys_dept、没绑 college_id」那类账号同一分支）。
 * 那种情况下结果里会出现 **>1 个学院**；真正收了窄的（学院管理员 = 本院、
 * 专业负责人 = 本专业）只会落在 1 个学院里。
 *
 * 各页据此决定：`true` ⇒ 服务端没收窄，需退回本地 `deptId → org_college` 反查兜底；
 * `false` ⇒ 以服务端为准（本地反查是启发式，与 `sys_user_ext` 可能不一致，不能叠加取交集）。
 * 空数组返回 `false`（服务端明确判定「无可见专业」，fail-closed）。
 *
 * @param {Array|null} scopeOptions `loadMajorScopeOptions()` 的返回值
 * @returns {boolean}
 */
export function isMajorScopeUnrestricted(scopeOptions) {
  if (!Array.isArray(scopeOptions)) return false
  return new Set(scopeOptions.map(o => o.collegeId)).size > 1
}

/* ------------------------------------------------------------------ *
 * 学院
 * ------------------------------------------------------------------ */
export function loadCollegeOptions() {
  return loadOnce('colleges', () =>
    listCollege({ pageNum: 1, pageSize: 999, status: '0' }).then(res => {
      const rows = res.rows || []
      return rows.map(c => ({
        value: c.collegeId,
        label: c.collegeName,
        code: c.collegeCode,
        raw: c
      }))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 批次
 * ------------------------------------------------------------------ */
export function loadBatchOptions() {
  // 批次列表走 yearScope，传 yearId: null 表示全部学年（不跟随顶部切换器）
  return loadOnce('batches', () =>
    listBatch({ pageNum: 1, pageSize: 999, yearId: null }).then(res => {
      const rows = res.rows || []
      return rows
        .map(b => ({
          value: b.batchId,
          label: b.batchName || b.batchCode,
          code: b.batchCode,
          yearId: b.yearId,
          raw: b
        }))
        // ★ 最新的排最前（2026-10-29 甲方要求）：原来直接沿用接口顺序，界面上是乱的。
        //   batchId 自增，倒序即「创建时间倒序」——实测 batch 28→17 与 createTime
        //   10-29→10-10 完全一致，比解析「第X批」这种中文批次名稳妥得多。
        .sort((a, b) => Number(b.value) - Number(a.value))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 用户（人员下拉）
 * 数据源：user-role/bindings 只读聚合（教务处亦可读），比 /system/user/list 权限更适配
 * ------------------------------------------------------------------ */
export function loadUserOptions() {
  return loadOnce('users', () =>
    listUserRoleBindings().then(res => {
      const list = Array.isArray(res.data) ? res.data : []
      const map = new Map()
      list.forEach(u => {
        if (u.status === '1') return // 停用账号不进下拉
        if (map.has(u.userId)) return
        map.set(u.userId, {
          value: u.userId,
          label: u.displayName || u.userName,
          userName: u.userName,
          roleKey: u.roleKey,
          roleName: u.roleName,
          collegeId: u.collegeId,
          majorId: u.majorId,
          raw: u
        })
      })
      return Array.from(map.values())
    })
  )
}

/** 人员按角色过滤（roleKey 单个或数组） */
export function filterUserByRole(options, roleKey) {
  const keys = Array.isArray(roleKey) ? roleKey : [roleKey]
  return options.filter(o => keys.includes(o.roleKey))
}

/** 人员按学院过滤（用于「学院 → 院长 / 专业主任」级联） */
export function filterUserByCollege(options, collegeId) {
  if (collegeId === null || collegeId === undefined || collegeId === '') return options
  return options.filter(o => o.collegeId === collegeId)
}

/* ------------------------------------------------------------------ *
 * 审定记录（生成决策单时选源）
 * ------------------------------------------------------------------ */
export function loadVerdictOptions() {
  return loadOnce('verdicts', () =>
    listVerdict({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = (res && res.data && res.data.rows) || []
      return rows.map(v => ({
        value: v.verdictId,
        label: buildVerdictLabel(v),
        majorId: v.majorId,
        majorName: v.majorName,
        category: v.finalCategory || v.suggestCategory,
        raw: v
      }))
    })
  )
}

function buildVerdictLabel(v) {
  const parts = []
  if (v.majorName) parts.push(v.majorName)
  if (v.yearCode) parts.push(v.yearCode)
  const cat = v.finalCategory || v.suggestCategory
  if (cat) parts.push(cat)
  if (!parts.length) return `审定记录 #${v.verdictId}`
  return `${parts.join(' · ')}（#${v.verdictId}）`
}

/* ------------------------------------------------------------------ *
 * 提报册（多处表单需要「选提报册」而非手填 submissionId）
 * ------------------------------------------------------------------ */
export function loadSubmissionOptions() {
  return loadOnce('submissions', () =>
    listSubmission({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = (res && res.data && res.data.rows) || res.rows || []
      return rows.map(s => ({
        value: s.submissionId,
        label: buildSubmissionLabel(s),
        majorId: s.majorId,
        majorName: s.majorName,
        batchId: s.batchId,
        raw: s
      }))
    })
  )
}

function buildSubmissionLabel(s) {
  const parts = []
  if (s.majorName) parts.push(s.majorName)
  if (s.yearCode) parts.push(s.yearCode)
  if (s.batchName) parts.push(s.batchName)
  if (!parts.length) return `提报册 #${s.submissionId}`
  return `${parts.join(' · ')}`
}

/* ------------------------------------------------------------------ *
 * 业务附件（「佐证附件」类字段：任务佐证 / 工单闭环佐证 …）
 *
 * ★ 附件数量可能很大，且按 bizType 分域。调用方**必须**传入 bizType 缩小范围；
 *   不传即全量 —— 会把产业图/岗位图等其它业务域的附件一起列出来（页面表现为
 *   「佐证附件」下拉里混进不相干的文件）。
 * ------------------------------------------------------------------ */

/**
 * 附件业务类型字典值（对应字典 `eval_file_biz_type`）
 *
 * ★ 权威源 = 后端常量类 `com.ruoyi.sztb.support.constant.SztbFileBizTypes`
 *   （该类的注释明确写了「代码里不要直接写这些字符串，一律引用本类常量」）。
 *   本表与该常量类、与 `sys_dict_data(dict_type='eval_file_biz_type')` 三处必须一致。
 *
 * ★ 匹配语义：后端 `/sztb/file/list` 的 bizType 是**等值匹配**
 *   （`BizFileServiceImpl#selectBizFileList` 用 `eq`），传精确码即可，不需要通配符。
 */
export const SZTB_FILE_BIZ_TYPES = {
  INDUSTRY_EVIDENCE: 'industry_evidence',          // 产业证据
  POST_EVIDENCE: 'post_evidence',                  // 岗位佐证
  ABILITY_EVIDENCE: 'ability_evidence',            // 能力表佐证
  INDUSTRY_MAP_EVIDENCE: 'industry_map_evidence',  // 产业图佐证
  OBJECTION: 'objection',                          // 异议附件
  IMPORT_SRC: 'import_src',                        // 导入源文件
  DECISION_EVIDENCE: 'decision_evidence',          // 任务佐证
  LIST_EXPORT: 'list_export',                      // 清单导出
  TICKET_EVIDENCE: 'ticket_evidence'               // 工单佐证
}

export function loadBizFileOptions(query = {}) {
  const key = 'bizfiles:' + JSON.stringify(query)
  return loadOnce(key, () =>
    listBizFile({ pageNum: 1, pageSize: 999, ...query }).then(res => {
      const rows = (res && res.data && res.data.rows) || []
      return rows.map(f => ({
        value: f.fileId,
        label: f.fileName ? `${f.fileName}（#${f.fileId}）` : `附件 #${f.fileId}`,
        raw: f
      }))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 企业（专家企业关系 / 冲突记录里的「关联企业」）
 * ------------------------------------------------------------------ */
export function loadEnterpriseOptions() {
  return loadOnce('enterprises', () =>
    listEnterprise({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = res.rows || []
      return rows.map(e => ({
        value: e.entId,
        label: e.entName || e.entFullName || `企业 #${e.entId}`,
        uscc: e.uscc,
        raw: e
      }))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 专家档案（评审分配 / 评分 / COI 等处的「专家」下拉）
 * ------------------------------------------------------------------ */
export function loadExpertOptions() {
  return loadOnce('experts', () =>
    listExpert({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = (res && res.data && res.data.rows) || []
      return rows.map(e => ({
        value: e.expertId,
        label: e.expertName ? `${e.expertName}${e.expertCode ? `（${e.expertCode}）` : ''}` : `专家 #${e.expertId}`,
        expertCode: e.expertCode,
        orgName: e.orgName,
        raw: e
      }))
    })
  )
}

/* ------------------------------------------------------------------ *
 * 评审分配单（评分录入时选「评审任务」）
 * ------------------------------------------------------------------ */
export function loadAssignOptions() {
  return loadOnce('assigns', () =>
    listReviewAssign({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = (res && res.data && res.data.rows) || []
      return rows.map(a => ({
        value: a.assignId,
        label: buildAssignLabel(a),
        expertId: a.expertId,
        majorId: a.majorId,
        batchId: a.batchId,
        submissionId: a.submissionId,
        raw: a
      }))
    })
  )
}

function buildAssignLabel(a) {
  const parts = []
  if (a.assignCode) parts.push(a.assignCode)
  if (a.expertName) parts.push(a.expertName)
  if (a.majorName) parts.push(a.majorName)
  if (!parts.length) return `分配单 #${a.assignId}`
  return `${parts.join(' · ')}（#${a.assignId}）`
}

/* ------------------------------------------------------------------ *
 * 决策单（任务 / 甘特按决策单选源）
 * ------------------------------------------------------------------ */
export function loadOrderOptions() {
  return loadOnce('orders', () =>
    listDecisionOrder({ pageNum: 1, pageSize: 999 }).then(res => {
      const rows = (res && res.data && res.data.rows) || []
      return rows.map(o => ({
        value: o.orderId,
        label: buildOrderLabel(o),
        orderCode: o.orderCode,
        majorId: o.majorId,
        majorName: o.majorName,
        collegeId: o.collegeId,
        batchId: o.batchId,
        yearId: o.yearId,
        raw: o
      }))
    })
  )
}

function buildOrderLabel(o) {
  const parts = []
  if (o.orderCode) parts.push(o.orderCode)
  if (o.majorName) parts.push(o.majorName)
  if (o.yearCode) parts.push(o.yearCode)
  if (!parts.length) return `决策单 #${o.orderId}`
  return parts.join(' · ')
}
