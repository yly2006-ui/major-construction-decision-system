<template>
  <div class="cm-cascade">
    <el-select
      :model-value="collegeId"
      :placeholder="collegePlaceholder"
      clearable
      filterable
      :loading="collegeLoading"
      class="cm-select"
      @change="onCollegeChange"
    >
      <el-option
        v-for="c in colleges"
        :key="c.collegeId"
        :label="c.collegeName"
        :value="c.collegeId"
      />
    </el-select>
    <el-select
      :model-value="majorId"
      :placeholder="majorPlaceholder"
      clearable
      filterable
      :loading="majorLoading"
      :disabled="!collegeId && requireCollege"
      class="cm-select"
      @change="onMajorChange"
    >
      <el-option
        v-for="m in majors"
        :key="m.majorId"
        :label="m.majorName"
        :value="m.majorId"
      />
    </el-select>
  </div>
</template>

<script setup>
/**
 * CollegeMajorCascade — 学院 → 专业 联动选择器（Mju 通用组件）
 *
 * 【为什么封装】
 *   组织维度的两个下拉（学院、专业）在多个页面都会用到，且专业必须随学院收敛：
 *   切学院后专业列表要重查（GET /sztb/org/major/list?collegeId=...），
 *   已选专业若不在新学院下要清空——这套联动逻辑各页各写必然口径漂移，收敛到一处。
 *
 * 【数据源】
 *   学院：GET /sztb/org/college/list（平铺 res.rows，一次取全量 pageSize=200）
 *   专业：GET /sztb/org/major/list?collegeId=...（平铺 res.rows，pageSize=500，
 *         专业量级 = 全校几十个，一次取全量后由本组件内存过滤，**不逐次翻页**）
 *   ⚠ 两个接口要求 sztb:college:list / sztb:major:list 权限
 *     （学院/教务处/院长/校领导默认有；系统管理员需执行
 *     sql/2026-09-28-user-role-overview.sql 补授）。
 *
 * 【用法】
 *   <CollegeMajorCascade v-model:college-id="q.collegeId" v-model:major-id="q.majorId" />
 *   任一变化即向上同步；清空学院会连带清空专业（专业列表本就挂在学院下）。
 *   requireCollege（默认 true）：未选学院时专业下拉禁用——
 *   专业表所有行都挂在某个学院下，跨学院选专业没有业务语义。
 */
import { ref, watch, onMounted } from 'vue'
import { listCollege } from '@/api/sztb/org/college'
import { listMajor } from '@/api/sztb/org/major'

const props = defineProps({
  /** 学院ID（v-model:college-id） */
  collegeId: { type: Number, default: null },
  /** 专业ID（v-model:major-id） */
  majorId: { type: Number, default: null },
  /** 未选学院时是否禁用专业下拉（默认禁用：专业必属学院） */
  requireCollege: { type: Boolean, default: true },
  collegePlaceholder: { type: String, default: '全部学院' },
  majorPlaceholder: { type: String, default: '全部专业' }
})

const emit = defineEmits(['update:collegeId', 'update:majorId'])

const colleges = ref([])
const majors = ref([])
const collegeLoading = ref(false)
const majorLoading = ref(false)
/** 当前 majors 列表对应的学院，防重复加载 / 加载串学院的旧列表 */
const loadedCollegeId = ref(null)

/** 学院主数据量级小（全校 ≤ 十几个），进页面一次取全量，之后纯内存 */
async function loadColleges() {
  collegeLoading.value = true
  try {
    const res = await listCollege({ pageNum: 1, pageSize: 200 })
    colleges.value = res.rows || []
  } finally {
    collegeLoading.value = false
  }
}

/** 专业随学院收敛； collegeId 为空时清空专业列表（requireCollege 口径下专业下拉已禁用） */
async function loadMajors(collegeId) {
  if (!collegeId) {
    majors.value = []
    loadedCollegeId.value = null
    return
  }
  majorLoading.value = true
  try {
    const res = await listMajor({ collegeId, pageNum: 1, pageSize: 500 })
    // 竞态兜底：等待期间学院又切走了，丢弃过期响应（loadedCollegeId 已指向新学院）
    if (loadedCollegeId.value !== collegeId) return
    majors.value = res.rows || []
  } finally {
    majorLoading.value = false
  }
}

/** 切学院：清专业（旧专业大概率不属于新学院）；专业列表加载统一由下方 watch 驱动 */
function onCollegeChange(val) {
  emit('update:collegeId', val || null)
  if (props.majorId != null) emit('update:majorId', null)
}

function onMajorChange(val) {
  emit('update:majorId', val || null)
}

/**
 * 专业列表加载统一由 collegeId 驱动：
 *  - 用户切学院（onCollegeChange 只 emit，prop 流回这里）→ 换学院重拉；
 *  - ★ 回填场景：外部（如修改弹窗）直接把 collegeId/majorId 设上时，majors
 *    还是空的——不补拉的话专业下拉「有值无 option」、只显示裸 ID。
 *    loadedCollegeId 防重复加载，也防「清空后又选回同一学院」不重拉。
 */
watch(
  () => props.collegeId,
  (val) => {
    if (val == null) {
      majors.value = []
      loadedCollegeId.value = null
    } else if (loadedCollegeId.value !== val) {
      loadedCollegeId.value = val
      loadMajors(val)
    }
  },
  { immediate: true }
)

onMounted(loadColleges)
</script>

<style lang="scss" scoped>
.cm-cascade {
  display: inline-flex;
  gap: 8px;
  align-items: center;

  .cm-select {
    width: 160px;
  }
}
</style>
