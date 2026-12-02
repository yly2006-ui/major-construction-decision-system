<!--
  我的专业填报（对应 v2 MVP `prof/MyMajor.vue`，专业负责人视角 · F 00）

  ★ 本页是**专业负责人（major_leader / roleKey 103）的落地页** —— 见
    `utils/roleMenu.js#ROLE_LANDING.major`（也是 `ROLE_MENU.major` 的首项），
    由 `permission.js` 的导航守卫在「回首页」时改跳过来。登录后第一眼就是它，
    所以它必须是能用的工作台，不能是空壳。

  ★ 取数链（入口 → 双闸 → 册子）：
      myBatches()                              // 账号绑定的专业 + 未归档的批次（后端粗筛）
        → applyWorkbenchGate()                 // ★ 前端准入双闸：填报期 且 本专业在参评范围内
        → mySubmission(batchId)                // 懒生成并取回册子（**只对通过双闸的批次调用**）
        → openSubmissionDetail(submissionId)   // sztb:submission:query → R<SubmissionDetailVo>，取 res.data
            一次拿到：册子头 + 四图一表 + 进度 + 预检报告 + 运行时阈值
        → （仅 rejected）listSubmissionLog()   // 同上权限 —— 取学院驳回理由

  ★★ 闸门为什么要放前端：后端 `myBatches` 只按「绑定专业 + 未归档」派活，既不看参评范围、
     也不看批次阶段 → 筹备期批次一打开工作台就被 `/my/{batchId}` 懒生成空册子、四张图卡片
     全亮「待办」，看起来像教务处派了活。改由本页在**调 `/my/{batchId}` 之前**先过滤。
     ⚠ 闸门取数用了两个**不在专业负责人授权集内**的接口（`batchMajor/list`、
     `user-role/bindings`）—— 当前 dev 把 `sztb.security.permission-enabled` 关掉了
     （`application.yml:163`）才调得通；一旦打开方法级鉴权，它们会 403，
     此时 `applyWorkbenchGate()` 按「取数失败一律放行」降级为只留阶段闸，页面不会坏。

  ★★ 为什么不走「先列批次，再 /submission/my/{batchId}」：
      `sztb:batch:list`（菜单 2265）实测**只授给 school_leader / college_admin / academic**，
      专业负责人没有（2026-09-27 查 sys_menu × sys_role_menu）→ 那条路第一步就 403。
      而 `sztb:submission:list` 本身就在他的授权集里，且服务层（FillPermissionSupport）
      已按 `sys_user_ext.major_id` 行级收窄到本专业，所以直接列册子既够用又不多要权限。

  ★★ 也不用 `output/dashboard/current-batch` 取批次名：
      `sztb:dashboard:query` 只授给 100 / 101 / 107，专业负责人调它必 403，
      且返回的是 HTTP 200 + body `{"code":403}` 的**隐性失败**，会被 catch 静默吞掉
      → 页头的批次名永远空。批次名 / 学年名直接从册子自己带出来
      （`SubmissionVo.batchName` / `yearName`，服务层已回填），一次请求都不用多发。

  ★ 阈值一律不硬编码：证据家数下限、样本企业下限、来源类别数下限、低星提醒档位
    全部来自 `detail.params`（FillRuntimeParamVo，服务端下发）。未下发时显示 «—»，
    不用本地常量兜底 —— 写死会出现「同一条规则两个答案」。
    唯一的例外是「至少挂 2 条链」：那是规则常量，不在运行时参数里（上限已取消，2026-10-12）。

  ★ 本页是**只读总览 + 提交闸口**：四图一表的实际编辑在各子页（产业图 / 岗位图 / 能力表）。
-->
<template>
  <div class="app-container" v-loading="loading">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">我的专业填报{{ majorName ? ' · ' + majorName : '' }}</h2>
        <!-- 批次切换：多批次同时开放填报时才出现（单批次不占位） -->
        <div v-if="batches.length > 1" class="batch-switch">
          <span class="batch-switch__label">填报批次</span>
          <el-select v-model="currentBatchId" size="small" style="width: 260px" @change="openBatch">
            <el-option v-for="b in batches" :key="b.batchId" :label="batchOptionLabel(b)" :value="b.batchId" />
          </el-select>
        </div>
      </div>
      <p class="mju-head-sub">
        <template v-if="submission">
          {{ submission.batchName || '—' }}
          <template v-if="submission.yearName"> · {{ submission.yearName }}</template>
          · 负责人 {{ submission.ownerName || userStore.nickName || userStore.name || '—' }}
        </template>
        <template v-else-if="currentBatch">当前批次：{{ currentBatch.batchName || currentBatch.batchCode || '—' }}</template>
        <template v-else>四图一表填报工作台</template>
      </p>
    </div>

    <el-alert v-if="loadError" type="error" :closable="false" show-icon class="tip">
      <template #title>{{ loadError }}</template>
    </el-alert>

    <!-- 路由带的专业与册子归属不一致：明确告知，避免把「我的册子」当成「这个专业的册子」 -->
    <el-alert v-if="majorMismatch" type="warning" :closable="false" show-icon class="tip">
      <template #title>
        页面地址指定的是专业 #{{ routeMajorId }}，而你名下的册子属于专业 #{{ submission.majorId }}（{{
          submission.majorName || '—'
        }}）
      </template>
    </el-alert>

    <!-- 册子状态条 -->
    <div v-if="submission" class="page-card sub-card">
      <div class="sub-row">
        <el-tag :type="statusTagType" effect="dark">{{ statusLabel }}</el-tag>
        <span class="sub-code">{{ submission.submissionCode || '—' }}</span>
        <span v-if="submission.batchName" class="sub-meta">批次：{{ submission.batchName }}</span>
        <span v-if="submission.collegeName" class="sub-meta">学院：{{ submission.collegeName }}</span>
        <span class="sub-meta" :class="editable ? 'is-ok' : 'is-mute'">
          {{ editable ? '当前可编辑' : '当前只读' }}
        </span>
        <!-- 填报完成后的四图一表入口（只读渲染，任何册子状态都可看） -->
        <el-button type="primary" link class="sub-chart-link" @click="goTab('charts')">
          查看四图一表 →
        </el-button>
      </div>

      <div class="flow-row">
        <template v-for="(st, i) in FLOW" :key="st">
          <div class="flow-step" :class="{ 'is-on': i <= flowIndex, 'is-cur': i === flowIndex }">
            <span class="flow-dot">{{ i + 1 }}</span>
            <span class="flow-label">{{ FLOW_LABEL[st] }}</span>
          </div>
          <span v-if="i < FLOW.length - 1" class="flow-bar" :class="{ 'is-on': i < flowIndex }"></span>
        </template>
      </div>

      <div v-if="timeLine.length" class="sub-row sub-row--time">
        <span v-for="t in timeLine" :key="t.k" class="sub-meta">{{ t.k }}：{{ t.v }}</span>
      </div>
    </div>

    <!-- 学院驳回提醒（理由取自流转留痕，不臆造） -->
    <el-alert v-if="isRejected" type="error" :closable="false" show-icon class="tip">
      <template #title>
        学院已驳回<template v-if="submission.rejectCount">（第 {{ submission.rejectCount }} 次）</template>，
        内容已回到可编辑状态，请修改后重新提交。
      </template>
      <p v-if="rejectReason" class="reject-line">
        驳回理由：<strong>{{ rejectReason }}</strong>
        <template v-if="rejectFieldPath">（定位：{{ rejectFieldPath }}）</template>
      </p>
      <p v-else class="reject-line">未取到驳回理由。</p>
    </el-alert>

    <!-- 无册子：空态分三种成因，提示语不同（都是「引导」而非报错） -->
    <div v-if="!loading && !submission && !loadError" class="page-card">
      <empty-state v-if="!batches.length" :text="emptyGate.text" :sub="emptyGate.sub" />
      <empty-state v-else text="本批次还没有你的填报册子" sub="册子在首次打开填报时自动生成。点击下方按钮创建并进入填报。">
        <el-button type="primary" :loading="loading" @click="openBatch(currentBatchId)">
          创建并进入填报
        </el-button>
      </empty-state>
    </div>

    <template v-if="submission">
      <el-alert v-if="!editable" type="info" :closable="false" show-icon class="tip">
        <template #title>{{ readOnlyReason }}</template>
      </el-alert>

      <!-- 步骤入口卡片 -->
      <div class="step-grid">
        <div v-for="(card, idx) in stepCards" :key="card.key" class="step-card" :class="card.cls">
          <div class="step-accent"></div>
          <div class="step-body">
            <div class="step-state">
              <span class="state-dot"></span>
              <span class="state-text">{{ progressKnown ? (card.done ? '已完成' : '待办') : '—' }}</span>
            </div>
            <span class="step-idx">{{ String(idx + 1).padStart(2, '0') }}</span>
            <span class="step-label">{{ card.title }}</span>
            <p class="step-desc">{{ card.desc }}</p>
            <div class="step-action">
              <!-- ★ 步骤集合由服务端下发（实测 4 步，第 4 步 key = `review`「预检提交」）。
                   四步都有落地页，统一走 goTab()；goTab 内部**先判空参数再拼路径** ——
                   直接拼 `/profile/${id}/${key}` 在 id 为空时会得到 `/profile//review`，
                   空段匹配不上 `:majorId`，整条落 catch-all 静默 404。 -->
              <el-button v-if="card.action === 'nav'" type="primary" link @click="goTab(card.key)">
                {{ card.cta }} →
              </el-button>
              <span v-else class="step-none">—</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 预检报告（detail 里带的是缓存结论；点「重新预检」会现跑一次） -->
      <div v-if="blocks.length || warns.length" class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon>
              <WarningFilled />
            </el-icon></span>
          <h3 class="card-title">提交预检</h3>
          <div class="card-head-extra">
            <el-tag :type="checkReport.passed ? 'success' : 'danger'" size="small">
              {{ checkReport.passed ? '硬校验通过' : '硬校验未通过' }}
            </el-tag>
          </div>
        </div>

        <div v-if="blocks.length" class="chk-group">
          <div class="chk-grp-title is-block">阻断项（{{ blocks.length }}）—— 不补齐不能提交</div>
          <ul class="chk-list">
            <li v-for="(it, i) in blocks" :key="'b' + i">
              <el-tag type="danger" size="small">阻断</el-tag>
              <span class="chk-msg">{{ it.message }}</span>
              <span v-if="it.target" class="chk-target">{{ it.target }}</span>
            </li>
          </ul>
        </div>

        <div v-if="warns.length" class="chk-group">
          <div class="chk-grp-title is-warn">提醒项（{{ warns.length }}）—— 不阻断提交</div>
          <ul class="chk-list">
            <li v-for="(it, i) in warns" :key="'w' + i">
              <el-tag type="warning" size="small">提醒</el-tag>
              <span class="chk-msg">{{ it.message }}</span>
              <span v-if="it.target" class="chk-target">{{ it.target }}</span>
            </li>
          </ul>
        </div>
      </div>

      <!-- 产业图 / 岗位图摘要已撤下（2026-11-02）：两张图改表格填报后，
           这里的老表摘要恒为 0，只会显示「尚未挂接产业链 / 尚未填写岗位信息」，
           与真实填报进度对不上。入口保留在步骤卡与预检页的「去填报」。 -->

      <!-- 能力表摘要（五维锚点档位 1~5，不折算成百分比） -->
      <div class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon>
              <Aim />
            </el-icon></span>
          <h3 class="card-title">能力表</h3>
          <div class="card-head-extra">
            <el-button type="primary" link @click="goTab('capability')">{{ editable ? '去填报' : '查看' }} →</el-button>
          </div>
        </div>

        <div v-if="abilities.length" class="cap-list">
          <div v-for="a in abilities" :key="a.dimCode || a.id" class="cap-row">
            <span class="cap-name">{{ a.dimLabel || dictLabel('eval_ability_dim', a.dimCode) || a.dimCode || '—'
              }}</span>
            <el-tag v-if="a.anchorLevel != null" size="small" type="primary">第 {{ a.anchorLevel }} 档 / 5</el-tag>
            <el-tag v-else size="small" type="info">未自评</el-tag>
            <el-tooltip v-if="a.sysTipFlag === '1'" :content="a.sysTipText || '档位低于提醒线'" placement="top">
              <el-icon class="cap-tip">
                <WarningFilled />
              </el-icon>
            </el-tooltip>
            <span v-if="a.confirmFlag === '1'" class="cap-ok">已确认诊断</span>
          </div>
        </div>
        <empty-state v-else text="尚未填写能力自评" sub="五维（师资 / 课程 / 实训 / 企业合作 / 成本）锚点档位自评" />
      </div>

      <!-- 常驻底部提交栏 -->
      <div class="submit-bar">
        <div class="sb-left">
          <span class="sb-label">申报进度</span>
          <!-- 进度没取到就不画进度条：0% 的红/蓝条会被读成「一点没填」，那是臆造 -->
          <template v-if="progressKnown">
            <el-progress :percentage="pctForBar" :stroke-width="8" :show-text="false"
              style="width: 200px; margin: 0 12px" />
            <span class="sb-count">
              已完成 {{ doneCount }}/{{ stepCards.length }} 步 ·
              {{ progress.percent != null ? progress.percent + '%' : '—' }}
            </span>
          </template>
          <span v-else class="sb-count">进度不可用（无册子查询权限或接口异常）</span>
        </div>
        <div class="sb-right">
          <el-button :icon="Refresh" :loading="checking" :disabled="!canCheck" @click="runCheck">
            预检
          </el-button>
          <!-- 只读态优先：文案与是否可提交一致，不给「提交申报」的错觉 -->
          <el-button v-if="!editable" type="primary" disabled>已锁定</el-button>
          <el-tooltip v-else-if="blocks.length" content="存在阻断项，补齐后才能提交" placement="top">
            <span><el-button type="primary" disabled>提交申报</el-button></span>
          </el-tooltip>
          <el-button v-else type="primary" :loading="submitting" :disabled="!canSubmit" @click="onSubmit">
            提交申报
          </el-button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup name="ProfMyMajor">
import { computed, getCurrentInstance, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Aim, Refresh, WarningFilled } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import EmptyState from '@/components/Mju/EmptyState.vue'
import { formatDateTime } from '@/utils/mju'
import { visibleCheckItems } from '@/utils/fillCheck'
import { useSztbDict } from '@/utils/sztbDict'
import {
  checkSubmission,
  listSubmission,
  listSubmissionLog,
  myBatches,
  mySubmission,
  openSubmissionDetail,
  submitSubmission
} from '@/api/sztb/fill/submission'
/* 工作台准入双闸的取数依赖：见下方 applyWorkbenchGate() */
import { listBatchMajor } from '@/api/sztb/batch/batchMajor'
/* 「本专业」解析已抽到 utils：画像总览页（views/major/portrait.vue）复用同一份，避免口径漂移 */
import { resolveMyMajorId } from '@/utils/myMajor'
/* 可编辑判定只认服务端下发（SubmissionDetailVo#editable）—— 见该文件头部的口径说明 */
import { createEditState } from '@/utils/submissionEditable'
import { atlasLocation, isAtlasTab } from '@/views/major/atlas/atlasRoute'

/** 册子状态机的四个主态（rejected 是可编辑的旁支，不进这条链） */
const FLOW = ['draft', 'college_audit', 'locked', 'snapshot']
/** ★ 文案以字典 eval_submission_status 的 dict_label 为准：college_audit = 「学院审核中」 */
const FLOW_LABEL = {
  draft: '草稿',
  college_audit: '学院审核中',
  locked: '已锁定',
  snapshot: '已快照'
}
/** 实际状态 → 主链下标（submitted 视作已进入学院初审；rejected 退回草稿步） */
const STATUS_TO_FLOW = { draft: 0, rejected: 0, submitted: 1, college_audit: 1, locked: 2, snapshot: 3 }

/** 进度接口不可用时的兜底步骤（服务端 steps 优先，前端只做排列） */
const STEP_FALLBACK = [
  { key: 'industry', title: '产业图' },
  { key: 'post', title: '岗位图' },
  { key: 'capability', title: '能力表' },
  { key: 'review', title: '预检提交' }
]

const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()

/**
 * eval_school_position —— 两用：取切入位置的标签配色（dictTag）+ 中文兜底（dictLabel）
 * eval_post_edu_req / eval_ability_dim —— 只用于中文兜底（见 dictLabel 的说明）
 */
const {
  eval_submission_status,
  eval_school_position,
  eval_post_edu_req,
  eval_ability_dim
} = useSztbDict(
  'eval_submission_status',
  'eval_school_position',
  'eval_post_edu_req',
  'eval_ability_dim'
)

const loading = ref(true)
const loadError = ref('')

/** 我可填报的批次（SubmissionBatchVo[]，按 batchId 倒序） */
const batches = ref([])
/** 批次列表为空的成因（'' | 'stage' | 'scope' | 'no-major'）—— 见 applyWorkbenchGate */
const gateReason = ref('')
/** 接口给的原话（未绑定专业时后端的中文 msg），用于空态直接展示 */
const gateMessage = ref('')
/** 当前打开的批次ID —— /my/{batchId} 的入参 */
const currentBatchId = ref(null)

const submissionId = ref(null)
const submission = ref(null)
const progress = ref(null)
const checkReport = ref(null)
const params = ref(null)
const logs = ref([])

const abilities = ref([])

const checking = ref(false)
const submitting = ref(false)

/* ---------------- 派生 ---------------- */

const routeMajorId = computed(() => {
  const p = route.params.majorId
  const q = route.query.majorId
  return p ? String(p) : q ? String(q) : ''
})
/** 本页实际操作的册子所属专业（无参进入时由册子回填） */
const effectiveMajorId = computed(() => routeMajorId.value || (submission.value?.majorId != null ? String(submission.value.majorId) : ''))
const majorName = computed(() => submission.value?.majorName || '')
const majorMismatch = computed(
  () =>
    !!routeMajorId.value &&
    submission.value?.majorId != null &&
    String(submission.value.majorId) !== String(routeMajorId.value)
)

function hasPerm(code) {
  const list = userStore.permissions || []
  return list.includes('*:*:*') || list.includes(code)
}
const canCheck = computed(() => hasPerm('sztb:submission:query'))
const canSubmit = computed(() => hasPerm('sztb:submission:submit'))

/**
 * 可编辑判定 —— ★★ **只认服务端**
 *
 * 后端 `SubmissionDetailVo#editable` 已把「行级归属 → 批次阶段 → 册子状态」三道合一下发，
 * 详见 `utils/submissionEditable.js`。前端**不得**再按 `submission.status` 自算一遍：
 * 工作台与专业画像的四图子页是两个入口，各算一遍必然漂移 —— 实锤 2026-10-08/09，
 * 批次推进到快照时工作台判「没有可填批次」、产业图判「可编辑」并能落库，同一份册子两个答案。
 * 旧口径（仅 status ∈ draft/rejected）在上面的注释里留档：BR-FILL-05「提交即锁」只覆盖
 * 状态那一维，阶段那一维（评审期起一律拒写，边界见 `SubmissionServiceImpl#stageEditableError`）
 * 前端无从得知，故必须由服务端下发。
 */
const { editable: serverEditable, editableError, applyDetail: applyEditState, reset: resetEditState } =
  createEditState()
const editable = computed(() => serverEditable.value === true)
/**
 * 只读原因：优先用后端的 `editableError`（阶段类原因**只有后端知道**，
 * 如「批次已进入评审及之后阶段（当前阶段：verdict）……」）；
 * 取不到时才退回本地句子（详情接口不可用的降级态）。
 */
const readOnlyReason = computed(
  () =>
    editableError.value ||
    `册子状态为「${statusLabel.value}」，内容已锁定只读。需修改请联系学院驳回或教务处解锁。`
)

/**
 * 空态文案：按「为什么一个批次都没有」分成三档，各给一条**能执行**的下一步
 * （原先是「没批次 / 有批次没册子」两档，把「未绑定专业」「不在参评范围」「不在填报阶段」
 * 三种完全不同的处置方式混成同一句，用户看了不知道该找谁。）
 */
const emptyGate = computed(() => {
  if (gateReason.value === 'no-major') {
    return {
      text: '当前账号未绑定专业',
      sub:
        gateMessage.value ||
        '系统无法定位你名下的专业，因而列不出可填报批次。请由教务处为你的账号绑定归属专业后再试。'
    }
  }
  if (gateReason.value === 'scope') {
    return {
      text: '当前没有需要你填报的批次',
      sub:
        '批次已在填报期内，但你的专业未纳入本批次参评范围（eval_batch_major.in_scope_flag=1）。如有疑问请联系教务处核对本批次的圈定范围。'
    }
  }
  if (gateReason.value === 'stage') {
    return {
      text: '当前没有需要你填报的批次',
      sub:
        '你名下的批次尚未进入填报期，或填报期已结束。'
    }
  }
  return {
    text: '当前没有需要你填报的批次',
    sub:
      '批次由教务处发起，需同时满足「批次处于填报期或快照定格」且「你的专业在本批次参评范围内」才会出现在这里。若确认批次已在填报中，请联系教务处确认是否已圈定你的专业。'
  }
})
const isRejected = computed(() => submission.value?.status === 'rejected')

function statusItem() {
  return (eval_submission_status.value || []).find((i) => String(i.value) === String(submission.value?.status)) || null
}
const statusLabel = computed(() => submission.value?.statusLabel || statusItem()?.label || submission.value?.status || '—')
const statusTagType = computed(() => statusItem()?.elTagType || 'info')

const flowIndex = computed(() => {
  const i = STATUS_TO_FLOW[submission.value?.status]
  return i === undefined ? 0 : i
})

const timeLine = computed(() => {
  const s = submission.value
  if (!s) return []
  const out = []
  const first = s.submitTime ? formatDateTime(s.submitTime) : ''
  const last = s.lastSubmitTime ? formatDateTime(s.lastSubmitTime) : ''
  if (first) out.push({ k: '首次提交', v: first })
  if (last && last !== first) out.push({ k: '最近提交', v: last })
  if (s.lockTime) out.push({ k: '锁定时间', v: formatDateTime(s.lockTime) })
  if (s.contentVersion != null) out.push({ k: '内容版本', v: 'v' + s.contentVersion })
  return out
})

/** 进度是否真的取到了（没取到就不猜「待办」，显示 «—»） */
const progressKnown = computed(() => !!progress.value)

/** 当前选中的批次记录（SubmissionBatchVo） */
const currentBatch = computed(
  () => batches.value.find((b) => String(b.batchId) === String(currentBatchId.value)) || null
)

/** 批次下拉的展示文案：批次名（批次号）· 阶段 */
function batchOptionLabel(b) {
  const name = b.batchName || b.batchCode || '批次 #' + b.batchId
  const code = b.batchName && b.batchCode ? '（' + b.batchCode + '）' : ''
  const stage = batchStageLabel(b.stage)
  return name + code + (stage ? ' · ' + stage : '')
}

/** 批次阶段中文（字典 eval_batch_stage 未拉取时的兜底文案，仅用于下拉展示） */
function batchStageLabel(stage) {
  const map = {
    prepare: '筹备',
    filling: '填报期',
    snapshot: '快照定格',
    reviewing: '评审期',
    verdict: '审定',
    list_lock: '清单锁定',
    archived: '归档'
  }
  return map[stage] || stage || ''
}

const doneMap = computed(() => {
  const p = progress.value
  const m = {}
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

/**
 * 有独立路由的步骤（含第 4 步 `review`「预检提交」→ `/profile/:majorId/review`）。
 * 服务端下发的 steps 实测有 4 个 key，全部有落地页；认不出的 key 不生成跳转动作。
 */
const NAV_TABS = ['industry', 'post', 'capability', 'review']

/**
 * 步骤卡的动作文案。
 *
 * ★★ 判据是**这一步本身填没填**（`progress.steps[].done`），**不是册子锁没锁**。
 *    早先按 `editable` 判，导致「已快照但一步没填」时四张卡全写「查看」——
 *    明明还没填过，却给了个只读的字眼，让人以为进不去；而点下去本来就是进填报页。
 *    现在：未完成一律给动作文案（`进入填报` / `去提交预检`），点了进对应子页；
 *    子页自己按 BR-FILL-05 决定能不能写（不可写时它会显示「已锁定只读」提示），
 *    入口文案不替子页做这个判断。
 * ★ 已完成：可编辑时仍给动作文案（还能进去改），已锁定才是「查看」。
 */
function ctaOf(key, done) {
  const isReview = key === 'review'
  if (!done) return isReview ? '去提交预检' : '进入填报'
  if (editable.value) return isReview ? '去提交预检' : '进入填报'
  return isReview ? '查看预检' : '查看'
}

const stepCards = computed(() => {
  const steps = progress.value?.steps?.length ? progress.value.steps : STEP_FALLBACK
  return steps.map((s) => {
    const done = !!doneMap.value[s.key]
    const title = s.title || (STEP_FALLBACK.find((f) => f.key === s.key) || {}).title || s.key
    const nav = NAV_TABS.includes(s.key)
    return {
      key: s.key,
      title,
      done,
      desc: stepDesc(s.key),
      // 'nav' = 有落地页；'' = 认不出的 key，不给动作（不臆造跳转）
      action: nav ? 'nav' : '',
      cta: nav ? ctaOf(s.key, done) : '',
      cls: progressKnown.value ? (done ? 'is-done' : 'is-todo') : ''
    }
  })
})

const doneCount = computed(() => stepCards.value.filter((c) => c.done).length)
const pctForBar = computed(() => {
  const p = progress.value?.percent
  return typeof p === 'number' ? Math.max(0, Math.min(100, p)) : 0
})

/** ★ 产业图 / 岗位图已改表格填报，老表口径的降级提醒不再展示（见 utils/fillCheck.js） */
const blocks = computed(() => visibleCheckItems(checkReport.value?.blocks))
const warns = computed(() => visibleCheckItems(checkReport.value?.warns))

const rejectLog = computed(() => {
  const arr = logs.value || []
  for (let i = arr.length - 1; i >= 0; i--) {
    if (arr[i].action === 'college_reject') return arr[i]
  }
  return null
})
const rejectReason = computed(() => rejectLog.value?.reason || '')
const rejectFieldPath = computed(() => rejectLog.value?.fieldPath || '')

/* ---------------- 展示辅助 ---------------- */

/** 阈值占位：未下发显示 «—»，绝不用本地常量兜底 */
function thr(v) {
  return v === null || v === undefined || v === '' ? '—' : v
}

function stepDesc(key) {
  const p = params.value || {}
  if (key === 'industry') {
    // 2026-11-02：甲方取消「≥2 条链 / 每条链 ≥3 家证据企业 / 含龙头」的口径，
    // 卡片文案不再摆阈值（后端也不再据此卡完成），只说明这一步要做什么。
    return '逐行填写产业链：典型企业、核心岗位、工作任务等，每格可填多条'
  }
  if (key === 'post') {
    // 同产业图：不再摆「每岗样本企业 ≥N 家 / 来源 ≥M 类」的阈值，只说填什么
    return '按上游 / 中游 / 下游三段填写岗位、典型企业与课程链，每格可填多条'
  }
  if (key === 'capability') {
    return `师资 / 课程 / 实训 / 企业合作 / 成本 五维自评（档位低于 ${thr(p.tipBelowStar)} 触发软提醒）`
  }
  if (key === 'review') {
    return '运行全量硬校验，通过后提交学院初审（提交即锁）'
  }
  return ''
}

/** 本页用到的字典 → 各自的响应式引用（免得在模板里写字符串 switch） */
const DICT_REF = {
  eval_school_position,
  eval_post_edu_req,
  eval_ability_dim
}

/** 字典接口不可用时的兜底标签（不臆造：只列库里确有的项；缺项仍回落到原始码） */
const LABEL_FALLBACK = {
  eval_school_position: {
    product_design: '产品设计',
    intelligent_mfg: '智能制造',
    industrial_ctrl: '工业控制',
    industrial_software: '工业软件',
    digital_ops: '数字化运营',
    tech_service: '技术服务与人才培训'
  },
  eval_post_edu_req: {
    high_school: '高中及以下',
    college: '专科',
    bachelor: '本科',
    master: '硕士',
    doctor: '博士'
  },
  eval_ability_dim: {
    faculty: '师资队伍',
    course: '课程体系',
    training: '实训条件',
    enterprise: '企业合作',
    cost: '办学成本'
  }
}

/**
 * 字典中文标签 —— 调用处一律写成 `row.xxxLabel || dictLabel(类型, 码) || 码`，
 * 保持「服务端下发字段优先」，后端补齐后这里的兜底自动失效、不需要回头删代码。
 *
 * ★★ 为什么前端要兜底（2026-09-30 探针实测）：
 *   `/sztb/fill/submission/detail/{id}` 这个**聚合接口在服务层漏了三个字典 label 的回填**。
 *   同一批数据，单资源接口有值、聚合接口是 null：
 *     industryMap/list → schoolPositionLabel="智能制造"  ／ detail 同字段 = null
 *     postMap/list     → eduReqLabel="本科"              ／ detail 同字段 = null
 *     abilitySelf/list → dimLabel="师资队伍"              ／ detail 同字段 = null
 *   于是本页（工作台摘要）直接把英文码甩给用户：intelligent_mfg / bachelor / faculty。
 *   根因在后端 `SubmissionServiceImpl`：`toIndustryMapVos` / `toPostMapVos` 与
 *   `vo.setAbilities(...)` 各自复刻了一套精简转换，只填主数据名、没调字典回填
 *   （对照 `IndustryMapServiceImpl.fillChainLabels` / `PostMapServiceImpl` 的
 *   `setEduReqLabel` / `AbilitySelfServiceImpl.toVos` 的 `setDimLabel`，那三处都有）。
 */
function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return ''
  const ref = DICT_REF[type]
  const items = (ref && ref.value) || []
  const hit = items.find((i) => String(i.value) === String(value))
  if (hit && hit.label) return hit.label
  return (LABEL_FALLBACK[type] || {})[value] || ''
}

function dictTag(type, value) {
  const ref = DICT_REF[type]
  const items = (ref && ref.value) || []
  const hit = items.find((i) => String(i.value) === String(value))
  return hit && hit.elTagType ? hit.elTagType : 'info'
}

/* ---------------- 跳转 ---------------- */

/**
 * 五张子页都有两套路由：带参 `/profile/:majorId/x` 与无参 Legacy `/profile/x`。
 * ★ 空参数会拼出 `/profile//x`，空段匹配不上 `:majorId`（`[^/]+?`）→ 整条落 catch-all 404。
 *   所以必须先判空再拼。
 *
 * ★ 2026-10-09：带上**批次上下文** `query.submissionId`。
 *   子页原先只拿到 majorId，只能自己从「该专业全部学年的册子」里挑一份 ——
 *   挑出来常常不是工作台正在打开的这一份（实测：工作台显示 917，进填报表却是 918，
 *   学年切换器停在往届时甚至会挑到被驳回的老批次 907）。带上 id 后子页优先认它。
 *
 * ★ 2026-11-01：产业图 / 岗位图**已迁出** `/profile/*`，改走独立的表格填报页
 *   `/atlas/industry`、`/atlas/post`（后端 `fill_chart_sheet`，按「册子 × 图」整表存）。
 *   迁移后这两张图与旧填报表是两套存储，跳转时必须把**当前册子**带过去 ——
 *   否则目标页会按「该专业最近一份册子」自己重挑，多批次时经常挑错那一份。
 *   另外三张（能力表 / 提交预检）仍在 `/profile/:majorId/*`，走下面的原逻辑。
 */
function goTab(tab) {
  const id = effectiveMajorId.value
  const sid = submissionId.value

  if (isAtlasTab(tab)) {
    router.push(atlasLocation(tab, { majorId: id, submissionId: sid }))
    return
  }

  const query = sid ? { submissionId: sid } : {}
  router.push(id ? { path: `/profile/${id}/${tab}`, query } : { path: `/profile/${tab}`, query })
}

/* ---------------- 加载 ---------------- */

/**
 * 多册子时选哪一份：**批次号最大的一份**
 *
 * ★ 2026-10-09 与四图子页口径**归一**：原先这里是「可编辑优先」，四个子页是
 *   「学年内批次号最大」。两套规则会让**工作台与子页各挑一份**（实测：工作台打开 917，
 *   进填报表却是 918 —— 反过来也一样）。子页那边 2026-09 已因同类理由改过一次
 *   （见 `industry.vue#pickSubmission` 注释里的 913/907 实例），工作台当时漏改。
 *   工作台候选已过双闸（`stage === filling`），不存在「挑到已归档老批次」的风险，
 *   故与子页统一为「批次号最大」，并与服务端 `SubmissionVo#current` 的同阶段裁决同向
 *   （后端：同阶段取批次号最大）。
 * ★ 兼容两种入参形态：
 *   · `myBatches()` 的 SubmissionBatchVo —— 只有 batchId/stage/submissionStatus，
 *     没有 submissionId 的批次代表「册子还没懒生成」（正常态，不是异常）
 *   · `listSubmission()` 的 SubmissionVo —— 带 status / submissionId
 *   两者都用 `batchId` 排序，故同一份实现即可复用。
 */
function pickSubmission(rows) {
  const sorted = rows.slice().sort((a, b) => Number(b.batchId || 0) - Number(a.batchId || 0))
  return sorted[0]
}

/* ---------------- 工作台准入双闸（仅在填报期 + 本专业在参评范围内） ---------------- */

/**
 * 阶段闸：工作台在**填报期与快照定格**两段开放
 *
 * ★ 为什么是 filling 而不是 prepare：筹备期是教务处搭基础档案、圈参评范围的窗口，
 *   四图一表的填报动作发生在填报期。若拿筹备期当条件，批次一进填报期任务就消失。
 * ★★ 为什么 snapshot 也要算「可填」（2026-10-09 由单值 `'filling'` 放宽为集合）：
 *   服务端的编辑边界画在**评审期（reviewing）**而非快照定格，见
 *   `SubmissionServiceImpl#stageEditableError` 的注释 —— 定格是**按册子**发生的，
 *   没定格的专业在快照阶段仍需补填；若把边界提前到 snapshot，漏填的专业会陷入
 *   「不可编辑 → 提交不了 → 初审不了 → 定格不了 → 批次被快照守卫永久卡住」的死结
 *   （实锤：2026-10-08 批次 10 因此被回退两次，理由「部分专业未填写」）。
 *   两处边界必须是同一条，否则又会出现「工作台说没有可填批次、产业图却能进去填」的漂移。
 *   阶段取值见字典 `eval_batch_stage`：prepare → filling → snapshot → reviewing
 *   → verdict → list_lock → archived。
 */
const WORKBENCH_GATE_STAGES = ['filling', 'snapshot']

/**
 * 解析「当前账号绑定的专业ID」—— 参评范围闸的对侧入参，拿不到就没法比对
 *
 * ★ 实现已抽到 `utils/myMajor.js` 并由本页 import：
 *   ① `listSubmission` —— 服务层按 `sys_user_ext.major_id` 行级收窄，任一条册子都带本人
 *      majorId；权限 `sztb:submission:list` 本就在专业负责人授权集内，最稳。
 *   ② `listUserRoleBindings` —— 一份册子都还没有的新账号兜底。
 *      ⚠ 权限 `sztb:userRoleOverview:query` **不在**专业负责人授权集内，当前 dev 关掉了
 *      方法级鉴权（`sztb.security.permission-enabled: false`）才可用 → 失败静默、绝不阻断工作台。
 *   两条路都不通返回 null（调用方跳过范围闸），**不臆造**专业ID。
 *   抽出去的原因是画像总览页（`views/major/portrait.vue`）也要认领本专业，
 *   两处各写一份必然漂移；附带「用户 + 60s」缓存，来回跳页不重复打台账接口。
 */

/**
 * 取某批次「已纳入参评范围」的专业ID集合（`eval_batch_major.in_scope_flag='1'`）
 *
 * ★ 口径与后端 `submission/generate/{batchId}` 批量建册**完全一致**：范围行存在但
 *   `in_scope_flag='0'` 表示「列进范围但本次不评」，不算参评 —— 必须带标志位过滤，
 *   不能只判行是否存在。
 * ★ 必须显式传 `yearId: null`：`listBatchMajor` 声明了 `yearScope: true`，
 *   不传会被注入顶部学年切换器的学年 → 切到别的学年时范围行被整批滤掉，
 *   把「在范围内」误判成「不在范围内」。批次内查询只按 batchId 收窄才对。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise<Set<string>>} 参评专业ID集合（字符串化，便于与后端 Long 比对）
 */
async function selectScopedMajorIds(batchId) {
  const res = await listBatchMajor({
    batchId,
    inScopeFlag: '1',
    yearId: null,
    pageNum: 1,
    pageSize: 999
  })
  return new Set((res.rows || []).map((r) => String(r.majorId)))
}

/**
 * 工作台准入双闸：**缺一不派**，过滤掉「不该出现在专业负责人工作台」的批次
 *
 * ① 阶段闸 —— 批次处于**填报期或快照定格**（`WORKBENCH_GATE_STAGES`，边界与服务端编辑守卫
 *   同一条：评审期起才拒写）；
 * ② 范围闸 —— 本专业在本批次参评范围内（与后端批量建册口径一致）。
 *
 * ★ 为什么闸门放在前端：后端 `myBatches` 只按「账号绑定的专业 + 未归档」派活，
 *   既不看参评范围、也不看阶段，于是筹备期批次／没圈进范围的专业一打开工作台
 *   就会被 `/my/{batchId}` 懒生成一份空册子，四张图卡片随即全亮「待办」——
 *   看上去像教务处派了活，实际没人派过。调用侧（`openBatch`）只在这个白名单里
 *   取批次，绝不拿被滤掉的批次去建册子。
 *
 * ★ 取数失败一律**放行并降级**（宁可少拦，也不要让校验变成新故障点）：
 *   · 解析不出本专业 → 跳过范围闸，只留阶段闸；
 *   · 某批次的参评范围查不到 → 该批次放行。
 *   两者叠加也只会退回「后端原行为」，不会把合法用户堵在门外。
 *
 * @param {Array} list myBatches 原始批次列表
 * @returns {Promise<{list: Array, reason: string}>}
 *   list   通过双闸的批次（原顺序）
 *   reason 空数组的成因，用于空态区分：''（确实没批次）/ 'stage'（阶段闸滤掉）/
 *          'scope'（范围闸滤掉）。**只有区分得开，空态才能给出可执行的下一步**
 *          —— 「没批次」叫人等通知，「不在范围」叫人找教务处核对圈定，
 *          「阶段不对」叫人在填报期/快照阶段再来，三句引导互不通用。
 */
async function applyWorkbenchGate(list) {
  if (!list.length) return { list: [], reason: '' }

  // ① 阶段闸
  const staged = list.filter((b) => WORKBENCH_GATE_STAGES.includes(b.stage))
  if (!staged.length) return { list: [], reason: 'stage' }

  // ② 范围闸
  const myMajorId = await resolveMyMajorId()
  if (myMajorId == null) return { list: staged, reason: '' }
  const mine = String(myMajorId)
  const checked = await Promise.all(
    staged.map(async (b) => {
      try {
        const scoped = await selectScopedMajorIds(b.batchId)
        return scoped.has(mine) ? b : null
      } catch (e) {
        return b
      }
    })
  )
  const kept = checked.filter(Boolean)
  return { list: kept, reason: kept.length ? '' : 'scope' }
}

/**
 * 载入「我能填的批次」—— 专业负责人工作台的**入口**
 *
 * ★★ 为什么改用 `/myBatches` 而不是只靠 `listSubmission`：
 *   册子是**打开工作台时才懒生成**的，所以「一份册子都没有」的新专业负责人
 *   在 `listSubmission` 里看不到任何行，页面只会显示空态，**永远进不去填报**——
 *   而 `/my/{batchId}` 恰恰需要 batchId，他却没有批次列表权限（无 `sztb:batch:list`）、
 *   没有驾驶舱权限（无 `sztb:dashboard:query`）、菜单里也没有批次页 → 死循环。
 *   `myBatches` 就是为了打破这个循环而加的：它按账号绑定的专业列出批次，
 *   册子为空也照常返回，前端据此引导用户进入填报。
 *
 * ★★ 准入双闸（填报期/快照定格 + 本专业在参评范围内）由 **`applyWorkbenchGate()` 在前端施加**：
 *   后端 `myBatches` 只做「绑定专业 + 未归档」的粗筛，不认阶段也不认参评范围。
 *   ★ 空数组是正常态（还没派活），不是错误。
 *
 * ★ 返回的 submissionStatusLabel 是服务端按字典翻译好的，可直接展示。
 *
 * @returns {Promise<{list: Array, reason: string, message: string}>} 见 applyWorkbenchGate；
 *   接口失败（典型：账号未绑定专业）时 `reason='no-major'`，`message` 带后端原话。
 */
async function loadMyBatches() {
  try {
    const res = await myBatches()
    const list = Array.isArray(res.data) ? res.data : []
    return await applyWorkbenchGate(list)
  } catch (e) {
    // 账号未绑定专业时后端返回业务错误（中文 msg：「查询失败，当前账号未绑定专业……」）。
    // ★ 这句原话是**最准的**成因说明，直接透到空态里，不再自己编一句近似的。
    return { list: [], reason: 'no-major', message: e?.message || '' }
  }
}

async function loadDetail(id) {
  try {
    const res = await openSubmissionDetail(id)
    const d = res.data || {}
    // ★ 可编辑判定由服务端唯一下发（SubmissionDetailVo#editable / #editableError）
    applyEditState(d)
    if (d.submission) {
      submission.value = Object.assign({}, submission.value, d.submission)
      progress.value = d.submission.progress || null
    }
    abilities.value = d.abilities || []
    checkReport.value = d.checkReport || null
    params.value = d.params || null
  } catch (e) {
    // 无 sztb:submission:query 的角色（院长 / 校领导）拿不到正文：册子头照常展示，正文降级为空态
    progress.value = null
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

async function init() {
  loading.value = true
  loadError.value = ''
  submissionId.value = null
  submission.value = null
  progress.value = null
  checkReport.value = null
  params.value = null
  logs.value = []
  abilities.value = []
  batches.value = []
  gateReason.value = ''
  gateMessage.value = ''
  // 可编辑判定清空 → 未知态按只读渲染，等详情回来再定（switch 批次时不留上一份的结论）
  resetEditState()
  try {
    // ① 先取「我能填的批次」—— 这是专业负责人拿 batchId 的唯一途径。
    //    册子没生成也照常返回（submissionId 为空），所以「新专业负责人」也能进来。
    const gate = await loadMyBatches()
    batches.value = gate.list
    gateReason.value = gate.reason || ''
    gateMessage.value = gate.message || ''
    if (!gate.list.length) return

    // ② 选批次：默认取批次号最大的一条（pickSubmission 按 batchId 倒序，与四图子页同规则）
    const picked = pickSubmission(gate.list)
    currentBatchId.value = picked.batchId

    // ③ 打开工作台：/my/{batchId} 会**懒生成**册子（不存在就建一条 draft 落库），
    //    拿到册子后再统一走详情加载。
    await openBatch(picked.batchId)
  } catch (e) {
    loadError.value = e?.message || '填报数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

/**
 * 打开指定批次的工作台
 *
 * ★ **准入双闸的落点**：这是全页**唯一会创建册子**的地方（`/my/{batchId}` 懒生成），
 *   所以进来先核对 batchId 是否在 `batches`（已过双闸的白名单）里 ——
 *   被双闸滤掉的批次一律不建册子，只提示并返回。
 * ★ `/my/{batchId}` 幂等：重复调用不会产生第二份册子（uk_sub_batch_major 兜底）。
 * ★ 它只回册子头（SubmissionVo）；四图一表正文要再调 detail 才有，
 *   所以这里拿到册子后接着 loadDetail。
 * ★ 失败（如账号不是该专业负责人、该专业不在其学院范围内）时给出可读提示，
 *   并回落到按册子台账挑一份，避免整页空白。
 */
async function openBatch(batchId) {
  if (!batchId) return
  // ★ 白名单校验：只有通过双闸的批次才允许走到 /my/{batchId}。
  //   batches 为空 = 当前账号没有可填报批次，空态已给出解释，这里不再弹窗。
  const allowed = batches.value.some((b) => String(b.batchId) === String(batchId))
  if (!allowed) {
    if (batches.value.length) {
      proxy.$modal.msgWarning('该批次当前不在填报中，或你的专业未纳入本批次参评范围，暂不能填报')
    }
    return
  }
  loading.value = true
  loadError.value = ''
  // ★ 切换批次时先清空册子头，否则会短暂显示上一批次的编码/状态（数据串台）
  submission.value = null
  submissionId.value = null
  progress.value = null
  checkReport.value = null
  params.value = null
  logs.value = []
  abilities.value = []
  resetEditState()
  try {
    const res = await mySubmission(batchId)
    const vo = res.data || null
    if (!vo) {
      submission.value = null
      submissionId.value = null
      return
    }
    submission.value = vo
    submissionId.value = vo.submissionId
    await loadDetail(vo.submissionId)
    if (vo.status === 'rejected') await loadLogs(vo.submissionId)
  } catch (e) {
    // 兜底：/my 不可用（权限或数据原因）时退回册子台账，尽量让页面有内容
    try {
      const query = { pageNum: 1, pageSize: 50 }
      if (routeMajorId.value) query.majorId = routeMajorId.value
      const res = await listSubmission(query)
      const rows = res.rows || []
      const picked = rows.length ? pickSubmission(rows) : null
      if (picked?.submissionId) {
        submissionId.value = picked.submissionId
        submission.value = picked
        await loadDetail(picked.submissionId)
        if (picked.status === 'rejected') await loadLogs(picked.submissionId)
        return
      }
    } catch (inner) {
      // 台账也不可用，落到下面的提示
    }
    loadError.value = e?.message || '填报数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

/* ---------------- 动作 ---------------- */

async function runCheck() {
  if (!submissionId.value || !canCheck.value) return
  checking.value = true
  try {
    const res = await checkSubmission(submissionId.value)
    checkReport.value = res.data || null
    if (checkReport.value?.passed) proxy.$modal.msgSuccess('预检通过')
    else proxy.$modal.msgWarning('预检未通过，请查看「提交预检」中的阻断项')
  } finally {
    checking.value = false
  }
}

async function onSubmit() {
  if (!submissionId.value || !editable.value || !canSubmit.value) return
  // 提交前后端也会跑一遍全量硬校验（不过即拒、拒在写库之前），这里先跑是为了把红标提前摆出来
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
    const res = await submitSubmission(submissionId.value)
    if (res.data) checkReport.value = res.data
    proxy.$modal.msgSuccess('已提交，册子进入学院初审并锁定')
    // 提交后刷新**当前批次**（不是整个 init）：避免又跳回默认批次，
    // 让用户看到的就是他刚提交的那一份。
    await openBatch(currentBatchId.value)
  } finally {
    submitting.value = false
  }
}

onMounted(init)
</script>

<style lang="scss" scoped>
.app-container {
  padding-bottom: 80px;
}

.tip {
  margin-bottom: 14px;
}

/* 批次切换器：靠右，多批次时才出现 */
.batch-switch {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;

  &__label {
    font-size: 13px;
    color: var(--mju-text-muted, #6b7280);
    white-space: nowrap;
  }
}

/* ---------------- 册子状态条 ---------------- */
.sub-card {
  padding: 16px 20px;
}

.sub-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 14px;

  .sub-chart-link {
    margin-left: auto;
  }
}

.sub-row--time {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--mju-card-edge);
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

.flow-row {
  display: flex;
  align-items: center;
  margin-top: 14px;
  overflow-x: auto;
}

.flow-step {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;

  .flow-dot {
    width: 20px;
    height: 20px;
    border-radius: 50%;
    background: #e5e6eb;
    color: #86909c;
    font-size: 11px;
    font-weight: 600;
    display: inline-flex;
    align-items: center;
    justify-content: center;
  }

  .flow-label {
    font-size: 12px;
    color: var(--mju-text-muted);
  }

  &.is-on .flow-dot {
    background: rgba(10, 87, 240, 0.88);
    color: #fff;
  }

  &.is-on .flow-label {
    color: var(--mju-text-primary);
  }

  &.is-cur .flow-dot {
    box-shadow: 0 0 0 4px rgba(10, 87, 240, 0.16);
  }

  &.is-cur .flow-label {
    font-weight: 600;
    color: var(--mju-primary);
  }
}

.flow-bar {
  width: 46px;
  height: 2px;
  background: #e5e6eb;
  margin: 0 10px;
  flex-shrink: 0;

  &.is-on {
    background: rgba(10, 87, 240, 0.55);
  }
}

.reject-line {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.6;
}

/* ---------------- 步骤卡片 ---------------- */
.step-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
  margin-bottom: 16px;

  @media (max-width: 1200px) {
    grid-template-columns: 1fr;
  }
}

.step-card {
  position: relative;
  display: flex;
  background: linear-gradient(180deg, var(--mju-card-bg-start), var(--mju-card-bg-end));
  border-radius: var(--mju-radius-card);
  border: 1px solid var(--mju-card-edge);
  box-shadow: var(--mju-card-shadow);
  overflow: hidden;
  transition: transform 0.25s, box-shadow 0.25s;

  &:hover {
    transform: translateY(-4px);
    box-shadow: var(--mju-card-shadow-hover);
  }
}

.step-accent {
  width: 4px;
  flex-shrink: 0;
  background: linear-gradient(180deg, #ceddfc 0%, #0a57f0 100%);

  .is-done & {
    background: linear-gradient(180deg, #b7ebbd 0%, #00b42a 100%);
  }

  .is-todo & {
    background: linear-gradient(180deg, #ffd59e 0%, #ff7d00 100%);
  }
}

.step-body {
  position: relative;
  flex: 1;
  min-width: 0;
  padding: 16px 18px 14px;
  display: flex;
  flex-direction: column;
}

.step-state {
  position: absolute;
  top: 12px;
  right: 14px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.state-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #c9cdd4;

  .is-done & {
    background: #00b42a;
    box-shadow: 0 0 0 3px rgba(0, 180, 42, 0.12);
  }

  .is-todo & {
    background: #ff7d00;
    box-shadow: 0 0 0 3px rgba(255, 125, 0, 0.15);
  }
}

.state-text {
  font-size: 12px;
  font-weight: 500;
  color: var(--mju-text-muted);
  letter-spacing: 0.5px;

  .is-done & {
    color: #00b42a;
  }

  .is-todo & {
    color: #ff7d00;
  }
}

.step-idx {
  font-size: 28px;
  font-weight: 800;
  line-height: 1;
  letter-spacing: -1px;
  color: var(--mju-primary);
  opacity: 0.18;
  margin-bottom: 4px;

  .is-done & {
    color: #00b42a;
  }

  .is-todo & {
    color: #ff7d00;
    opacity: 0.3;
  }
}

.step-label {
  font-size: 16px;
  font-weight: 600;
  color: var(--mju-text-primary);
  margin-bottom: 8px;
}

.step-desc {
  flex: 1;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.55;
  margin: 0 0 12px;
}

.step-action {
  display: flex;
  align-items: center;
}

/* ---------------- 预检报告 ---------------- */
.chk-group+.chk-group {
  margin-top: 12px;
}

.chk-grp-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;

  &.is-block {
    color: #f53f3f;
  }

  &.is-warn {
    color: #ff7d00;
  }
}

.chk-list {
  margin: 0;
  padding: 0;
  list-style: none;

  li {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    padding: 6px 0;
    border-bottom: 1px dashed var(--mju-card-edge);

    &:last-child {
      border-bottom: none;
    }
  }
}

.chk-msg {
  flex: 1;
  font-size: 13px;
  color: var(--mju-text-primary);
  line-height: 1.5;
}

.chk-target {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.cap-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.cap-row {
  display: flex;
  align-items: center;
  /* ★ 内容居中：`.cap-name` 是定宽 76px，所以五行整体居中后档位标签仍左右对齐 */
  justify-content: center;
  gap: 10px;
}

.cap-name {
  width: 76px;
  flex-shrink: 0;
  font-size: 13px;
  font-weight: 500;
  color: var(--mju-text-primary);
}

.cap-tip {
  color: #ff7d00;
  cursor: help;
}

.cap-ok {
  font-size: 12px;
  color: #00b42a;
}

/* ---------------- 常驻底部提交栏 ---------------- */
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

.sb-left {
  display: flex;
  align-items: center;
}

.sb-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--mju-text-secondary);
}

.sb-count {
  font-size: 12px;
  color: var(--mju-text-muted);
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
