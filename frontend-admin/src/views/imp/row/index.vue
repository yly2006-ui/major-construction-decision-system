<!--
  导入指标明细（A 线 模块 03 · T03-3）
  数据源：/sztb/imp/row/list（只读）
  说明：招生/就业指标长表（指标 × 年份 × 维度）。行数据由导入引擎产生，
        不开放手工增删改 —— 要改数据只能驳回原批次后重传。
        P07 招生图 / P08 就业图按 majorId 从这里取「招生五指标 × 5 年」「就业六维 × 3 年」趋势。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">导入指标明细</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院专业。范围由脚本 applyCollegeScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="导入明细接口未返回数据"
    />

    <!-- 学院范围未裁定：学院管理员但反查不到本院 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />

    <!-- 后端未按本院收窄：账号没绑 sys_user_ext.college_id，后端按「不受限」放行全校
         → 行数据已由本页按本院过滤，但表头合计仍是后端口径，必须说清楚 -->
    <data-fallback-alert
      :show="scopeBackendOpen"
      title="该账号尚未绑定学院，表头合计可能仍是全校口径"
    />

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <el-form-item label="导入批次ID">
        <el-input-number
          v-model="query.importId"
          :min="1"
          :controls="false"
          placeholder="精确"
          style="width: 130px"
        />
      </el-form-item>
      <el-form-item label="专业">
        <!-- 学院管理员的专业下拉只列本院专业：后端不对本接口的专业选项做过筛，
             列出别院专业等于给了「选了必然查空」的假入口 -->
        <el-select
          v-model="query.majorId"
          :placeholder="isCollegeAdmin ? '本院专业' : '全部'"
          clearable
          filterable
          style="width: 220px"
        >
          <el-option
            v-for="m in selectableMajors"
            :key="m.majorId"
            :label="`${m.majorName}（${m.majorCode}）`"
            :value="m.majorId"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="指标">
        <!-- 2026-11-01：指标是 dim_indicator 里定死的字典值，改成下拉选中文名。
             提交值仍是 indicatorCode（接口与后端查询零改动）；
             下拉里输入编码也能搜到 —— 甲方不用记编码，开发排查也不用切页面。 -->
        <el-select
          v-model="query.indicatorCode"
          placeholder="全部"
          clearable
          filterable
          :filter-method="filterIndicator"
          style="width: 230px"
        >
          <el-option-group
            v-for="group in indicatorGroups"
            :key="group.name"
            :label="group.name"
          >
            <el-option
              v-for="o in group.options"
              :key="o.indicatorCode"
              :label="o.indicatorName"
              :value="o.indicatorCode"
            />
          </el-option-group>
        </el-select>
      </el-form-item>
      <el-form-item label="数据年份">
        <el-input-number
          v-model="query.dataYear"
          :min="2000"
          :max="2100"
          :controls="false"
          placeholder="如 2025"
          style="width: 120px"
        />
      </el-form-item>
      <el-form-item label="质量标签">
        <el-select v-model="query.qualityTag" placeholder="全部" clearable style="width: 150px">
          <el-option
            v-for="d in eval_quality_tag"
            :key="d.value"
            :label="d.label"
            :value="d.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="行状态">
        <el-select v-model="query.rowStatus" placeholder="全部" clearable style="width: 120px">
          <el-option
            v-for="d in eval_row_status"
            :key="d.value"
            :label="d.label"
            :value="d.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 列表 -->
    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Grid /></el-icon></span>
        <span class="card-title">指标明细</span>
        <div class="card-head-extra">
          <!-- <span class="toolbar-note">只读 · 按专业、指标编码、年份升序（趋势图取数顺序）</span> -->
        </div>
      </div>

      <div class="toolbar">
        <el-button plain @click="load">刷新</el-button>
      </div>

      <!-- ★ 2026-10-10：数据源由 rows 换成 visibleList —— 学院管理员只出本院专业的行。
           后端 ImpRowDataServiceImpl 经 ImpPermissionSupport#applyRowDataScope 按
           sys_user_ext.college_id 收窄，但该列为空时按「不受限」放行全校；本页按
           sys_dept.dept_id 反查的本院再兜一道，见脚本 visibleList / applyCollegeScope。 -->
      <el-table v-loading="loading" :data="visibleList" border stripe style="width: 100%">
        <el-table-column label="序号" type="index" :index="seqIndex(query)" align="center" width="70" />
        <el-table-column label="导入批次" width="100" align="center">
          <template #default="{ row }">{{ row.importId ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="专业" min-width="180" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ majorName(row.majorId) }}</template>
        </el-table-column>
        <el-table-column label="指标" min-width="190" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ indicatorLabel(row) }}</template>
        </el-table-column>
        <el-table-column label="数据年份" width="100" align="center">
          <template #default="{ row }">{{ row.dataYear ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="维度键" width="120" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.dimKey || '—' }}</template>
        </el-table-column>
        <el-table-column label="数值" width="120" align="right">
          <template #default="{ row }">
            <span :class="{ 'num-empty': row.valueNum == null }">{{ row.valueNum ?? '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="文本值" min-width="150" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.valueText || '—' }}</template>
        </el-table-column>
        <el-table-column label="对标值" width="120" align="right">
          <template #default="{ row }">
            <span :class="{ 'num-empty': row.compareValue == null }">
              {{ row.compareValue ?? '—' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="对标年份" width="100" align="center">
          <template #default="{ row }">{{ row.compareYear ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="质量标签" width="150" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_quality_tag" :value="row.qualityTag" />
          </template>
        </el-table-column>
        <el-table-column label="行状态" width="100" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_row_status" :value="row.rowStatus" />
          </template>
        </el-table-column>
        <el-table-column label="源文件行号" width="110" align="center">
          <template #default="{ row }">{{ row.sourceRowNo ?? '—' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty :description="emptyText" />
        </template>
      </el-table>

      <pagination
        v-show="total > 0"
        v-model:page="query.pageNum"
        v-model:limit="query.pageSize"
        :total="total"
        @pagination="load"
      />
    </div>
  </div>
</template>

<script setup name="ImpRow">
import { computed, getCurrentInstance, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Grid } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useSztbDict } from '@/utils/sztbDict'
import { resolveMenuRole } from '@/utils/roleMenu'
import useUserStore from '@/store/modules/user'
import { loadCollegeOptions, loadMajorScopeOptions, isMajorScopeUnrestricted } from '@/utils/optionSources'
import { listImpRowData } from '@/api/sztb/imp/impRowData'
import { listObjectionIndicatorOptions } from '@/api/sztb/imp/dqObjection'
import { listMajor } from '@/api/sztb/org/major'

const route = useRoute()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()

const dicts = useSztbDict('eval_quality_tag', 'eval_row_status')
const eval_quality_tag = dicts.eval_quality_tag
const eval_row_status = dicts.eval_row_status

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  importId: null,
  majorId: null,
  indicatorCode: '',
  dataYear: null,
  qualityTag: '',
  rowStatus: '',
  pageNum: 1,
  pageSize: 10
})

/** 专业下拉（用于 majorId → 专业名映射；每行都带 collegeId，见 OrgMajorVo） */
const majorOptions = ref([])
/**
 * 服务端权威的「专业候选可见范围」＝ `GET /sztb/org/major/options/major`
 * 返回的专业ID集合。`null` = 没取到（接口失败）⇒ 退回本地口径。
 */
const serverScopeMajorIds = ref(null)
/**
 * 服务端那一份**是否没做行级收窄**（结果里出现 >1 个学院）。
 * `true` ⇒ 两项绑定都为空、放行全校 ⇒ 才需要本地兜底。见 `selectableMajors`。
 */
const serverScopeUnrestricted = ref(false)

/* ==================== 数据范围（学院隔离） ==================== */

/**
 * 是否学院管理员 —— 决定本页数据范围是否收窄到「本院」。
 *
 * 与 `views/major/index.vue` / `views/snapshot/gate/index.vue` 同源（都走 `resolveMenuRole`，
 * 与顶部菜单 / 落地页一致）。
 * ★ 不能只看「有没有 deptId」：教务处 / 校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const isCollegeAdmin = computed(() => resolveMenuRole(userStore.roles) === 'college')

/** 学院档案（归一化成 { collegeId, collegeName, deptId } —— deptId 是反查的挂接点） */
const colleges = ref([])
/** 反查出的本院档案；未识别到为 null */
const scopeCollege = ref(null)
/** 学院管理员但未能反查出本院 → 不展示全校，改为空态 + 提示 */
const scopeFailed = ref(false)
/**
 * 后端疑似未按本院收窄（取回来的行里出现了别院专业）→ 一次性置位。
 * 用于给出「表头合计仍是全校口径」的提示：后端 stats/total 是它自己算的，
 * 前端收窄不了它，只能把口径差异说出来，不能装作一致。
 */
const scopeBackendOpen = ref(false)

/** 本院专业ID集合；未裁定或非学院管理员时为 null（= 不做前端收窄） */
const myMajorIds = computed(() => {
  if (!isCollegeAdmin.value || !scopeCollege.value) return null
  const ids = new Set()
  majorOptions.value.forEach((m) => {
    if (m.collegeId === scopeCollege.value.collegeId) ids.add(m.majorId)
  })
  return ids
})

/**
 * 专业下拉可选项 —— 两级来源，**服务端优先**：
 *
 *   ① 服务端：`GET /sztb/org/major/options/major`（`loadMajorScopeOptions()`）按
 *      `sys_user_ext` 收窄 —— 专业负责人＝本专业、学院管理员＝本院、无绑定＝全校。
 *      与列表接口的收窄同源，是权威口径。
 *   ② 本地兜底：`/sztb/org/major/list` 不做行级过滤，故按 `deptId → org_college` 反查本院
 *      （每行都带 `collegeId`）。**只在服务端没做收窄时才用。**
 *
 * 【为什么不叠加取交集】本地那道是**启发式**（`user.deptId → org_college.dept_id`），
 * 与 `sys_user_ext.college_id` 可能指向不同学院（2026-10-11 实测 `test_college`：
 * ext.college_id=2，而 dept 100 反查得 8）—— 取交集会把下拉裁成空，
 * 比不收窄更糟：用户明明有权限，却一个专业都选不了。
 *
 * 【判据】服务端结果里出现 **>1 个学院** ⇒ 它没做行级收窄 ⇒ 才退回本地兜底。
 * `serverScopeMajorIds` 为 `null`（没取到）同理退回本地。
 */
const selectableMajors = computed(() => {
  // 服务端做了收窄 ⇒ 以它为准（本地反查是启发式，可能裁错学院）
  if (serverScopeMajorIds.value && !serverScopeUnrestricted.value) {
    return majorOptions.value.filter((m) => serverScopeMajorIds.value.has(m.majorId))
  }
  // 服务端没收窄（缺口）或没取到 ⇒ 本地兜底
  return !isCollegeAdmin.value
    ? majorOptions.value
    : (scopeCollege.value ? majorOptions.value.filter((m) => m.collegeId === scopeCollege.value.collegeId) : [])
})

/**
 * 表格数据 —— 学院管理员的第二道收窄。
 *
 * 【为什么后端收了还要再收一道】
 *   后端 `ImpPermissionSupport#applyRowDataScope` 按 `sys_user_ext.college_id` 收窄，
 *   **该列为空时按「不受限」放行全校**（与教务处同一分支）—— 2026-10-10 实测：
 *   只绑了部门、没绑学院的学院管理员账号，本接口返回的是全校行。
 *   本页按 `sys_dept.dept_id → org_college.dept_id`（**另一来源**）反查本院，
 *   两道合起来才能封住这个缺口。
 *
 * 【fail-closed】学院管理员但反查不到本院 ⇒ 返回空数组，不展示全校 ——
 *   学院管理员的语义就是「只看本院」，静默放宽成全校属于越权展示。
 * 【majorId 为 null 的行】归不到任何学院，对学院管理员一律不展示
 *   （与后端 byCollege 分支 `in(majorId, 本院专业)` 同一效果）。
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value) return rows.value
  if (!myMajorIds.value) return []
  return rows.value.filter((r) => r.majorId != null && myMajorIds.value.has(r.majorId))
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (!isCollegeAdmin.value) return ''
  return scopeCollege.value
    ? `学院管理员 · 仅显示本院专业（${scopeCollege.value.collegeName}）的指标明细`
    : '学院管理员 · 仅显示本院专业的指标明细'
})

/** 表格空态文案：区分「范围没裁定出来」与「确实没有数据」 */
const emptyText = computed(() => {
  if (isCollegeAdmin.value && scopeFailed.value) return '未能确定当前账号所属学院，暂不展示数据'
  if (isCollegeAdmin.value) return '本院暂无指标明细'
  return '暂无指标明细'
})

/**
 * 学院范围裁定（必须在学院档案与专业档案都加载后调用）。
 *
 * 链路：`getInfo` 下发的 `user.deptId`（sys_dept）→ 在 org_college 里按 `deptId` 反查
 * → 得 `collegeId` → 收窄列表与专业下拉。
 * ★ 反查不到时**不回落成全校**，而是置 `scopeFailed`，由 `load()` 短路不取数。
 *   口径与 `views/major/index.vue#applyCollegeScope` 保持一致（多页同一件事，别各自漂移）。
 * ★ 同一个 `dept_id` 可能挂多条学院档案（测试库里 college 1 / 5 都是 dept 200，
 *   2 / 17 都是 dept 201），取 `collegeId` 最小的一条 —— 生产库一 dept 一学院，不受影响。
 *
 * @returns {boolean} 是否可以按当前范围取数（false = 学院管理员但未裁定出本院）
 */
function applyCollegeScope() {
  if (!isCollegeAdmin.value) {
    // 教务处 / 校领导 / 超管等：口径为全校，不做任何锁定
    scopeCollege.value = null
    scopeFailed.value = false
    return true
  }
  const deptId = userStore.deptId
  const hit = deptId == null
    ? null
    : colleges.value
        .filter((c) => String(c.deptId) === String(deptId))
        .sort((a, b) => a.collegeId - b.collegeId)[0] || null
  scopeCollege.value = hit
  scopeFailed.value = !hit
  return !!hit
}

/** 采样判断后端是否真的按本院收窄（出现别院专业 ⇒ 没收到），命中一次即置位 */
function markScopeBackendOpen() {
  if (scopeBackendOpen.value || !myMajorIds.value) return
  const open = rows.value.some((r) => r.majorId != null && !myMajorIds.value.has(r.majorId))
  if (open) scopeBackendOpen.value = true
}

function majorName(majorId) {
  if (majorId == null) return '—'
  const hit = majorOptions.value.find((m) => m.majorId === majorId)
  return hit ? `${hit.majorName}（${hit.majorCode}）` : String(majorId)
}

async function load() {
  // 学院管理员但没能裁定出本院 ⇒ 不取数：后端此时按「不受限」放行全校，取了就是越权展示
  if (isCollegeAdmin.value && scopeFailed.value) {
    rows.value = []
    total.value = 0
    degraded.value = false
    loading.value = false
    return
  }
  loading.value = true
  try {
    const res = await listImpRowData(query)
    rows.value = res.rows || []
    total.value = res.total || 0
    degraded.value = false
    markScopeBackendOpen()
  } catch (e) {
    rows.value = []
    total.value = 0
    degraded.value = true
  } finally {
    loading.value = false
  }
}

async function loadMajorOptions() {
  try {
    const res = await listMajor({ pageNum: 1, pageSize: 500 })
    majorOptions.value = res.rows || []
  } catch (e) {
    majorOptions.value = []
    proxy.$modal.msgError('专业列表加载失败（GET /sztb/org/major/list），相关专业暂显示为数字，请刷新重试')
  }
}

/* ==================== 指标中文名（2026-11-01） ==================== */

/**
 * 指标下拉选项 —— 复用异议页那份 `GET /sztb/imp/objection/options/indicator`：
 * 返回 `{ indicatorCode, indicatorName, groupName }`，已按「招生图 / 就业图」分好组，
 * 且受 `sztb:dqObjection:list` 保护，学院管理员有该权限（菜单里已配）。
 * 不复用指标字典页的 `GET /sztb/org/indicator/list`：那个要 `sztb:indicator:list`，
 * 学院管理员打它 403，下拉会整片空白。
 */
const indicatorOptions = ref([])
/** 下拉里的过滤词：中文名与编码都参与匹配 */
const indicatorKeyword = ref('')

/** 按分组渲染（保持接口给的顺序：招生图在前、就业图其次） */
const indicatorGroups = computed(() => {
  const kw = indicatorKeyword.value.trim().toLowerCase()
  const matched = !kw
    ? indicatorOptions.value
    : indicatorOptions.value.filter(
        (o) =>
          String(o.indicatorName || '').toLowerCase().includes(kw) ||
          String(o.indicatorCode || '').toLowerCase().includes(kw)
      )
  const groups = []
  matched.forEach((o) => {
    const name = o.groupName || '其他'
    let g = groups.find((x) => x.name === name)
    if (!g) {
      g = { name, options: [] }
      groups.push(g)
    }
    g.options.push(o)
  })
  return groups
})

/** el-select 自定义过滤：接管默认的「只按 label 前缀匹配」 */
function filterIndicator(keyword) {
  indicatorKeyword.value = keyword || ''
}

/**
 * 行上的指标显示：优先用后端回填的中文名，
 * 指标已被删除（历史行，如 8025）时回退下拉里的名字，再回退编码。
 */
const indicatorNameByCode = computed(() => {
  const map = new Map()
  indicatorOptions.value.forEach((o) => map.set(o.indicatorCode, o.indicatorName))
  return map
})

function indicatorLabel(row) {
  return row.indicatorName || indicatorNameByCode.value.get(row.indicatorCode) || row.indicatorCode || '—'
}

async function loadIndicatorOptions() {
  try {
    const res = await listObjectionIndicatorOptions()
    indicatorOptions.value = res.data || []
  } catch (e) {
    indicatorOptions.value = []
    proxy.$modal.msgError('指标选项加载失败（GET /sztb/imp/objection/options/indicator），指标暂显示为编码')
  }
}

function handleQuery() {
  query.pageNum = 1
  load()
}

function resetQuery() {
  query.importId = null
  query.majorId = null
  query.indicatorCode = ''
  indicatorKeyword.value = ''
  query.dataYear = null
  query.qualityTag = ''
  query.rowStatus = ''
  handleQuery()
}

/** 支持从「数据导入」页带 importId 跳入（query 里是字符串，需转数值） */
function applyRouteQuery() {
  const importId = route.query.importId
  if (importId) {
    const n = Number(importId)
    if (!Number.isNaN(n)) query.importId = n
  }
  const majorId = route.query.majorId
  if (majorId) {
    const n = Number(majorId)
    if (!Number.isNaN(n)) query.majorId = n
  }
  // 从路由带进来的专业若不在可选范围内（含服务端收窄那一道），直接丢掉
  // （留着会拿出一张必然为空的表，看着像「本院没有数据」）
  const allowed = new Set(selectableMajors.value.map((m) => m.majorId))
  if (allowed.size && query.majorId != null && !allowed.has(query.majorId)) {
    query.majorId = null
  }
}

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案必须先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② 专业档案（每行带 `collegeId`）就位后才能算出「本院专业集合」；
 *   ③ `applyCollegeScope()` 据此决定「列表取不取数」「专业下拉列哪些」；
 *   ④ 最后才是路由参数 + 列表取数。
 * （学院档案走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求；
 *   专业候选范围 `loadMajorScopeOptions()` 只喂下拉、不参与范围裁定，可与①②并行。）
 */
async function boot() {
  const [loadedColleges, loadedScopeMajors] = await Promise.all([
    loadCollegeOptions(),
    loadMajorScopeOptions(),
    // 指标下拉与学院/专业档案互不依赖，放一起并行；失败只会让指标列退回编码，不挡列表取数
    loadIndicatorOptions()
  ])
  colleges.value = loadedColleges.map((c) => ({
    collegeId: c.value,
    collegeName: c.label,
    deptId: c.raw?.deptId ?? null
  }))
  serverScopeMajorIds.value = loadedScopeMajors == null
    ? null
    : new Set(loadedScopeMajors.map((m) => m.value))
  serverScopeUnrestricted.value = isMajorScopeUnrestricted(loadedScopeMajors)
  await loadMajorOptions()
  applyCollegeScope()
  applyRouteQuery()
  load()
}

boot()
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.toolbar-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}

.num-empty {
  color: var(--mju-text-muted, #9ca3af);
}
</style>
