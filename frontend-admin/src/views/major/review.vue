<!--
  提交预检（对应 v2 MVP `prof/FillReview.vue` · F 04）

  ★ 这是**专业负责人填报流程的第 4 步**（服务端 `SubmissionProgressVo.steps` 下发的第 4 个 key 正是
    `review`，标题「预检提交」）。此前本项目没有这一页，工作台的步骤卡只能把该步渲染成
    「原地跑预检」的动作；现在按 key 直接跳到这里。

  ★ 校验结果**全部来自服务端** `GET /sztb/fill/submission/check/{id}`（blocks 阻断 / warns 提醒），
    不在前端按规则常量重算 —— v2 是 mock 版本地算 BR-FILL-0x，本项目后端已实现全量硬校验，
    两套规则并存必然出现「同一册子两个答案」。

  ★ 提交即锁（BR-FILL-05）：`POST submit/{id}` 前后端会再跑一遍全量硬校验，不过即拒；
    过了才落 college_audit 并写留痕，内容随即只读。
-->
<template>
  <div class="app-container" v-loading="loading">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/prof/my-major' }">专业填报</el-breadcrumb-item>
        <el-breadcrumb-item>提交预检</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">提交预检</h2>
      </div>
      <!-- <p class="mju-head-sub">
        填报完成度与硬校验结果，通过后提交学院初审
        <template v-if="submission"> · {{ submission.submissionCode || submission.submissionId }}</template>
      </p> -->
    </div>

    <el-alert v-if="loadError" type="error" :closable="false" show-icon class="tip">
      <template #title>{{ loadError }}</template>
    </el-alert>


    <el-alert v-if="!canCheck" type="warning" :closable="false" show-icon class="tip">
      <template #title>
        当前账号缺少预检所需权限，校验清单与提交按钮不可用。
      </template>
    </el-alert>

    <div v-if="!loading && !submission && !loadError" class="page-card">
      <empty-state
        :text="yearEmpty ? '本学年暂无该专业的提报册子' : '未找到可预检的册子'"
        :sub="
          yearEmpty
            ? '本专业在顶部选中的这个学年里没有册子。请用顶部学年切换器换一个学年，或联系教务处按批次派发。'
            : '册子挂在批次与专业下，由教务处按批次发起或专业负责人首次填报时按需生成'
        "
      />
    </div>

    <template v-if="submission">
      <!-- 册子状态 -->
      <div class="page-card sub-card">
        <div class="sub-row">
          <el-tag :type="statusTag" effect="dark">{{ statusLabel }}</el-tag>
          <span class="sub-code">{{ submission.batchName || '—' }}</span>
          <span v-if="submission.majorName" class="sub-meta">专业：{{ submission.majorName }}</span>
          <span v-if="submission.batchName" class="sub-meta">批次：{{ submission.batchName }}</span>
          <span class="sub-meta" :class="editable ? 'is-ok' : 'is-mute'">
            {{ editable ? '当前可编辑' : '当前只读' }}
          </span>
        </div>
      </div>

      <el-alert v-if="!editable" type="info" :closable="false" show-icon class="tip">
        <template #title>{{ readOnlyReason }}</template>
      </el-alert>

      <!-- 概览三卡 -->
      <div class="ov-grid">
        <div class="ov-card">
          <div class="ov-num">{{ progressKnown ? pctForBar + '%' : '—' }}</div>
          <div class="ov-lbl">填报完成度</div>
          <el-progress v-if="progressKnown" :percentage="pctForBar" :stroke-width="8" :show-text="false" />
          <div v-else class="ov-hint">进度接口不可用</div>
        </div>

        <div class="ov-card">
          <div class="ov-num">{{ doneCount }} / {{ stepCards.length }}</div>
          <div class="ov-lbl">步骤完成</div>
          <div class="ov-steps">
            <span v-for="s in stepCards" :key="s.key" class="ov-step" :class="s.done ? 'done' : ''">
              {{ s.title }}
            </span>
          </div>
        </div>

        <div class="ov-card">
          <div class="ov-num" :class="{ err: blocks.length > 0 }">{{ blocks.length }}</div>
          <div class="ov-lbl">阻断项</div>
          <div v-if="blocks.length" class="ov-warn">⚠ 有 {{ blocks.length }} 项硬校验未通过</div>
          <div v-else-if="checkReport" class="ov-ok">✅ 硬校验已通过</div>
          <div v-else class="ov-hint">尚未运行预检</div>
        </div>
      </div>

      <!-- 校验清单（服务端） -->
      <div class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon><Checked /></el-icon></span>
          <h3 class="card-title">校验清单</h3>
          <div class="card-head-extra">
            <el-tag v-if="checkReport" :type="checkReport.passed ? 'success' : 'danger'" size="small">
              {{ checkReport.passed ? '硬校验通过' : '硬校验未通过' }}
            </el-tag>
            <el-button type="primary" link :loading="checking" :disabled="!canCheck" @click="runCheck">
              重新预检
            </el-button>
          </div>
        </div>

        <div class="card-body">
          <template v-if="checkItems.length">
            <el-table :data="checkItems" size="small" :border="false" style="width: 100%">
              <el-table-column label="类型" width="90">
                <template #default="{ row }">
                  <el-tag :type="row.severity === 'block' ? 'danger' : 'warning'" size="small">
                    {{ row.severity === 'block' ? '阻断' : '提醒' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="message" label="说明" min-width="360" show-overflow-tooltip />
              <el-table-column label="定位" width="220">
                <template #default="{ row }">
                  <span v-if="row.target" class="br-code">{{ row.target }}</span>
                  <span v-else class="muted">—</span>
                </template>
              </el-table-column>
            </el-table>
          </template>
          <empty-state
            v-else
            :text="checkReport ? '校验清单为空' : '尚未运行预检'"
            :sub="checkReport ? '服务端未返回任何阻断项或提醒项' : '点右上角「重新预检」按当前内容跑一遍全量硬校验'"
          />
        </div>
      </div>

      <!-- 四图一表完成度（按册子各子资源条数） -->
      <div class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon><Files /></el-icon></span>
          <h3 class="card-title">四图一表完成度</h3>
        </div>
        <div class="card-body">
          <div class="side-grid">
            <div v-for="b in blocks4" :key="b.key" class="blk">
              <div class="blk-head">
                <span class="blk-name">{{ b.title }}</span>
                <el-tag size="small" :type="b.done ? 'success' : 'warning'">
                  {{ b.done ? '已完成' : '待完善' }}
                </el-tag>
              </div>
              <p class="blk-metric">{{ b.metric }}</p>
              <p class="blk-desc">{{ b.desc }}</p>
              <el-button type="primary" link @click="goTab(b.key)">
                {{ editable ? '去填报' : '查看' }} →
              </el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 流转留痕 -->
      <div v-if="logs.length" class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon><Clock /></el-icon></span>
          <h3 class="card-title">流转留痕</h3>
        </div>
        <div class="card-body">
          <ul class="log-list">
            <li v-for="(l, i) in logs" :key="i">
              <span class="log-time">{{ logTime(l) }}</span>
              <el-tag size="small" :type="logTag(l)" effect="plain">{{ logLabel(l) }}</el-tag>
              <span class="log-op">{{ l.operatorName || l.operatorId || '—' }}</span>
              <span v-if="l.reason" class="log-reason">理由：{{ l.reason }}</span>
              <span v-if="l.fieldPath" class="log-path">定位：{{ l.fieldPath }}</span>
            </li>
          </ul>
        </div>
      </div>

      <!-- 底部操作条 -->
      <div class="submit-bar">
        <div class="sb-left">
          <span class="sb-label">提交后进入学院初审，内容随即锁定</span>
        </div>
        <div class="sb-right">
          <el-button @click="goWorkbench">返回工作台</el-button>
          <el-button :icon="Refresh" :loading="checking" :disabled="!canCheck" @click="runCheck">运行预检</el-button>
          <el-tooltip v-if="editable && blocks.length" content="存在阻断项，补齐后才能提交" placement="top">
            <span><el-button type="primary" disabled>提交申报</el-button></span>
          </el-tooltip>
          <el-button
            v-else-if="editable"
            type="primary"
            :loading="submitting"
            :disabled="!canSubmit"
            @click="onSubmit"
          >
            提交申报
          </el-button>
          <el-button v-else type="primary" disabled>已锁定</el-button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup name="MajorFillReview">
import { computed, getCurrentInstance, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Checked, Clock, Files, Refresh } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import useYearStore from '@/store/modules/year'
import EmptyState from '@/components/Mju/EmptyState.vue'
import { formatDateTime } from '@/utils/mju'
import { visibleCheckItems } from '@/utils/fillCheck'
import { useSztbDict } from '@/utils/sztbDict'
import {
  checkSubmission,
  listSubmission,
  listSubmissionLog,
  openSubmissionDetail,
  submitSubmission
} from '@/api/sztb/fill/submission'
/* 可编辑判定只认服务端下发（SubmissionDetailVo#editable）—— 见该文件头部的口径说明 */
import { createEditState } from '@/utils/submissionEditable'
import { atlasLocation, isAtlasTab } from '@/views/major/atlas/atlasRoute'

const router = useRouter()
const route = useRoute()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const yearStore = useYearStore()

const { eval_submission_status } = useSztbDict('eval_submission_status')

const loading = ref(true)
const loadError = ref('')
const checking = ref(false)
const submitting = ref(false)

const submission = ref(null)
const progress = ref(null)
const checkReport = ref(null)
const logs = ref([])
/** 列表里有册子、但都不属于顶部选中的学年 → 空态提示切学年（不再退回全量，见 pickSubmission） */
const yearEmpty = ref(false)

/** 能力表仍走老表（fill_ability_self），产业图 / 岗位图已改表格填报、不再取老表条数 */
const abilities = ref([])

/* ---------------- 权限 / 派生 ---------------- */

function hasPerm(code) {
  const list = userStore.permissions || []
  return list.includes('*:*:*') || list.includes(code)
}
const canCheck = computed(() => hasPerm('sztb:submission:query'))
const canSubmit = computed(() => hasPerm('sztb:submission:submit'))
/**
 * ★★ 可编辑判定**只认服务端**（`SubmissionDetailVo#editable`），不再按 `submission.status` 自算 ——
 * 口径见 `utils/submissionEditable.js`。提交动作仍叠加 `canSubmit`（角色权限），
 * 见下方 `onSubmit` 与模板按钮的 `editable && canSubmit`。服务端未表态时按只读处理（fail-closed）。
 */
const { editable: serverEditable, editableError, applyDetail: applyEditState, reset: resetEditState } =
  createEditState()
const editable = computed(() => serverEditable.value === true)
/** 只读原因（服务端 editableError 优先；取不到时退回本地句子） */
const readOnlyReason = computed(
  () =>
    editableError.value ||
    `册子状态为「${statusLabel.value}」，内容已锁定只读。需修改请联系学院驳回或教务处解锁。`
)

function findDict(value) {
  return (eval_submission_status.value || []).find((d) => String(d.value) === String(value))
}
const statusLabel = computed(() => {
  const hit = findDict(submission.value?.status)
  return submission.value?.statusLabel || (hit ? hit.label : submission.value?.status) || '—'
})
const statusTag = computed(() => {
  const hit = findDict(submission.value?.status)
  return hit && hit.elTagType ? hit.elTagType : 'info'
})

const progressKnown = computed(() => !!progress.value)
const pctForBar = computed(() => {
  const p = progress.value?.percent
  return typeof p === 'number' ? Math.max(0, Math.min(100, p)) : 0
})

const doneMap = computed(() => {
  const m = {}
  const p = progress.value
  if (!p) return m
  if (Array.isArray(p.steps) && p.steps.length) {
    p.steps.forEach((s) => {
      m[s.key] = !!s.done
    })
    return m
  }
  m.industry = !!p.industryDone
  m.post = !!p.postDone
  m.capability = !!p.capabilityDone
  return m
})

/** 步骤保持服务端下发顺序（第 1/2/3/4 步），不要按完成度重排 —— 顺序本身是流程语义 */
const stepCards = computed(() =>
  (progress.value?.steps || []).map((s) => ({
    key: s.key,
    title: s.title || s.key,
    done: !!doneMap.value[s.key]
  }))
)
const doneCount = computed(() => stepCards.value.filter((s) => s.done).length)

/**
 * ★ 清单展示前先滤掉「图已改表格填报」的降级提醒（见 `utils/fillCheck.js`）：
 *   这两张图改表格填报后，老表的「至少 2 条链 / 至少 1 个岗位」计数对填报人已无意义。
 *   真阻断（BLOCK）不过滤 —— 那是提交被拒的原因。
 */
const blocks = computed(() => visibleCheckItems(checkReport.value?.blocks).map((b) => ({ ...b, severity: 'block' })))
const warns = computed(() => visibleCheckItems(checkReport.value?.warns).map((w) => ({ ...w, severity: 'warn' })))
const checkItems = computed(() => blocks.value.concat(warns.value))

/**
 * 四图一表完成度
 *
 * ★ 2026-11-02：产业图 / 岗位图改表格填报后，**不再显示老表条数与阈值口径**
 *   （「≥2 条链」「每条链证据企业 ≥N 家」等需求已取消）。
 *   这两张图的条数取自老表（`fill_industry_map` / `fill_post_map`），改表格后恒为 0，
 *   继续显示「已挂接 0 条产业链」既不准也会让人以为没填。
 *   完成状态只看服务端进度（`doneMap`），描述改成「要填什么」。
 *   能力表仍走老表，条数照旧。
 */
const blocks4 = computed(() => {
  return [
    {
      key: 'industry',
      title: '产业图',
      done: !!doneMap.value.industry,
      metric: '逐行填写产业链与典型企业',
      desc: '一条产业链一行；典型企业、核心岗位、工作任务每格可填多条'
    },
    {
      key: 'post',
      title: '岗位图',
      done: !!doneMap.value.post,
      metric: '按上游 / 中游 / 下游三段填写岗位',
      desc: '每段一行；典型企业、课程链每格可填多条'
    },
    {
      key: 'capability',
      title: '能力表',
      count: abilities.value.length,
      done: abilities.value.length > 0 && !!doneMap.value.capability,
      metric: `已自评 ${abilities.value.length} 个维度`,
      desc: '五维（师资 / 课程 / 实训 / 企业合作 / 成本）锚点档位自评'
    }
  ]
})

/* ---------------- 留痕展示 ---------------- */

/**
 * 留痕动作兜底文案。
 * ★ 权威来源 = 后端 SubmissionServiceImpl 的动作名常量（ACTION_NAME_SUBMIT/GENERATE/
 *   PASS/REJECT/UNLOCK）= 提交 / 生成 / 初审通过 / 初审驳回 / 解锁 —— 服务端记录的
 *   action 就用这套，兜底必须与之同字面，否则「服务端有 label 时显示 A、兜底显示 B」。
 *   （注意与字典 eval_submission_action 略有差异：字典里是「学院初审通过」，此处跟后端常量。）
 *   正常路径由 l.actionLabel（服务端下发）优先，这里只在它缺失时兜底。
 */
const LOG_LABEL = {
  generate: '生成',
  submit: '提交',
  college_pass: '初审通过',
  college_reject: '初审驳回',
  unlock: '解锁'
}
function logLabel(l) {
  return LOG_LABEL[l.action] || l.actionLabel || l.action || '—'
}
function logTag(l) {
  if (l.action === 'college_reject') return 'danger'
  if (l.action === 'college_pass') return 'success'
  if (l.action === 'unlock') return 'warning'
  return 'info'
}
function logTime(l) {
  const t = l.createTime || l.operTime || l.actionTime
  return t ? formatDateTime(t) : '—'
}

/* ---------------- 加载 ---------------- */

/**
 * 多册子时选哪一份：**先按顶部学年切换器收窄，再取该学年内批次号最大的一份**。
 *
 * `listSubmission` 未声明 yearScope，服务端一次返回该专业**全部学年**的册子，
 * 所以这里必须自己按 `yearStore.selectedYearId` 过滤 —— 否则会像以前那样越过顶部
 * 学年、滑到别的学年的册子（实锤：2026-2027 学年被 907（2025-2026 学年 · batch2）
 * 顶掉，而正确的应是 913（2026-2027 学年 · batch6））。
 *
 * ⚠ 早先的规则是「可编辑优先」（`status ∈ draft/rejected`）。但当前批次的册子一旦已提交
 *   （`college_audit` / `locked` / `snapshot` …），该规则会**静默跳到老批次的草稿** ——
 *   同样以 913/907 为实例。现在：已提交的册子照常展示（由 `editable` 降级为只读）；
 *   要改某份老草稿，用状态行右侧的册子下拉切换。
 *
 * 兜底：`selectedYearId == null`（如角色无学年权限而降级）时不按学年收窄，取批次号最大的一份。
 *
 * ★ 2026-10-09 删掉旧兜底「本学年一份都没有 → 退回全量」：那正是把人带到**别的学年**的
 *   那条路 —— 顶部学年停在 2025-2026 时，全量里批次号最大的一份落在该学年的**被驳回**老批次
 *   907 上，页面上就冒出别批次的产业链数据。现在本学年没有册子即返回 null，
 *   由调用方显示空态并提示切学年。
 * ⚠ 学年比较一律 `String()` 化：接口把 `yearId` 回成字符串时严格比较会**静默失配**
 *   （每行都匹不上，看着像「本学年没册子」）。
 */
function pickSubmission(rows) {
  const sorted = rows.slice().sort((a, b) => Number(b.batchId || 0) - Number(a.batchId || 0))
  const yid = yearStore.selectedYearId
  if (yid == null) return sorted[0] || null
  return sorted.find((s) => String(s.yearId) === String(yid)) || null
}

async function init() {
  loading.value = true
  loadError.value = ''
  submission.value = null
  progress.value = null
  checkReport.value = null
  logs.value = []
  abilities.value = []
  // 未知态按只读渲染，等详情回来再定（别把上一份册子的结论带过来）
  resetEditState()
  try {
    const res = await listSubmission({ pageNum: 1, pageSize: 50 })
    const rows = res.rows || []
    yearEmpty.value = false
    if (!rows.length) return
    // 取一份的优先级：地址带的批次上下文 → 服务端标的 current → 本学年内批次号最大
    const qid = Number(route.query.submissionId)
    const picked =
      (qid && rows.find((r) => String(r.submissionId) === String(qid))) ||
      rows.find((r) => r.current) ||
      pickSubmission(rows)
    if (!picked) {
      // 列表有行、但本学年一份都没有 → 空态提示切学年（不再退回全量，见 pickSubmission 注释）
      yearEmpty.value = true
      return
    }
    submission.value = picked
    await loadDetail(picked.submissionId)
    await loadLogs(picked.submissionId)
  } catch (e) {
    loadError.value = e?.message || '预检数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function loadDetail(id) {
  if (!canCheck.value) return
  try {
    const res = await openSubmissionDetail(id)
    const d = res.data || {}
    // ★ 可编辑判定由服务端唯一下发
    applyEditState(d)
    if (d.submission) {
      submission.value = Object.assign({}, submission.value, d.submission)
      progress.value = d.submission.progress || null
    }
    abilities.value = d.abilities || []
    checkReport.value = d.checkReport || null
  } catch (e) {
    // 无 sztb:submission:query 时降级：只展示册子头，各区块空白（不臆造 0）
  }
}

async function loadLogs(id) {
  try {
    const res = await listSubmissionLog(id)
    logs.value = res.data || []
  } catch (e) {
    logs.value = []
  }
}

/* ---------------- 动作 ---------------- */

async function runCheck() {
  const id = submission.value?.submissionId
  if (!id || !canCheck.value) return
  checking.value = true
  try {
    const res = await checkSubmission(id)
    checkReport.value = res.data || null
    if (checkReport.value?.passed) proxy.$modal.msgSuccess('预检通过，可以提交')
    else proxy.$modal.msgWarning('预检未通过，请先处理阻断项')
  } finally {
    checking.value = false
  }
}

async function onSubmit() {
  const id = submission.value?.submissionId
  if (!id || !editable.value || !canSubmit.value) return
  await runCheck()
  if (blocks.value.length) {
    proxy.$modal.msgWarning('存在阻断项，补齐后才能提交')
    return
  }
  try {
    await proxy.$modal.confirm('提交后将进入学院初审，内容随即锁定。确定提交？')
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    const res = await submitSubmission(id)
    if (res.data) checkReport.value = res.data
    proxy.$modal.msgSuccess('已提交，册子进入学院初审并锁定')
    await init()
  } finally {
    submitting.value = false
  }
}

function goWorkbench() {
  router.push('/prof/my-major')
}

/**
 * 子页有两套路由（带参 / 无参 Legacy）；空参数拼 `/profile//x` 会落 404，必须先判空。
 *
 * ★ 2026-11-01：产业图 / 岗位图已迁出 `/profile/*`，改走 `/atlas/industry|post`
 *   （后端 `fill_chart_sheet`，按「册子 × 图」存）。本页拿得到 `submission.value`，
 *   所以把 `submissionId` 一并带过去 —— 预检页看的哪一份册子，进去就必须是哪一份。
 *   能力表仍在 `/profile/:majorId/capability`。
 */
function goTab(key) {
  const sid = submission.value?.submissionId
  const mid = submission.value?.majorId

  if (isAtlasTab(key)) {
    router.push(atlasLocation(key, { majorId: mid, submissionId: sid }))
    return
  }

  const id = mid != null ? String(mid) : ''
  router.push(id ? `/profile/${id}/${key}` : `/profile/${key}`)
}

onMounted(init)
</script>

<style lang="scss" scoped>
.app-container {
  padding-bottom: 80px;
}

.head-crumb {
  margin-bottom: 12px;
}

.tip {
  margin-bottom: 14px;
}

/* ---------------- 册子状态 ---------------- */
.sub-card {
  padding: 14px 20px;
}

.sub-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;
}

.sub-code {
  font-family: 'DM Sans', 'PingFang SC', monospace;
  font-size: 13px;
  font-weight: 600;
  color: var(--mju-text-primary);
}

.sub-meta {
  font-size: 12px;
  color: var(--mju-text-muted);

  &.is-ok {
    color: #00b42a;
  }

  &.is-mute {
    color: #ff7d00;
  }
}

/* ---------------- 概览三卡 ---------------- */
.ov-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  margin-bottom: 16px;

  @media (max-width: 960px) {
    grid-template-columns: 1fr;
  }
}

.ov-card {
  background: linear-gradient(180deg, var(--mju-card-bg-start), var(--mju-card-bg-end));
  border: 1px solid var(--mju-card-edge);
  border-radius: var(--mju-radius-card);
  box-shadow: var(--mju-card-shadow);
  padding: 18px 20px;
  text-align: center;
}

.ov-num {
  font-size: 32px;
  font-weight: 700;
  line-height: 1.1;
  color: var(--mju-primary);
  font-family: 'DM Sans', 'PingFang SC', sans-serif;

  &.err {
    color: #f53f3f;
  }
}

.ov-lbl {
  font-size: 13px;
  color: var(--mju-text-muted);
  margin: 6px 0 12px;
}

.ov-steps {
  display: flex;
  gap: 6px;
  justify-content: center;
  flex-wrap: wrap;
}

.ov-step {
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 10px;
  background: #f2f3f5;
  color: #9ca3af;

  &.done {
    background: #e8ffea;
    color: #00b42a;
  }
}

.ov-warn {
  font-size: 12px;
  color: #ff7d00;
}

.ov-ok {
  font-size: 12px;
  color: #00b42a;
}

.ov-hint {
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* ---------------- 四图一表完成度 ---------------- */
.side-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;

  @media (max-width: 960px) {
    grid-template-columns: 1fr;
  }
}

.blk {
  border: 1px solid var(--mju-card-edge);
  border-radius: 8px;
  padding: 12px 14px;
}

.blk-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.blk-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--mju-text-primary);
}

.blk-metric {
  margin: 0 0 4px;
  font-size: 13px;
  color: var(--mju-text-primary);
}

.blk-desc {
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.5;
}

/* ---------------- 留痕 ---------------- */
.log-list {
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    padding: 7px 0;
    border-bottom: 1px dashed var(--mju-card-edge);
    font-size: 13px;

    &:last-child {
      border-bottom: none;
    }
  }
}

.log-time {
  width: 150px;
  flex-shrink: 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.log-op {
  font-size: 12px;
  color: var(--mju-text-secondary);
}

.log-reason {
  color: #f53f3f;
}

.log-path {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.br-code {
  font-family: 'DM Sans', monospace;
  font-size: 12px;
  color: var(--mju-text-secondary);
  background: #f2f3f5;
  padding: 1px 6px;
  border-radius: 4px;
}

.muted {
  color: var(--mju-text-muted);
  font-size: 12px;
}

/* ---------------- 底部操作条 ---------------- */
.submit-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  z-index: 50;
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 28px;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(12px);
  border-top: 1px solid var(--mju-card-edge);
}

.sb-label {
  font-size: 13px;
  color: var(--mju-text-secondary);
}

.sb-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

html.dark .submit-bar {
  background: rgba(29, 30, 31, 0.96);
}
</style>
