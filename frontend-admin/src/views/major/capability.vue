<!--
  能力表填报（对应 v2 MVP `prof/FillCapability.vue` · F 03 · P09 的五维自评部分）

  ★ 本页是**专业负责人的填报页**（不是只读画像）：
    同 `industry.vue` / `post.vue`，走 `/profile/:majorId/capability`，无参时走 Legacy
    `/profile/capability`（按 `sys_user_ext.major_id` 收窄到本专业）。学院管理员 / 校领导
    进来看到的是只读态（无 `sztb:abilitySelf:edit`）。

  ★ 取数链（全部落在「五个业务角色都有」的读权限内）：
      listSubmission({majorId?})            // sztb:submission:list → 平铺分页，取 res.rows
        → 挑一份册子（可编辑优先）→ 拿 submissionId
        → listAbilitySelfBySubmission(id)   // R<List> → res.data 是**数组**，未自评的维度**不造行**
        → getAbilityDiagnosis(id)           // R<List> → 差距诊断（只对已自评维度出条目）
        → listAnchorScale({pageSize:200})   // A 线平铺 → 锚点量表（5 档描述 + 版本号）
    册子只读时（locked/snapshot/college_audit）整页禁用，但内容照常展示。

  ★★ 量表版本必须随保存上送（BR-DICT-05）：接口注释写明「不存版本事后换量表就无法复算」。
    版本号来源 = A 线 `org/anchorScale/list` 里 `status='0'` 的 **max(scaleVersion)**，
    与后端 `FillAbilitySelfMapper.selectLatestScaleVersion` 的取法一致。
    ⚠ `abilitySelf/options/anchorScale` **不下发版本号**，不能拿它来取版本。

  ★ 五维一次保存（`saveAbilitySelfBatch`）：服务层按 (submissionId, dimCode) upsert，
    没有单维接口。保存校验（后端同款，前端先挡一道）：档位 1-5、量表版本非空、说明非空。

  ★ 低星提醒（sysTipFlag/sysTipText）与差距诊断文案都是**服务端算的**，前端只展示，
    不在本地按档位重算 —— 否则同一档位会出现两套说法。
-->
<template>
  <div class="app-container" v-loading="loading">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="portraitTo">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>能力表</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">能力表填报{{ displayMajorName ? ' · ' + displayMajorName : '' }}</h2>
      </div>
      <p class="mju-head-sub">
        五维锚点自评 1~5 档 · 系统初拟差距诊断、专业负责人确认
        <template v-if="scaleVersion"> · 量表版本 {{ scaleVersion }}</template>
        <template v-if="submission"> · 册子 {{ submission.batchName || submissionId }}</template>
      </p>
    </div>

    <el-alert v-if="loadError" type="error" :closable="false" show-icon class="tip">
      <template #title>{{ loadError }}</template>
    </el-alert>

    <!-- 册子：多份时可切换（一份册子一套自评） -->
    <div v-if="submissions.length > 1" class="page-card sub-pick">
      <span class="sp-label">填报册子</span>
      <el-select v-model="submissionId" style="width: 320px" @change="onSubmissionChange">
        <el-option
          v-for="s in submissions"
          :key="s.submissionId"
          :value="s.submissionId"
          :label="`${s.batchName || s.submissionCode || '批次 #' + s.batchId} · ${s.statusLabel || labelOf(eval_submission_status, s.status)}`"
        />
      </el-select>
    </div>

    <!-- 无册子 -->
    <div v-if="!loading && !submissionId && !loadError" class="page-card">
      <empty-state
        :text="yearEmpty ? '本学年暂无该专业的提报册子' : '未找到可填报的册子'"
        :sub="
          yearEmpty
            ? '本专业在顶部选中的这个学年里没有册子。请用顶部学年切换器换一个学年，或联系教务处按批次派发。'
            : '册子挂在批次与专业下，由教务处按批次发起或专业负责人首次填报时按需生成'
        "
      />
    </div>

    <template v-if="submissionId">
      <!-- 只读态说明（原因以服务端 editableError 为准；未知态也按只读提示） -->
      <el-alert v-if="!editableByServer" type="info" :closable="false" show-icon class="tip">
        <template #title>{{ readOnlyReason }}</template>
      </el-alert>
      <el-alert v-else-if="!canEditAbility" type="warning" :closable="false" show-icon class="tip">
        <template #title>当前账号没有能力表填报权限，仅可查看。</template>
      </el-alert>

      <!-- 量表口径说明 -->
      <div class="page-card scale-card">
        <div class="sc-item">
          <span class="sc-k">量表版本</span>
          <span class="sc-v">{{ scaleVersion || '—' }}</span>
        </div>
        <div class="sc-item">
          <span class="sc-k">已自评维度</span>
          <span class="sc-v">{{ ratedCount }} / {{ dims.length }}</span>
        </div>
        <div class="sc-item">
          <span class="sc-k">低星提醒</span>
          <span class="sc-v" :class="{ 'is-warn': tippedCount > 0 }">{{ tippedCount }} 维</span>
        </div>
        <div class="sc-item">
          <span class="sc-k">诊断确认</span>
          <span class="sc-v" :class="allConfirmed ? 'is-ok' : ''">{{ allConfirmed ? '已确认' : '待确认' }}</span>
        </div>
        <p class="sc-note">
          档位与说明由专业负责人填写并提交；系统按锚点量表翻译成差距诊断文案，负责人确认即可。
        </p>
      </div>

      <!-- 版本漂移告警：已存自评的版本 ≠ 当前生效版本 -->
      <el-alert v-if="staleDims.length" type="warning" :closable="false" show-icon class="tip">
        <template #title>
          有 {{ staleDims.length }} 个维度上次是按旧量表版本自评的（{{ staleVersions.join(' / ') }}），
          当前生效版本是 {{ scaleVersion }}。重新保存后这些维度将按当前版本记录。
        </template>
      </el-alert>

      <!-- 五维自评 -->
      <template v-for="(d, idx) in dims" :key="d.value">
      <div
        v-if="forms[d.value]"
        class="page-card dim-card"
        :class="[`lvl-${levelOf(d.value) || 0}`, { 'is-tipped': forms[d.value].sysTipFlag === '1' }]"
      >
        <div class="card-header">
          <span class="card-title-icon"><el-icon><Grid /></el-icon></span>
          <h3 class="card-title">{{ String(idx + 1).padStart(2, '0') }} · {{ d.label }}</h3>
          <div class="card-head-extra">
            <el-tag v-if="forms[d.value]?.sysTipFlag === '1'" type="warning" size="small" effect="plain">
              低于提醒线
            </el-tag>
            <el-tag v-if="forms[d.value]?.confirmFlag === '1'" type="success" size="small" effect="plain">
              诊断已确认
            </el-tag>
            <span class="dim-cur">{{ levelOf(d.value) ? levelOf(d.value) + ' 档' : '未自评' }}</span>
          </div>
        </div>

        <div class="card-body">
          <!-- 档位选择：1~5，档位名与描述来自锚点量表 -->
          <el-radio-group v-model="forms[d.value].anchorLevel" :disabled="!canEdit" class="lv-group">
            <el-radio-button v-for="lv in LEVELS" :key="lv" :value="lv">
              {{ lv }} 档
              <span v-if="anchorOf(d.value, lv)?.levelLabel" class="lv-name">
                {{ anchorOf(d.value, lv).levelLabel }}
              </span>
            </el-radio-button>
          </el-radio-group>

          <div v-if="anchorOf(d.value, forms[d.value].anchorLevel)" class="anchor-hint">
            <span class="ah-label">第 {{ forms[d.value].anchorLevel }} 档</span>
            <span class="ah-desc">{{ anchorOf(d.value, forms[d.value].anchorLevel).descriptor || '（该档位无量表描述）' }}</span>
            <span v-if="anchorOf(d.value, forms[d.value].anchorLevel).rangeHint" class="ah-range">
              数据区间：{{ anchorOf(d.value, forms[d.value].anchorLevel).rangeHint }}
            </span>
          </div>
          <p v-else-if="!scaleReady" class="anchor-hint is-miss">
            锚点量表未取到档位描述（量表接口不可用或该维度无量表条目）——档位仍可选择，保存后由服务端按量表复算诊断。
          </p>

          <!-- 结构化说明（必填，后端同款校验） -->
          <el-input
            v-model="forms[d.value].descText"
            type="textarea"
            :rows="3"
            :maxlength="2000"
            show-word-limit
            :disabled="!canEdit"
            placeholder="结构化说明（必填）：写清支撑该档位的现状依据，例如师资数量/结构、课程与实训条件、合作企业数量等"
          />

          <!-- 佐证附件（2.5：一维度可挂**多份**，每份一条 biz_file 记录）
               ★ 挂载口径从「册子ID」改成「本维自评行 id」——同一册子 5 个维度的附件不再混在
                 一个 biz_id 下；老数据仍按 evidence_file_id 单值回显（见 loadEvidenceFiles）。 -->
          <div class="evi-row">
            <span class="evi-label"><el-icon><Paperclip /></el-icon> 佐证材料</span>
            <div class="evi-list">
              <template v-if="evidenceOf(d.value).length">
                <div v-for="f in evidenceOf(d.value)" :key="f.fileId" class="evi-item">
                  <span class="evi-name">{{ f.fileName || ('附件 #' + f.fileId) }}</span>
                  <el-button link type="primary" @click="onDownloadFile(f)">下载</el-button>
                  <el-button v-if="canEdit" link type="danger" @click="removeEvidence(d.value, f)">移除</el-button>
                </div>
              </template>
              <!-- 已选未上传（首次填报还没有行 id，文件先攒着，随「保存」一起提交） -->
              <div v-for="p in pendingOf(d.value)" :key="p.uid" class="evi-item is-pending">
                <span class="evi-name">{{ p.name }}</span>
                <el-tag size="small" type="info" effect="plain">待上传</el-tag>
                <el-button v-if="canEdit" link type="danger" @click="removePending(d.value, p.uid)">移除</el-button>
              </div>
              <span v-if="!evidenceOf(d.value).length && !pendingOf(d.value).length" class="evi-empty">未上传</span>
            </div>
            <el-upload
              v-if="canEdit"
              :show-file-list="false"
              multiple
              :accept="EVI_ACCEPT"
              :http-request="(opt) => onUpload(opt, d.value)"
              class="evi-upload"
            >
              <el-button size="small" :icon="Upload" :loading="uploadingDim === d.value">
                {{ evidenceOf(d.value).length || pendingOf(d.value).length ? '继续上传' : '上传' }}
              </el-button>
            </el-upload>
            <span class="evi-tip">
              可上传多份（PDF/JPG/PNG/XLSX/ZIP），单份 ≤20MB
              <!-- <em v-if="!rowIdOf(d.value)" class="evi-tip-em">选好文件点「保存」，会与五维一起提交</em> -->
            </span>
          </div>

          <!-- 服务端低星提醒 -->
          <p v-if="forms[d.value].sysTipFlag === '1'" class="sys-tip">
            <el-icon><WarningFilled /></el-icon>
            {{ forms[d.value].sysTipText || '该维度档位低于提醒线' }}
          </p>
        </div>
      </div>
      </template>

      <!-- 差距诊断（服务端按量表翻译，只对已自评维度出条目） -->
      <div class="page-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon><DataAnalysis /></el-icon></span>
          <h3 class="card-title">系统初拟差距诊断</h3>
          <div class="card-head-extra">
            <el-tag size="small" type="info" effect="plain">服务端按锚点量表生成</el-tag>
          </div>
        </div>
        <div class="card-body">
          <el-table
            v-if="diagnosis.length"
            :data="diagnosis"
            size="small"
            :border="false"
            style="width: 100%"
            :empty-text="'已自评维度暂无诊断文案'"
          >
            <el-table-column prop="dimLabel" label="维度" width="120" />
            <el-table-column label="档位" width="150">
              <template #default="{ row }">
                <el-tag v-if="row.anchorLevel" size="small" type="primary">
                  第 {{ row.anchorLevel }} 档{{ row.levelLabel ? ' · ' + row.levelLabel : '' }}
                </el-tag>
                <span v-else class="muted">—</span>
              </template>
            </el-table-column>
            <el-table-column prop="tipText" label="诊断与建议" min-width="320" show-overflow-tooltip>
              <template #default="{ row }">
                <span v-if="row.tipText">{{ row.tipText }}</span>
                <span v-else class="muted">（无可展示文案）</span>
              </template>
            </el-table-column>
          </el-table>
          <empty-state v-else text="暂无诊断" sub="完成自评并保存后，系统按锚点量表生成差距诊断文案" />
        </div>
      </div>

      <!-- 底部操作条 -->
      <div class="submit-bar">
        <div class="sb-left">
          <span class="sb-label">五维自评</span>
          <span class="sb-count">已填 {{ ratedCount }} / {{ dims.length }} 维</span>
          <span v-if="lastSavedAt" class="sb-count">· 最近保存 {{ lastSavedAt }}</span>
        </div>
        <div class="sb-right">
          <el-button :icon="Refresh" :loading="loading" @click="reload">刷新</el-button>
          <el-button v-if="canConfirm && !allConfirmed" :loading="confirming" :disabled="!ratedCount" @click="onConfirm">
            确认差距诊断
          </el-button>
          <el-button type="primary" :loading="saving" :disabled="!canEdit" @click="onSaveAndReview">
            {{ savingTip || '暂存并进入预检 →' }}
          </el-button>
          <!-- ★ 提交册子（BR-FILL-05 提交即锁）——本页是四图填报的**最后一步**，
               终局动作放这里才顺（原先挂在产业图：第 1 张图就摆「提交并锁定整本册子」，
               用户只看完产业图就可能把整本未填完的册子交出去）。 -->
          <el-button v-if="canEdit && canSubmit" :loading="submitting" @click="doSubmit">
            提交册子（提交即锁）
          </el-button>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup name="MajorCapability">
import { computed, getCurrentInstance, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { saveAs } from 'file-saver'
import { DataAnalysis, Grid, Paperclip, Refresh, Upload, WarningFilled } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import useYearStore from '@/store/modules/year'
import EmptyState from '@/components/Mju/EmptyState.vue'
import { formatDateTime } from '@/utils/mju'
import { useSztbDict } from '@/utils/sztbDict'
import { getMajor } from '@/api/sztb/org/major'
import { listAnchorScale } from '@/api/sztb/org/anchorScale'
import { ElMessageBox } from 'element-plus'
import { listSubmission, openSubmissionDetail, checkSubmission, submitSubmission } from '@/api/sztb/fill/submission'
import {
  confirmAbilityDiagnosis,
  getAbilityDiagnosis,
  listAbilitySelfBySubmission,
  saveAbilitySelfBatch
} from '@/api/sztb/fill/abilitySelf'
import { delBizFile, downloadBizFile, getBizFile, listBizFile, uploadBizFile } from '@/api/sztb/support/bizFile'
/* 可编辑判定只认服务端下发（SubmissionDetailVo#editable）—— 见该文件头部的口径说明 */
import { createEditState } from '@/utils/submissionEditable'

/** 能力表佐证的业务类型（字典 eval_file_biz_type） */
const EVI_BIZ_TYPE = 'ability_evidence'
const EVI_BIZ_PREFIX = '能力表'

/**
 * 佐证材料允许的扩展名（2026-10-29）
 *
 * ★ 与后端 `sys_config.file.allowExt` 同口径（`pdf,jpg,png,xlsx,zip`），不含 xls。
 *   页面提示里早就写了这几个格式，但此前**没有前端拦截** —— 传错格式要等后端报错，
 *   提示还不一定点明允许哪些，和产业图页面对齐后统一在这里把关。
 */
const EVI_ALLOW_EXT = ['pdf', 'jpg', 'png', 'xlsx', 'zip']
/** 与页面提示、后端 `file.maxSize` 同口径 */
const EVI_MAX_MB = 20
/** 文件选择器过滤（便利项，真正的把关在 onUpload） */
const EVI_ACCEPT = EVI_ALLOW_EXT.map((e) => '.' + e).join(',')

/**
 * 选文件的第一道关（格式 + 大小），返回 true 表示可以继续
 * @returns {boolean}
 */
function checkEvidenceFile(file) {
  const dot = file.name.lastIndexOf('.')
  const ext = dot >= 0 ? file.name.slice(dot + 1).toLowerCase() : ''
  if (!EVI_ALLOW_EXT.includes(ext)) {
    proxy.$modal.msgWarning(`「${file.name}」格式不支持，仅支持 PDF / JPG / PNG / XLSX / ZIP`)
    return false
  }
  if (file.size > EVI_MAX_MB * 1024 * 1024) {
    const mb = (file.size / 1024 / 1024).toFixed(1)
    proxy.$modal.msgWarning(`「${file.name}」${mb}MB，超过 ${EVI_MAX_MB}MB 上限，请压缩后再上传`)
    return false
  }
  return true
}

/** 档位取值域 1~5（固定值域，不是字典） */
const LEVELS = [1, 2, 3, 4, 5]
/** 五维的标准展示顺序（字典里若还有别的维度，排在后面） */
const DIM_ORDER = ['faculty', 'course', 'training', 'enterprise', 'cost']
/** 字典缺失时的维度名兜底（与后端字典 eval_ability_dim 对齐） */
const DIM_LABEL_FALLBACK = {
  faculty: '师资队伍',
  course: '课程体系',
  training: '实训条件',
  enterprise: '企业合作',
  cost: '办学成本'
}

const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const yearStore = useYearStore()

const { eval_ability_dim, eval_submission_status } = useSztbDict('eval_ability_dim', 'eval_submission_status')

const loading = ref(true)
const loadError = ref('')
const saving = ref(false)
/** 保存分步提示（首次填报要「建行 → 上传 N 份 → 写子表」，佐证可能几百 MB，必须让用户看到在动） */
const savingTip = ref('')
const submitting = ref(false)
const confirming = ref(false)
const uploadingDim = ref('')
const lastSavedAt = ref('')

const submissions = ref([])
const submissionId = ref(null)
const submission = ref(null)
/** 列表里有册子、但都不属于顶部选中的学年 → 空态提示切学年（不再退回全量，见 pickSubmission） */
const yearEmpty = ref(false)
const routeMajorName = ref('')

/** dimCode → { anchorLevel, descText, evidenceFileId, evidenceName, sysTipFlag, sysTipText, confirmFlag } */
const forms = ref({})

/**
 * dimCode → 该维度的**全部**佐证附件 `[{ fileId, fileName }]`（2.5：一维度多份）
 *
 * 数据源是 `/sztb/file/list?bizType=ability_evidence&bizId=<本维自评行 id>`，
 * 不再只看 `fill_ability_self.evidence_file_id` 单列 —— 单列放不下多份，而 biz_file 天然一拖多。
 * 该列仍会在上传/删除后同步为「第一份」，保证评审端与导出继续拿得到一份主佐证。
 */
const evidenceFiles = ref({})

/**
 * 待上传队列：`{ dimCode: [{ uid, file, name }] }`（2026-10-26）
 *
 * 【为什么要这个队列】
 *   `biz_file.biz_id` 挂的是**本维自评行 id**（`fill_ability_self.id`），而行 id 要等
 *   「保存」之后才有 —— 首次填报时「上传」根本无处可挂，旧逻辑只能弹
 *   「请先保存该维度的自评，再上传佐证材料」，逼用户先把五维存一遍、再传文件、再存一遍。
 *   现在：行 id 还不存在时，文件先留在本地队列，**点一次「保存」由 `onSave()` 依次完成
 *   「建行 → 上传 → 写子表」**，用户只按一次。
 *
 * 【生命周期】纯内存，刷新 / 切换册子即丢（`init()` 里清空）。故队列非空时离开要提示。
 */
const pendingFiles = ref({})
/** 服务端自评行原样留存：字典/维度列表晚于首屏到达时，用它重建表单槽 */
const abilitiesRaw = ref([])
const diagnosis = ref([])

/** A 线锚点量表原始行 */
const scaleRows = ref([])

/* ---------------- 权限 / 派生 ---------------- */

function hasPerm(code) {
  const list = userStore.permissions || []
  return list.includes('*:*:*') || list.includes(code)
}
const canEditAbility = computed(() => hasPerm('sztb:abilitySelf:edit'))
const canConfirm = computed(() => hasPerm('sztb:abilitySelf:confirm'))
/** 册子详情 / 诊断增强需要 sztb:submission:query（102/103/107 有） */
const canCheck = computed(() => hasPerm('sztb:submission:query'))
/** 提交册子需要 sztb:submission:submit（与「提交预检」页同一权限） */
const canSubmit = computed(() => hasPerm('sztb:submission:submit'))
/**
 * ★★ 可编辑判定**只认服务端**（`SubmissionDetailVo#editable`），不再按 `submission.status` 自算 ——
 * 口径见 `utils/submissionEditable.js`。本页再叠加「账号有没有能力表填报权限」这一维
 * （角色问题，服务端 editable 不覆盖）；服务端未表态时按只读处理（fail-closed）。
 */
const { editable: serverEditable, editableError, applyDetail: applyEditState, reset: resetEditState } =
  createEditState()
/** 服务端明确允许改（未知态 false）—— 只读提示第一档按它判，与「有没有写权限」分开 */
const editableByServer = computed(() => serverEditable.value === true)
const canEdit = computed(() => editableByServer.value && canEditAbility.value)
/**
 * 只读原因：优先后端 `editableError`（阶段类原因只有后端知道，如「批次已进入评审及之后阶段
 * （当前阶段：reviewing）……」）；取不到时退回本地句子「册子状态为「X」，已锁定只读」。
 */
const readOnlyReason = computed(
  () =>
    editableError.value ||
    `册子状态为「${statusLabel.value}」，能力表已锁定只读。需修改请联系学院驳回或教务处解锁。`
)

const routeMajorId = computed(() => (route.params.majorId ? String(route.params.majorId) : ''))
const displayMajorName = computed(() => submission.value?.majorName || routeMajorName.value || '')
const statusLabel = computed(() => submission.value?.statusLabel || labelOf(eval_submission_status, submission.value?.status))

const portraitTo = computed(() => (routeMajorId.value ? `/profile/${routeMajorId.value}` : '/profile'))

/** 取字典项。入参可能是 ref（JS 里）或已解包的数组（模板里 setup ref 自动解包） */
function findDict(refObj, value) {
  const list = Array.isArray(refObj) ? refObj : refObj?.value
  if (!Array.isArray(list)) return undefined
  return list.find((d) => String(d.value) === String(value))
}
function labelOf(refObj, value) {
  const hit = findDict(refObj, value)
  return hit ? hit.label : value || '—'
}

/** 五维（字典驱动，按 DIM_ORDER 排序；字典为空时用内置兜底，保证页面可用） */
const dims = computed(() => {
  const dict = eval_ability_dim.value || []
  const list = dict.length
    ? dict.map((d) => ({ value: d.value, label: d.label || DIM_LABEL_FALLBACK[d.value] || d.value }))
    : DIM_ORDER.map((k) => ({ value: k, label: DIM_LABEL_FALLBACK[k] }))
  return list.slice().sort((a, b) => {
    const ia = DIM_ORDER.indexOf(a.value)
    const ib = DIM_ORDER.indexOf(b.value)
    return (ia === -1 ? 99 : ia) - (ib === -1 ? 99 : ib)
  })
})

/* ---------------- 量表 ---------------- */

/** 当前生效版本 = 未停用条目里 scaleVersion 的最大值（与后端 selectLatestScaleVersion 同规则） */
const scaleVersion = computed(() => {
  const versions = scaleRows.value.map((r) => r.scaleVersion).filter(Boolean)
  if (!versions.length) return ''
  return versions.slice().sort()[versions.length - 1]
})

const scaleReady = computed(() => !!scaleVersion.value)

/** dimCode → { 档位: 量表行 }（只保留当前生效版本） */
const scaleMap = computed(() => {
  const map = {}
  scaleRows.value.forEach((r) => {
    if (!r.dimCode || r.anchorLevel == null) return
    if (scaleVersion.value && r.scaleVersion && r.scaleVersion !== scaleVersion.value) return
    const cell = map[r.dimCode] || (map[r.dimCode] = {})
    cell[r.anchorLevel] = r
  })
  return map
})

function anchorOf(dimCode, level) {
  return level ? (scaleMap.value[dimCode] || {})[level] : null
}

/* ---------------- 自评 ---------------- */

function levelOf(dimCode) {
  return Number(forms.value[dimCode]?.anchorLevel) || 0
}
const ratedCount = computed(() => dims.value.filter((d) => levelOf(d.value) > 0).length)
const tippedCount = computed(() => dims.value.filter((d) => forms.value[d.value]?.sysTipFlag === '1').length)
const allConfirmed = computed(() => {
  const rated = dims.value.filter((d) => levelOf(d.value) > 0)
  return rated.length > 0 && rated.every((d) => forms.value[d.value]?.confirmFlag === '1')
})

/** 已存自评的版本与当前生效版本不一致的维度 */
const staleDims = computed(() =>
  Object.values(forms.value).filter((f) => f.anchorLevel && f.scaleVersion && scaleVersion.value && f.scaleVersion !== scaleVersion.value)
)
const staleVersions = computed(() => [...new Set(staleDims.value.map((f) => f.scaleVersion))])

/** 用服务端自评行覆盖本地表单；未自评的维度留空槽（**不按 0 档造行**） */
function syncForms(rows) {
  const map = {}
  dims.value.forEach((d) => {
    map[d.value] = {
      dimCode: d.value,
      anchorLevel: null,
      descText: '',
      evidenceFileId: null,
      evidenceName: '',
      scaleVersion: '',
      sysTipFlag: null,
      sysTipText: '',
      confirmFlag: null
    }
  })
  ;(rows || []).forEach((a) => {
    if (!a.dimCode) return
    map[a.dimCode] = {
      dimCode: a.dimCode,
      anchorLevel: a.anchorLevel ?? null,
      descText: a.descText || '',
      evidenceFileId: a.evidenceFileId ?? null,
      evidenceName: '',
      scaleVersion: a.scaleVersion || '',
      sysTipFlag: a.sysTipFlag,
      sysTipText: a.sysTipText || '',
      confirmFlag: a.confirmFlag
    }
  })
  forms.value = map
}

/** 取某维度的佐证列表（模板里少写一层空值判断） */
function evidenceOf(dimCode) {
  return evidenceFiles.value[dimCode] || []
}

/** 取某维度「已选未上传」的文件（首次填报时行 id 还没落库，先攒着） */
function pendingOf(dimCode) {
  return pendingFiles.value[dimCode] || []
}

/** 维度是否已有自评行 id（有 → 可以立即上传；无 → 只能进待上传队列） */
function rowIdOf(dimCode) {
  return (abilitiesRaw.value || []).find((a) => a.dimCode === dimCode)?.id || null
}

/** 移出待上传队列（还没真正上传，纯本地操作，无需确认框） */
function removePending(dimCode, uid) {
  pendingFiles.value[dimCode] = pendingOf(dimCode).filter((x) => x.uid !== uid)
}

/**
 * 拉取每个维度的全部佐证附件（2.5：一维度多份）
 *
 * 取数优先级（改了别乱动，后端 a77f804 起以子表为准）：
 *   ① `AbilitySelfVo.evidenceFileIds` —— 后端权威来源（子表 `fill_ability_self_evidence`）
 *   ② `evidenceFileId` 单值 —— 老册子的单份兼容字段
 *   ③ 按 `biz_id = 本维自评行 id` 查 `biz_file` —— 兜底：2026-10-25 版前端上传后
 *      只挂在 biz_file 上、还没经过一次「保存」把 id 写进子表的附件
 *
 * ★ 已知口径风险（如实记着）：biz_id 在两套语义间切换过（册子ID / 行ID），
 *   若某天某行 id 恰好等于某个 submissionId，理论上会串到别的册子的老附件。
 *   当前数据（册子 900 段、行 id 从 11 起）不重叠；要彻底根治得后端给 biz_file 加维度列。
 */
async function loadEvidenceFiles() {
  const next = {}
  const rows = abilitiesRaw.value || []
  await Promise.all(
    rows.map(async (a) => {
      if (!a.dimCode) return
      let list = []
      if (Array.isArray(a.evidenceFileIds) && a.evidenceFileIds.length) {
        list = a.evidenceFileIds.map((id) => ({ fileId: id, fileName: '' }))
      } else if (a.evidenceFileId) {
        list = [{ fileId: a.evidenceFileId, fileName: '' }]
      }
      if (!list.length && a.id) {
        try {
          const res = await listBizFile({ bizType: EVI_BIZ_TYPE, bizId: a.id, pageNum: 1, pageSize: 100 })
          list = (res.data?.rows || []).map((f) => ({ fileId: f.fileId, fileName: f.fileName || '' }))
        } catch (e) {
          list = []
        }
      }
      next[a.dimCode] = list
    })
  )
  evidenceFiles.value = next
  await fillEvidenceNames()
}

/** 补齐附件名（台账没带文件名时单独查详情；老数据必须走这一步才有名字） */
async function fillEvidenceNames() {
  const jobs = []
  Object.values(evidenceFiles.value).forEach((list) => {
    list.forEach((f) => {
      if (f.fileId && !f.fileName) {
        jobs.push(
          getBizFile(f.fileId)
            .then((res) => { f.fileName = res.data?.fileName || '' })
            .catch(() => { f.fileName = '' })
        )
      }
    })
  })
  await Promise.all(jobs)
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
 *   同样以 913/907 为实例。现在：已提交的册子照常展示（由 `canEdit` 降级为只读，判据为服务端下发的 `editable`）；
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

async function loadScale() {
  try {
    const res = await listAnchorScale({ pageNum: 1, pageSize: 200 })
    // 只取未停用条目（status 缺省视为正常）
    scaleRows.value = (res.rows || []).filter((r) => r.status == null || String(r.status) === '0')
  } catch (e) {
    scaleRows.value = []
  }
}

async function reloadAbilities() {
  if (!submissionId.value) return
  const [selfRes, diagRes] = await Promise.all([
    listAbilitySelfBySubmission(submissionId.value).catch(() => null),
    getAbilityDiagnosis(submissionId.value).catch(() => null)
  ])
  abilitiesRaw.value = selfRes?.data || []
  syncForms(abilitiesRaw.value)
  diagnosis.value = diagRes?.data || []
  // 佐证按「维度行 id」聚合（多份），不再只认自评行上的单值列
  await loadEvidenceFiles()
}

async function init() {
  loading.value = true
  loadError.value = ''
  submissions.value = []
  submissionId.value = null
  submission.value = null
  forms.value = {}
  // 换册子必须清空上一册的佐证缓存，否则会短暂显示别人的附件
  evidenceFiles.value = {}
  // 待上传队列同理：文件只在内存里，换册子不清会串到别的册子的行 id 上
  pendingFiles.value = {}
  diagnosis.value = []
  yearEmpty.value = false
  // 未知态按只读渲染，等详情回来再定（别把上一份册子的结论带过来）
  resetEditState()
  try {
    await loadScale()
    const params = { pageNum: 1, pageSize: 50 }
    if (routeMajorId.value) params.majorId = routeMajorId.value
    const res = await listSubmission(params)
    const rows = res.rows || []
    submissions.value = rows
    if (!rows.length) {
      if (routeMajorId.value) await loadMajorName(routeMajorId.value)
      return
    }
    // 取一份的优先级：地址带的批次上下文 → 服务端标的 current → 本学年内批次号最大
    const qid = Number(route.query.submissionId)
    const picked =
      (qid && rows.find((r) => String(r.submissionId) === String(qid))) ||
      rows.find((r) => r.current) ||
      pickSubmission(rows)
    if (!picked) {
      // 列表有行、但本学年一份都没有 → 空态提示切学年（不再退回全量，见 pickSubmission 注释）
      yearEmpty.value = true
      if (routeMajorId.value) await loadMajorName(routeMajorId.value)
      return
    }
    submissionId.value = picked.submissionId
    submission.value = picked
    // ★ 先按当前维度列表建好空槽再渲染：模板里是 `forms[d.value].anchorLevel`，
    //   槽位缺失会让首屏直接抛 "Cannot read properties of undefined"。
    syncForms(abilitiesRaw.value)
    await Promise.all([reloadAbilities(), enrichSubmission(picked.submissionId)])
  } catch (e) {
    loadError.value = e?.message || '能力表数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

/** 册子头增强（学院名 / 学年名 / 行级状态）+ 可编辑判定 —— 均取自详情接口（需 sztb:submission:query） */
async function enrichSubmission(id) {
  if (!canCheck.value) return
  try {
    const res = await openSubmissionDetail(id)
    // ★ 可编辑判定由服务端唯一下发
    applyEditState(res.data)
    if (res.data?.submission) submission.value = Object.assign({}, submission.value, res.data.submission)
  } catch (e) {
    // 降级：册子头用 list 的字段，不影响自评正文；可编辑态保持「未知 → 只读」
  }
}

async function loadMajorName(id) {
  try {
    const res = await getMajor(id)
    routeMajorName.value = res.data?.majorName || ''
  } catch (e) {
    routeMajorName.value = ''
  }
}

async function reload() {
  await init()
}

function onSubmissionChange(id) {
  const hit = submissions.value.find((s) => s.submissionId === id)
  submission.value = hit || null
  // ★ 换册子必须重取可编辑判定，否则会把上一份册子的「可编辑/只读」结论带过来
  resetEditState()
  reloadAbilities()
  enrichSubmission(id)
}

/* ---------------- 动作 ---------------- */

/** 收集要提交的维度：只提交已选档位的（后端 upsert，未提交的维度保持原样） */
function buildDims() {
  const out = []
  for (const d of dims.value) {
    const f = forms.value[d.value]
    if (!f || !f.anchorLevel) continue
    if (!f.descText || !f.descText.trim()) {
      proxy.$modal.msgWarning(`「${d.label}」已选档位，请补上结构化说明`)
      return null
    }
    out.push({
      dimCode: d.value,
      anchorLevel: f.anchorLevel,
      scaleVersion: scaleVersion.value,
      descText: f.descText.trim(),
      // 单值兼容字段（后端会写主表 evidence_file_id，= 列表首件）
      evidenceFileId: f.evidenceFileId || null,
      // ★ 一维多份的权威入参：后端 `replaceEvidence()` 整表覆盖写子表 `fill_ability_self_evidence`。
      //   只传 evidenceFileId 的话，其余份会在保存时被覆盖掉（2026-10-26 后端 a77f804 起生效）。
      evidenceFileIds: (evidenceFiles.value[d.value] || []).map((x) => x.fileId)
    })
  }
  if (!out.length) {
    proxy.$modal.msgWarning('请至少为一个维度选择档位')
    return null
  }
  return out
}

/**
 * 保存五维自评 + 佐证（**一次点击，用户不必先存五维再存佐证**）
 *
 * 后端约束决定了只能这样编排：`biz_file.biz_id` 必须是本维自评行 id，而行 id 要保存后才生成；
 * 且 `saveBatch` 返回 `R.to(true, null, ...)`（不含 id），只能靠 `reloadAbilities()` 回查。
 * 于是按「是否需要建行」分两条路，用户感知都是**按一次保存**：
 *
 *   A. 队列里有文件、且对应维度还没行 id（首次填报）
 *      ① saveBatch（先建行，此时证据还是空的）
 *      ② reloadAbilities() 拿 id
 *      ③ flushPendingFiles() 逐个上传
 *      ④ saveBatch（带 evidenceFileIds，写子表 + 主表首件）
 *      ⇒ 内部两次保存，但没有第一次就永远拿不到 biz_id，这是后端模型的硬约束。
 *
 *   B. 行 id 都在（二次编辑 / 只是补传附件）
 *      ① flushPendingFiles() 直接上传
 *      ② saveBatch 一次
 *      ⇒ 只保存一次。
 *
 * 失败处理：单份上传失败**不丢文件**（留在队列里），五维本身已保存成功，提示用户再按一次即可；
 *          第二次 saveBatch 失败（子表没写进去）也只提示重试，不明说「成功了」。
 */
async function onSave() {
  if (!canEdit.value) return false
  if (!scaleVersion.value) {
    proxy.$modal.msgWarning('未取到锚点量表版本号，无法保存（量表数据源不可用）')
    return false
  }
  const payloadDims = buildDims()
  if (!payloadDims) return false

  const queuedDims = Object.keys(pendingFiles.value).filter((dc) => pendingOf(dc).length)
  // 队列非空、且至少一维还没有行 id ⇒ 必须先落一次行
  const needRowFirst = queuedDims.some((dc) => !rowIdOf(dc))

  saving.value = true
  savingTip.value = ''
  try {
    if (needRowFirst) {
      savingTip.value = '正在保存五维自评…'
      await saveAbilitySelfBatch({ submissionId: submissionId.value, dims: payloadDims })
      // reload 内部会一并 loadEvidenceFiles()（按行 id 回查子表）；此时子表还是空的，
      // 本地已有的附件清单会被服务端结果覆盖 —— 队列里的文件不受影响，下一步照常上传。
      await reloadAbilities()
    }

    let failed = []
    let uploaded = 0
    if (queuedDims.length) {
      const r = await flushPendingFiles()
      failed = r.failed
      uploaded = r.ok
    }

    // 终态保存：把（老附件 + 本次新上传）的完整 evidenceFileIds 写进子表
    savingTip.value = '正在写入佐证关联…'
    const finalDims = buildDims()
    if (!finalDims) return false
    await saveAbilitySelfBatch({ submissionId: submissionId.value, dims: finalDims })

    lastSavedAt.value = formatDateTime(new Date())
    await reloadAbilities()

    if (failed.length) {
      proxy.$modal.msgWarning(
        `自评已保存；${failed.length} 份佐证上传失败，已留在待上传列表，再点一次「保存」可重试`
      )
    } else if (uploaded) {
      proxy.$modal.msgSuccess(`自评与 ${uploaded} 份佐证已一起保存`)
    } else {
      proxy.$modal.msgSuccess('自评已保存')
    }
    return true
  } catch (e) {
    return false
  } finally {
    saving.value = false
    savingTip.value = ''
  }
}

async function onSaveAndReview() {
  const ok = await onSave()
  if (!ok) return
  // 还有没传成功的文件（onSave 已提示「再点一次保存可重试」）⇒ 别把人跳到预检页，
  // 否则他看不到待上传列表，也不知道自己那几份佐证其实没进去
  if (Object.values(pendingFiles.value).some((l) => l && l.length)) return
  const id = routeMajorId.value || submission.value?.majorId || ''
  router.push(id ? `/profile/${id}/review` : '/profile/review')
}

/** 阻断项文案来自服务端（含专业名等可变内容），进 HTML 前必须转义 */
function escapeHtml(v) {
  return String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;'
  })[c])
}

/**
 * 提交册子（BR-FILL-05 提交即锁）
 *
 * ★ 本页是四图填报的**最后一步**（产业图 → 岗位图 → 能力表 → 预检提交），
 *   终局动作放这里才顺：原先「提交册子」挂在产业图上，等于第 1 张图就能把
 *   整本册子锁掉，用户看完产业图还没填岗位图/能力表就会误交。
 *
 * 顺序固定，任一步不过即中止：
 *   ① **先落盘**：整页是「暂存」式编辑（档位与说明都在本地 `forms`），
 *      不先保存的话屏幕上刚选的档位根本没进册子；`onSave()` 内部已含
 *      「档位 1-5 / 量表版本非空 / 说明非空 / 至少一维」的校验。
 *   ② **再预检**：`checkSubmission` 取服务端硬校验结论，有 BLOCK 就把清单摊给用户，
 *      不让他吃一个「提交失败：校验未通过」的黑盒错误。
 *      ⚠ 预检**接口本身失败不阻断提交**：后端 `submit` 前后会再跑一遍全量硬校验，
 *        这里只是「提前告知」，不该成为新的失败点。
 *   ③ 确认框（提交即锁、要改须学院退回或教务处解锁）→ `submitSubmission` → 重拉册子
 *      （状态转 college_audit，整页随即只读）。
 */
async function doSubmit() {
  if (!canEdit.value || !canSubmit.value || !submissionId.value) return

  // ① 落盘（未通过则用户已收到具体提示）
  const saved = await onSave()
  if (!saved) return

  // ② 预检
  let report = null
  try {
    const res = await checkSubmission(submissionId.value)
    report = res.data || null
  } catch (e) {
    report = null
  }
  const blockList = report?.blocks || []
  if (blockList.length) {
    const shown = blockList.slice(0, 8)
    const html = [
      '<div style="line-height:1.8">以下硬校验未通过，补齐后才能提交：</div>',
      '<ol style="margin:8px 0 0;padding-left:20px;line-height:1.8">',
      ...shown.map(
        (b) => `<li>${escapeHtml(b.message || b.code || '未通过项')}${b.target ? '（' + escapeHtml(b.target) + '）' : ''}</li>`
      ),
      '</ol>',
      blockList.length > shown.length
        ? `<div style="margin-top:8px;color:#909399">另有 ${blockList.length - shown.length} 项，完整清单见「提交预检」页。</div>`
        : ''
    ].join('')
    ElMessageBox.alert(html, '提交预检未通过', {
      type: 'warning',
      dangerouslyUseHTMLString: true,
      confirmButtonText: '知道了'
    }).catch(() => {})
    return
  }

  // ③ 确认 → 提交
  try {
    await proxy.$modal.confirm(
      '提交后册子内容立即锁定为只读并进入学院初审；如需修改须由学院退回或教务处解锁。确定提交？'
    )
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    await submitSubmission(submissionId.value)
    proxy.$modal.msgSuccess('已提交，册子进入学院初审并锁定')
    await reload()
  } catch (e) {
    /* 拦截器已提示（含后端 submit 时的全量硬校验拒绝；阻断项可去「提交预检」页看） */
  } finally {
    submitting.value = false
  }
}

async function onConfirm() {
  confirming.value = true
  try {
    await confirmAbilityDiagnosis(submissionId.value)
    proxy.$modal.msgSuccess('差距诊断已确认')
    await reloadAbilities()
  } catch (e) {
    // 全局拦截器已提示（重复确认会被后端拒绝）
  } finally {
    confirming.value = false
  }
}

/**
 * 选一份佐证（2.5）
 *
 * 两条路径（2026-10-26 起支持「五维 + 佐证一次保存」）：
 *   ① **本维已有自评行 id** ⇒ 立即上传（老路径，选完马上能看到文件名）；
 *   ② **本维还没有行 id**（首次填报，还没点过保存）⇒ 不报错了，文件进 `pendingFiles`
 *      待上传队列，点「保存」时由 `onSave()` 先建行、再逐个上传、最后写子表 —— 用户只按一次。
 *
 * ★ 上传只负责把文件写进 `biz_file`，bizId 用**本维自评行 id**（附件管理页按它归属到维度）；
 *   真正的"一维多份"关系由**保存**写入后端子表 `fill_ability_self_evidence`
 *   —— 见 `buildDims()` 里的 `evidenceFileIds`（后端 a77f804 起）。
 * ★ 主表单值列同步为第一份（`syncPrimaryEvidence`），保住评审端/导出的既有口径。
 */
async function onUpload(opt, dimCode) {
  // 格式 / 大小先拦（两个分支共用，别只在某一条路上校验）
  if (!checkEvidenceFile(opt.file)) {
    opt.onError && opt.onError(new Error('文件校验未通过'))
    return
  }
  const rowId = rowIdOf(dimCode)
  // ② 没有行 id：攒进队列，不写库（绝不为了传附件把半成品自评偷偷写库）
  if (!rowId) {
    // `multiple` 时每个文件各调一次，只在队列由空变非空时提示，否则一次选 5 份会弹 5 条
    const wasEmpty = !pendingOf(dimCode).length
    pendingFiles.value[dimCode] = pendingOf(dimCode).concat([
      {
        uid: `${dimCode}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
        file: opt.file,
        name: opt.file.name
      }
    ])
    if (wasEmpty) proxy.$modal.msgSuccess('已加入待上传，点「保存」时与五维一并提交')
    opt.onSuccess && opt.onSuccess({})
    return
  }
  // ① 已有行 id：立即上传
  uploadingDim.value = dimCode
  try {
    const res = await uploadBizFile(opt.file, EVI_BIZ_TYPE, EVI_BIZ_PREFIX, rowId)
    const d = res.data || {}
    if (!d.fileId) throw new Error('上传未返回附件ID')
    const list = evidenceFiles.value[dimCode] || []
    // 后端对同 bizId 同内容（SHA-256）会幂等复用同一条记录 ⇒ 按 fileId 去重，避免重复展示
    if (!list.some((f) => String(f.fileId) === String(d.fileId))) {
      evidenceFiles.value[dimCode] = list.concat([
        { fileId: d.fileId, fileName: d.fileName || opt.file.name }
      ])
    }
    syncPrimaryEvidence(dimCode)
    // ★ 与 removeEvidence 的提示口径保持一致：上传只落 `biz_file`（文件 + bizId），
    //   真正的「一维多份」关系要等「保存」整表覆盖写子表 `fill_ability_self_evidence`。
    //   此前这里只说「佐证已上传」，专业负责人以为已存好就关了页面 —— 册子 932 的 3 份佐证
    //   就是因此只存在于 biz_file、子表为空（评审页汇总不到，靠前端兜底才看得见）。
    proxy.$modal.msgSuccess('佐证已上传，点「保存」后生效')
    opt.onSuccess && opt.onSuccess(res)
  } catch (e) {
    opt.onError && opt.onError(e)
  } finally {
    uploadingDim.value = ''
  }
}

/**
 * 把待上传队列里的文件真正上传（供 `onSave()` 编排调用）
 *
 * 前提：调用前必须已保证每个队列里的维度都有行 id（`onSave()` 会先落一次行）。
 * 失败的文件**留在队列里**而不是丢弃 —— 用户可以再点一次「保存」重试。
 *
 * @returns {Promise<{ok:number, failed:string[]}>}
 */
async function flushPendingFiles() {
  const queued = Object.keys(pendingFiles.value).filter((dc) => pendingOf(dc).length)
  const total = queued.reduce((n, dc) => n + pendingOf(dc).length, 0)
  if (!total) return { ok: 0, failed: [] }

  let done = 0
  let ok = 0
  const failed = []
  for (const dimCode of queued) {
    const rowId = rowIdOf(dimCode)
    const left = []
    for (const item of pendingOf(dimCode)) {
      if (!rowId) {
        left.push(item)
        failed.push(item.name)
        continue
      }
      savingTip.value = `正在上传佐证材料…（${done + 1}/${total}）`
      try {
        const res = await uploadBizFile(item.file, EVI_BIZ_TYPE, EVI_BIZ_PREFIX, rowId)
        const d = res.data || {}
        if (!d.fileId) throw new Error('上传未返回附件ID')
        const cur = evidenceFiles.value[dimCode] || []
        if (!cur.some((f) => String(f.fileId) === String(d.fileId))) {
          evidenceFiles.value[dimCode] = cur.concat([
            { fileId: d.fileId, fileName: d.fileName || item.name }
          ])
        }
        ok += 1
      } catch (e) {
        // 单份失败不打断其余文件（zip 可能几百 MB，全量重来代价太大）
        left.push(item)
        failed.push(item.name)
      }
      done += 1
    }
    pendingFiles.value[dimCode] = left
    syncPrimaryEvidence(dimCode)
  }
  savingTip.value = ''
  return { ok, failed }
}

/** 把该维度第一份附件同步到自评行的单值列（后端只有这一列，评审端/导出按它取） */
function syncPrimaryEvidence(dimCode) {
  const f = forms.value[dimCode]
  if (!f) return
  const first = (evidenceFiles.value[dimCode] || [])[0]
  f.evidenceFileId = first ? first.fileId : null
  f.evidenceName = first ? (first.fileName || '') : ''
}

/** 移除某一份佐证（逻辑删除，已进快照的会被后端拒绝并提示） */
async function removeEvidence(dimCode, item) {
  if (!item?.fileId) return
  try {
    await proxy.$modal.confirm(`确定移除「${item.fileName || '附件 #' + item.fileId}」？`)
  } catch (e) {
    return
  }
  try {
    await delBizFile(item.fileId)
    evidenceFiles.value[dimCode] = (evidenceFiles.value[dimCode] || []).filter(
      (f) => String(f.fileId) !== String(item.fileId)
    )
    syncPrimaryEvidence(dimCode)
    // 真值在后端子表 `fill_ability_self_evidence`，整表覆盖写发生在「保存」时 ——
    // 这里只更新本地清单，提示用户点保存，避免以为已经落库（刷新会回来）
    proxy.$modal.msgSuccess('已移除该份佐证，点「保存」后生效')
  } catch (e) {
    /* 拦截器已提示（快照锁定 / 无权限等） */
  }
}

/** 下载某一份佐证 */
async function onDownloadFile(item) {
  if (!item?.fileId) return
  try {
    const meta = await getBizFile(item.fileId).catch(() => null)
    const blob = await downloadBizFile(item.fileId)
    saveAs(blob, meta?.data?.fileName || item.fileName || `能力表佐证_${item.fileId}`)
  } catch (e) {
    proxy.$modal.msgError('佐证下载失败')
  }
}

/**
 * 字典是异步到的：若它在首屏之后才返回，`dims` 会从兜底五维切换成字典维度，
 * 此时必须按服务端自评行重建表单槽 —— 否则模板访问 `forms[d.value]` 会拿到 undefined。
 */
watch(dims, () => syncForms(abilitiesRaw.value))

watch(() => routeMajorId.value, () => init())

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

.sub-pick {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 20px;
}

.sp-label {
  font-size: 13px;
  color: var(--mju-text-secondary);
}

/* ---------------- 量表概览 ---------------- */
.scale-card {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px 36px;
  padding: 14px 20px;
}

.sc-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.sc-k {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.sc-v {
  font-size: 14px;
  font-weight: 600;
  color: var(--mju-text-primary);

  &.is-warn {
    color: #ff7d00;
  }

  &.is-ok {
    color: #00b42a;
  }
}

.sc-note {
  flex: 1 1 100%;
  margin: 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.6;
}

/* ---------------- 维度卡 ---------------- */
.dim-card {
  border-left: 4px solid transparent;

  &.lvl-1 { border-left-color: #f53f3f; }
  &.lvl-2 { border-left-color: #ff7d00; }
  &.lvl-3 { border-left-color: #9ca3af; }
  &.lvl-4 { border-left-color: #00b42a; }
  &.lvl-5 { border-left-color: #0a57f0; }

  &.is-tipped {
    box-shadow: 0 0 0 1px rgba(255, 125, 0, 0.35);
  }
}

.dim-cur {
  font-size: 13px;
  font-weight: 600;
  color: var(--mju-primary);
}

.lv-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;

  :deep(.el-radio-button__inner) {
    padding: 8px 14px;
  }
}

.lv-name {
  margin-left: 4px;
  opacity: 0.85;
}

.anchor-hint {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px;
  padding: 8px 12px;
  margin-bottom: 12px;
  border-radius: 6px;
  background: rgba(10, 87, 240, 0.05);
  font-size: 12px;
  line-height: 1.6;

  &.is-miss {
    background: rgba(255, 125, 0, 0.08);
    color: #b25c00;
    margin-top: -4px;
  }
}

.ah-label {
  font-weight: 600;
  color: var(--mju-primary);
}

.ah-desc {
  color: var(--mju-text-primary);
}

.ah-range {
  color: var(--mju-text-muted);
}

.evi-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 10px;
  font-size: 12px;
}

.evi-label {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--mju-text-secondary);
}

.evi-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.evi-item {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.evi-name {
  color: var(--mju-text-primary);
}

/* 已选未上传：弱化显示，与「已落库」的附件区分开 */
.evi-item.is-pending .evi-name {
  color: var(--mju-text-muted);
}

.evi-empty {
  color: var(--mju-text-muted);
}

.evi-upload {
  display: inline-block;
}

.evi-tip {
  color: var(--mju-text-muted);
}

/* 「首次保存时与五维一起提交」这句只在还没行 id 时出现 */
.evi-tip-em {
  margin-left: 4px;
  font-style: normal;
  color: var(--mju-color-primary, #0a57f0);
}

.sys-tip {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 10px 0 0;
  font-size: 12px;
  color: #ff7d00;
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

.sb-left {
  display: flex;
  align-items: center;
  gap: 10px;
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
