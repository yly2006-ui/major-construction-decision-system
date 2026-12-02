
<template>
  <el-dialog
    :model-value="visible"
    title="选择参评专业范围"
    width="940px"
    append-to-body
    destroy-on-close
    @open="onOpen"
    @update:model-value="(v) => emit('update:visible', v)"
  >
    <el-descriptions :column="3" border size="small" class="mb12">
      <el-descriptions-item label="批次">{{ batchName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="当前阶段">
        <dict-tag :options="eval_batch_stage" :value="stage" />
      </el-descriptions-item>
      <el-descriptions-item label="已圈定专业">
        <!-- 专业档案没拉到时 rows 只剩范围行 → 分母是假的，如实显示「—」而不是 1 / 1 -->
        <b class="num">{{ inScopeCount }}</b> / {{ majorLoadFailed ? '—' : rows.length }}
      </el-descriptions-item>
    </el-descriptions>

    <el-alert
      v-if="!editable"
      type="error"
      :closable="false"
      show-icon
      class="mb12"
      title="本批次不在筹备阶段，参评专业范围不可调整"
    />

    <!-- 档案 / 范围任一接口失败：显式告警，别把「请求失败」伪装成「档案缺失」 -->
    <el-alert
      v-if="loadError"
      type="warning"
      :closable="false"
      show-icon
      class="mb12"
      title="数据加载失败，下方表格可能不完整"
      :description="loadError"
    />

    <!-- 工具条 -->
    <div class="scope-toolbar">
      <el-input
        v-model="filter.keyword"
        placeholder="专业名称 / 编码"
        clearable
        style="width: 190px"
      />
      <el-select v-model="filter.collegeId" placeholder="全部学院" clearable style="width: 150px">
        <el-option
          v-for="c in collegeOptions"
          :key="c.collegeId"
          :label="c.collegeName"
          :value="c.collegeId"
        />
      </el-select>
      <el-checkbox
        :model-value="allVisibleChecked"
        :indeterminate="someVisibleChecked"
        :disabled="!editable || !filteredRows.length"
        @change="toggleAllVisible"
      >
        全选当前
      </el-checkbox>
      <span class="toolbar-note">
        筛选后 {{ filteredRows.length }} 个 · 已选 {{ selectedIds.length }} 个
      </span>
      <div class="flex-1"></div>
      <el-button plain size="small" :loading="loading" @click="loadAll">刷新</el-button>
      <el-button
        v-if="editable"
        type="primary"
        plain
        size="small"
        :loading="generating"
        @click="doGenerate"
      >
        按专业档案生成
      </el-button>
    </div>

    <!-- 专业档案 × 本批次范围（合成后的唯一数据源） -->
    <el-table
      v-loading="loading"
      :data="filteredRows"
      border
      stripe
      size="small"
      max-height="380"
      row-key="majorId"
    >
      <el-table-column label="参评" width="58" align="center">
        <template #default="{ row }">
          <el-checkbox
            :model-value="selectedIds.includes(row.majorId)"
            :disabled="!editable"
            @change="(v) => toggleOne(row.majorId, v)"
          />
        </template>
      </el-table-column>
      <el-table-column label="专业名称" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.majorName }}
          <el-tag v-if="row.orphan && !majorLoadFailed" type="danger" size="small" effect="plain">
            档案缺失
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="专业编码" prop="majorCode" width="104" align="center">
        <template #default="{ row }">{{ row.majorCode || '—' }}</template>
      </el-table-column>
      <el-table-column label="所属学院" prop="collegeName" min-width="120" show-overflow-tooltip />
      <el-table-column label="专业状态" width="96" align="center">
        <template #default="{ row }">
          <dict-tag v-if="row.majorStatus" :options="eval_major_status" :value="row.majorStatus" />
          <span v-else class="dim">—</span>
        </template>
      </el-table-column>
      <el-table-column label="档案参评" width="92" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.evalFlag === '1'" type="success" size="small" effect="plain">是</el-tag>
          <el-tag v-else-if="row.evalFlag === '0'" type="info" size="small" effect="plain">否</el-tag>
          <span v-else class="dim">—</span>
        </template>
      </el-table-column>
      <el-table-column label="本批次" width="96" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.inScope" type="primary" size="small">已圈定</el-tag>
          <el-tag v-else-if="row.scopeRowId" type="info" size="small" effect="plain">已排除</el-tag>
          <span v-else class="dim">未维护</span>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty
          :description="majorLoadFailed ? '专业档案加载失败，请点「刷新」重试' : '没有匹配的专业档案'"
        />
      </template>
    </el-table>

    <!-- 待保存差异（保存前先让人看清改了什么） -->
    <div v-if="diffTotal" class="diff-note">
      待保存：
      <span v-if="diff.add.length">新增 <b>{{ diff.add.length }}</b> 个</span>
      <span v-if="diff.on.length">恢复参评 <b>{{ diff.on.length }}</b> 个</span>
      <span v-if="diff.off.length">移出 <b>{{ diff.off.length }}</b> 个</span>
    </div>

    <!-- 保存结果 -->
    <div v-if="result" class="result-block">
      <el-alert
        :type="result.fail > 0 ? 'warning' : 'success'"
        :closable="false"
        show-icon
        class="mb12"
        :title="`保存完成：成功 ${result.ok} 条 · 失败 ${result.fail} 条`"
      />
      <el-table v-if="result.fails.length" :data="result.fails" border size="small" max-height="180">
        <el-table-column label="专业" prop="majorName" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" prop="action" width="96" align="center" />
        <el-table-column label="原因" prop="msg" min-width="200" show-overflow-tooltip />
      </el-table>
      <el-button
        v-if="result.fail > 0"
        type="warning"
        size="small"
        class="mt10"
        :loading="saving"
        @click="retryFails"
      >
        重试失败项
      </el-button>
    </div>

    <template #footer>
      <el-button @click="emit('update:visible', false)">关闭</el-button>
      <el-button
        type="primary"
        :loading="saving"
        :disabled="!editable || !diffTotal"
        @click="save"
      >
        保存{{ diffTotal ? `（${diffTotal} 项）` : '' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, getCurrentInstance, ref } from 'vue'
import { useSztbDict } from '@/utils/sztbDict'
import {
  listBatchMajor,
  addBatchMajor,
  updateBatchMajor,
  generateBatchScope
} from '@/api/sztb/batch/batchMajor'
import { listMajor } from '@/api/sztb/org/major'
import { listCollege } from '@/api/sztb/org/college'

const props = defineProps({
  visible: { type: Boolean, default: false },
  batchId: { type: [Number, String], default: null },
  batchName: { type: String, default: '' },
  /** 批次当前阶段：只有 prepare 可写，其余只读 */
  stage: { type: String, default: '' }
})
const emit = defineEmits(['update:visible', 'saved'])

const { proxy } = getCurrentInstance()
const { eval_batch_stage, eval_major_status } = useSztbDict(
  'eval_batch_stage',
  'eval_major_status'
)

const loading = ref(false)
const saving = ref(false)
const generating = ref(false)
/** 专业档案 ∪ 本批次范围行（合成后每行：档案字段 + scopeRowId/inScopeFlag） */
const rows = ref([])
const collegeOptions = ref([])
const selectedIds = ref([])
const filter = ref({ keyword: '', collegeId: null })
const result = ref(null)
/** 加载失败说明（空串 = 三个接口全成功）。★ 绝不静默降级成空数组 */
const loadError = ref('')
/** 专业档案是否加载失败：失败时范围行的 orphan 标签一律不打（全表都会命中，属假状态） */
const majorLoadFailed = ref(false)

/** 只有筹备期可写（与后端校验口径一致） */
const editable = computed(() => props.stage === 'prepare')
const inScopeCount = computed(() => rows.value.filter((r) => r.inScope).length)

/* ---------- 视图 ---------- */
const filteredRows = computed(() => {
  const kw = (filter.value.keyword || '').trim()
  const cid = filter.value.collegeId
  return rows.value.filter((r) => {
    if (cid && r.collegeId !== cid) return false
    if (!kw) return true
    return (
      (r.majorName || '').includes(kw) ||
      (r.majorCode || '').includes(kw) ||
      String(r.majorId) === kw
    )
  })
})

const allVisibleChecked = computed(
  () =>
    filteredRows.value.length > 0 &&
    filteredRows.value.every((r) => selectedIds.value.includes(r.majorId))
)
const someVisibleChecked = computed(
  () =>
    !allVisibleChecked.value &&
    filteredRows.value.some((r) => selectedIds.value.includes(r.majorId))
)

function toggleOne(majorId, v) {
  const set = new Set(selectedIds.value)
  if (v) set.add(majorId)
  else set.delete(majorId)
  selectedIds.value = [...set]
}

function toggleAllVisible(v) {
  const set = new Set(selectedIds.value)
  filteredRows.value.forEach((r) => (v ? set.add(r.majorId) : set.delete(r.majorId)))
  selectedIds.value = [...set]
}

/* ---------- 保存差异（后端无批量接口，按三类差异扇出） ---------- */
const diff = computed(() => {
  const sel = new Set(selectedIds.value)
  const add = []
  const on = []
  const off = []
  for (const r of rows.value) {
    const want = sel.has(r.majorId)
    if (want && !r.scopeRowId) add.push(r)
    else if (want && r.scopeRowId && r.inScopeFlag !== '1') on.push(r)
    else if (!want && r.scopeRowId && r.inScopeFlag === '1') off.push(r)
  }
  return { add, on, off }
})
const diffTotal = computed(() => diff.value.add.length + diff.value.on.length + diff.value.off.length)

/* ---------- 加载 ---------- */
function onOpen() {
  result.value = null
  loadError.value = ''
  majorLoadFailed.value = false
  filter.value = { keyword: '', collegeId: null }
  loadAll()
}

async function loadAll() {
  if (!props.batchId) {
    loadError.value = ''
    majorLoadFailed.value = false
    return
  }
  loading.value = true
  try {
    // 三个都是 A 线（res.rows）。
    // ★ 一律 allSettled 后逐项判定，**绝不 `.catch(() => ({ rows: [] }))` 静默降级**：
    //   listMajor 失败被吞掉后，每一行范围都会退化成「专业 #N / 档案缺失」，
    //   把「请求失败」伪装成「数据缺失」（实锤误判过一次）。
    //   失败项统一上顶部告警；范围行 / 学院档案失败仍不阻断维护（名称退化为 #ID）。
    const [majorRet, scopeRet, collegeRet] = await Promise.allSettled([
      listMajor({ pageNum: 1, pageSize: 999 }),
      // ★ 显式传 yearId:null 关掉学年作用域注入（改接口标了 yearScope）：
      //   本查询只按 batchId 收窄；否则顶部切换器选到别的学年时范围行会被 yearId 过滤掉，
      //   弹窗会把「已圈定」误显示成「未维护」，save 时还会按错误差异去补偿。
      listBatchMajor({ batchId: props.batchId, yearId: null, pageNum: 1, pageSize: 999 }),
      listCollege({ pageNum: 1, pageSize: 999 })
    ])
    const rowsOf = (r) => (r.status === 'fulfilled' ? r.value?.rows || [] : [])
    const msgOf = (r) =>
      r.status === 'rejected' ? (r.reason && (r.reason.msg || r.reason.message)) || '' : ''

    const majors = rowsOf(majorRet)
    const scopes = rowsOf(scopeRet)
    collegeOptions.value = rowsOf(collegeRet)

    majorLoadFailed.value = majorRet.status === 'rejected'
    const failed = [
      ['专业档案', majorRet],
      ['批次参评范围', scopeRet],
      ['学院档案', collegeRet]
    ].filter(([, r]) => r.status === 'rejected')
    loadError.value = failed.length
      ? `${failed
          .map(([name, r]) => (msgOf(r) ? `${name}（${msgOf(r)}）` : name))
          .join('、')}加载失败。当前表格可能不完整，请点「刷新」重试。`
      : ''

    const collegeMap = new Map(collegeOptions.value.map((c) => [c.collegeId, c.collegeName]))
    const scopeMap = new Map(scopes.map((s) => [s.majorId, s]))
    const nameOfCollege = (cid) => collegeMap.get(cid) || (cid ? `学院 #${cid}` : '—')

    const list = majors.map((m) => {
      const s = scopeMap.get(m.majorId)
      return {
        majorId: m.majorId,
        majorCode: m.majorCode,
        majorName: m.majorName,
        collegeId: m.collegeId,
        collegeName: nameOfCollege(m.collegeId),
        majorStatus: m.majorStatus,
        evalFlag: m.evalFlag,
        scopeRowId: s ? s.id : null,
        inScopeFlag: s ? s.inScopeFlag : null,
        inScope: !!s && s.inScopeFlag === '1'
      }
    })

    // 兜底：范围行还在、专业档案查不到（理论上不该有 —— 已入范围的专业拒绝删除）
    const known = new Set(list.map((r) => r.majorId))
    scopes.forEach((s) => {
      if (known.has(s.majorId)) return
      list.push({
        majorId: s.majorId,
        majorCode: '',
        majorName: `专业 #${s.majorId}`,
        collegeId: s.collegeId,
        collegeName: nameOfCollege(s.collegeId),
        majorStatus: '',
        evalFlag: '',
        scopeRowId: s.id,
        inScopeFlag: s.inScopeFlag,
        inScope: s.inScopeFlag === '1',
        // 专业档案整个拉失败时，全表都会落到这个兜底分支 —— 那是「请求失败」不是「档案缺失」，
        // 不打标签（顶部已有告警），只有当档案确实拉到了、这条真的查不到时才算 orphan。
        orphan: !majorLoadFailed.value
      })
    })

    rows.value = list
    selectedIds.value = list.filter((r) => r.inScope).map((r) => r.majorId)
  } finally {
    loading.value = false
  }
}

/* ---------- 并发池（后端无批量接口，逐条扇出时限流） ---------- */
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

function buildTasks() {
  const tasks = []
  diff.value.add.forEach((r) =>
    tasks.push({
      row: r,
      action: '新增',
      run: () => addBatchMajor({ batchId: props.batchId, majorId: r.majorId, inScopeFlag: '1' })
    })
  )
  diff.value.on.forEach((r) =>
    tasks.push({
      row: r,
      action: '恢复参评',
      run: () => updateBatchMajor({ id: r.scopeRowId, inScopeFlag: '1' })
    })
  )
  diff.value.off.forEach((r) =>
    tasks.push({
      row: r,
      action: '移出',
      run: () => updateBatchMajor({ id: r.scopeRowId, inScopeFlag: '0' })
    })
  )
  return tasks
}

async function save() {
  if (!editable.value || !diffTotal.value || saving.value) return
  saving.value = true
  result.value = { ok: 0, fail: 0, fails: [] }
  try {
    await runPool(buildTasks(), 5, async (t) => {
      try {
        await t.run()
        result.value.ok++
      } catch (e) {
        result.value.fail++
        result.value.fails.push({
          majorName: t.row.majorName,
          action: t.action,
          msg: (e && e.msg) || '写入失败',
          task: t
        })
      }
    })
    await loadAll()
    if (result.value.ok > 0) {
      proxy.$modal.msgSuccess(`已保存 ${result.value.ok} 项参评专业范围`)
      emit('saved')
    }
  } finally {
    saving.value = false
  }
}

/** 失败项用保存下来的闭包重试（重新 loadAll 后 diff 已归零，不能再靠差异计算） */
async function retryFails() {
  const fails = result.value?.fails || []
  if (!fails.length || saving.value) return
  saving.value = true
  result.value = { ok: 0, fail: 0, fails: [] }
  try {
    await runPool(fails, 5, async (f) => {
      try {
        await f.task.run()
        result.value.ok++
      } catch (e) {
        result.value.fail++
        result.value.fails.push({ ...f, msg: (e && e.msg) || '写入失败' })
      }
    })
    await loadAll()
    if (result.value.ok > 0) emit('saved')
  } finally {
    saving.value = false
  }
}

/* ---------- 按专业档案一键生成（幂等） ---------- */
async function doGenerate() {
  try {
    await proxy.$modal.confirm(
      '将按专业档案中「参与本学年评审」标记为「是」的专业，批量本批次参评范围（已存在的跳过、可重复执行）。是否继续？'
    )
  } catch (e) {
    return // 用户取消
  }
  generating.value = true
  try {
    const res = await generateBatchScope(props.batchId)
    const d = res.data || {}
    proxy.$modal.msgSuccess(
      `生成完成：新增 ${d.generated ?? 0} 行，跳过已存在 ${d.skipped ?? 0} 行，当前共 ${d.total ?? 0} 行`
    )
    await loadAll()
    emit('saved')
  } finally {
    generating.value = false
  }
}
</script>

<style lang="scss" scoped>
.mb12 {
  margin-bottom: 12px;
}
.mt10 {
  margin-top: 10px;
}
.num {
  padding: 0 2px;
  color: #0a57f0;
}
.dim {
  color: var(--mju-text-muted, #9ca3af);
}
.flex-1 {
  flex: 1;
}
.scope-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
.toolbar-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}
.diff-note {
  margin-top: 10px;
  font-size: 13px;
  color: var(--mju-text-primary, #1f2937);

  span + span {
    margin-left: 10px;
  }
  b {
    padding: 0 2px;
    color: #0a57f0;
  }
}
</style>
