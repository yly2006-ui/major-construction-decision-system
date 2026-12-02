<template>
  <div class="app-container tree-sidebar-manage-wrap">
    <tree-panel title="组织机构" :tree-data="deptOptions" search-placeholder="请输入部门名称" storage-key="dept-sidebar-width" :defaultExpandAll="true" @node-click="handleNodeClick" @refresh="getDeptTree" ref="deptTreeRef" />
    <div class="tree-sidebar-content">
      <div class="content-inner">
        <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="68px">
          <el-form-item label="用户名称" prop="userName">
            <el-input v-model="queryParams.userName" placeholder="请输入用户名称" clearable style="width: 240px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="手机号码" prop="phonenumber">
            <el-input v-model="queryParams.phonenumber" placeholder="请输入手机号码" clearable style="width: 240px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="用户状态" clearable style="width: 240px">
              <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="创建时间" style="width: 308px">
            <el-date-picker v-model="dateRange" value-format="YYYY-MM-DD" type="daterange" range-separator="-" start-placeholder="开始日期" end-placeholder="结束日期"></el-date-picker>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['system:user:add']">新增</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['system:user:edit']">修改</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['system:user:remove']">删除</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="info" plain icon="Upload" @click="handleImport" v-hasPermi="['system:user:import']">导入</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="warning" plain icon="Download" @click="handleExport" v-hasPermi="['system:user:export']">导出</el-button>
          </el-col>
          <!-- 学院是「用户与角色」的归属载体：用户在学院（部门）下，角色按学院分配。
               故把「添加学院」放在本页工具栏，紧邻用户维护动作，作为组织主数据的入口。
               权限用模块 01 的 sztb:college:add（menu 2216）—— 若依既有学院管理页用的是同一个串，
               不新造权限，避免同一动作两套授权。 -->
          <el-col :span="1.5">
            <el-button
              type="primary"
              plain
              icon="OfficeBuilding"
              @click="handleAddCollege"
              v-hasPermi="['sztb:college:add']"
            >添加学院</el-button>
          </el-col>
          <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" :columns="columns" storageKey="xxxxxxxx"></right-toolbar>
        </el-row>

        <el-table v-loading="loading" :data="userList" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="50" align="center" />
          <el-table-column label="用户编号" align="center" key="userId" prop="userId" v-if="columns.userId.visible" />
          <el-table-column label="用户名称" align="center" key="userName" v-if="columns.userName.visible" :show-overflow-tooltip="true">
            <template #default="scope">
              <a class="link-type" style="cursor:pointer" @click="handleViewData(scope.row)">{{ scope.row.userName }}</a>
            </template>
         </el-table-column>
          <el-table-column label="用户昵称" align="center" key="nickName" prop="nickName" v-if="columns.nickName.visible" :show-overflow-tooltip="true" />
          <el-table-column label="部门" align="center" key="deptName" prop="dept.deptName" v-if="columns.deptName.visible" :show-overflow-tooltip="true" />
          <el-table-column label="手机号码" align="center" key="phonenumber" prop="phonenumber" v-if="columns.phonenumber.visible" width="120" />
          <!-- 归属专业：只有专业负责人（major_leader）角色才显示，其余行落占位符 -->
          <el-table-column label="归属专业" align="center" key="majorName" v-if="columns.majorName.visible" min-width="160" :show-overflow-tooltip="true">
            <template #default="scope">
              <span v-if="majorNameOf(scope.row)">{{ majorNameOf(scope.row) }}</span>
              <span v-else class="muted-col">—</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" align="center" key="status" v-if="columns.status.visible">
            <template #default="scope">
              <el-switch
                v-model="scope.row.status"
                active-value="0"
                inactive-value="1"
                @change="handleStatusChange(scope.row)"
              ></el-switch>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" align="center" prop="createTime" v-if="columns.createTime.visible" width="160">
            <template #default="scope">
              <span>{{ parseTime(scope.row.createTime) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-tooltip content="修改" placement="top" v-if="scope.row.userId !== 1">
                <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:user:edit']"></el-button>
              </el-tooltip>
              <el-tooltip content="删除" placement="top" v-if="scope.row.userId !== 1">
                <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:user:remove']"></el-button>
              </el-tooltip>
              <el-tooltip content="重置密码" placement="top" v-if="scope.row.userId !== 1">
                <el-button link type="primary" icon="Key" @click="handleResetPwd(scope.row)" v-hasPermi="['system:user:resetPwd']"></el-button>
              </el-tooltip>
              <el-tooltip content="分配角色" placement="top" v-if="scope.row.userId !== 1">
                <el-button link type="primary" icon="CircleCheck" @click="handleAuthRole(scope.row)" v-hasPermi="['system:user:edit']"></el-button>
              </el-tooltip>
            </template>
          </el-table-column>
        </el-table>
        <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
      </div>
    </div>

    <!-- 添加或修改用户配置对话框 -->
    <el-dialog :title="title" v-model="open" width="600px" append-to-body>
      <el-form :model="form" :rules="rules" ref="userRef" label-width="80px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户昵称" prop="nickName">
              <el-input v-model="form.nickName" placeholder="请输入用户昵称" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <!--
              ★ 2026-10-01：文案「归属部门」→「归属学院」。
                值仍是若依部门（sys_user.dept_id → sys_dept），**不是**业务学院主数据
                （sztb 的 org_college）：建号接口 POST /system/user 只收 deptId，
                SysUser 实体没有 collegeId 字段。sys_dept 里本来就是按学院建的
                （如「计算机与信息工程学院」），所以改名后语义一致。

              ★ 2026-10-10：不再「只做展示，不参与判权」—— 判权读的是
                sys_user_ext.college_id，此前只改部门等于没绑（学院管理员的收窄范围
                永远停在旧值，甚至全校可见）。现在保存时对**学院管理员**账号按
                org_college.dept_id 反查 collegeId，调
                POST /sztb/support/user/{id}/college-bind 同步 college_id
                （部门由后端联动回写，见 syncCollegeBind）。非学院管理员不动，
                避免把教务处/校领导/专业负责人降权成单学院可见。
            -->
            <el-form-item label="归属学院" prop="deptId">
              <!-- ★ 2026-10-11：加 default-expand-all + filterable —— 此前点开下拉只显示根节点「闽江学院」
                   一行（Element Plus 树选择器默认不展开），操作员以为「只能选根节点、选不到别的学院」；
                   数据其实是全的（/system/user/deptTree 实测返回根 + 8 个学院，disabled 全 false）。
                   回显值若是「闽江学院」，那是该账号 dept_id=100 的真实归属（解绑已还原到根节点），不是缺项。 -->
              <el-tree-select v-model="form.deptId" :data="enabledDeptOptions" :props="{ value: 'id', label: 'label', children: 'children' }" value-key="id" placeholder="请选择归属学院" clearable check-strictly filterable :default-expand-all="true" @change="onDeptChange" @clear="onDeptChange" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="手机号码" prop="phonenumber">
              <el-input v-model="form.phonenumber" placeholder="请输入手机号码" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item v-if="form.userId == undefined" label="用户名称" prop="userName">
              <el-input v-model="form.userName" placeholder="请输入用户名称" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item v-if="form.userId == undefined" label="用户密码" prop="password" :rules="pwdValidator">
              <el-input v-model="form.password" placeholder="请输入用户密码" type="password" maxlength="20" show-password />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="用户性别">
              <el-select v-model="form.sex" placeholder="请选择">
                <el-option v-for="dict in sys_user_sex" :key="dict.value" :label="dict.label" :value="dict.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-radio-group v-model="form.status">
                <el-radio v-for="dict in sys_normal_disable" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <!--
          ★ 2026-10-01：「角色」下拉恢复。
            - 修改态：form.roleIds 由 getUser 原样带回回填 —— updateUser 会全量重建
              sys_user_role（先删后插），操作员在这里看到的必须是该账号当前的全部角色，
              否则一保存就会把没显示出来的角色删掉（之前去掉下拉就是靠「字段留在 form 里
              不展示」规避的，现在展示了反而更安全，因为所见即所提交）；
            - 新增态：勾了业务角色即时生效。专业负责人角色另有兜底——绑归属专业时
              UserMajorBindServiceImpl#ensureMajorLeaderRole 会同事务补授，
              所以就算这里漏勾了「专业负责人」，绑完专业也会自动有。
        -->
        <!--
          ★ 2026-10-01：弹窗只留「角色」，删「岗位」——两者在本系统语义重复，
            判权（接口权限/菜单矩阵/行级身份）全部只认角色 roleKey，岗位
            sys_user_post 在 ruoyi-sztb 业务模块零引用。岗位字段仍留在 form 里
            由 getUser 回填原样提交（updateUser 全量重建 sys_user_post，缺了就清空，
            虽无业务影响但不做无谓写入）。
        -->
        <el-row>
          <el-col :span="24">
            <el-form-item label="角色">
              <el-select v-model="form.roleIds" multiple placeholder="请选择" style="width: 100%">
                <el-option v-for="item in roleOptions" :key="item.roleId" :label="item.roleName" :value="item.roleId" :disabled="item.status == 1"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <!--
          归属专业：角色里勾了「专业负责人（major_leader）」才出现。
          落库位点是 sys_user_ext（college_id / major_id）—— 后端据此做行级收窄：
          专业负责人登录后在册子台账只看到自己这条专业的册子。

          ★ 2026-10-01 口径（用户拍板）：
            ① 只在「修改」里选专业，新增时不选。硬约束在后端：建号接口写不了
              sys_user_ext，绑专业接口要已存在的 userId——建号与绑专业必然两步。
            ② 这里**只有一个专业下拉**（全量专业、可搜索），不再放第二个学院下拉：
              上面的「归属学院」选过一次就够了，学院信息由后端按所选专业反推
              （college_id 是冗余列、传了也不读）——此前级联组件里还有个独立学院
              下拉，跟上面的归属学院互不联动，用户选完学院专业下拉仍是禁用态。
            ③ 显示条件 = 修改态即可（不再要求已有 major_leader 角色）：给账号绑专业
              本身就是「授予专业负责人」的入口（后端同事务补授角色）；
              非专业负责人身份的账号（教务处等）误选时后端会拒绝并说明。
        -->
        <el-row v-if="isEditMode">
          <el-col :span="24">
            <el-form-item label="归属专业">
              <el-select
                v-model="extBind.majorId"
                placeholder="请选择归属专业"
                filterable
                clearable
                style="width: 100%"
              >
                <el-option
                  v-for="m in majorOptions"
                  :key="m.majorId"
                  :label="m.majorName"
                  :value="m.majorId"
                />
              </el-select>
              <!-- <div class="ext-tip">
                选择并保存后，后端会自动为该账号授予「专业负责人」角色，并按专业反推学院；此项决定该账号登录后能看到哪个专业的填报与画像。
              </div> -->
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" placeholder="请输入内容"></el-input>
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

    <!-- 用户详情抽屉 -->
    <user-view-drawer ref="userViewRef" />
    <!-- 学院新增：本页工具栏「添加学院」触发；成功后刷新左侧部门树（映射部门可能刚被引用） -->
    <college-form-dialog ref="collegeRef" :preset-dept-id="queryParams.deptId" @success="handleCollegeAdded" />
    <!-- 用户导入对话框 -->
    <excel-import-dialog ref="importUserRef" title="用户导入" action="/system/user/importData" template-action="/system/user/importTemplate" template-file-name="user_template" update-support-label="是否更新已经存在的用户数据" @success="getList" />
  </div>
</template>

<script setup name="User">
import TreePanel from "@/components/TreePanel"
import ExcelImportDialog from "@/components/ExcelImportDialog"
import UserViewDrawer from "./view"
import CollegeFormDialog from "@/components/Mju/CollegeFormDialog.vue"
import { usePasswordRule } from "@/utils/passwordRule"
import { changeUserStatus, listUser, resetUserPwd, delUser, getUser, updateUser, addUser, deptTreeSelect } from "@/api/system/user"
import { listUserRoleBindings } from "@/api/sztb/support/userRole"
import { bindUserMajor, bindUserCollege, unbindUserCollege } from "@/api/sztb/support/userExt"
import { listMajor } from "@/api/sztb/org/major"
import { listCollege } from "@/api/sztb/org/college"
import { resolveMenuRole } from "@/utils/roleMenu"

const router = useRouter()
const { proxy } = getCurrentInstance()
const { pwdValidator, pwdPromptValidator } = usePasswordRule()
const { sys_normal_disable, sys_user_sex } = useDict("sys_normal_disable", "sys_user_sex")

const userList = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref("")
const dateRange = ref([])
const deptOptions = ref(undefined)
const enabledDeptOptions = ref(undefined)
const initPassword = ref(undefined)
const postOptions = ref([])
const roleOptions = ref([])
const collegeRef = ref()
// 列显隐信息
const columns = ref({
  userId: { label: '用户编号', visible: true },
  userName: { label: '用户名称', visible: true },
  nickName: { label: '用户昵称', visible: true },
  deptName: { label: '部门', visible: true },
  phonenumber: { label: '手机号码', visible: true },
  majorName: { label: '归属专业', visible: true },
  status: { label: '状态', visible: true },
  createTime: { label: '创建时间', visible: true }
})

// ---------------- 归属专业（sys_user_ext） ----------------
/**
 * userId → { roleKeys, collegeName, majorName }
 *
 * 【为什么另拉一份】若依 /system/user/list 只返回账号与部门，不带业务角色、
 * 也不带 sys_user_ext 绑定；而 roleKey 要不要显示「归属专业」全看角色是不是
 * major_leader。已存在的只读聚合接口 GET /sztb/support/user-role/bindings
 * 一行 = 一个 (用户, 角色) 组合，正好含 roleKey + majorName，合并后即可用。
 *
 * 【降级】该接口要 sztb:userRoleOverview:query，没授权时静默失败、本列显示「—」，
 * 不影响用户管理主流程。
 */
const bindingMap = ref({})

async function loadBindings() {
  try {
    const res = await listUserRoleBindings()
    const rows = res?.data || []
    const map = {}
    for (const b of rows) {
      if (!map[b.userId]) {
        map[b.userId] = {
          roleKeys: [],
          collegeId: b.collegeId ?? null,
          majorId: b.majorId ?? null,
          collegeName: b.collegeName || null,
          majorName: b.majorName || null
        }
      } else {
        // 多角色用户出多行，collegeId/majorId 来自同一行 sys_user_ext；为 null 时补齐防漏
        const e = map[b.userId]
        e.collegeId = e.collegeId ?? b.collegeId ?? null
        e.majorId = e.majorId ?? b.majorId ?? null
        e.collegeName = e.collegeName || b.collegeName || null
        e.majorName = e.majorName || b.majorName || null
      }
      if (b.roleKey) map[b.userId].roleKeys.push(b.roleKey)
    }
    bindingMap.value = map
  } catch (e) {
    bindingMap.value = {}
  }
}

/** 该用户是不是专业负责人：按 roleKey 翻业务角色，不硬编码 roleId / roleKey */
function isRoleMajor(row) {
  const b = bindingMap.value[row.userId]
  return !!b && b.roleKeys.some(k => resolveMenuRole([k]) === 'major')
}

/** 归属专业：只有专业负责人角色才显示，其余显示占位符 */
function majorNameOf(row) {
  if (!isRoleMajor(row)) return ''
  return bindingMap.value[row.userId].majorName || '未绑定'
}

// ---------------- 弹窗内的「归属专业」绑定 ----------------
/**
 * extBind = 弹窗表单里的学院 / 专业；extBound = 打开弹窗时该账号是否已有**归属专业**绑定。
 * 学院下拉仅用于级联过滤专业（后端由专业反推 college_id，不参与提交）。
 * ★ 后端绑定接口不提供解绑（major_id 置 null 是提权），extBound 只用于
 *   「取消专业负责人角色」时给出明确提示，不再尝试清绑定。
 * ★ 2026-10-11 修误报：原判据是 `collegeId != null || majorId != null`，
 *   于是**每个学院管理员**（ext 里只有 college_id、没有 major_id）保存时都会
 *   被弹「归属专业绑定不支持在此解除」——对象与事实都不对（它压根没有归属专业）。
 *   收窄为只看 majorId：它要回答的问题只有一个「这账号原本有没有归属专业」。
 *   学院侧的「不支持解绑」由 syncCollegeBind 单独提示，两件事不再互相串味。
 */
const extBind = ref({ collegeId: null, majorId: null })
const extBound = ref(false)
/** 打开修改弹窗时该账号的 deptId 快照：保存时对比，部门变了提示「重新登录生效」 */
let origDeptIdOnOpen = null

/**
 * 归属专业下拉数据源：全量专业一次取齐（majorAll 缓存），展示层按「归属学院」过滤。
 * ★ 2026-10-01 口径（用户拍板）：选了什么学院，下面的专业就是什么学院的。
 *   映射链是现成的：org_college.dept_id ↔ sys_dept.dept_id（学院主数据自带挂接点），
 *   deptId → collegeId 用 listCollege 返回行本地换算，不必按名称匹配、后端零改动。
 *   deptId 没选/映射不到时回退全量（例如历史数据 dept_id 为 NULL 的学院）。
 */
const majorAll = ref([])
const collegeRows = ref([])
const majorOptions = computed(() => {
  const ids = collegeIdsOfDept(form.value.deptId)
  if (!ids.length) return majorAll.value
  // 过滤后可能为空：该学院下没建专业（明确空列表，而非接口坏了）
  return majorAll.value.filter(m => ids.includes(Number(m.collegeId)))
})
/** deptId → collegeId 可能一对多（演示库 dept 200 挂了两个 college），按集合过滤 */
function collegeIdsOfDept(deptId) {
  if (deptId == null) return []
  return (collegeRows.value || [])
    .filter(x => Number(x.deptId) === Number(deptId))
    .map(x => Number(x.collegeId))
}

/**
 * 用户主动换「归属学院」时清掉已选归属专业：
 * 专业列表会随学院收敛，旧专业大概率不在新学院里，留着会显示裸 ID、
 * 保存时还会把错误绑定提交给后端。只在用户交互（change/clear）时触发，
 * 程序回填（handleUpdate 里 form.value 整体赋值）不会 emit change，不影响回显。
 */
function onDeptChange() {
  if (extBind.value.majorId != null) {
    extBind.value.majorId = null
  }
}
async function loadMajorOptions() {
  if (majorAll.value.length) return
  try {
    const [majors, colleges] = await Promise.all([
      listMajor({ pageNum: 1, pageSize: 500 }),
      listCollege({ pageNum: 1, pageSize: 200 })
    ])
    majorAll.value = majors.rows || []
    collegeRows.value = colleges.rows || []
  } catch (e) {
    // 失败留空：下次打开弹窗再试；下拉空时用户至少能看到明确无可选项而非报错中断
    majorAll.value = []
    collegeRows.value = []
  }
}

/** 当前勾选的角色里有没有「专业负责人」：按 roleKey 翻业务角色，不硬编码 roleId */
/** 弹窗是「修改」态（有 userId）还是「新增」态：归属专业只能在修改态选，见模板注释 */
const isEditMode = computed(() => form.value.userId != undefined)

const isMajorRoleSelected = computed(() => {
  const keys = (roleOptions.value || [])
    .filter(r => (form.value.roleIds || []).includes(r.roleId))
    .map(r => r.roleKey)
  return keys.some(k => resolveMenuRole([k]) === 'major')
})

/**
 * 当前勾选的角色里有没有「学院管理员」：同上按 roleKey 翻业务角色，不硬编码 roleId。
 *
 * ★ 2026-10-10：只有它为真才同步 sys_user_ext.college_id —— college-bind 是唯一
 *   写学院归属（+ 补授 college_admin 角色 + 写 user_type）的入口，对专业负责人 /
 *   评审专家 / 教务处 / 校领导调它后端会直接拒绝（身份白名单），前端不必白跑一趟。
 */
const isCollegeAdminSelected = computed(() => {
  const keys = (roleOptions.value || [])
    .filter(r => (form.value.roleIds || []).includes(r.roleId))
    .map(r => r.roleKey)
  return keys.some(k => resolveMenuRole([k]) === 'college')
})

/**
 * 回填弹窗内的归属专业。
 *
 * ★ 2026-10-01 修「不回显」：原实现调 GET /sztb/support/user-ext/{userId}——
 *   该接口后端从未提供（全仓无此路由），恒 404 → catch → 两个下拉永远空白
 *   （实锤截图：major01 已绑定专业，修改弹窗里学院/专业均空）。
 *   改从本页已加载的绑定总览（GET /sztb/support/user-role/bindings，每行带
 *   collegeId/majorId）取；该用户不在列表里（超管无显式授权行、或总览接口
 *   被 403 降级成空）时重拉一次兜底，仍没有则留空由操作员手选。
 */
async function loadExtBind(userId) {
  let b = bindingMap.value[userId]
  if (!b) {
    await loadBindings()
    b = bindingMap.value[userId]
  }
  extBind.value = { collegeId: b?.collegeId ?? null, majorId: b?.majorId ?? null }
  // ★ 只看 majorId：这是「归属专业」快照，学院管理员（只有 college_id）不该命中
  extBound.value = b?.majorId != null
}

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    userName: undefined,
    phonenumber: undefined,
    status: undefined,
    deptId: undefined
  },
  rules: {
    userName: [{ required: true, message: "用户名称不能为空", trigger: "blur" }, { min: 2, max: 20, message: "用户名称长度必须介于 2 和 20 之间", trigger: "blur" }],
    nickName: [{ required: true, message: "用户昵称不能为空", trigger: "blur" }],
    email: [{ type: "email", message: "请输入正确的邮箱地址", trigger: ["blur", "change"] }],
    phonenumber: [{ pattern: /^1[3|4|5|6|7|8|9][0-9]\d{8}$/, message: "请输入正确的手机号码", trigger: "blur" }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 查询用户列表 */
function getList() {
  loading.value = true
  listUser(proxy.addDateRange(queryParams.value, dateRange.value)).then(res => {
    loading.value = false
    userList.value = res.rows
    total.value = res.total
    // 列表渲染依赖角色 / 专业绑定，顺带刷新（失败不影响主流程）
    loadBindings()
  })
}

/** 查询部门下拉树结构 */
function getDeptTree() {
  deptTreeSelect().then(response => {
    deptOptions.value = response.data
    enabledDeptOptions.value = filterDisabledDept(JSON.parse(JSON.stringify(response.data)))
  })
}

/** 过滤禁用的部门 */
function filterDisabledDept(deptList) {
  return deptList.filter(dept => {
    if (dept.disabled) {
      return false
    }
    if (dept.children && dept.children.length) {
      dept.children = filterDisabledDept(dept.children)
    }
    return true
  })
}

/** 节点单击事件 */
function handleNodeClick(data) {
  queryParams.value.deptId = data.id
  handleQuery()
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  dateRange.value = []
  proxy.resetForm("queryRef")
  queryParams.value.deptId = undefined
  proxy.$refs.deptTreeRef.setCurrentKey(null)
  handleQuery()
}

/** 删除按钮操作 */
function handleDelete(row) {
  const userIds = row.userId || ids.value
  proxy.$modal.confirm('是否确认删除用户编号为"' + userIds + '"的数据项？').then(function () {
    return delUser(userIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess("删除成功")
  }).catch(() => {})
}

/** 导出按钮操作 */
function handleExport() {
  proxy.download("system/user/export", {
    ...queryParams.value,
  },`user_${new Date().getTime()}.xlsx`)
}

/** 用户状态修改  */
function handleStatusChange(row) {
  let text = row.status === "0" ? "启用" : "停用"
  proxy.$modal.confirm('确认要"' + text + '""' + row.userName + '"用户吗?').then(function () {
    return changeUserStatus(row.userId, row.status)
  }).then(() => {
    proxy.$modal.msgSuccess(text + "成功")
  }).catch(function () {
    row.status = row.status === "0" ? "1" : "0"
  })
}

/** 更多操作 */
function handleCommand(command, row) {
  switch (command) {
    case "handleResetPwd":
      handleResetPwd(row)
      break
    case "handleAuthRole":
      handleAuthRole(row)
      break
    default:
      break
  }
}

/** 跳转角色分配 */
function handleAuthRole(row) {
  const userId = row.userId
  router.push("/system/user-auth/role/" + userId)
}

/** 添加学院：把左侧部门树当前选中节点作为「映射部门」预填 */
function handleAddCollege() {
  collegeRef.value.openCreate(queryParams.value.deptId)
}

/** 学院新增成功：部门树里可能多了挂接点，刷新一下；用户列表不变 */
function handleCollegeAdded() {
  getDeptTree()
}

/** 重置密码按钮操作 */
function handleResetPwd(row) {
  proxy.$prompt(`请输入「${row.userName}」的新密码`, "重置密码", {
    confirmButtonText: "确定",
    cancelButtonText: "取消",
    closeOnClickModal: false,
    inputValidator: pwdPromptValidator
  }).then(({ value }) => {
    resetUserPwd(row.userId, value).then(() => {
      proxy.$modal.msgSuccess("修改成功，新密码是：" + value)
    })
  }).catch(() => {})
}

/** 选择条数  */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.userId)
  single.value = selection.length != 1
  multiple.value = !selection.length
}

/** 详情按钮操作 */
function handleViewData(row) {
  proxy.$refs["userViewRef"].open(row.userId)
}

/** 导入按钮操作 */
function handleImport() {
  proxy.$refs["importUserRef"].open()
}

/** 重置操作表单 */
function reset() {
  form.value = {
    userId: undefined,
    deptId: undefined,
    userName: undefined,
    nickName: undefined,
    password: undefined,
    phonenumber: undefined,
    email: undefined,
    sex: undefined,
    status: "0",
    remark: undefined,
    postIds: [],
    roleIds: []
  }
  // 归属专业是本页额外维护的绑定，不属用户表单本体，重置时一并清掉
  extBind.value = { collegeId: null, majorId: null }
  extBound.value = false
  proxy.resetForm("userRef")
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  loadMajorOptions()
  getUser().then(response => {
    postOptions.value = response.posts
    roleOptions.value = response.roles
    open.value = true
    title.value = "添加用户"
    form.value.password = initPassword.value
  })
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  loadMajorOptions()
  const userId = row.userId || ids.value
  getUser(userId).then(response => {
    form.value = response.data
    postOptions.value = response.posts
    roleOptions.value = response.roles
    form.value.postIds = response.postIds
    form.value.roleIds = response.roleIds
    // 记住打开弹窗时的部门：保存时对比，变了要提示「重新登录才生效」
    // （若依 getInfo 在登录时下发 user.deptId 并缓存在会话里，后改部门旧会话不感知）
    origDeptIdOnOpen = form.value.deptId ?? null
    open.value = true
    title.value = "修改用户"
    form.value.password = ""
    // 已有归属专业要回填，否则「改一下手机号」就成了悄悄解绑
    loadExtBind(userId)
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs["userRef"].validate(valid => {
    if (valid) {
      // 归属专业不是 el-form 字段，在 userRef 校验通过后单独兜一层。
      // ★ 只拦「原本就是专业负责人却把专业清空」：有 major_leader 角色 + 无绑定
      //   = 后端判 unrestricted（全校可见），且绑定接口不支持解绑，必须在提交前挡下。
      //   普通账号（教务处等）不选专业直接保存是合法的——行都不该对他们有要求。
      if (isEditMode.value && isMajorRoleSelected.value && extBind.value.majorId == null) {
        proxy.$modal.msgError("该账号是专业负责人，必须保留归属专业（不支持解绑）；如需移交请改选其他专业或走停用流程")
        return
      }
      if (isEditMode.value) {
        updateUser(form.value).then(async () => {
          // 业务绑定串行落库：两个接口都写 sys_user_ext 同一行，并发只会抢行锁
          await syncExtBind(form.value.userId)
          await syncCollegeBind(form.value.userId)
          proxy.$modal.msgSuccess("修改成功")
          open.value = false
          getList()
          // ★ 部门（归属学院）变了必须点名：该账号登录会话里的 user.deptId 是
          //   登录时 getInfo 下发的快照，改库不会同步到已登录的 token/Pinia ——
          //   不重登的话，专业台账等按 deptId 反查学院范围的页面仍按旧学院出数据
          //   （2026-10-01 college4/college05 连续两次被此坑）。
          if ((form.value.deptId ?? null) !== (origDeptIdOnOpen ?? null)) {
            proxy.$modal.msgWarning("归属学院已变更：该账号需退出重新登录，新的学院数据范围才会生效")
          }
        })
      } else {
        addUser(form.value).then(() => {
          proxy.$modal.msgSuccess("新增成功")
          open.value = false
          getList()
          // ★ 新增不落 sys_user_ext（后端建号不支持，绑定接口又只认已存在的 userId），
          //   绑专业走「修改」。「有 major_leader 角色 + 没绑专业」是危险中间态：
          //   后端判 unrestricted（全校可见），必须显式提醒去补绑。
          //   提示按实际勾选分流（2026-10-01 角色下拉恢复后，此处不能再无条件喊"暂无角色"——
          //   那是角色下拉被移除期间的旧假设，勾了角色也弹，纯属误报）：
          //   ① 勾了专业负责人 → 提醒去「修改」补绑归属专业；
          //   ② 一个角色都没勾 → 才提醒"暂无角色"（登录后无菜单，账号悬空）；
          //   ③ 只勾了其他业务角色 → 不打扰。
          if (isMajorRoleSelected.value) {
            proxy.$modal.msgWarning("请再到「修改」里绑定该账号的归属专业；未绑定前它不受专业数据隔离")
          } else if (!(form.value.roleIds || []).length) {
            proxy.$modal.msgWarning("请到「修改」里绑定归属专业")
          }
        })
      }
    }
  })
}

// （2026-10-01 删除 resolveUserIdByUserName：它只为「新增后回查主键再绑专业」服务，
//   现口径新增不绑专业，该函数与 listUser 的这次用途一并作废）
/**
 * 把弹窗里的归属专业落库（POST /sztb/support/user/{userId}/major-bind）
 *
 * 后端契约（UserMajorBindController / UserMajorBindServiceImpl）：
 *  - body 只要 majorId，学院由后端按专业反推（页面上的「归属学院」是若依部门、纯展示，不提交）；
 *  - 首绑/改绑同一接口、幂等；同事务自动补授 major_leader 角色；
 *  - 该账号已有其他业务身份（评审专家/学院管理员等）时后端拒绝，错误信息原样透出；
 *  - ★ 不提供解绑：取消专业负责人角色时清不掉 sys_user_ext.major_id
 *    （置 null 是提权），只能提示走改绑/停用，不假装成功。
 *
 * ⚠ 绑定失败时账号本体（增/改）已经成功，不能把整页判失败：catch 后补一句
 *   业务后果提示，让用户知道「专业没绑上」而不是当成已保存。
 */
async function syncExtBind(userId) {
  if (!userId) return
  if (isMajorRoleSelected.value) {
    const majorId = extBind.value.majorId
    if (majorId == null) return // 提交前已校验必选，理论上到不了
    try {
      await bindUserMajor(userId, majorId)
    } catch (e) {
      proxy.$modal.msgWarning("账号已保存，但归属专业未绑定成功，请核对该账号的业务身份后重试")
    }
    return
  }
  // 没勾专业负责人但原本**有归属专业**：后端不解绑，明确告知而不是静默保留。
  // ★ extBound 现只判 majorId（见 loadExtBind）：学院管理员走到这里不再误弹。
  if (extBound.value) {
    proxy.$modal.msgWarning("账号已保存；该账号原有归属专业不随角色取消而解除（后端不支持解绑），如需移交请改选其他专业或走停用流程")
  }
}

/**
 * 把弹窗里的「归属学院」同步到业务绑定（POST /sztb/support/user/{userId}/college-bind）
 *
 * ★ 2026-10-10 新增。判权读的是 sys_user_ext.college_id（FillPermissionSupport#currentScope），
 *   不读 sys_user.dept_id —— 只把部门选对等于没绑。此前用户页改「归属学院」只写部门
 *   （updateUser 不碰 user_ext），学院管理员的收窄范围因此永远停在旧值。实例：
 *   college03 / college4 / college05 / college06 四个账号「有部门、没绑定」
 *   ⇒ sys_user_ext.college_id 为 NULL ⇒ 后端 fail-open ⇒ 学院初审页看到全校册子。
 *
 * 口径（四条）：
 *  ① 只在**学院管理员**身份下走这条：college-bind 会写 user_type='college_admin'
 *     并补授角色；对专业负责人 / 教务处 / 校领导后端直接拒绝，且方向是把「不受限」
 *     收窄成「只看一个学院」= 降权，不是本页该做的事。
 *  ② 部门 → 学院用 listCollege 返回行本地换算（org_college.dept_id 映射，后端零改动），
 *     唯一命中才调。映射不到（非学院部门 / 学院已删）或一对多歧义时不调，
 *     且**只在操作员确实动过归属学院时才提示**，避免「只改手机号」也弹警告。
 *  ③ 已绑的就是它 → 幂等跳过，不发多余请求（后端同样幂等，双保险）。
 *  ④ ★ 2026-10-11：清空归属学院 = 真正解绑（POST .../college-unbind）。过去这里只弹
 *     「后端不支持解绑，本次未同步」——是当时后端确实没有解绑能力（college_id 置空 =
 *     unrestricted 提权）；现在解绑接口会成套回收归属 + college_admin 角色 + dean 残留引用，
 *     并把 sys_user.dept_id 还原到部门树根节点（本页的「归属学院」读的就是它，故清空后
 *     刷新列表即不再挂在学院下），提权口子已堵死，「把某人的学院归属清掉」从「做不到」
 *     变成「做得到且安全」，操作员所见即所得。
 *
 * ⚠ 绑定失败时账号本体（+ 部门）已经保存成功，不能把整页判失败：
 *   catch 后补一句业务后果提示，让操作员知道「学院数据范围没跟着改」。
 */
async function syncCollegeBind(userId) {
  if (!userId) return
  if (!isCollegeAdminSelected.value) return
  // 部门 → 学院映射表可能尚未加载完（handleUpdate 里与专业一起预热）；此时补一次
  if (!collegeRows.value.length) await loadMajorOptions()
  const ids = collegeIdsOfDept(form.value.deptId)
  const deptChanged = (form.value.deptId ?? null) !== (origDeptIdOnOpen ?? null)
  if (ids.length !== 1) {
    if (deptChanged) {
      // ★ 2026-10-11 修误报：此前「清空部门」也会落进 ids.length === 0 分支，
      //   弹「归属学院未映射到业务学院主数据」——事实是操作员主动清空了归属，
      //   不是映射表坏了。清空单列出来说清楚：本次不同步 + 原归属仍在。
      if (form.value.deptId == null) {
        // 原本就没绑学院 → 清空等于什么都没变，静默（少一次无意义告警）
        if (extBind.value.collegeId != null) {
          // ★ 2026-10-11：清空归属 = 真正解绑（后端成套回收归属与角色，并把部门还原到根节点）
          try {
            await unbindUserCollege(userId)
            proxy.$modal.msgWarning("已解除该账号的学院绑定（学院数据范围与学院管理员角色一并移除、归属部门已还原），该账号需退出重新登录")
          } catch (e) {
            proxy.$modal.msgWarning("账号已保存，但原学院绑定解除失败，该账号仍按原学院收窄；请核对其业务身份后重试")
          }
        }
      } else if (ids.length === 0) {
        proxy.$modal.msgWarning("归属学院未映射到业务学院主数据，该账号的学院数据范围未更新")
      } else {
        proxy.$modal.msgWarning("该部门对应多个学院，无法自动判定归属，请到「学院管理」指派学院管理员")
      }
    }
    return
  }
  if (Number(extBind.value.collegeId) === Number(ids[0])) return
  try {
    await bindUserCollege(userId, ids[0])
  } catch (e) {
    proxy.$modal.msgWarning("账号已保存，但归属学院未绑定成功，请核对该账号的业务身份后重试")
  }
}

onMounted(() => {
  getDeptTree()
  getList()
  proxy.getConfigKey("sys.user.initPassword").then(response => {
    initPassword.value = response.msg
  })
})
</script>

<style lang="scss" scoped>
/* 归属专业列：非专业负责人行的占位符 */
.muted-col {
  color: var(--el-text-color-placeholder);
}

/* 归属专业下拉占满整行（2026-10-01 改单专业下拉，级联两下拉布局作废） */
.ext-tip {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}
</style>
