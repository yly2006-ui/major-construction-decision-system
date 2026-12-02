<!--
  专业档案（模块 01 · T01-2）

  对应后端已登记菜单：sys_menu 2204「专业档案」/ component = org/major/index
  （挂在「数据生产 › 组织与主数据」下，真实路由 /production/org/major）

  数据源（接口优先，无接口处走空态，不臆造）：
    · 专业列表   GET  /sztb/org/major/list         A 线**平铺**信封 → res.rows / res.total
    · 专业详情   GET  /sztb/org/major/{majorId}    → res.data
    · 学院下拉   GET  /sztb/org/college/list        用于「所属学院」筛选与列表名称映射
    · 新增       POST /sztb/org/major
    · 修改       PUT  /sztb/org/major
    · 删除       DELETE /sztb/org/major/{majorId}  逻辑删除（del_flag=2）

  契约要点（读自 OrgMajorCreate / Update / Vo / Query）：
    · major_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 填充，表单不含
    · majorCode 全局唯一：新增必填，**修改不可变更**（传了必须与原值一致）→ 表单内禁用
    · collegeId 必填，服务端校验学院存在且未删除
    · majorStatus / degreeType 走字典（eval_major_status / eval_degree_type），
      不硬编码取值 —— 后端按字典命中校验，写死值会被判非法
    · evalFlag（是否参与本学年评审）/ isNewFlag（是否新设）：后端无对应字典，
      为 1/0 二值标记，故用本地静态选项

  ★ 本页由后端菜单驱动（generateRoutes → loadView('views/{component}.vue')），
    故**不写静态路由**，建好文件即可访问；按钮权限串照抄 sys_menu 的 F 记录。

  ★ A 线口径提醒：org 包的 VO **不回填展示名**（无 collegeName），
    故列表的「所属学院」由前端按 collegeId 在学院下拉结果里建映射取得。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">专业档案</h2>
      </div>
      <p class="mju-head-sub">共 {{ total }} 个专业</p>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="专业编码" prop="majorCode">
        <el-input v-model="queryParams.majorCode" placeholder="请输入专业编码" clearable style="width: 170px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="专业名称" prop="majorName">
        <el-input v-model="queryParams.majorName" placeholder="请输入专业名称" clearable style="width: 170px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="所属学院" prop="collegeId">
        <el-select v-model="queryParams.collegeId" placeholder="全部学院" clearable filterable style="width: 200px">
          <el-option v-for="item in collegeOptions" :key="item.collegeId" :label="item.collegeName" :value="item.collegeId" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业状态" prop="majorStatus">
        <el-select v-model="queryParams.majorStatus" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="dict in eval_major_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="是否参评" prop="evalFlag">
        <el-select v-model="queryParams.evalFlag" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="item in EVAL_FLAG_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 110px">
          <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Collection /></el-icon></span>
        <span class="card-title">专业列表</span>
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:major:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="majorList">
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="专业编码" align="center" prop="majorCode" width="110" />
        <el-table-column label="专业名称" align="left" prop="majorName" min-width="170" :show-overflow-tooltip="true" />
        <el-table-column label="所属学院" align="left" min-width="190" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ collegeName(scope.row.collegeId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="学制" align="center" width="80">
          <template #default="scope">
            <span>{{ scope.row.schoolingYear ? scope.row.schoolingYear + ' 年' : '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="设立年份" align="center" prop="setupYear" width="100">
          <template #default="scope">
            <span>{{ scope.row.setupYear ?? '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="专业状态" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_major_status" :value="scope.row.majorStatus" />
          </template>
        </el-table-column>
        <el-table-column label="是否参评" align="center" width="100">
          <template #default="scope">
            <el-tag v-if="scope.row.evalFlag === '1'" type="success" size="small">参评</el-tag>
            <el-tag v-else-if="scope.row.evalFlag === '0'" type="info" size="small">不参评</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="授予学位" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_degree_type" :value="scope.row.degreeType" />
          </template>
        </el-table-column>
        <el-table-column label="新设" align="center" width="80">
          <template #default="scope">
            <el-tag v-if="scope.row.isNewFlag === '1'" type="warning" size="small">新设</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="排序" align="center" prop="sortNo" width="80" />
        <el-table-column label="状态" align="center" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:major:edit']">修改</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:major:remove']">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无专业数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="600px" append-to-body>
      <el-form ref="majorRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="专业编码" prop="majorCode">
          <el-input v-model="form.majorCode" :disabled="isEdit" placeholder="国家专业目录编码，如 080902" />
        </el-form-item>
        <el-form-item label="专业名称" prop="majorName">
          <el-input v-model="form.majorName" placeholder="如 软件工程" />
        </el-form-item>
        <el-form-item label="所属学院" prop="collegeId">
          <el-select v-model="form.collegeId" placeholder="请选择所属学院" filterable style="width: 100%">
            <el-option v-for="item in collegeOptions" :key="item.collegeId" :label="item.collegeName" :value="item.collegeId" />
          </el-select>
        </el-form-item>
        <el-form-item label="专业负责人" prop="leaderUserIds">
          <el-select v-model="form.leaderUserIds" multiple filterable clearable
            placeholder="可选择多位（一个专业可有多名负责人）"
            :loading="leaderLoading" :no-data-text="leaderEmptyText" style="width: 100%">
            <el-option v-for="u in leaderOptions" :key="u.userId" :label="u.name" :value="u.userId">
              <span>{{ u.fullLabel }}</span>
              <span v-if="u.current" class="leader-current-tag">本专业现有</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="学制（年）" prop="schoolingYear">
          <el-input-number v-model="form.schoolingYear" :min="1" :max="10" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="设立年份" prop="setupYear">
          <el-input-number v-model="form.setupYear" :min="1900" :max="2100" controls-position="right" placeholder="如 2018" style="width: 100%" />
        </el-form-item>
        <el-form-item label="专业状态" prop="majorStatus">
          <el-select v-model="form.majorStatus" placeholder="请选择专业状态" style="width: 100%">
            <el-option v-for="dict in eval_major_status" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否参评" prop="evalFlag">
          <el-radio-group v-model="form.evalFlag">
            <el-radio v-for="item in EVAL_FLAG_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="授予学位" prop="degreeType">
          <el-select v-model="form.degreeType" placeholder="请选择授予学位" clearable style="width: 100%">
            <el-option v-for="dict in eval_degree_type" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否新设" prop="isNewFlag">
          <el-radio-group v-model="form.isNewFlag">
            <el-radio v-for="item in NEW_FLAG_OPTIONS" :key="item.value" :value="item.value">{{ item.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序号" prop="sortNo">
          <el-input-number v-model="form.sortNo" :min="0" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="OrgMajor">
import { listMajor, getMajor, addMajor, updateMajor, delMajor } from '@/api/sztb/org/major'
import { listCollege } from '@/api/sztb/org/college'
import { listUserRoleBindings } from '@/api/sztb/support/userRole'
import { bindUserMajor } from '@/api/sztb/support/userExt'
import { useSztbDict } from '@/utils/sztbDict'
import { Collection } from '@element-plus/icons-vue'

/**
 * 是否参评 / 是否新设的本地静态选项
 * 后端无对应字典（Create/Update 里是 max=1 的自由串），故在此给出 1/0 二值。
 */
const EVAL_FLAG_OPTIONS = [
  { value: '1', label: '参评' },
  { value: '0', label: '不参评' }
]
const NEW_FLAG_OPTIONS = [
  { value: '0', label: '非新设' },
  { value: '1', label: '新设' }
]

const { proxy } = getCurrentInstance()
const { eval_major_status, eval_degree_type, sys_normal_disable } = useSztbDict('eval_major_status', 'eval_degree_type', 'sys_normal_disable')

const majorList = ref([])
const collegeOptions = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    majorCode: undefined,
    majorName: undefined,
    collegeId: undefined,
    majorStatus: undefined,
    evalFlag: undefined,
    status: undefined
  },
  rules: {
    majorCode: [
      { required: true, message: '专业编码不能为空', trigger: 'blur' },
      { max: 32, message: '专业编码长度不能超过 32 个字符', trigger: 'blur' }
    ],
    majorName: [
      { required: true, message: '专业名称不能为空', trigger: 'blur' },
      { max: 100, message: '专业名称长度不能超过 100 个字符', trigger: 'blur' }
    ],
    collegeId: [{ required: true, message: '所属学院不能为空', trigger: 'change' }],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 是否修改态（有 majorId 即为修改；新增时 majorId 为空） */
const isEdit = computed(() => form.value.majorId !== undefined && form.value.majorId !== null)

/** 按 collegeId 取学院名称（org 包 VO 不回填 collegeName，故前端建映射） */
function collegeName(collegeId) {
  const hit = collegeOptions.value.find((c) => c.collegeId === collegeId)
  return hit ? hit.collegeName : collegeId != null ? String(collegeId) : '—'
}

/** 学院下拉（同时供列表名称映射用） */
function loadColleges() {
  listCollege({ pageNum: 1, pageSize: 200 }).then(response => {
    collegeOptions.value = response.rows || []
  }).catch(() => {
    collegeOptions.value = []
  })
}

// ---------------- 弹窗里的「专业负责人」（**只在新增态出现**） ----------------
/**
 * 专业负责人候选 = **有「专业负责人」身份（role_key = major_leader）**的账号。
 *
 * 【数据源为什么是 /sztb/support/user-role/bindings】
 *   候选必须按身份筛，而身份（sys_user_role.role_key）只有这一处读得到：
 *   /system/user/list 回的是 sys_user 本体，没有任何角色信息，只能拿到「全部 32 个账号」。
 *   该接口是 sys_user × sys_user_role 的**内连接** —— 「没授过角色 ⇒ 不是专业负责人 ⇒ 不出现」
 *   正是要的语义；顺带每行带 majorId / majorName，所以「是否已被占用」不用再发请求。
 *
 * 【候选池：只放「尚未归属任何专业」的负责人】★ 最容易被改错的地方
 *   用户 2026-10-10 口径「只能绑没有被绑过的」——绑定接口对同一 userId 是 **upsert 改绑**，
 *   把「已负责甲专业」的人选进来等于把他从甲专业挪走、甲专业静默失去负责人。
 *   藏候选比事后提示更可靠。代价（如实记录）：库里 7 位 major_leader 目前**全部已归属专业**
 *   ⇒ 这个下拉当下是空的；要点出人来，得先把某人从原专业摘下来。
 *
 * 【为什么修改态整个不渲染】后端只提供 upsert（POST .../major-bind，主键 user_id），
 *   **没有解绑**（置空 major_id = 提权成全校可见）。所以「改派」在数据上做不到 —— 只会追加一位，
 *   原负责人不会消失（实测同一专业已挂 3 位）。摆一个改不了的下拉是假承诺，故编辑态直接不给这个字段。
 *
 * 【本地过滤】
 *   ① status='1' 已停用：后端 UserMajorBindServiceImpl#requireActiveUser 直接拒绝，选了必失败；
 *   ② 一人多角色会产生多行 ⇒ 先按 roleKey 过滤再按 userId 去重，避免同一人出两条。
 *   其余冲突（该账号已有学院管理员/评审专家等 user_type，后端 updateBind 会拒）交后端判 ——
 *   前端不复制那份白名单，否则两边漂移时前端会拦下后端其实允许的人。
 *
 * 【权限】本页使用者是教务处(academic) / 系统管理员(eval_admin)，两者都持有
 *   sztb:userRoleOverview:query（库已核对）。但**只有教务处持有 sztb:userMajor:bind**，
 *   系统管理员选了人也会 403 → 见 submitAdd 的失败分支（专业保留 + 单独提示）。
 */
/** 专业负责人的角色标识（sys_role.role_key，role_id=103） */
const MAJOR_LEADER_ROLE_KEY = 'major_leader'
const leaderLoading = ref(false)
/** bindings 原始行（一人多角色 ⇒ 一人多行），过滤去重后才进下拉 */
const leaderBindings = ref([])
/**
 * 打开修改弹窗时的负责人快照（回显出来的**全部**负责人 userId）：
 * 保存时对比，只对**这次新增的** id 发绑定请求（没变就是幂等重放，白跑一趟）。
 */
let origLeaderUserIdsOnOpen = []

/** 全部「专业负责人」档案（一人一条，带当前归属专业），新增/修改共用 */
const leaderProfiles = computed(() => {
  const seen = new Set()
  const list = []
  for (const b of leaderBindings.value) {
    if (b.roleKey !== MAJOR_LEADER_ROLE_KEY) continue
    if (b.userId == null || seen.has(b.userId)) continue
    seen.add(b.userId)
    list.push({
      userId: b.userId,
      userName: b.userName,
      displayName: b.displayName || b.userName || b.userId,
      status: b.status,
      majorId: b.majorId ?? null,
      majorName: b.majorName || null
    })
  }
  return list
})

/**
 * 本专业**现有的**负责人（编辑态用于回显与提示；新增态恒为空）。
 * ★ 一个专业可以挂多位（实测同一专业已有挂 3 位的先例），全部列出。
 */
const currentLeaders = computed(() => {
  if (!isEdit.value) return []
  const mid = Number(form.value.majorId)
  return leaderProfiles.value.filter(p => p.majorId != null && Number(p.majorId) === mid)
})

/**
 * 下拉选项 = 可选池（尚未归属任何专业的负责人） ∪ 编辑态下本专业现有负责人（供回显）。
 *
 * ★ 2026-10-11：编辑态必须把「本专业现有负责人」放进候选，否则 v-model 上是个 userId
 *   而下拉里没有对应 option → 选择框显示空白（和「学院管理员」当初同款坑）。
 *   这类账号 majorId != null（已被占用），所以**不受**「只放未归属」的过滤；
 *   也**不做 status 过滤** —— 已停用的现任负责人同样要能显示出来，不然回显还是空白。
 */
const leaderOptions = computed(() => {
  const editingMajorId = isEdit.value ? Number(form.value.majorId) : null
  return leaderProfiles.value
    .filter(p => {
      if (editingMajorId != null && p.majorId != null && Number(p.majorId) === editingMajorId) return true
      return p.majorId == null && p.status !== '1'
    })
    .map(p => ({
      userId: p.userId,
      /** tag 上显示的字（= el-option 的 :label）：只给姓名，简短不被截断 */
      name: p.displayName,
      /** 列表项文本：「姓名（账号）」——账号用来区分重名，也便于操作员核对登录名 */
      fullLabel: `${p.displayName}（${p.userName}）`,
      /** 已被本专业占用（= 现任负责人），列表项右侧给个标记，和"新绑谁"区分开 */
      current: p.majorId != null
    }))
})

/** 下拉为空时说明原因 + 该去哪补，否则用户会以为「加载失败」 */
const leaderEmptyText = computed(() => {
  if (leaderOptions.value.length) return '暂无匹配的账号'
  if (!leaderProfiles.value.length) return '暂无「专业负责人」身份的账号，请先到「用户管理」授予该角色'
  return '全部「专业负责人」均已归属专业，暂无可选账号'
})

/**
 * 字段下方的说明文案：把「这是追加式绑定、摘不掉原负责人」讲在明处。
 * 新增态讲清"保存即归属本专业"，编辑态把现任负责人点名。
 */
const leaderTip = computed(() => {
  if (!isEdit.value) {
    return '可多选。选中并保存后，这些账号归属本专业（后端同事务自动授予「专业负责人」角色）。'
  }
  if (!currentLeaders.value.length) {
    return '本专业当前无负责人。选中并保存后，这些账号归属本专业；绑定为追加式，不会影响其他账号的归属。'
  }
  const names = currentLeaders.value.map(p => p.displayName).join('、')
  return `本专业当前负责人：${names}。`
})

/** 把 userId 显示成「姓名（账号）」（提示文案用）；候选里找不到就回落裸 ID，不吞掉信息 */
function leaderLabel(userId) {
  const hit = leaderOptions.value.find(u => String(u.userId) === String(userId))
  if (hit) return hit.fullLabel
  // 候选池只含「未归属的人 + 本专业现任」，所以别院/别专业的负责人要回档案里翻
  const p = leaderProfiles.value.find(x => String(x.userId) === String(userId))
  return p ? `${p.displayName}（${p.userName}）` : String(userId)
}

/** 只取姓名（提示文案里点名用，与框内 tag 的口径一致） */
function leaderName(userId) {
  const p = leaderProfiles.value.find(x => String(x.userId) === String(userId))
  return p ? p.displayName : String(userId)
}

/** 拉候选账号（失败静默降级：下拉为空、其余功能不受影响，不当成致命错）。返回 Promise 供编辑态等回填 */
function loadLeaderOptions() {
  leaderLoading.value = true
  return listUserRoleBindings().then(response => {
    leaderBindings.value = response.data || []
  }).catch(() => {
    leaderBindings.value = []
  }).finally(() => {
    leaderLoading.value = false
  })
}

/** 查询专业列表 */
function getList() {
  loading.value = true
  listMajor(queryParams.value).then(response => {
    // A 线平铺信封：专业 Controller 直接返回 TableDataInfo，取 response.rows（不是 data.rows）
    majorList.value = response.rows || []
    total.value = response.total || 0
    loading.value = false
  }).catch(() => {
    majorList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 表单重置 */
function reset() {
  form.value = {
    majorId: undefined,
    majorCode: undefined,
    majorName: undefined,
    collegeId: undefined,
    schoolingYear: 4,
    setupYear: undefined,
    majorStatus: 'active',
    evalFlag: '1',
    degreeType: undefined,
    isNewFlag: '0',
    sortNo: undefined,
    status: '0',
    remark: undefined,
    leaderUserIds: []
  }
  origLeaderUserIdsOnOpen = []
  proxy.resetForm('majorRef')
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  loadLeaderOptions()
  open.value = true
  title.value = '新增专业'
}

/**
 * 修改按钮操作
 *
 * ★ 2026-10-11：编辑态新增「专业负责人」字段，所以这里要多做一步 ——
 *   先拉 bindings（负责人是「账号 ↔ 专业」绑定，org_major 查不到），
 *   再按本专业 majorId 反查出**当前全部负责人**回填到 form.leaderUserIds，最后拍快照。
 *   bindings 每次打开都重拉（不缓存）：负责人可能刚在「用户管理」被改过，
 *   拿旧数据回显会让人一保存就把负责人改回旧值。
 */
async function handleUpdate(row) {
  reset()
  try {
    const response = await getMajor(row.majorId)
    form.value = response.data
    // 后端未返回的字段补默认值，避免 radio-group / select 绑到 undefined
    if (form.value.evalFlag === undefined || form.value.evalFlag === null) form.value.evalFlag = '1'
    if (form.value.isNewFlag === undefined || form.value.isNewFlag === null) form.value.isNewFlag = '0'
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    await loadLeaderOptions()
    // ★ 本专业现有负责人（可能多位 / 可能已停用）**全部**回显为 tag。
    //   不按 status 挑人：挑一位会让其余负责人看起来"丢了"（多选前的老写法就这毛病）。
    //   已停用的也照显 —— 那是事实，摘不掉（后端无解绑），藏起来反而让人以为绑错了。
    form.value.leaderUserIds = currentLeaders.value.map(p => p.userId)
    origLeaderUserIdsOnOpen = [...form.value.leaderUserIds]
    open.value = true
    title.value = '修改专业'
  } catch (e) {
    // 详情读取失败由响应拦截器弹错，这里只需确保弹窗不开（避免打开一个空表单）
    open.value = false
  }
}

/** 提交按钮（新增走 POST、修改走 PUT；负责人绑定是旁路接口，两种态都在主保存后单独发一次，见 submitAdd / submitEdit） */
function submitForm() {
  proxy.$refs['majorRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (isEdit.value) {
      submitEdit()
    } else {
      submitAdd()
    }
  })
}

/**
 * 修改保存：PUT 专业本体（负责人不在 body 里），随后把**新增的**负责人逐个绑定。
 *
 * 【为什么负责人不进 PUT】org_major 没有负责人列 —— 它是「账号 ↔ 专业」的绑定
 *   （sys_user_ext.major_id），由旁路接口 POST /sztb/support/user/{id}/major-bind 写。
 *   所以必须先把 leaderUserIds 从 payload 里剔除，别把前端专属字段混进 PUT。
 *
 * 【三条分支（★ 2026-10-11 改多选后重写）】
 *   ① 名单没动（含「原本无负责人且没选」）→ 不发请求，直接报成功；
 *   ② 移除了某人（取消勾选）→ 后端**没有解绑**（major_id 置 null = 提权成全校可见），
 *      **一个请求都不发**，如实告知这些人仍归属本专业，不假装成功；
 *   ③ 新增了人 → 逐个 bind（接口按 user_id 幂等 upsert，一个账号一次请求）。
 *      ⚠ 是**追加**：后端不会顺手把原负责人摘掉（候选池已挡掉「已归属其他专业」的人，
 *      所以不会掏空别人的专业）。
 *
 * ⚠ 绑定失败时专业本体已经保存成功，不能把整单判失败：用常驻 alert 把
 *   「专业改了、谁没绑上」讲清楚（toast 3 秒会被冲掉）。
 */
async function submitEdit() {
  const payload = { ...form.value }
  const leaderUserIds = (Array.isArray(payload.leaderUserIds) ? payload.leaderUserIds : []).map(String)
  const majorId = payload.majorId
  delete payload.leaderUserIds

  try {
    await updateMajor(payload)
  } catch (e) {
    // 失败原因由响应拦截器统一弹出，这里只要保住弹窗（让人改完再提交）
    return
  }

  open.value = false
  getList()

  const prevIds = origLeaderUserIdsOnOpen.map(String)
  const added = leaderUserIds.filter(id => !prevIds.includes(id))
  const removed = prevIds.filter(id => !leaderUserIds.includes(id))

  // ① 名单没动 → 不发多余请求（后端虽然幂等，但白跑一趟没必要）
  if (!added.length && !removed.length) {
    proxy.$modal.msgSuccess('修改成功')
    return
  }

  // ② 新增的逐个绑定（一个账号一次请求；某个失败不连坐其它）
  const bound = []
  const failed = []
  for (const id of added) {
    try {
      await bindUserMajor(Number(id), majorId)
      bound.push(leaderName(id))
    } catch (e) {
      failed.push(`「${leaderLabel(id)}」：${(e && e.message) || '未知原因'}`)
    }
  }

  // ③ 被移除的**不发请求**（后端无解绑），但要如实说明这些人还在
  if (removed.length) {
    const names = removed.map(id => leaderName(id)).join('、')
    proxy.$modal.msgWarning(
      `「${names}」的归属不会自动摘除（后端未提供解绑），本专业负责人仍为 ` +
      `${leaderUserIds.length + removed.length} 位；如需摘除请到「用户管理」处理。`
    )
  }

  if (failed.length) {
    proxy.$modal.alert(
      `专业「${payload.majorName}」已修改成功，但有 ${failed.length} 位负责人未绑定成功：\n` +
      `${failed.join('\n')}\n可稍后在「用户管理」中修改这些账号的归属专业。`
    )
    return
  }
  if (bound.length) {
    proxy.$modal.msgSuccess(`修改成功，已绑定专业负责人：${bound.join('、')}`)
  } else {
    proxy.$modal.msgSuccess('修改成功')
  }
}

/**
 * 新增保存：先建专业，选了负责人再把这些账号绑成该专业的负责人（可多位）。
 *
 * 【为什么是两步、还要回查一次主键】
 *   POST /sztb/org/major 回的是 R.ok(null)（见 OrgMajorServiceImpl#create 的 R.to(save, null, ACTION_ADD)），
 *   **不返回新主键**；而绑定走的是另一个接口 POST /sztb/support/user/{userId}/major-bind（要 majorId）。
 *   所以只能按 majorCode 回查一次把主键捞回来 —— major_code 上有 uk_major_code 全局唯一，能唯一定位。
 *
 * 【为什么绑定失败不整单回滚、也不说「新增失败」】
 *   专业其实已经建好了，说成失败会让人再点一次、撞上「专业编码已存在」。
 *   所以：专业保留、弹窗照关，把绑定这一半单独讲清楚（用常驻 alert，不会被 3 秒 toast 冲掉）。
 */
async function submitAdd() {
  const payload = { ...form.value }
  const leaderUserIds = (Array.isArray(payload.leaderUserIds) ? payload.leaderUserIds : []).map(String)
  delete payload.leaderUserIds

  try {
    await addMajor(payload)
  } catch (e) {
    // 失败原因由响应拦截器统一弹出，这里只要保住弹窗（让人改完再提交）
    return
  }

  open.value = false
  getList()

  if (!leaderUserIds.length) {
    proxy.$modal.msgSuccess('新增成功')
    return
  }

  // 逐个绑定（一个账号一次请求；某个失败不连坐其它）
  const bound = []
  const failed = []
  try {
    const majorId = await resolveNewMajorId(payload.majorCode)
    for (const id of leaderUserIds) {
      try {
        const res = await bindUserMajor(Number(id), majorId)
        const vo = res && res.data ? res.data : {}
        bound.push(vo.displayName || leaderName(id))
      } catch (e) {
        failed.push(`「${leaderLabel(id)}」：${(e && e.message) || '未知原因'}`)
      }
    }
  } catch (e) {
    // 主键没捞到 ⇒ 全部绑不上
    proxy.$modal.alert(
      `专业「${payload.majorName}」已新增成功，但未能定位新专业主键，${leaderUserIds.length} 位负责人均未绑定：` +
      `${(e && e.message) || '未知原因'}。\n可稍后在「用户管理」中修改这些账号的归属专业。`
    )
    return
  }

  if (failed.length) {
    proxy.$modal.alert(
      `专业「${payload.majorName}」已新增成功，但有 ${failed.length} 位负责人未绑定成功：\n` +
      `${failed.join('\n')}\n可稍后在「用户管理」中修改这些账号的归属专业。`
    )
    return
  }
  proxy.$modal.msgSuccess(`新增成功，已绑定专业负责人：${bound.join('、')}`)
}

/**
 * 按专业编码回查刚新增的主键
 *
 * ⚠ 列表的 majorCode 是 like 模糊匹配（OrgMajorServiceImpl#pageQuery 用的 lqw.like），
 *   所以必须先捞出候选再**精确比一次**，否则 080901 会把 0809010 / 0809011 一起带回来。
 *
 * @param {string} majorCode 专业编码（uk_major_code 全局唯一）
 * @returns {Promise<number>} 新专业的主键
 */
async function resolveNewMajorId(majorCode) {
  const res = await listMajor({ pageNum: 1, pageSize: 200, majorCode })
  const hit = (res.rows || []).find(m => m.majorCode === majorCode)
  if (!hit) {
    throw new Error('未能在专业档案中定位到刚新增的专业，请刷新后到「用户管理」中绑定')
  }
  return hit.majorId
}

/** 删除按钮操作（逻辑删除；已入批次参评范围的专业后端会拒绝并带回原因） */
function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除专业「' + (row.majorName || row.majorId) + '」？').then(function () {
    return delMajor(row.majorId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

loadColleges()
getList()
</script>

<style lang="scss" scoped>
.form-tip {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 18px;
  color: #909399;
}

.table-empty-text {
  font-size: 13px;
  color: #909399;
}

/* 下拉里「本专业现有负责人」的右侧标记：和"可新绑的账号"区分开 */
.leader-current-tag {
  float: right;
  margin-left: 8px;
  font-size: 12px;
  color: #e6a23c;
}
</style>
