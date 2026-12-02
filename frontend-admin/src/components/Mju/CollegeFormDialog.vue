<template>
  <el-dialog
    :title="title"
    v-model="visible"
    width="620px"
    append-to-body
    :close-on-click-modal="false"
    @closed="reset"
  >

    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="学院编码" prop="collegeCode">
            <el-input
              v-model="form.collegeCode"
              placeholder="如 C-CS"
              maxlength="32"
              :disabled="isEdit"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="学院名称" prop="collegeName">
            <el-input v-model="form.collegeName" placeholder="如 计算机与信息工程学院" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="简称" prop="shortName">
            <el-input v-model="form.shortName" placeholder="如 计科院" maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="显示排序" prop="sortNo">
            <el-input-number v-model="form.sortNo" controls-position="right" :min="0" style="width: 100%" />
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="映射部门" prop="deptId">
            <el-tree-select
              v-model="form.deptId"
              :data="deptOptions"
              :props="{ value: 'id', label: 'label', children: 'children' }"
              value-key="id"
              check-strictly
              clearable
              filterable
              placeholder="留空则自动创建同名部门"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="学院管理员" prop="deanUserId">
            <el-select
              v-model="form.deanUserId"
              placeholder="选择学院管理员账号"
              filterable
              clearable
              style="width: 100%"
            >
              <el-option
                v-for="u in userOptions"
                :key="u.userId"
                :label="`${u.nickName || u.userName}（${u.userName}）`"
                :value="u.userId"
              />
            </el-select>
          </el-form-item>
        </el-col>

        <el-col :span="12">
          <el-form-item label="状态" prop="status">
            <el-radio-group v-model="form.status">
              <el-radio value="0">正常</el-radio>
              <el-radio value="1">停用</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="备注" prop="remark">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>

    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="submitting" @click="submitForm">确 定</el-button>
        <el-button @click="visible = false">取 消</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup name="CollegeCreateDialog">
/**
 * 学院新增 / 修改弹窗（模块 01 · T01-1）
 *
 * 对接 `POST /sztb/org/college`（新增）与 `PUT /sztb/org/college`（修改）。
 *
 * ★ 后端契约要点（`OrgCollegeCreate` + `OrgCollegeServiceImpl#create`）：
 *   · 必填：collegeCode（≤32，全局唯一）、collegeName（≤100）；其余选填
 *   · `status` 只允许 `^[01]$`，空则由后端补 `0`
 *   · `sortNo` 空则由后端补 0；`delFlag` 不出现在入参里
 *   · 编码唯一键**不区分 del_flag** → 已逻辑删除的编码也占用，重复会 500
 *   · 修改时**编码不可改**（后端会拒），故编辑态把编码输入框置灰
 *
 * ★ 落点：系统管理员「用户与角色」页（`/system/users`）。学院是用户与角色的
 *   归属载体（`sys_dept` 映射 + 学院管理员账号），放在这一页最顺手。
 *   （2026-10-08：原写作 `/admin/users`，已随落地页订正为 `/system/users`，
 *     改由后端 sys_menu 下发 —— 见 `utils/roleMenu.js#ROLE_LANDING` 注释。）
 */
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { addCollege, updateCollege, getCollege } from '@/api/sztb/org/college'
import { deptTreeSelect, listUser } from '@/api/system/user'

const props = defineProps({
  /** 预设的若依部门ID（从用户页左侧部门树带入） */
  presetDeptId: { type: [Number, String], default: undefined }
})

const emit = defineEmits(['success'])

const { proxy } = getCurrentInstance()

const visible = ref(false)
const isEdit = ref(false)
const title = ref('新增学院')
const submitting = ref(false)
const deptOptions = ref([])
const userOptions = ref([])

function defaultForm() {
  return {
    collegeId: undefined,
    collegeCode: '',
    collegeName: '',
    shortName: '',
    deptId: props.presetDeptId,
    deanUserId: undefined,
    sortNo: 1,
    status: '0',
    remark: ''
  }
}

const data = reactive({
  form: defaultForm(),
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
const { form, rules } = toRefs(data)

/** 部门下拉树（复用若依 `/system/user/deptTree`，返回已是 label/children 结构） */
function loadDeptTree() {
  deptTreeSelect()
    .then((res) => {
      deptOptions.value = res.data || []
    })
    .catch(() => {
      deptOptions.value = []
    })
}

/** 院长候选：拉一页用户即可（学院管理员账号数量有限） */
function loadUsers() {
  listUser({ pageNum: 1, pageSize: 200, status: '0' })
    .then((res) => {
      userOptions.value = res.rows || []
    })
    .catch(() => {
      userOptions.value = []
    })
}

function reset() {
  form.value = defaultForm()
  isEdit.value = false
  submitting.value = false
  proxy.resetForm('formRef')
}

/** 打开新增弹窗 */
function openCreate(deptId) {
  reset()
  if (deptId !== undefined) form.value.deptId = deptId
  title.value = '新增学院'
  isEdit.value = false
  visible.value = true
  loadDeptTree()
  if (!userOptions.value.length) loadUsers()
}

/** 打开修改弹窗（页面上暂无入口，留作后续「学院管理」页复用） */
function openEdit(row) {
  reset()
  title.value = '修改学院'
  isEdit.value = true
  loadDeptTree()
  if (!userOptions.value.length) loadUsers()
  const collegeId = row?.collegeId
  if (!collegeId) {
    Object.assign(form.value, row || {})
    visible.value = true
    return
  }
  getCollege(collegeId)
    .then((res) => {
      Object.assign(form.value, res.data || row)
      visible.value = true
    })
    .catch(() => {
      Object.assign(form.value, row)
      visible.value = true
    })
}

function submitForm() {
  proxy.$refs['formRef'].validate((valid) => {
    if (!valid) return
    submitting.value = true
    const payload = { ...form.value }
    // 空串按「不传」处理，避免后端把 '' 当有效值（编码/名称由后端 @NotBlank 兜底）
    Object.keys(payload).forEach((k) => {
      if (payload[k] === '') payload[k] = undefined
    })
    const call = isEdit.value ? updateCollege : addCollege
    call(payload)
      .then(() => {
        proxy.$modal.msgSuccess(isEdit.value ? '修改成功' : '新增成功')
        visible.value = false
        emit('success')
      })
      .catch(() => {
        // 后端把业务拒绝（编码重复等）以 code=500 + 中文 msg 返回，
        // request 拦截器已统一弹出错误提示，这里只负责解除 loading。
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

defineExpose({ openCreate, openEdit })
</script>

<style lang="scss" scoped>
.college-tip {
  margin-bottom: 16px;
}

.dept-hint {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}
</style>
