<!-- 批次评审进度（模块 05 · 页面 P11a）
     数据源：GET /sztb/review/progress/{batchId}（聚合接口，一次拿全 overall / overdueExperts / perTask）
     ⚠️ 口径（照后端 BatchReviewProgressVo）：
       total = done + pending；overdue 是 pending 的**子集**，不是并列项 —— 四张卡不能相加。
     明细 perTask 上限 500 条且不含轮次/终评/材料不全字段；需要翻页或那些字段请改走
     /sztb/expert/assign/list?batchId=xxx（本页底部提供入口）。 -->
<template>
  <div class="app-container">
    <div class="page-card">
      <el-page-header @back="back">
        <template #content></template>
      </el-page-header>

      <div class="mju-page-head">
        <div class="mju-head-row">
          <h2 class="mju-head-title">批次评审进度</h2>
        </div>
        <p class="mju-head-sub">{{ batchName }} · {{ batchCode }}</p>
      </div>

      <DataFallbackAlert :show="degraded" />

      <div v-loading="loading">
        <div class="batch-meta">
          <el-tag v-if="batchCode" type="info" size="small" effect="plain">{{ batchCode }}</el-tag>
          <span v-if="stageLabel" class="meta-item">
            当前阶段：<b>{{ stageLabel }}</b>
          </span>
          <span v-if="!batchId" class="meta-item muted">未指定批次，无法加载进度。</span>
        </div>

        <div class="progress-summary">
          <el-row :gutter="16">
            <el-col :span="6">
              <KpiCard label="总任务" :value="overall.total" icon="Tickets" color="#2B5BFF" />
            </el-col>
            <el-col :span="6">
              <KpiCard
                label="已完成"
                :value="overall.done"
                icon="CircleCheck"
                :color="overall.total > 0 && overall.done === overall.total ? '#16A34A' : '#0EA5E9'"
              />
            </el-col>
            <el-col :span="6">
              <KpiCard
                label="待评"
                :value="overall.pending"
                icon="Clock"
                color="#F59E0B"
                :meta="{ text: '含已逾期部分' }"
              />
            </el-col>
            <el-col :span="6">
              <KpiCard
                label="逾期"
                :value="overall.overdue"
                icon="Warning"
                :color="overall.overdue > 0 ? '#DC2626' : '#6B7280'"
                :meta="{ text: '待评的子集 · 不与之相加' }"
              />
            </el-col>
          </el-row>
        </div>

        <el-alert
          v-if="overall.overdue > 0"
          type="error"
          :closable="false"
          style="margin: 16px 0"
          show-icon
        >
          <template #title>存在 {{ overall.overdue }} 条逾期未提交任务</template>
          下方已列出具体专家，可直接用于催办。
        </el-alert>

        <template v-if="overdueExperts.length">
          <h4 class="section-title">
            逾期未提交（{{ overdueExperts.length }}）
          </h4>
          <el-table :data="overdueExperts" border size="small" style="width: 100%">
            <el-table-column label="序号" type="index" align="center" width="70" />
            <el-table-column prop="assignCode" label="分配编码" width="150" />
            <el-table-column label="专家" width="120">
              <template #default="{ row }">{{ row.expertName || row.expertId }}</template>
            </el-table-column>
            <el-table-column label="评分截止时间">
              <template #default="{ row }">{{ formatDate(row.deadlineAt) }}</template>
            </el-table-column>
            <el-table-column label="逾期天数" width="110">
              <template #default="{ row }">
                <span class="overdue-days">{{ overdueDays(row.deadlineAt) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>

        <h4 class="section-title">
          任务明细
          <span class="section-sub">
            共 {{ overall.total }} 条
            <template v-if="overall.total > tasks.length">
              ，此处显示前 {{ tasks.length }} 条（接口上限 500）
            </template>
          </span>
        </h4>

        <div class="page-card filter-card filters">
          <el-select v-model="filterStatus" placeholder="按分配状态" clearable style="width: 170px">
            <el-option v-for="d in eval_assign_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
          <el-select v-model="filterCoi" placeholder="按 COI 状态" clearable style="width: 160px">
            <el-option v-for="d in eval_coi_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
          <span class="filters-count">筛选后 {{ filteredTasks.length }} 条</span>
          <span class="filters-note">需翻页或查看轮次/终评/材料不全等字段，请走「评审任务分配」页</span>
        </div>

        <el-table :data="filteredTasks" border style="width: 100%" max-height="460">
          <el-table-column label="序号" type="index" align="center" width="70" />
          <el-table-column prop="assignCode" label="分配编码" width="150" />
          <el-table-column label="专家" width="120">
            <template #default="{ row }">{{ row.expertName || row.expertId }}</template>
          </el-table-column>
          <el-table-column label="专业" min-width="140" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ row.majorName || row.majorId }}</template>
          </el-table-column>
          <el-table-column label="分配状态" width="120">
            <template #default="{ row }">
              <dict-tag :options="eval_assign_status" :value="row.assignStatus" />
            </template>
          </el-table-column>
          <el-table-column label="COI 状态" width="120">
            <template #default="{ row }">
              <dict-tag :options="eval_coi_status" :value="row.coiStatus" />
            </template>
          </el-table-column>
          <el-table-column label="已提交" width="100" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.submitted" type="success" size="small">已交</el-tag>
              <span v-else class="muted">未交</span>
            </template>
          </el-table-column>
          <el-table-column label="评分截止时间" width="180">
            <template #default="{ row }">{{ formatDate(row.deadlineAt) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </div>
  </div>
</template>

<script setup name="BatchReviewProgress">
import KpiCard from '@/components/Mju/KpiCard.vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useBusinessBundle } from '@/composables/useBusinessData'
import { getBatchReviewProgress } from '@/api/sztb/expert/reviewProgress'
import { useSztbDict } from '@/utils/sztbDict'
import { formatDate } from '@/utils/mju'

const route = useRoute()
const router = useRouter()
const batchId = route.params.id

const { eval_assign_status, eval_coi_status, eval_batch_stage } = useSztbDict(
  'eval_assign_status',
  'eval_coi_status',
  'eval_batch_stage'
)

// 单个聚合接口，一次拿全；不再按 4 个 list 的 total 拼凑计数
// ⚠️ 无 batchId 时传非函数 fetcher，让 useBusinessBundle 走「接口未接入」分支（不裸发 /undefined 请求）
const biz = useBusinessBundle({
  progress: { fetcher: batchId ? () => getBatchReviewProgress(batchId) : null }
})

const loading = biz.loading
const degraded = biz.degraded
const load = biz.load

/** 聚合对象：响应体 {code,msg,data:{...}}，取 res.data */
const progress = computed(() => biz.progress.value?.data || {})

const overall = computed(() => progress.value.overall || {})
const tasks = computed(() => progress.value.perTask || [])
const overdueExperts = computed(() => progress.value.overdueExperts || [])
const batchCode = computed(() => progress.value.batchCode || '')
const batchName = computed(() => progress.value.batchName || String(batchId || '—'))
const stageLabel = computed(() => {
  const s = progress.value.stage
  if (!s) return ''
  const items = eval_batch_stage.value || []
  const hit = items.find((d) => String(d.value) === String(s))
  return hit ? hit.label : String(s)
})

/** 逾期天数（按自然日；deadlineAt 已过才调用，故恒为正） */
function overdueDays(deadlineAt) {
  if (!deadlineAt) return '—'
  const ts = new Date(String(deadlineAt).replace(/-/g, '/')).getTime()
  if (!Number.isFinite(ts)) return '—'
  const days = Math.ceil((Date.now() - ts) / 86400000)
  return days > 0 ? `${days} 天` : '不足 1 天'
}

const filterStatus = ref('')
const filterCoi = ref('')

const filteredTasks = computed(() =>
  tasks.value.filter((t) => {
    if (filterStatus.value && t.assignStatus !== filterStatus.value) return false
    if (filterCoi.value && t.coiStatus !== filterCoi.value) return false
    return true
  })
)

function back() {
  // ★ 2026-10-08：批次管理已转后端动态路由，真机实测路径 /batchMain/batch（office01 /getRouters）。
  //   原静态 /batch/index 已删除，别改回去。
  router.push('/batchMain/batch')
}

/** 明细需要翻页 / 查看轮次、终评、材料不全等本接口未下发的字段时，改走评审任务分配页
 *  （该页由后端菜单动态注册，无静态路由，故此处不硬跳转，仅由文案引导）。 */

onMounted(load)
</script>

<style lang="scss" scoped>
.batch-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 16px 0 0;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

.meta-item b {
  color: var(--mju-text-primary, #1f2937);
}

.progress-summary {
  margin: 20px 0 8px;
}

.section-title {
  margin: 24px 0 12px;
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

.section-sub {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--mju-text-secondary, #6b7280);
}

.filters {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.filters-count {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

.filters-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}

.empty-line {
  margin: 16px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--mju-text-secondary, #6b7280);
}

.overdue-days {
  color: #dc2626;
  font-weight: 600;
}

.muted {
  color: var(--mju-text-muted, #9ca3af);
}
</style>
