
<template>
  <div class="app-container" v-loading="loading">
    <el-breadcrumb separator="/" class="head-crumb">
      <el-breadcrumb-item :to="{ path: '/review/tasks' }">评审任务</el-breadcrumb-item>
      <el-breadcrumb-item>COI 自报</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">COI 自报</h2>
      </div>
      <p class="mju-head-sub">{{ headSub }}</p>
    </div>

    <div class="page-card">
      <!-- 状态横幅：四分支按后端真实状态判定，不发明第五种 -->
      <el-alert
        v-if="locked"
        type="error"
        show-icon
        :closable="false"
        title="本任务已被 COI 锁定"
        class="banner"
      />
      <el-alert
        v-else-if="submitted && hit"
        type="warning"
        show-icon
        :closable="false"
        title="已申报命中利益冲突"
        class="banner"
      />
      <el-alert
        v-else-if="submitted"
        type="success"
        show-icon
        :closable="false"
        title="COI 已清"
        description="可继续进入评分环节"
        class="banner"
      />
      <el-alert
        v-else
        type="info"
        show-icon
        :closable="false"
        title="尚未申报"
        class="banner"
      />

      <el-descriptions :column="2" border size="small" class="info-grid">
        <el-descriptions-item label="任务 ID">{{ assign?.assignCode || assignId || '—' }}</el-descriptions-item>
        <el-descriptions-item label="专业">
          {{ assign?.majorName || assign?.majorId || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="批次">
          {{ assign?.batchName || assign?.batchId || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          {{ dictLabel('eval_assign_status', assign?.assignStatus) }}
        </el-descriptions-item>
      </el-descriptions>

      <h4 class="section-h">COI 申报问卷</h4>

      <!--
        label-width 用 auto：EP 2.13 会测量所有 item，取**最长标签**作为统一列宽
        （`registerLabelWidth` → `autoLabelWidth`），各标签仍右对齐、零多余空隙。
        ★ 不能用固定 px —— 固定宽度会用一列空白把「标签+单选」整组顶到左边，
          即便表单本身居中，看上去也还是左对齐（这就是改前的样子）。
      -->
      <el-form :model="form" label-width="auto" label-position="right" class="coi-form">
        <el-form-item v-for="q in QUESTIONS" :key="q.key" :label="q.text">
          <el-radio-group v-model="form[q.key]" :disabled="formDisabled">
            <el-radio value="1">是</el-radio>
            <el-radio value="0">否</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item label="是否主动申请回避">
          <el-switch v-model="form.declareAvoid" :disabled="formDisabled" />
          <span class="switch-hint">打开即申报回避，提交后本任务将被锁定，不能进入评分</span>
        </el-form-item>

        <el-form-item label-width="0" class="action-row">
          <el-button
            type="primary"
            :loading="submitting"
            :disabled="formDisabled"
            @click="submitDeclare"
          >
            提交申报
          </el-button>
          <!--
            「进入评分」常驻显示（未申报也看得见入口），但**未过闸门前一律禁用**：
            禁用态 = 后端 checkCoiSubmitted 三条硬校验的前端镜像，不是自己发明的规则。
            理由就近写在按钮右侧，避免用户点了没反应还以为是坏了。
          -->
          <el-button type="success" :disabled="!canScore" @click="goScore">进入评分</el-button>
          <span v-if="!canScore" class="block-hint" :class="{ 'hint-pending': !submitted }">
            {{ blockReason }}
          </span>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup name="ReviewCoi">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSztbDict } from '@/utils/sztbDict'
import { getReviewAssign } from '@/api/sztb/expert/reviewAssign'
import {
  listCoiSurvey,
  addCoiSurvey,
  updateCoiSurvey,
  submitCoiSurvey
} from '@/api/sztb/expert/coiSurvey'

const { proxy } = getCurrentInstance()
const route = useRoute()
const router = useRouter()

const assignId = Number(route.params.assignId)
const dicts = useSztbDict('eval_assign_status')

/** 四项强制申报（口径见 eval_coi_item 字典与后端 validateItems；顺序按 v2 页面） */
const QUESTIONS = [
  { key: 'qGraduate', text: '您是否曾在该校（含本学院）毕业或任职？' },
  { key: 'qEnterprise', text: '您是否与被评专业有合作企业（含横向课题）关系？' },
  { key: 'qStudent', text: '您与被评专业负责人是否存在师生关系？' },
  { key: 'qProject', text: '您是否承担过与被评专业相关的横向课题？' }
]

const loading = ref(true)
const submitting = ref(false)
const assign = ref(null)
/** 已申报的问卷（未申报为 null）；submitTime 非空即「已提交锁定」 */
const survey = ref(null)

const form = reactive({
  qGraduate: '0',
  qEnterprise: '0',
  qStudent: '0',
  qProject: '0',
  declareAvoid: false
})

const submitted = computed(() => !!survey.value?.submitTime)
const locked = computed(() => assign.value?.assignStatus === 'coi_locked')
const hit = computed(() => survey.value?.hitFlag === '1')
/** 已提交后问卷锁定：后端 updateSurvey/submitSurvey 都会拒绝，故前端一并置灰 */
const formDisabled = computed(() => submitted.value)

/**
 * 是否可进评分 —— 照抄后端 checkCoiSubmitted 的三条硬校验
 * ① 任务未处于 coi_locked；② 问卷已提交；③ 不是「申报了回避且仍命中」
 */
const canScore = computed(() => {
  if (!assign.value || !survey.value || !survey.value.submitTime) return false
  if (assign.value.assignStatus === 'coi_locked') return false
  if (survey.value.declareAvoid === '1' && assign.value.coiStatus === 'hit') return false
  return true
})

/** 按钮禁用时的原因，逐条对应 canScore 的四个否分支（顺序即校验顺序） */
const blockReason = computed(() => {
  if (!assign.value) return '任务信息未加载，暂不可评分'
  if (!submitted.value) return '请先提交申报，提交后方可进入评分'
  if (locked.value) return '本任务已被 COI 锁定，等待教务处重派或豁免后可评分'
  if (hit.value) return '已申报命中利益冲突，等待教务处处置后可评分'
  if (survey.value?.declareAvoid === '1' && assign.value.coiStatus === 'hit') {
    return '已申报回避，本任务不能进入评分'
  }
  return ''
})

const headSub = computed(() => {
  const code = assign.value?.assignCode || assignId
  const major = assign.value?.majorName ? ` · ${assign.value.majorName}` : ''
  return `任务 ${code}${major} · 专家 COI 申报与拦截`
})

function pick(list, value) {
  return (list.value || []).find((d) => String(d.value) === String(value))
}
function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return '—'
  return pick(dicts[type], value)?.label || String(value)
}

async function load() {
  loading.value = true
  try {
    const [assignRes, surveyRes] = await Promise.all([
      getReviewAssign(assignId),
      // 用 list 探测：未申报时返回空 rows 而不是失败响应
      listCoiSurvey({ assignId, pageNum: 1, pageSize: 1 })
    ])
    assign.value = assignRes.data || null
    survey.value = surveyRes.data?.rows?.[0] || null

    if (survey.value) {
      // 已申报：回显（提交后按钮只读，字段照常展示）
      form.qGraduate = survey.value.qGraduate ?? '0'
      form.qEnterprise = survey.value.qEnterprise ?? '0'
      form.qStudent = survey.value.qStudent ?? '0'
      form.qProject = survey.value.qProject ?? '0'
      form.declareAvoid = survey.value.declareAvoid === '1'
    }
  } catch (e) {
    assign.value = null
    survey.value = null
  } finally {
    loading.value = false
  }
}

/** 提交申报：未建则 POST 新增，已建则 PUT 修改，最后统一 submit 锁定 */
async function submitDeclare() {
  submitting.value = true
  try {
    const payload = {
      qGraduate: form.qGraduate,
      qEnterprise: form.qEnterprise,
      qStudent: form.qStudent,
      qProject: form.qProject,
      declareAvoid: form.declareAvoid ? '1' : '0'
    }

    let surveyId = survey.value?.surveyId
    if (!surveyId) {
      const res = await addCoiSurvey({ assignId, ...payload })
      surveyId = res.data?.surveyId
    } else {
      await updateCoiSurvey({ surveyId, ...payload })
    }
    if (!surveyId) throw new Error('未取得问卷ID，无法提交')

    await submitCoiSurvey(surveyId)
    proxy.$modal.msgSuccess(form.declareAvoid ? '已提交申报，并已申请回避' : '已提交 COI 申报')
    await load()
  } catch (e) {
    // 失败原因由全局拦截器弹出（后端 msg 为中文）
  } finally {
    submitting.value = false
  }
}

function goScore() {
  router.push(`/review/tasks/${assignId}/score`)
}

load()
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 8px;
}

.banner {
  margin-bottom: 16px;

  :deep(.el-alert__content) {
    display: flex;
    align-items: center;
  }

  :deep(.el-alert__title) {
    margin-bottom: 0;
  }

  :deep(.el-alert__description) {
    display: inline;
    margin: 0 0 0 8px;
  }
}

.info-grid {
  margin-bottom: 20px;
}

.section-h {
  margin: 0 0 16px;
  font-size: 15px;
  font-weight: 600;
}

.coi-form {
  max-width: 900px;
  margin: 0 auto;

  /*
    问卷 + 底部按钮整体居中
    ★ 两件事必须同时做，缺一则居中失效：
      1) `flex: 0 0 auto` 让控件列收缩到内容宽。EP 默认给 .el-form-item__content
         设 `flex: 1`，会撑满剩余宽度 ⇒ 「标签+控件」这一组恒占满整行，居中无从谈起；
      2) `justify-content: center` 把收缩后的这一组推到行中间。
    行结构（label-position=right）：.el-form-item(flex) = [label-wrap][content]
  */
  :deep(.el-form-item) {
    justify-content: center;
  }

  :deep(.el-form-item__content) {
    flex: 0 0 auto;
  }

  :deep(.el-form-item__label) {
    color: var(--mju-text-secondary);
  }
}

.switch-hint {
  margin-left: 12px;
  font-size: 12px;
  color: var(--mju-text-muted);
}

/*
  底部动作行：按钮一行居中，原因提示换行到第二行居中
  ★ 不能靠 `flex-basis: 100%` 把 span 挤下去 —— 上面给 content 设了 `flex: 0 0 auto`
    （收缩到内容宽），百分比基准会变成 content 自身的 max-content（= 按钮+提示并排的宽度），
    于是「正好放得下」，提示仍留在第一行。故此处改成**确定宽度**：
    ① `.action-row` 的 content 占满整行（已知宽度，百分比才有意义）；
    ② `.block-hint` basis 100% ⇒ 必然换行；两行各自居中，共用同一中轴。
*/
.action-row {
  margin-top: 8px;
  margin-bottom: 0;

  :deep(.el-form-item__content) {
    flex: 0 0 100%;
    justify-content: center;
  }
}

.action-row .block-hint {
  margin: 6px 0 0;
  flex-basis: 100%;
  text-align: center;
}

.block-hint {
  margin-left: 12px;
  font-size: 12px;
  color: #f53f3f;

  /* 「还没提交」是待办不是错误，用灰字；锁定/命中/回避才用红字 */
  &.hint-pending {
    color: var(--mju-text-muted);
  }
}
</style>
