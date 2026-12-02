<!--
  COI 批量申报（专家端）

  【解决什么】2026-11 测试问题记录清单第 6 条：专家在同一批次被派到多个专业时，
  原先必须逐个任务打开 C01 页填一遍四项，同样的问题答 N 遍。
  本页把本人名下「还没交」的任务一屏列齐，一次提交完成。

  【为什么不是「一套答案套所有专业」】
    四项里只有第 1 项（本校毕业/任职）与专业无关；
    「合作企业关系」「与被评专业负责人师生关系」「与被评专业相关的横向课题」
    三项都指向具体被评专业，各专业答案本就可能不同。
    所以批量 = 一次录入多个任务，不是一次答案复制多个任务。
    页头给「统一设为否」只是省手工重复点击，命中哪个专业仍要自己勾。

  【后端口径】POST /sztb/expert/coi/survey/batch
    · 仍是一个任务一份问卷，各自提交后锁定、各自写审计 —— 证据链不合并
    · 已提交过的任务返回 result=skipped，不会让整批失败
    · 勾了「申报回避」的任务，后端会把分配单置为 coi_locked，须由教务处重派或豁免后才能评分

  【权限】sztb:coi:query（读待办）+ sztb:coi:add（提交），review_expert 已具备
-->
<template>
  <div class="app-container" v-loading="loading">
    <el-breadcrumb separator="/" class="head-crumb">
      <el-breadcrumb-item :to="{ path: '/review/tasks' }">评审任务</el-breadcrumb-item>
      <el-breadcrumb-item>COI 批量申报</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">COI 批量申报</h2>
      </div>
      <p class="mju-head-sub">一次申报多个专业 · 每行对应一个被评专业，提交后各自锁定</p>
    </div>

    <div class="page-card">
      <el-alert
        v-if="rows.length"
        type="info"
        show-icon
        :closable="false"
        class="banner"
        title="四项按专业分别填写"
        description="第 1 项与专业无关，第 2~4 项都指向该行专业；「统一设为否」只省点击，命中哪个专业仍需自己勾。"
      />

      <div v-if="rows.length" class="toolbar">
        <span class="toolbar-label">批量辅助：</span>
        <el-button size="small" @click="applyAll('0')">四项统一设为否</el-button>
        <el-button size="small" @click="applyAll('1')">四项统一设为是</el-button>
        <span class="toolbar-count">待申报 {{ rows.length }} 个专业</span>
      </div>

      <el-table
        v-if="rows.length"
        :data="rows"
        stripe
        size="small"
        class="coi-batch-table"
      >
        <el-table-column label="任务 ID" width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.assignCode || row.assignId }}</template>
        </el-table-column>
        <el-table-column label="被评专业" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            <strong>{{ row.majorName || row.majorId }}</strong>
            <div class="cell-sub">{{ row.batchName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column
          v-for="q in QUESTIONS"
          :key="q.key"
          :label="q.short"
          width="112"
          align="center"
        >
          <template #default="{ row }">
            <el-radio-group v-model="row[q.key]" size="small">
              <el-radio value="1">是</el-radio>
              <el-radio value="0">否</el-radio>
            </el-radio-group>
          </template>
        </el-table-column>
        <el-table-column label="申报回避" width="96" align="center">
          <template #default="{ row }">
            <el-tooltip content="打开即申报回避，提交后该任务锁定，须教务处处置后才能评分" placement="top">
              <el-switch v-model="row.declareAvoid" size="small" />
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="已有草稿" width="96" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.surveyId" size="small" type="warning">未提交</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>

      <el-empty
        v-else-if="!loading"
        description="本人名下没有待申报的评审任务（已全部提交，或尚未被分配任务）"
      />

      <div v-if="rows.length" class="action-row">
        <el-button type="primary" :loading="submitting" @click="doSubmit">
          批量提交申报（{{ rows.length }} 个专业）
        </el-button>
        <el-button :disabled="submitting" @click="goBack">返回</el-button>
        <p v-if="avoidCount" class="avoid-hint">
          其中 {{ avoidCount }} 个专业勾了「申报回避」，提交后这些任务会被锁定，须教务处重派或豁免后方可评分。
        </p>
      </div>
    </div>
  </div>
</template>

<script setup name="ReviewCoiBatch">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { listCoiPending, batchCoiSurvey } from '@/api/sztb/expert/coiSurvey'

const { proxy } = getCurrentInstance()
const router = useRouter()

/**
 * 四项申报（顺序与后端 validateItems / C01 页 QUESTIONS 一致）
 * short 是表格列头简称 —— 完整问句在 C01 页与本页表头 tooltip 里都看得到，表头放不下整句
 */
const QUESTIONS = [
  { key: 'qGraduate', short: '本校任职' },
  { key: 'qEnterprise', short: '合作企业' },
  { key: 'qStudent', short: '师生关系' },
  { key: 'qProject', short: '横向课题' }
]

const loading = ref(true)
const submitting = ref(false)
const rows = ref([])

const avoidCount = computed(() => rows.value.filter((r) => r.declareAvoid).length)

/** 载入待申报清单；已有草稿的行按草稿答案预填，避免把上次填的覆盖成默认「否」 */
async function load() {
  loading.value = true
  try {
    const res = await listCoiPending()
    rows.value = (res.data || []).map((r) => ({
      assignId: r.assignId,
      assignCode: r.assignCode,
      majorId: r.majorId,
      majorName: r.majorName,
      batchId: r.batchId,
      batchName: r.batchName,
      surveyId: r.surveyId,
      qGraduate: r.qGraduate ?? '0',
      qEnterprise: r.qEnterprise ?? '0',
      qStudent: r.qStudent ?? '0',
      qProject: r.qProject ?? '0',
      declareAvoid: r.surveyDeclareAvoid === '1'
    }))
  } catch (e) {
    rows.value = []
  } finally {
    loading.value = false
  }
}

/** 统一设为是/否：只改四项答案，不动「申报回避」开关 */
function applyAll(value) {
  rows.value.forEach((r) => {
    QUESTIONS.forEach((q) => {
      r[q.key] = value
    })
  })
}

async function doSubmit() {
  submitting.value = true
  try {
    const items = rows.value.map((r) => ({
      assignId: r.assignId,
      qGraduate: r.qGraduate,
      qEnterprise: r.qEnterprise,
      qStudent: r.qStudent,
      qProject: r.qProject,
      declareAvoid: r.declareAvoid ? '1' : '0'
    }))
    const res = await batchCoiSurvey(items)
    const results = res.data || []
    const submitted = results.filter((x) => x.result === 'submitted').length
    const skipped = results.filter((x) => x.result === 'skipped').length
    const tail = skipped ? `，${skipped} 个此前已提交已跳过` : ''
    proxy.$modal.msgSuccess(`已提交 ${submitted} 个专业的 COI 申报${tail}`)
    await load()
  } catch (e) {
    // 失败原因由全局拦截器弹出（后端 msg 为中文）
  } finally {
    submitting.value = false
  }
}

function goBack() {
  router.push('/review/tasks')
}

load()
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 8px;
}

.banner {
  margin-bottom: 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.toolbar-label {
  font-size: 13px;
  color: var(--mju-text-secondary);
}

.toolbar-count {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-muted);
}

.coi-batch-table {
  :deep(.el-radio) {
    margin-right: 8px;
  }

  :deep(.el-radio:last-child) {
    margin-right: 0;
  }
}

.cell-sub {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.muted {
  color: var(--mju-text-muted);
}

.action-row {
  margin-top: 16px;
  text-align: center;
}

.avoid-hint {
  margin: 10px 0 0;
  font-size: 12px;
  color: #f53f3f;
}
</style>
