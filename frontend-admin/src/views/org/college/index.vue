<!--
  学院管理（模块 01 · T01-1）

  对应后端已登记菜单：sys_menu 2203「学院管理」/ component = org/college/index
  （挂在「数据生产 › 组织与主数据」下，真实路由 /production/org/college）

  ★ 对话框/工具栏写法照 `views/system/dept/index.vue`（系统管理员端的「新增部门」）：
    · 顶部 toolbar 直接放「新增」按钮（不裹 page-card）
    · 对话框用 el-row + el-col :span=12 双列布局
    · submitForm 走 proxy.$refs["collegeRef"].validate(valid => ...)
    · reset() 后 proxy.resetForm("collegeRef")

  数据源（接口优先，无接口处走空态，不臆造）：
    · 学院列表   GET  /sztb/org/college/list        A 线**平铺**信封 → res.rows / res.total
    · 学院详情   GET  /sztb/org/college/{collegeId} → res.data
    · 新增学院   POST /sztb/org/college
    · 修改学院   PUT  /sztb/org/college
    · 删除学院   DELETE /sztb/org/college/{collegeId}  逻辑删除（学院下仍有专业时拒绝）
    · 新增专业   POST /sztb/org/major                  （学院行级「新增专业」入口复用）

  契约要点（读自 OrgCollegeCreate / Update / Vo / Query / OrgMajorCreate）：
    · college_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 填充，表单不含
    · collegeCode 全局唯一：新增必填，**修改不可变更** → 表单内 :disabled="isEdit"
    · deptId 留空（不传或 0）时服务端自动建同名部门并回填
      ★ 2026-10-08：前端**表单不暴露 deptId**（原「部门ID」输入框已移除）——
        新增时不传 → 服务端自动建同名部门（正是我们要的「建学院同时建部门」）；
        修改时 getCollege 返回的原值随 form 一起提交 → 沿用原部门，不受影响。
        故「部门」一事对用户完全透明，无需手填 ID。
    · 专业编码 majorCode 全局唯一、collegeId 必填（行级新增专业时预填且禁用）

  ★ 本页由后端菜单驱动（generateRoutes → loadView('views/{component}.vue')），不写静态路由。
-->
<template>
  <div class="app-container">
    <!-- 页头 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">学院管理</h2>
      </div>
      <p class="mju-head-sub">共 {{ total }} 个学院</p>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="学院编码" prop="collegeCode">
        <el-input v-model="queryParams.collegeCode" placeholder="请输入学院编码" clearable style="width: 200px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="学院名称" prop="collegeName">
        <el-input v-model="queryParams.collegeName" placeholder="请输入学院名称" clearable style="width: 200px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="学院状态" clearable style="width: 200px">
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
        <span class="card-title-icon"><el-icon>
            <Collection />
          </el-icon></span>
        <span class="card-title">学院列表</span>
      </div>
      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd"
            v-hasPermi="['sztb:college:add']">新增学院</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="collegeList" row-key="collegeId" @expand-change="handleExpandChange">
        <!-- <el-table-column label="学院ID" align="center" prop="collegeId" width="90" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="学院编码" align="center" prop="collegeCode" width="140" />
        <el-table-column label="学院名称" align="left" prop="collegeName" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="简称" align="center" prop="shortName" width="120" :show-overflow-tooltip="true" />
        <el-table-column label="学院管理员" align="center" prop="deanUserId" width="240" :show-overflow-tooltip="true">
          <template #default="scope">
            <!-- ★ 2026-10-08：原为裸 user_id（如 100001），改成人名对人可读。
                 查不到对应人时回落显示 ID，不丢信息（可能是已停用/未绑定的账号）。
                 ★ 2026-10-11：只给姓名（不再带账号）—— 列宽 200 → 240，
                 因为一个学院可能有多个管理员，「张三、凌妙妙、小廖」带账号根本放不下。
                 ★ 2026-10-11：一个学院可以有**多个**学院管理员（sys_user_ext.college_id 是多对一），
                 故本列列出该学院全部管理员（「、」分隔）；org_college.dean_user_id 那位（主院长）
                 始终兜底包含，避免表格出现「没有院长」。 -->
            <span>{{ deanListLabel(scope.row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="排序" align="center" prop="sortNo" width="80" />
        <el-table-column label="状态" align="center" prop="status" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="260" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)"
              v-hasPermi="['sztb:college:edit']">修改</el-button>
            <el-button link type="primary" icon="Plus" @click="handleAddMajor(scope.row)"
              v-hasPermi="['sztb:major:add']">新增专业</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)"
              v-hasPermi="['sztb:college:remove']">删除</el-button>
          </template>
        </el-table-column>
        <!-- 下拉展开：查看该学院下的专业（放在最右侧；首次点击时懒加载，结果按学院缓存） -->
        <el-table-column type="expand" width="60" label="专业" align="center">
          <template #default="scope">
            <div class="expand-major" v-loading="isMajorLoading(scope.row.collegeId)">
              <template v-if="(majorMap[scope.row.collegeId] || []).length">
                <el-table :data="majorMap[scope.row.collegeId]" size="small" border class="expand-major-table">
                  <el-table-column label="序号" type="index" align="center" width="70" />
                  <el-table-column label="专业编码" align="center" prop="majorCode" width="120" />
                  <el-table-column label="专业名称" align="left" prop="majorName" min-width="180"
                    :show-overflow-tooltip="true" />
                  <el-table-column label="学制" align="center" prop="schoolingYear" width="80">
                    <template #default="s"><span>{{ s.row.schoolingYear ?? '—' }}</span></template>
                  </el-table-column>
                  <el-table-column label="设立年份" align="center" prop="setupYear" width="100">
                    <template #default="s"><span>{{ s.row.setupYear ?? '—' }}</span></template>
                  </el-table-column>
                  <el-table-column label="专业状态" align="center" prop="majorStatus" width="110">
                    <template #default="s"><dict-tag :options="eval_major_status"
                        :value="s.row.majorStatus" /></template>
                  </el-table-column>
                  <el-table-column label="授予学位" align="center" prop="degreeType" width="110">
                    <template #default="s"><dict-tag :options="eval_degree_type" :value="s.row.degreeType" /></template>
                  </el-table-column>
                  <el-table-column label="是否参评" align="center" prop="evalFlag" width="100">
                    <template #default="s">
                      <span>{{ s.row.evalFlag === '1' || s.row.evalFlag === 1 ? '参评' : '不参评' }}</span>
                    </template>
                  </el-table-column>
                </el-table>
              </template>
              <el-empty v-else :image-size="60"
                :description="isMajorLoading(scope.row.collegeId) ? '正在加载专业…' : '该学院下暂无专业'" />
            </div>
          </template>
        </el-table-column>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <!-- 添加或修改学院对话框（照 dept/index.vue 双列布局） -->
    <el-dialog :title="title" v-model="open" width="600px" append-to-body>
      <el-form ref="collegeRef" :model="form" :rules="rules" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="学院编码" prop="collegeCode">
              <el-input v-model="form.collegeCode" :disabled="isEdit" placeholder="全局唯一，如 C-CS" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学院名称" prop="collegeName">
              <el-input v-model="form.collegeName" placeholder="如 计算机与信息工程学院" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="简称" prop="shortName">
              <el-input v-model="form.shortName" placeholder="如 信息学院" />
            </el-form-item>
          </el-col>
          <!-- ★ 2026-10-08：院长仅在**修改**态出现（v-if="isEdit"）。
               新增时学院刚建、还没有可指派的院长人选，且后端新增接口本就不要求 deanUserId
               （留空即可，后续从本页「修改」再指派）。避免新增表单暴露一个语义未就绪的字段。
               列在表格里仍显示（新增后为「—」，指派后即显示姓名）。 -->
          <!-- ★ 2026-10-11：本项独占整行（span 24）。原先与「显示排序」挤在 12 栅格里，
               下拉可用宽度只有 ~180px，多个管理员 tag 必然换行/截断；拉宽后一行放得下几名管理员。 -->
          <el-col :span="24" v-if="isEdit">
            <el-form-item label="学院管理员" prop="deanUserIds">
              <el-select v-model="form.deanUserIds" multiple filterable clearable
                placeholder="可多选（一个学院可有多名学院管理员）"
                style="width: 100%" :loading="deanLoading">
                <el-option v-for="u in deanOptionList" :key="u.userId" :label="u.label" :value="u.userId">
                  <span>{{ u.label }}（{{ u.userName }}）</span>
                  <!-- 标记用**内联**样式：下拉 popper 被 teleport 到 body，
                       写在 scoped <style> 里的类名不会生效。 -->
                  <span v-if="u.current" style="float: right; margin-left: 8px; color: #e6a23c; font-size: 12px">本学院现有</span>
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序" prop="sortNo">
              <el-input-number v-model="form.sortNo" controls-position="right" :min="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学院状态" prop="status">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in sys_normal_disable" :key="dict.value" :value="dict.value">{{ dict.label
                }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit
                placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 行级「新增专业」对话框：所属学院预填且禁用，其余字段照专业档案页 -->
    <el-dialog :title="majorTitle" v-model="majorOpen" width="680px" append-to-body>
      <el-form ref="majorRef" :model="majorForm" :rules="majorRules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="所属学院" prop="collegeId">
              <el-select v-model="majorForm.collegeId" disabled style="width: 100%">
                <el-option :label="majorForm._collegeName || ('学院#' + majorForm.collegeId)"
                  :value="majorForm.collegeId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专业编码" prop="majorCode">
              <el-input v-model="majorForm.majorCode" placeholder="国家专业目录编码，如 080902" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专业名称" prop="majorName">
              <el-input v-model="majorForm.majorName" placeholder="如 软件工程" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学制（年）" prop="schoolingYear">
              <el-input-number v-model="majorForm.schoolingYear" controls-position="right" :min="1" :max="10" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设立年份" prop="setupYear">
              <el-input-number v-model="majorForm.setupYear" controls-position="right" :min="1900" :max="2100"
                placeholder="如 2018" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专业状态" prop="majorStatus">
              <el-select v-model="majorForm.majorStatus" placeholder="请选择" style="width: 100%">
                <el-option v-for="dict in eval_major_status" :key="dict.value" :label="dict.label"
                  :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否参评" prop="evalFlag">
              <el-radio-group v-model="majorForm.evalFlag">
                <el-radio v-for="item in EVAL_FLAG_OPTIONS" :key="item.value" :value="item.value">{{ item.label
                }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授予学位" prop="degreeType">
              <el-select v-model="majorForm.degreeType" placeholder="请选择" clearable style="width: 100%">
                <el-option v-for="dict in eval_degree_type" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="是否新设" prop="isNewFlag">
              <el-radio-group v-model="majorForm.isNewFlag">
                <el-radio v-for="item in NEW_FLAG_OPTIONS" :key="item.value" :value="item.value">{{ item.label
                }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序" prop="sortNo">
              <el-input-number v-model="majorForm.sortNo" controls-position="right" :min="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="majorForm.status">
                <el-radio v-for="dict in sys_normal_disable" :key="dict.value" :value="dict.value">{{ dict.label
                }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="majorForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit
                placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitMajorForm">确 定</el-button>
          <el-button @click="cancelMajor">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="OrgCollege">
import { listCollege, getCollege, addCollege, updateCollege, delCollege, listCollegeDeanOptions } from '@/api/sztb/org/college'
import { addMajor, listMajor } from '@/api/sztb/org/major'
import { listUserRoleBindings } from '@/api/sztb/support/userRole'
import { bindUserCollege, unbindUserCollege } from '@/api/sztb/support/userExt'
import { useSztbDict } from '@/utils/sztbDict'

const EVAL_FLAG_OPTIONS = [
  { value: '1', label: '参评' },
  { value: '0', label: '不参评' }
]
const NEW_FLAG_OPTIONS = [
  { value: '0', label: '非新设' },
  { value: '1', label: '新设' }
]

const { proxy } = getCurrentInstance()
const { sys_normal_disable, eval_major_status, eval_degree_type } = useSztbDict('sys_normal_disable', 'eval_major_status', 'eval_degree_type')

const collegeList = ref([])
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
    collegeCode: undefined,
    collegeName: undefined,
    status: undefined
  },
  rules: {
    collegeCode: [
      { required: true, message: '学院编码不能为空', trigger: 'blur' },
      { max: 32, message: '学院编码长度不能超过 32 个字符', trigger: 'blur' }
    ],
    collegeName: [
      { required: true, message: '学院名称不能为空', trigger: 'blur' },
      { max: 100, message: '学院名称长度不能超过 100 个字符', trigger: 'blur' }
    ],
    shortName: [{ max: 50, message: '简称长度不能超过 50 个字符', trigger: 'blur' }],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 是否修改态（有 collegeId 即为修改；新增时 collegeId 为空） */
const isEdit = computed(() => form.value.collegeId !== undefined && form.value.collegeId !== null)

// ---- 学院管理员下拉（候选项按学院收窄；人名/归属另走 bindings） ----
/**
 * 下拉**选项** = `GET /sztb/org/college/options/dean?collegeId=`
 * （服务端已按该学院收窄：本院的管理员 + 尚未绑定任何学院的 + 该学院当前 dean_user_id 兜底项）。
 *
 * ★ 2026-10-11 改源。此前是「拉全量 bindings 再本地按 roleKey='college_admin' 过滤」，
 *   结果下拉里列出**全校所有**学院的管理员（别院的也在），既噪音大又和接口口径不一致。
 *   bindings 现在只服务两件事：user_id → 姓名（表格列）、谁已绑本院（回显/多管理员）。
 *
 * ★ 为什么不用 `/system/user/list`：那条挂 `system:user:list`，实测仅 105 系统管理员
 *   （+超管）持有；本页使用者是教务处（107），调用必 403 → 下拉永远为空。
 *
 * ⚠ 该接口 `collegeId` 必传（缺了服务端 400，宁可报错也不退回全量），
 *   所以候选是**按弹窗里那个学院**现取的 —— 打开修改弹窗时调用。
 */
const deanLoading = ref(false)
const deanOptions = ref([])
/**
 * 全量 (用户, 角色) 绑定聚合（`/sztb/support/user-role/bindings`）。
 * 只当「名称字典 + 归属映射」用：把 user_id 翻成姓名、判断某账号是否已绑本院。
 * ⚠ 不要拿它当下拉候选（会被别院的人刷屏）—— 候选走上面的 deanOptions。
 */
const deanBindings = ref([])

/** 拉取该学院的管理员候选（失败静默降级：下拉为空但页面可用，不当成致命错） */
async function loadDeanOptions(collegeId) {
  if (collegeId === null || collegeId === undefined || collegeId === '') {
    deanOptions.value = []
    return
  }
  deanLoading.value = true
  try {
    const res = await listCollegeDeanOptions(collegeId)
    const rows = res?.data || []
    // ★ label = 显示在 tag 上的字 ⇒ 只取姓名（nickName 优先，回落账号）；
    //   账号单列成 userName，仅在下拉列表项里当灰色副文本用（区分重名，不撑长 tag）。
    deanOptions.value = rows.map((u) => ({
      userId: u.userId,
      label: u.nickName || u.userName,
      userName: u.userName,
      status: u.status
    }))
  } catch (e) {
    deanOptions.value = []
  } finally {
    deanLoading.value = false
  }
}

/** 拉取全量绑定聚合（名称字典 + 归属映射，进页面预取一次） */
async function loadDeanBindings() {
  try {
    const res = await listUserRoleBindings()
    deanBindings.value = res?.data || []
  } catch (e) {
    deanBindings.value = []
  }
}
/** 打开修改弹窗时的院长快照：保存时对比，只有变了才去同步该账号的学院归属 */
let origDeanUserIdOnOpen = null
/**
 * 打开修改弹窗时的「该学院全部管理员」快照（多选数组）。
 * ★ 2026-10-11：与 origDeanUserIdOnOpen 并存 —— 前者仍是 org_college.dean_user_id 单值
 *   （提交用），本快照用于算出「这次新增了谁 / 移除了谁」。
 */
let origDeanIdsOnOpen = []

/**
 * user_id → 姓名（回显统一只用姓名，不带账号 —— 2026-10-11 用户确认）。
 * 查不到时回落显示原始 ID（原有行为），不丢信息 —— 该账号可能是已停用或被解绑的。
 * ★ 人名走 bindings（全量、带别院的人），不是下拉候选 —— 候选已按学院收窄，
 *   拿它翻别院的 user_id 会翻不出来（表格会退化成裸 ID）。
 */
function deanLabel(userId) {
  if (userId === null || userId === undefined || userId === '') return '—'
  const hit = deanBindings.value.find((b) => String(b.userId) === String(userId))
  return hit ? (hit.displayName || hit.userName) : String(userId)
}

// ---- 一个学院可有多名学院管理员（2026-10-11 新增） ----
/**
 * `collegeId → 该学院现任管理员[]`（来自 user-role/bindings 的 collegeId 分组）。
 *
 * ★ 数据依据：`sys_user_ext.college_id` 是「用户 → 学院」的多对一映射，
 *   所以一个学院天然可以有多个 college_admin（实测学院 20 有 3 个：
 *   college03 李三 / college10 凌妙妙 / xiao 小廖）。
 * ★ 而 `org_college.dean_user_id` 只有**一列**（历史命名，单值）—— 它记的是「主院长」，
 *   多出来的管理员靠 `POST /sztb/support/user/{id}/college-bind` 写进 sys_user_ext。
 *   ⇒ 下拉的多选值 = dean_user_id 那位（首位，提交用）+ 本分组里的其他人。
 */
const deanByCollege = computed(() => {
  const map = {}
  const seen = new Set()
  for (const b of deanBindings.value) {
    // 只算「学院管理员」身份，且必须已绑到某个学院（未绑定的不进任何学院分组）
    if (b.roleKey !== 'college_admin') continue
    const cid = b.collegeId
    if (cid === null || cid === undefined || cid === '') continue
    const key = String(cid)
    const dedup = key + '#' + b.userId
    if (seen.has(dedup)) continue
    seen.add(dedup)
    if (!map[key]) map[key] = []
    map[key].push({
      userId: b.userId,
      // 只存姓名：表格列「学院管理员」直接拼这串文案
      label: b.displayName || b.userName
    })
  }
  return map
})

/** 该学院全部管理员的 userId 数组（首位恒为 primaryUserId，保证提交时主院长不被换掉） */
function resolveDeanIds(collegeId, primaryUserId) {
  const list = (deanByCollege.value[String(collegeId)] || []).map((u) => u.userId)
  const out = []
  const has = (v) => out.some((i) => String(i) === String(v))
  if (primaryUserId !== null && primaryUserId !== undefined && primaryUserId !== '') out.push(primaryUserId)
  for (const id of list) if (!has(id)) out.push(id)
  return out
}

/**
 * 下拉**列表项**（★ 2026-10-11 显示口径对齐「专业档案 › 专业负责人」）：
 *   文本「姓名（账号）」，已绑本学院的项在右侧标「本学院现有」（橙色）。
 *
 * ★ 为什么 tag 与列表项显示不同：el-option 的 `:label` 才是**选中后 tag 上的字**
 *   （用户 2026-10-11 确认「回显给姓名够了」→ 仍只给姓名），列表项内容由 slot 决定。
 *   两者分离，既能保持 tag 简短不被截断，又能在列表里把重名（账号）和"现任"区分开。
 * ★ 标记必须**响应式计算**：候选（`/options/dean`）与绑定聚合（bindings）是两个独立异步，
 *   谁先回来不确定；写死在 loadDeanOptions 里 bindings 后到就会全部标错。
 * ★ 判据 = deanByCollege（bindings 的 collegeId 分组，权威）
 *   ∪ 当前已选值（弹窗回显出来的就是本院现任，兜住 bindings 恰好缺行的情况）。
 */
const deanOptionList = computed(() => {
  const currentIds = new Set((deanByCollege.value[String(form.value.collegeId)] || []).map((u) => String(u.userId)))
  for (const id of (form.value.deanUserIds || [])) currentIds.add(String(id))
  return (deanOptions.value || []).map((u) => ({
    userId: u.userId,
    label: u.label,
    userName: u.userName,
    current: currentIds.has(String(u.userId))
  }))
})

/**
 * 表格列文案：该学院的全部学院管理员（「、」分隔）。
 * `dean_user_id` 那位若不在 bindings 分组里（ext 未绑定 / 已停用 / 无该角色）也要补上，
 * 否则会出现「表格不显示院长」的错觉。
 */
function deanListLabel(row) {
  const labels = (deanByCollege.value[String(row.collegeId)] || []).map((u) => u.label)
  const primary = deanLabel(row.deanUserId)
  if (primary !== '—' && !labels.includes(primary)) labels.unshift(primary)
  return labels.length ? labels.join('、') : '—'
}

/**
 * 同步「学院管理员」们的学院归属（POST /sztb/support/user/{userId}/college-bind）
 *
 * ★ 2026-10-10 新增，2026-10-11 改多值。本页「学院管理员」过去只写
 *   org_college.dean_user_id（updateCollege 不碰 sys_user_ext），而**判权读的是
 *   sys_user_ext.college_id**（FillPermissionSupport#currentScope）—— 不绑就等于
 *   「有部门、没绑定」，该院长登录后 fail-open 看到全校册子（实例：college03 在学院初审页看到全校 23 份）。
 *
 * 口径：
 *  ① 下拉候选项本来就只含 college_admin 角色的人，身份天然匹配后端白名单；
 *  ② 只对**本次新增**的 id 发请求（没变就是幂等重放，后端只会记「无变更」）；
 *  ③ 被移除的 id 调配套的解绑接口（2026-10-11 起：POST .../college-unbind）。
 *     后端在一个事务里成套回收四处：ext.college_id 置空 + user_type 回落 'staff'、还原 sys_user.dept_id
 *     到部门树根节点、回收 college_admin 角色、清掉 org_college.dean_user_id 残留引用。
 *     过去「不提供解绑」的顾虑（college_id 置空 =
 *     unrestricted 全校可见的提权）由「一并回收角色」堵死 —— 没角色的账号进不了业务页面。
 *
 * ⚠ 绑定失败时学院本体已保存成功（dean_user_id 已落库）：不能把整页判失败，
 *   收集成提示后统一说明「谁的学院归属没跟着改」，避免表格显示新院长、判权却仍按旧学院。
 */
async function syncDeanCollegeBinds(collegeId) {
  const nextIds = (Array.isArray(form.value.deanUserIds) ? form.value.deanUserIds : []).map(String)
  const origIds = origDeanIdsOnOpen.map(String)
  const added = nextIds.filter((id) => !origIds.includes(id))
  const removed = origIds.filter((id) => !nextIds.includes(id))
  if (!added.length && !removed.length) return

  // 候选与归属映射可能尚未加载完（handleUpdate 里未 await）→ 补一次
  if (!deanBindings.value.length) await loadDeanBindings()

  const notes = []
  // 新增的管理员：逐个落 sys_user_ext.college_id（本页只写 org_college.dean_user_id，判权读的却是 ext）
  for (const id of added) {
    const prev = deanBindings.value.find(
      (b) => b.roleKey === 'college_admin' && String(b.userId) === id
    )
    // 文案统一只给姓名（与下拉 tag / 表格列一致）
    const display = prev ? (prev.displayName || prev.userName) : `用户#${id}`
    const prevCollegeId = prev?.collegeId ?? null
    try {
      await bindUserCollege(Number(id), collegeId)
      if (prevCollegeId != null && Number(prevCollegeId) !== Number(collegeId)) {
        const prevName = prev?.collegeName || ('学院#' + prevCollegeId)
        notes.push(`${display} 原归属「${prevName}」，已改绑到本学院`)
      }
    } catch (e) {
      notes.push(`${display} 的学院数据范围未绑定成功，请核对其业务身份后重试`)
    }
  }
  // 移除：调解绑接口（后端成套回收归属 + 角色 + dean 残留引用，并把部门还原到根节点）
  for (const id of removed) {
    // 文案统一只给姓名（与下拉 tag / 表格列一致）
    const display = deanLabel(id)
    try {
      await unbindUserCollege(Number(id))
      notes.push(`${display} 已解除学院管理员绑定（其学院数据范围与角色一并移除、归属部门已还原，该账号需重新登录才生效）`)
    } catch (e) {
      // 后端拒绝（他是专业负责人/评审专家等身份）或网络失败：原因已由拦截器弹出，这里补业务后果
      notes.push(`${display} 的解绑未成功，请核对其业务身份后重试`)
    }
  }
  if (notes.length) proxy.$modal.msgWarning(notes.join('；'))
}

// ---- 行级「新增专业」表单 ----
const majorOpen = ref(false)
const majorTitle = ref('')
const majorForm = reactive({
  collegeId: undefined,
  _collegeName: undefined,
  majorCode: undefined,
  majorName: undefined,
  schoolingYear: 4,
  setupYear: undefined,
  majorStatus: 'active',
  evalFlag: '1',
  degreeType: undefined,
  isNewFlag: '0',
  sortNo: undefined,
  status: '0',
  remark: undefined
})
const majorRules = {
  majorCode: [
    { required: true, message: '专业编码不能为空', trigger: 'blur' },
    { max: 32, message: '专业编码长度不能超过 32 个字符', trigger: 'blur' }
  ],
  majorName: [
    { required: true, message: '专业名称不能为空', trigger: 'blur' },
    { max: 100, message: '专业名称长度不能超过 100 个字符', trigger: 'blur' }
  ],
  remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
}

/** 查询学院列表 */
function getList() {
  loading.value = true
  listCollege(queryParams.value).then(response => {
    // A 线平铺信封：学院 Controller 直接返回 TableDataInfo，取 response.rows（不是 data.rows）
    collegeList.value = response.rows || []
    total.value = response.total || 0
    loading.value = false
  }).catch(() => {
    collegeList.value = []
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
    collegeId: undefined,
    collegeCode: undefined,
    collegeName: undefined,
    // ⚠ deptId 不在表单里暴露（2026-10-08 移除该字段）：新增时留空，
    //   由服务端自动建同名部门并回填；修改时 getCollege 返回的原值会随 form 一起提交，
    //   不会被本函数清掉（reset 只在打开弹窗前调用一次）。
    deanUserId: undefined,
    // ★ 2026-10-11：弹窗下拉绑的是这个多选数组（一个学院可有多名学院管理员）。
    //   提交时取首位写回 deanUserId（后端 org_college.dean_user_id 是单值列），
    //   body 里不会带本字段 —— 见 submitForm 的 payload 处理。
    deanUserIds: [],
    shortName: undefined,
    sortNo: 0,
    status: '0',
    remark: undefined
  }
  proxy.resetForm('collegeRef')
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
  open.value = true
  title.value = '添加学院'
  // ★ 新增态不显示院长（v-if="isEdit"），故这里无需预取候选项
}

/** 修改按钮操作 */
async function handleUpdate(row) {
  reset()
  const collegeId = row.collegeId
  try {
    const response = await getCollege(collegeId)
    form.value = response.data
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    if (form.value.sortNo === undefined || form.value.sortNo === null) form.value.sortNo = 0
    // ★ 修改态必须加载：否则 form.deanUserId 是个 ID，而 el-select 里没有对应
    //   option → 选择框显示空白（看起来像「院长丢了」）
    if (!deanBindings.value.length) await loadDeanBindings()
    // ★ 下拉候选按**本学院**现取（/options/dean 的 collegeId 必传，服务端据它收窄）
    await loadDeanOptions(form.value.collegeId)
    // 快照院长：保存时对比，变了才去同步该账号的 sys_user_ext.college_id
    origDeanUserIdOnOpen = form.value.deanUserId ?? null
    // ★ 2026-10-11：回显该学院**全部**学院管理员 —— 首位是 org_college.dean_user_id 的主院长，
    //   其后是本学院 ext 绑定上的其他管理员（大学院可以有多个）。
    form.value.deanUserIds = resolveDeanIds(form.value.collegeId, origDeanUserIdOnOpen)
    origDeanIdsOnOpen = [...form.value.deanUserIds]
    open.value = true
    title.value = '修改学院'
  } catch (e) {
    proxy.$modal.msgError('读取学院详情失败，请稍后重试')
  }
}

/** 提交按钮（新增走 POST，修改走 PUT） */
function submitForm() {
  proxy.$refs['collegeRef'].validate(valid => {
    if (valid) {
      if (form.value.collegeId != undefined) {
        // ★ 2026-10-11：下拉是多选，而后端 org_college.dean_user_id 只有一列
        //   ⇒ 取数组首位作「主院长」写回单值列，其余管理员由 syncDeanCollegeBinds
        //   逐个落 sys_user_ext.college_id（判权读的是 ext，不是这一列）。
        //   deanUserIds 是本页专用的前端字段，不能混进请求体。
        const ids = Array.isArray(form.value.deanUserIds) ? form.value.deanUserIds : []
        form.value.deanUserId = ids.length ? ids[0] : null
        const payload = { ...form.value }
        delete payload.deanUserIds
        const savedCollegeId = form.value.collegeId
        updateCollege(payload).then(async () => {
          // 管理员有增减 → 同步这些账号的 sys_user_ext.college_id（判权依据，本页另一接口不管）
          await syncDeanCollegeBinds(savedCollegeId)
          // ★ 2026-10-11：表格「学院管理员」列**不是**列表接口给的，而是读 bindings 聚合
          //   （collegeId → 该学院管理员[]）算出来的 ⇒ 光 getList() 刷不出新人名。
          //   归属刚在上一行改完，这里必须重拉一次 bindings，列表才会显示新的管理员。
          await loadDeanBindings()
          proxy.$modal.msgSuccess('修改成功')
          open.value = false
          getList()
        })
      } else {
        // 新增态没有院长项（v-if="isEdit"），deanUserIds 恒为 []，同样不能混进请求体
        const payload = { ...form.value }
        delete payload.deanUserIds
        addCollege(payload).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          open.value = false
          getList()
        })
      }
    }
  })
}

/** 删除按钮操作（逻辑删除；学院下仍有专业时后端会拒绝并带回原因） */
function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除学院「' + (row.collegeName || row.collegeId) + '」？').then(function () {
    return delCollege(row.collegeId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => { })
}

// ==================== 行展开：查看该学院下的专业 ====================

/** collegeId → 专业行缓存 */
const majorMap = ref({})
/** collegeId → 是否正在加载 */
const majorLoadingMap = ref({})
/** collegeId → 是否已加载过（区分「加载过且为空」与「从未加载」） */
const majorLoadedMap = ref({})

function isMajorLoading(collegeId) {
  return !!majorLoadingMap.value[collegeId]
}

/** 懒加载某学院的专业并缓存（A 线分页 pageNum+pageSize 双必填，缺 pageNum 会 500） */
function loadMajors(collegeId) {
  if (collegeId == null) return
  if (majorLoadedMap.value[collegeId] || majorLoadingMap.value[collegeId]) return
  majorLoadingMap.value[collegeId] = true
  listMajor({ collegeId, pageNum: 1, pageSize: 100 })
    .then(res => {
      majorMap.value[collegeId] = res.rows || []
    })
    .catch(() => {
      majorMap.value[collegeId] = []
    })
    .finally(() => {
      majorLoadingMap.value[collegeId] = false
      majorLoadedMap.value[collegeId] = true
    })
}

/** Element Plus 展开回调：(row, expandedRows) / (row, expanded) */
function handleExpandChange(row, expandedRows) {
  const expanded = Array.isArray(expandedRows)
    ? expandedRows.some(r => r.collegeId === row.collegeId)
    : !!expandedRows
  if (expanded) loadMajors(row.collegeId)
}

/** 新增专业后让该学院的缓存失效并立即重拉（此时行多半仍展开） */
function refreshMajors(collegeId) {
  delete majorLoadedMap.value[collegeId]
  loadMajors(collegeId)
}

// ==================== 行级「新增专业」 ====================

/** 重置专业表单（保留 collegeId 预填由调用方覆盖） */
function resetMajorForm() {
  majorForm.collegeId = undefined
  majorForm._collegeName = undefined
  majorForm.majorCode = undefined
  majorForm.majorName = undefined
  majorForm.schoolingYear = 4
  majorForm.setupYear = undefined
  majorForm.majorStatus = 'active'
  majorForm.evalFlag = '1'
  majorForm.degreeType = undefined
  majorForm.isNewFlag = '0'
  majorForm.sortNo = undefined
  majorForm.status = '0'
  majorForm.remark = undefined
  proxy.resetForm('majorRef')
}

/** 行级「新增专业」：所属学院预填且禁用 */
function handleAddMajor(row) {
  resetMajorForm()
  majorForm.collegeId = row.collegeId
  majorForm._collegeName = row.collegeName
  majorOpen.value = true
  majorTitle.value = '在「' + (row.collegeName || row.collegeCode) + '」下新增专业'
}

function cancelMajor() {
  majorOpen.value = false
  resetMajorForm()
}

/** 提交新增专业（只新增，不在此页做修改；修改走专业档案页） */
function submitMajorForm() {
  proxy.$refs['majorRef'].validate(valid => {
    if (valid) {
      // 去掉仅用于显示的临时字段 _collegeName
      const { _collegeName, ...payload } = majorForm
      const collegeId = majorForm.collegeId
      addMajor(payload).then(() => {
        proxy.$modal.msgSuccess('专业新增成功')
        majorOpen.value = false
        // 让该学院的专业缓存失效并重拉，展开中的行能立刻看到新专业
        refreshMajors(collegeId)
        resetMajorForm()
      })
    }
  })
}

getList()
// ★ 全量绑定聚合（name 字典 + 归属映射）进页面就预取：表格「学院管理员」列靠它把
//   user_id 翻成姓名，否则首屏会先渲染出裸 ID，要等打开弹窗才变人名。
//   ⚠ 下拉**选项**不在这里预取 —— 那份按学院现取（见 loadDeanOptions(collegeId)）。
loadDeanBindings()
</script>

<style scoped lang="scss">
/* 展开行：该学院下的专业 */
.expand-major {
  padding: 8px 16px 12px;
  background: #fafbfd;

  .expand-major-table {
    width: 100%;
  }

  :deep(.el-empty) {
    padding: 12px 0;

    .el-empty__description p {
      margin: 0;
      color: #909399;
      font-size: 13px;
    }
  }
}
</style>
