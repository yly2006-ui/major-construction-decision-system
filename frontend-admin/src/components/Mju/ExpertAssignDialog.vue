<template>
  <el-dialog
    :model-value="visible"
    title="分配评审专家"
    width="980px"
    append-to-body
    destroy-on-close
    @open="onOpen"
    @update:model-value="(v) => emit('update:visible', v)"
  >
    <el-descriptions :column="3" border size="small" class="mb12">
      <el-descriptions-item label="批次">{{ batchName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="阶段">
        <dict-tag :options="eval_batch_stage" value="reviewing" />
      </el-descriptions-item>
      <el-descriptions-item label="建议每专业评委数">{{ expertQuota ?? '—' }}</el-descriptions-item>
    </el-descriptions>

    <el-collapse v-if="existingAssigns.length" v-model="existingOpen" class="mb12 existing-collapse">
      <el-collapse-item :title="`已有分配明细（${existingAssigns.length} 条）`" name="ex">
        <el-table :data="existingAssigns" border size="small" max-height="220">
          <el-table-column label="专业" prop="majorName" min-width="140" show-overflow-tooltip />
          <el-table-column label="专家" prop="expertName" width="90" />
          <el-table-column label="轮次" prop="roundNo" width="62" align="center" />
          <el-table-column label="状态" width="104" align="center">
            <template #default="{ row }">
              <dict-tag :options="eval_assign_status" :value="row.assignStatus" />
            </template>
          </el-table-column>
          <el-table-column label="分配时间" prop="assignTime" width="152" />
        </el-table>
      </el-collapse-item>
    </el-collapse>

    <el-alert
      v-for="(w, i) in scopeWarns"
      :key="i"
      type="warning"
      :closable="false"
      show-icon
      class="mb12"
      :title="w"
    />

    <el-row :gutter="16">
      <!-- 左：可分配的专业 = 参评范围 ∪ 已建册（两张表独立，只认其一都会漏） -->
      <el-col :span="10">
        <div class="pick-title">
          参评专业
          <span class="pick-sub">范围 ∪ 已建册 · 默认全选「有提报册」的</span>
        </div>
        <el-table
          ref="majorTable"
          :data="majorOptions"
          border
          height="320"
          row-key="majorId"
          @selection-change="(s) => (selectedMajorIds = s.map((m) => m.majorId))"
        >
          <el-table-column type="selection" width="42" :selectable="(r) => r.hasSubmission" :reserve-selection="true" />
          <el-table-column label="专业" prop="majorName" min-width="110" show-overflow-tooltip />
          <el-table-column label="学院" prop="collegeName" min-width="96" show-overflow-tooltip />
          <el-table-column label="状态" width="172" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.hasSubmission" type="success" size="small">有册</el-tag>
              <el-tag v-else type="info" size="small">缺册</el-tag>
              <el-tag
                v-if="!row.inScope"
                type="danger"
                size="small"
                effect="plain"
                class="tag-gap"
              >
                超范围
              </el-tag>
              <el-tag
                v-if="existingCountByMajor(row.majorId)"
                type="primary"
                size="small"
                effect="plain"
                class="tag-gap"
              >
                已分 {{ existingCountByMajor(row.majorId) }} 人
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </el-col>

      <!-- 右：专家库 -->
      <el-col :span="14">
        <div class="pick-title">
          评审专家
          <span class="pick-sub">已选 {{ selectedExpertIds.length }} 人</span>
        </div>
        <div class="expert-filter">
          <el-input
            v-model="expertQuery.expertName"
            placeholder="姓名"
            clearable
            style="width: 120px"
          />
          <el-select v-model="expertQuery.expertType" placeholder="类型" clearable style="width: 130px">
            <el-option v-for="d in eval_expert_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </div>
        <el-table
          ref="expertTable"
          v-loading="expertLoading"
          :data="filteredExperts"
          border
          height="284"
          row-key="expertId"
          @selection-change="(s) => (selectedExpertIds = s.map((e) => e.expertId))"
        >
          <el-table-column type="selection" width="42" :reserve-selection="true" />
          <el-table-column label="姓名" prop="expertName" width="84" />
          <el-table-column label="单位" prop="orgName" min-width="100" show-overflow-tooltip />
          <el-table-column label="类型" width="84" align="center">
            <template #default="{ row }">
              <dict-tag :options="eval_expert_type" :value="row.expertType" />
            </template>
          </el-table-column>
          <el-table-column label="领域" prop="specialty" min-width="86" show-overflow-tooltip />
          <el-table-column label="已分配" width="84" align="center">
            <template #default="{ row }">
              <el-tag v-if="existingCountByExpert(row.expertId)" type="warning" size="small" effect="plain">
                {{ existingCountByExpert(row.expertId) }} 专业
              </el-tag>
              <span v-else class="dim">—</span>
            </template>
          </el-table-column>
        </el-table>
      </el-col>
    </el-row>

    <!-- 公共参数 -->
    <el-form :inline="true" label-width="88px" class="assign-params">
      <el-form-item label="轮次">
        <el-input-number v-model="roundNo" :min="1" :max="9" controls-position="right" style="width: 110px" />
      </el-form-item>
      <el-form-item label="是否终评">
        <el-select v-model="isFinalFlag" style="width: 100px">
          <el-option label="是" value="1" />
          <el-option label="否" value="0" />
        </el-select>
      </el-form-item>
      <!-- ★ 必填（原为「选填」）：`eval_review_assign.deadline_at` 是**唯一**的截止时间来源，
           后端 `insertAssign` 从不给它兜底，批次 `review_end_at` 也不会下发到分配单 ——
           留空就会永久是 NULL。而「批次评审进度」页的逾期统计与催办清单 SQL 都带
           `AND deadline_at IS NOT NULL`（EvalReviewAssignMapper:111/:143）⇒ 没填的任务
           **永远不会被算作逾期**，催办静默漏人。故此处强校验。 -->
      <el-form-item label="截止时间" required>
        <el-date-picker
          v-model="deadlineAt"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="请选择"
          style="width: 200px"
        />
      </el-form-item>
      <el-form-item label="COI 预检">
        <el-switch v-model="doCoi" />
        <!-- <span class="hint">命中仅提示，不阻断（1.0）</span> -->
      </el-form-item>
    </el-form>

    <!-- 结果 -->
    <div v-if="result" class="result-block">
      <el-alert
        :type="result.fail > 0 ? 'warning' : 'success'"
        :closable="false"
        show-icon
        :title="`成功 ${result.ok} · 跳过(已存在) ${result.skip} · 失败 ${result.fail}`"
      />
      <div v-if="result.coiHits.length" class="coi-block">
        <div class="hint">COI 命中（仅提示，未锁定）：</div>
        <el-tag v-for="h in result.coiHits" :key="h.key" type="danger" size="small" class="coi-tag">
          {{ h.text }}
        </el-tag>
      </div>
      <el-table v-if="result.fails.length" :data="result.fails" border size="small" max-height="200" class="mt10">
        <el-table-column label="专业" prop="majorName" min-width="120" show-overflow-tooltip />
        <el-table-column label="专家" prop="expertName" width="90" />
        <el-table-column label="原因" prop="msg" min-width="160" show-overflow-tooltip />
      </el-table>
      <el-button v-if="result.fail > 0" type="warning" class="mt10" :loading="assigning" @click="retryFails">
        重试失败项
      </el-button>
    </div>

    <template #footer>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
      <el-button
        type="primary"
        :loading="assigning"
        :disabled="!canAssign"
        :title="canAssign ? '开始创建分配单' : previewText"
        @click="startAssign"
      >
        开始分配（预计 {{ previewCount }} 条）
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref } from 'vue'
import { useSztbDict } from '@/utils/sztbDict'
import { listBatchMajor } from '@/api/sztb/batch/batchMajor'
import { listSubmission } from '@/api/sztb/fill/submission'
import { listExpert } from '@/api/sztb/expert/expert'
import { listReviewAssign, addReviewAssign } from '@/api/sztb/expert/reviewAssign'
import { matchCoiConflict } from '@/api/sztb/expert/coiMatch'

const props = defineProps({
  visible: { type: Boolean, default: false },
  batchId: { type: [Number, String], default: null },
  batchName: { type: String, default: '' },
  expertQuota: { type: [Number, String], default: null }
})
const emit = defineEmits(['update:visible', 'assigned'])

const { proxy } = getCurrentInstance()
const { eval_batch_stage, eval_expert_type, eval_assign_status } = useSztbDict(
  'eval_batch_stage',
  'eval_expert_type',
  'eval_assign_status'
)

/* ---------- 数据 ---------- */
const loadingScope = ref(false)
const scopeWarns = ref([])
/** { majorId, collegeId, majorName, collegeName, inScope, hasSubmission, submissionId } */
const majorOptions = ref([])
const selectedMajorIds = ref([])

const expertLoading = ref(false)
const expertRows = ref([]) // 全量 active 专家（本地过滤 + 跨过滤保留选择）
const expertTotal = ref(0)
const expertQuery = ref({ expertName: '', expertType: '' })
const selectedExpertIds = ref([])

const roundNo = ref(1)
const isFinalFlag = ref('1')
const deadlineAt = ref('')
const doCoi = ref(true)

const assigning = ref(false)
const result = ref(null)

const majorTable = ref()
const expertTable = ref()

const filteredExperts = computed(() => {
  const name = (expertQuery.value.expertName || '').trim()
  const type = expertQuery.value.expertType
  return expertRows.value.filter(
    (e) => (!name || (e.expertName || '').includes(name)) && (!type || e.expertType === type)
  )
})

const previewCount = computed(() => selectedMajorIds.value.length * selectedExpertIds.value.length)

/**
 * 已选的截止时间是否早于「现在」。
 *
 * 后端 `EvalReviewAssignServiceImpl.normalizeAndValidate` 有一条硬校验
 * 「评分截止时间不能早于分配时间」→ 早于此刻的取值会整批 500 失败。
 * 前端先拦一道，免得用户填完才发现。
 */
const deadlinePast = computed(() => {
  if (!deadlineAt.value) return false
  const t = new Date(String(deadlineAt.value).replace(/-/g, '/')).getTime()
  return Number.isFinite(t) && t < Date.now()
})

const previewText = computed(() => {
  const m = selectedMajorIds.value.length
  const e = selectedExpertIds.value.length
  if (!m || !e) return '请先选择参评专业与评审专家'
  if (!deadlineAt.value) {
    return '还差「截止时间」未填。'
  }
  if (deadlinePast.value) return '截止时间不能早于当前时间，请重新选择。'
  return `将为 ${m} 个专业 × ${e} 名专家创建分配单（${m * e} 条）。`
})

const canAssign = computed(
  () =>
    selectedMajorIds.value.length > 0 &&
    selectedExpertIds.value.length > 0 &&
    !!deadlineAt.value &&
    !deadlinePast.value &&
    !assigning.value
)

const majorMap = computed(() => {
  const map = new Map()
  majorOptions.value.forEach((m) => map.set(m.majorId, m))
  return map
})

const expertMap = computed(() => {
  const map = new Map()
  expertRows.value.forEach((e) => map.set(e.expertId, e))
  return map
})

/* ---------- 已有分配（回显 + 去重的唯一来源） ---------- */
/** 本批次已存在的分配单（打开弹窗即拉，点「开始分配」前再拉一次保准） */
const existingAssigns = ref([])
const existingLoading = ref(false)
/** 明细折叠面板展开项（默认收起，只显示汇总） */
const existingOpen = ref([])

/** 去重键与后端唯一约束对齐：同一批次下 majorId + expertId + roundNo 唯一 */
const existingKeySet = computed(() => {
  const set = new Set()
  existingAssigns.value.forEach((a) => set.add(`${a.majorId}-${a.expertId}-${a.roundNo}`))
  return set
})

const majorCountMap = computed(() => {
  const map = new Map()
  existingAssigns.value.forEach((a) => map.set(a.majorId, (map.get(a.majorId) || 0) + 1))
  return map
})

const expertCountMap = computed(() => {
  const map = new Map()
  existingAssigns.value.forEach((a) => map.set(a.expertId, (map.get(a.expertId) || 0) + 1))
  return map
})

const existingCountByMajor = (majorId) => majorCountMap.value.get(majorId) || 0
const existingCountByExpert = (expertId) => expertCountMap.value.get(expertId) || 0

const existingSummary = computed(() => {
  const n = existingAssigns.value.length
  if (!n) return '本批次尚未创建任何评审分配单，分配后可在「已有分配明细」中查看'
  const majors = new Set(existingAssigns.value.map((a) => a.majorId)).size
  const experts = new Set(existingAssigns.value.map((a) => a.expertId)).size
  const rounds = [...new Set(existingAssigns.value.map((a) => a.roundNo))].sort((x, y) => x - y).join('、')
  return `本批次已创建 ${n} 条评审分配单：${majors} 个专业 × ${experts} 名专家；轮次 ${rounds}`
})

/* ---------- 打开即加载 ---------- */
function onOpen() {
  if (!props.batchId) return
  resetState()
  loadScope()
  loadExperts()
  loadExisting()
}

function resetState() {
  result.value = null
  selectedMajorIds.value = []
  selectedExpertIds.value = []
  scopeWarns.value = []
  existingAssigns.value = []
  existingOpen.value = []
  roundNo.value = 1
  isFinalFlag.value = '1'
  deadlineAt.value = ''
  doCoi.value = true
  expertQuery.value = { expertName: '', expertType: '' }
}

async function loadScope() {
  loadingScope.value = true
  try {
    // 参评专业范围（A 线 res.rows）
    // ⚠ A 线分页走 @Validated PageQuery，pageNum/pageSize 均为 @NotNull —— 漏传即 500「页码不能为空」
    // ★ 必须显式传 `yearId: null`：接口声明了 `yearScope: true`，不传会被注入顶部学年切换器
    //   的学年；批次与顶部学年不同源时（如批次属 2025-2026、切换器停在 2026-2027）会被整批滤掉，
    //   误报「本批次既没有参评专业范围、也没有任何提报册」。批次内查询只按 batchId 收窄。
    const [majorRes, subRes] = await Promise.all([
      listBatchMajor({ batchId: props.batchId, inScopeFlag: '1', yearId: null, pageNum: 1, pageSize: 999 }),
      listSubmission({ batchId: props.batchId, pageNum: 1, pageSize: 999 })
    ])
    const scopeMajors = majorRes.rows || []
    const subs = subRes.rows || []
    const subByMajor = new Map()
    subs.forEach((s) => {
      if (!subByMajor.has(s.majorId)) subByMajor.set(s.majorId, s)
    })
    const scopeIds = new Set(scopeMajors.map((m) => m.majorId))

    // ★★★ 必须取「参评范围 ∪ 已建册」的并集：
    //   `eval_batch_major`（教务处圈范围）与 `eval_submission`（填报期建册）是**两张独立表**，
    //   实务中经常一张有一张没有 —— 只以范围为准会把已建册专业整批吞掉（点进去左栏空的），
    //   只以册子为准又会漏掉"该评但没人填"的专业。分配单只认 submissionId，故并集最稳。
    const options = []
    scopeMajors.forEach((m) => {
      const s = subByMajor.get(m.majorId)
      options.push({
        majorId: m.majorId,
        collegeId: s ? s.collegeId : m.collegeId,
        majorName: s ? s.majorName : `专业 #${m.majorId}`,
        collegeName: s ? s.collegeName : '',
        inScope: true,
        hasSubmission: !!s,
        submissionId: s ? s.submissionId : null
      })
    })
    const outOfScope = subs.filter((s) => !scopeIds.has(s.majorId))
    outOfScope.forEach((s) => {
      options.push({
        majorId: s.majorId,
        collegeId: s.collegeId,
        majorName: s.majorName || `专业 #${s.majorId}`,
        collegeName: s.collegeName || '',
        inScope: false,
        hasSubmission: true,
        submissionId: s.submissionId
      })
    })
    majorOptions.value = options

    const warns = []
    const noSub = options.filter((o) => !o.hasSubmission)
    if (noSub.length) {
      warns.push(
        `本批次 ${options.length} 个专业中，${noSub.length} 个尚未生成提报册，无法分配（已置灰）：${noSub
          .map((o) => o.majorName)
          .join('、')}`
      )
    }
    if (!scopeMajors.length) {
      warns.push(
        subs.length
          ? `本批次未圈定参评专业范围，请确认是否确实要在这批评审。`
          : '本批次既没有参评专业范围、也没有任何提报册，无法分配评审专家。请先维护参评专业范围，并通知专业负责人填报。'
      )
    } else if (outOfScope.length) {
      warns.push(
        `${outOfScope.length} 个专业已有提报册但不在参评专业范围内，已一并列出，选中前请确认。`
      )
    }
    scopeWarns.value = warns

    // 默认全选有提报册的专业
    await nextTick()
    const toSelect = options.filter((o) => o.hasSubmission)
    toSelect.forEach((o) => majorTable.value?.toggleRowSelection(o, true))
  } catch (e) {
    proxy.$modal.msgError('加载参评专业范围失败')
  } finally {
    loadingScope.value = false
  }
}

async function loadExperts() {
  expertLoading.value = true
  try {
    // 专家库（B 线 res.data.rows）；一次性拉全部启用专家，前端过滤 + 跨过滤保留选择
    const res = await listExpert({ expertStatus: 'active', pageNum: 1, pageSize: 999 })
    const page = res.data || {}
    expertRows.value = page.rows || []
    expertTotal.value = page.total || expertRows.value.length
  } catch (e) {
    expertRows.value = []
    expertTotal.value = 0
  } finally {
    expertLoading.value = false
  }
}

async function loadExisting() {
  existingLoading.value = true
  try {
    // 已有分配单（B 线 res.data.rows）
    const res = await listReviewAssign({ batchId: props.batchId, pageNum: 1, pageSize: 999 })
    const page = res.data || {}
    existingAssigns.value = page.rows || []
  } catch (e) {
    // 拉不到只影响回显，不阻断分配（提交前还会再拉一次并用后端唯一约束兜底）
    existingAssigns.value = []
  } finally {
    existingLoading.value = false
  }
}

/* ---------- 并发池 ---------- */
async function runPool(items, limit, worker) {
  let i = 0
  const n = Math.min(limit, items.length)
  const workers = Array.from({ length: n }, async () => {
    while (i < items.length) {
      const idx = i++
      await worker(items[idx], idx)
    }
  })
  await Promise.all(workers)
}

/* ---------- 构建分配计划（去重 + 缺册跳过） ---------- */
function buildPlan(existingSet) {
  const plan = []
  const noSub = []
  let skipped = 0
  for (const mid of selectedMajorIds.value) {
    const m = majorMap.value.get(mid)
    if (!m || !m.submissionId) {
      if (m) noSub.push(m)
      continue
    }
    for (const eid of selectedExpertIds.value) {
      const key = `${mid}-${eid}-${roundNo.value}`
      if (existingSet.has(key)) {
        skipped++
        continue
      }
      plan.push({
        batchId: props.batchId,
        majorId: m.majorId,
        collegeId: m.collegeId || null,
        submissionId: m.submissionId,
        expertId: eid,
        roundNo: roundNo.value,
        isFinalFlag: isFinalFlag.value,
        deadlineAt: deadlineAt.value || null
      })
    }
  }
  return { plan, noSub, skipped }
}

function newResult() {
  return { ok: 0, skip: 0, fail: 0, fails: [], coiHits: [] }
}

async function startAssign() {
  if (!canAssign.value) return
  assigning.value = true
  result.value = newResult()
  try {
    // 1) 提交前再拉一次已有分配单：既保证去重准确（期间可能有人刚分过），也顺带刷新回显
    await loadExisting()

    const { plan, noSub, skipped } = buildPlan(existingKeySet.value)
    result.value.skip += noSub.length + skipped // 缺册 + 已存在，都按跳过计（界面已分别提示）

    // 2) 可选 COI 预检（命中仅记录，不阻断）
    if (doCoi.value && plan.length) {
      await runPool(plan, 5, async (item) => {
        try {
          const r = await matchCoiConflict(item.expertId, item.submissionId)
          const hit = r && r.data && r.data.hit
          if (hit) {
            const ex = expertMap.value.get(item.expertId)
            const mj = majorMap.value.get(item.majorId)
            result.value.coiHits.push({
              key: `${item.majorId}-${item.expertId}`,
              text: `${ex?.expertName || item.expertId} × ${mj?.majorName || item.majorId}`
            })
          }
        } catch (e) {
          /* 预检失败忽略 */
        }
      })
    }

    // 3) 扇出创建分配单（B 线）
    await runPool(plan, 5, async (item) => {
      const ex = expertMap.value.get(item.expertId)
      const mj = majorMap.value.get(item.majorId)
      try {
        await addReviewAssign(item)
        result.value.ok++
      } catch (e) {
        result.value.fail++
        result.value.fails.push({
          majorName: mj?.majorName || `专业 #${item.majorId}`,
          expertName: ex?.expertName || `专家 #${item.expertId}`,
          msg: (e && e.msg) || '创建失败'
        })
      }
    })

    if (result.value.ok > 0) {
      await loadExisting() // 刷新回显：不关弹窗直接再点开也能看到刚建的分配
      proxy.$modal.msgSuccess(`已创建 ${result.value.ok} 条评审分配`)
      emit('assigned')
    } else if (result.value.fail === 0 && plan.length === 0) {
      proxy.$modal.msgInfo(
        skipped > 0
          ? `没有需要新建的分配单：所选的 ${skipped} 个「专业 × 专家 × 轮次」组合都已存在，可在「已有分配明细」中查看`
          : '没有需要新建的分配单（所选专业均无提报册）'
      )
    }
  } finally {
    assigning.value = false
  }
}

/* 重试仅失败项：重新扇出 fails 对应的组合 */
async function retryFails() {
  if (!result.value || !result.value.fails.length) return
  assigning.value = true
  try {
    const targets = result.value.fails.map((f) => {
      const m = majorOptions.value.find((o) => o.majorName === f.majorName)
      const e = expertRows.value.find((x) => x.expertName === f.expertName)
      return m && e
        ? {
            batchId: props.batchId,
            majorId: m.majorId,
            collegeId: m.collegeId || null,
            submissionId: m.submissionId,
            expertId: e.expertId,
            roundNo: roundNo.value,
            isFinalFlag: isFinalFlag.value,
            deadlineAt: deadlineAt.value || null
          }
        : null
    }).filter(Boolean)
    const before = result.value.fail
    result.value.fails = []
    await runPool(targets, 5, async (item) => {
      const ex = expertMap.value.get(item.expertId)
      const mj = majorMap.value.get(item.majorId)
      try {
        await addReviewAssign(item)
        result.value.ok++
        result.value.fail--
      } catch (e) {
        result.value.fails.push({
          majorName: mj?.majorName || `专业 #${item.majorId}`,
          expertName: ex?.expertName || `专家 #${item.expertId}`,
          msg: (e && e.msg) || '创建失败'
        })
      }
    })
    if (result.value.fail < before && result.value.ok > 0) {
      await loadExisting()
      emit('assigned')
    }
  } finally {
    assigning.value = false
  }
}
</script>

<style lang="scss" scoped>
.mb12 {
  margin-bottom: 12px;
}
.dim {
  color: var(--mju-text-muted, #9ca3af);
}
.existing-collapse {
  :deep(.el-collapse-item__header) {
    font-size: 13px;
    height: 36px;
    line-height: 36px;
  }
}
.mt10 {
  margin-top: 10px;
}
.tag-gap {
  margin-left: 4px;
}
.pick-title {
  font-weight: 500;
  font-size: 13px;
  margin-bottom: 8px;
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.pick-sub {
  font-weight: 400;
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}
.expert-filter {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
}
.assign-params {
  margin-top: 14px;
}
.hint {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
  margin-left: 6px;
}
.result-block {
  margin-top: 14px;
}
.coi-block {
  margin-top: 10px;
}
.coi-tag {
  margin: 2px 4px 2px 0;
}
</style>
