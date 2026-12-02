<template>
  <div class="app-container admin-users-page">
    <!-- 页头：标题 + 动作 -->
    <div class="page-head">
      <div>
        <h3 class="page-title">用户角色管理</h3>
        <div class="page-sub">
          系统内建 6 类角色 × {{ userTotal }} 名在册用户，含权限矩阵与多维映射关系
        </div>
      </div>
      <el-button type="primary" plain :icon="User" @click="goUserManage">
        用户管理（增删改 / 分配角色）
      </el-button>
    </div>

    <!-- 角色卡矩阵：数据驱动（人数来自绑定关系聚合），配置见 ROLE_CARDS -->
    <el-row :gutter="16" v-loading="loading" class="card-grid">
      <el-col v-for="card in roleCards" :key="card.id" :xs="24" :sm="12" :lg="8" :xl="6">
        <div class="role-card" :class="'is-' + card.id">
          <div class="role-card__head">
            <span class="role-card__name">{{ card.label }}</span>
            <span class="role-card__count">{{ card.userCount }} 人</span>
          </div>
          <div class="role-card__body">
            <div class="block">
              <div class="block__label">默认入口</div>
              <code class="entry">{{ card.landing }}</code>
            </div>
            <div class="block">
              <div class="block__label">可访问页面</div>
              <div class="chips">
                <el-tag
                  v-for="m in card.menus"
                  :key="m"
                  size="small"
                  class="chip"
                  effect="plain"
                >
                  {{ m }}
                </el-tag>
              </div>
            </div>
            <div class="block">
              <div class="block__label">权限要点</div>
              <ul class="features">
                <li v-for="f in card.features" :key="f">{{ f }}</li>
              </ul>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 用户 ↔ 角色 绑定关系 -->
    <div class="section">
      <div class="section__head">
        <span class="section__title">
          <el-icon><Connection /></el-icon>
          用户 ↔ 角色 绑定关系
          <span class="section__tip">（每行 N:1，可多角色叠加）</span>
        </span>
        <div class="section__filters">
          <el-input
            v-model="keyword"
            placeholder="姓名 / 账号"
            clearable
            style="width: 160px"
            :prefix-icon="Search"
          />
          <!-- 学院 → 专业联动筛选：专业列表随学院收敛（复用 Mju 通用组件） -->
          <CollegeMajorCascade
            v-model:college-id="filterCollegeId"
            v-model:major-id="filterMajorId"
          />
        </div>
      </div>

      <el-table v-loading="loading" :data="filteredUserRows" stripe>
        <el-table-column label="序号" type="index" align="center" width="70" />
        <el-table-column label="姓名" prop="displayName" min-width="140" show-overflow-tooltip />
        <el-table-column label="账号" prop="userName" min-width="120" show-overflow-tooltip />
        <el-table-column label="当前角色" min-width="200">
          <template #default="{ row }">
            <el-tag
              v-for="r in row.roles"
              :key="r.roleId"
              size="small"
              class="role-tag"
              :type="roleTagType(r.roleKey)"
            >
              {{ r.roleName }}
            </el-tag>
            <span v-if="!row.roles.length" class="muted">未授权角色</span>
          </template>
        </el-table-column>
        <el-table-column label="角色 ID" min-width="110">
          <template #default="{ row }">
            {{ row.roles.map(r => r.roleKey).join(' / ') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="学院 / 专业" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.collegeName || row.majorName">
              {{ row.collegeName || '—' }}<template v-if="row.majorName"> · {{ row.majorName }}</template>
            </span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="绑定生效" prop="createTime" width="120">
          <template #default="{ row }">
            {{ (row.createTime || '').slice(0, 10) || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === '0' ? 'success' : 'info'" size="small">
              {{ row.status === '0' ? 'active' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="没有符合条件的绑定记录" :image-size="80" />
        </template>
      </el-table>
    </div>

    <!-- 角色 → 用户 反向统计 -->
    <div class="section">
      <div class="section__head">
        <span class="section__title">
          <el-icon><DataAnalysis /></el-icon>
          角色 → 用户 反向统计
        </span>
      </div>
      <el-row :gutter="16">
        <el-col v-for="g in reverseGroups" :key="g.id" :xs="24" :sm="12" :lg="8" :xl="6">
          <div class="stat-card" :class="'is-' + g.id">
            <div class="stat-card__head">
              <span class="stat-card__name">{{ g.label }}</span>
              <span class="stat-card__count">{{ g.users.length }} 人</span>
            </div>
            <div class="stat-card__users">
              <span v-for="u in g.users" :key="u.userId" class="stat-user">{{ u.displayName }}</span>
              <span v-if="!g.users.length" class="muted">暂无绑定用户</span>
            </div>
          </div>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script setup name="AdminUsers">
/**
 * 用户与角色 · 总览页（系统管理员落地页 /system/users）
 *
 * 【设计口径】设计稿 = 「角色卡矩阵 + 用户↔角色绑定关系 + 角色→用户反向统计」的
 * 只读总览；账号 CRUD（增删改 / 分配角色 / 重置密码）**不在这里做**，
 * 走右上角按钮 → `/system/user`（复用若依 system/user 页面）。
 * 总览只看、CRUD 管账，两页职责分离，互不挤在一屏里。
 *
 * 【数据同源纪律】角色卡人数、绑定关系表、反向统计三块数字**必须同源**：
 * 全部由 GET /sztb/support/user-role/bindings 一次取回的绑定行在前端聚合
 * （一行 = 一个 用户×角色 组合，一人多角色出多行），不要另调接口拼数。
 *
 * 【角色识别】后端下发的是 role_key（school_leader / eval_admin / ...），
 * 统一走 roleMenu.resolveMenuRole 翻成业务角色 id——与顶部菜单 / 落地页同一套映射，
 * 库里改 role_key（如 sztb_* 前瞻命名）时本页不用动。
 */
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { User, Search, Connection, DataAnalysis } from '@element-plus/icons-vue'
import { listUserRoleBindings } from '@/api/sztb/support/userRole'
import CollegeMajorCascade from '@/components/Mju/CollegeMajorCascade.vue'
import {
  ROLE_LABELS,
  ROLE_MENU,
  ROLE_LANDING,
  menuLeaves,
  resolveMenuRole
} from '@/utils/roleMenu'

const router = useRouter()
const loading = ref(false)
const bindings = ref([])

/** 绑定关系行（原始，一人多角色多行） */
async function load() {
  loading.value = true
  try {
    const res = await listUserRoleBindings()
    bindings.value = res?.data || []
  } finally {
    loading.value = false
  }
}
load()

/** 在册用户数（去重），页头口径 = 有显式角色授权的用户 */
const userTotal = computed(
  () => new Set(bindings.value.map((b) => b.userId)).size
)

/**
 * 角色卡配置。可访问页面 chips 取自 roleMenu.ROLE_MENU（与顶部菜单同源、永远对得上），
 * 默认入口取 ROLE_LANDING（与登录守卫同源）；权限要点是口径描述、各角色固定文案。
 * 主题色只落在 role-card.is-* 的样式里，不在 JS 里写颜色。
 */
const ROLE_FEATURES = {
  leader: ['查看各层级驾驶舱 KPI', '查看三张清单（只读）', '跨院系决策看板'],
  academic: ['创建 / 推进批次', '指派评审任务', '设定阈值与三张清单', '审定决议', '数据导入'],
  college: ['查看本院专业台账', '初审 / 退回本院填报', '从台账查看单专业画像'],
  major: ['填报五图', '查看本专业画像', '查看本专业决策单'],
  expert: ['查看指派任务', 'COI 自报 / 回避', '按五维量表评分'],
  sysadmin: ['用户管理', '角色权限维护', '参数中心（红线和权重）', '审计日志查看']
}

const roleCards = computed(() =>
  ['leader', 'academic', 'college', 'major', 'expert', 'sysadmin'].map((id) => ({
    id,
    label: ROLE_LABELS[id],
    landing: ROLE_LANDING[id] || '/dashboard',
    // 分组项下钻 children —— chips 列的是**真正能进的页面**，
    // 别把「快照与审定」这类分组名当成一个页面（与顶部菜单同源，永远对得上）
    menus: menuLeaves(ROLE_MENU[id] || []).map((m) => m.label),
    features: ROLE_FEATURES[id] || [],
    userCount: usersByRole(id).length
  }))
)

/** 按业务角色 id 取绑定用户（去重） */
function usersByRole(roleId) {
  const seen = new Map()
  for (const b of bindings.value) {
    if (resolveMenuRole([b.roleKey]) === roleId && !seen.has(b.userId)) {
      seen.set(b.userId, b)
    }
  }
  return [...seen.values()]
}

// ---------------- 绑定关系表 ----------------
const keyword = ref('')
const filterCollegeId = ref(null)
const filterMajorId = ref(null)

/** 一人多角色合并成一行：角色列渲染标签组 */
const userRows = computed(() => {
  const map = new Map()
  for (const b of bindings.value) {
    if (!map.has(b.userId)) {
      map.set(b.userId, {
        userId: b.userId,
        userName: b.userName,
        displayName: b.displayName,
        status: b.status,
        createTime: b.createTime,
        collegeName: b.collegeName,
        majorName: b.majorName,
        roles: []
      })
    }
    map.get(b.userId).roles.push({ roleId: b.roleId, roleKey: b.roleKey, roleName: b.roleName })
  }
  return [...map.values()]
})

/** 表格过滤：关键字（姓名/账号）+ 学院/专业联动（前端内存过滤，全量数据已在手） */
const filteredUserRows = computed(() =>
  userRows.value.filter((u) => {
    if (keyword.value) {
      const kw = keyword.value.trim().toLowerCase()
      if (
        !u.userName?.toLowerCase().includes(kw) &&
        !u.displayName?.toLowerCase().includes(kw)
      ) {
        return false
      }
    }
    if (filterCollegeId.value != null && !hasCollege(u)) return false
    if (filterMajorId.value != null && !hasMajor(u)) return false
    return true
  })
)

/**
 * 学院/专业过滤按 **ID** 而不是名称匹配——名称可能被改，ID 是绑定本体。
 * 绑定行本身带 collegeId/majorId，但合并行丢掉了，这里从原始绑定行回查。
 */
function hasCollege(u) {
  return bindings.value.some((b) => b.userId === u.userId && b.collegeId === filterCollegeId.value)
}
function hasMajor(u) {
  return bindings.value.some((b) => b.userId === u.userId && b.majorId === filterMajorId.value)
}

/** 角色 tag 颜色按业务角色映射（与角色卡主题色同套语义） */
function roleTagType(roleKey) {
  const map = {
    leader: 'primary',
    academic: 'success',
    college: 'warning',
    major: 'warning',
    expert: 'info',
    sysadmin: 'danger'
  }
  return map[resolveMenuRole([roleKey])] || 'info'
}

// ---------------- 反向统计 ----------------
/** 角色 → 用户：与角色卡同一套分组口径，数字互相对得上 */
const reverseGroups = computed(() =>
  ['leader', 'academic', 'college', 'major', 'expert', 'sysadmin'].map((id) => ({
    id,
    label: ROLE_LABELS[id],
    users: usersByRole(id)
  }))
)

function goUserManage() {
  // ★ 2026-10-08：目标页改指 `/system/user`。
  //   原 `/admin/user-manage` 随 `/admin/*` 静态块一起被删除（系统管理改由动态路由收敛），
  //   账号 CRUD 复用 `router/index.js` dynamicRoutes 里登记的 `/system/user`
  //   （带 `roles:['admin']`，只有超管登录时才注册）。
  //   ⚠ 非超管（eval_admin）访问本页时该路由未注册 → 点此按钮会落 404；
  //     待后端为「用户管理」下发菜单后一并解决（已反馈）。
  router.push('/system/user')
}
</script>

<style lang="scss" scoped>
.admin-users-page {
  .page-head {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    margin-bottom: 12px;

    .page-title {
      margin: 0 0 4px;
      font-size: 20px;
    }
    .page-sub {
      color: var(--el-text-color-secondary);
      font-size: 13px;
    }
  }

  .hint-bar {
    margin-bottom: 16px;
  }

  // 角色卡：主题色集中在 --card-color，卡片各部位统一引用，避免样式漂移
  .card-grid {
    row-gap: 16px;
    margin-bottom: 8px;
  }

  .role-card {
    --card-color: var(--el-color-primary);
    height: 100%;
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-lighter);
    border-top: 3px solid var(--card-color);
    border-radius: 8px;
    overflow: hidden;

    &.is-leader   { --card-color: #2b5bff; }
    &.is-academic { --card-color: #16a34a; }
    &.is-college  { --card-color: #9333ea; }
    &.is-major    { --card-color: #f59e0b; }
    &.is-expert   { --card-color: #06b6d4; }
    &.is-sysadmin { --card-color: #ef4444; }

    &__head {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 10px 14px;
      background: color-mix(in srgb, var(--card-color) 8%, var(--el-bg-color));

      .role-card__name {
        font-weight: 600;
        color: var(--card-color);
      }
      .role-card__count {
        font-size: 12px;
        color: var(--el-text-color-secondary);
        background: var(--el-fill-color-light);
        border-radius: 10px;
        padding: 1px 8px;
      }
    }

    &__body {
      padding: 10px 14px 12px;

      .block + .block {
        margin-top: 10px;
      }
      .block__label {
        font-size: 12px;
        color: var(--el-text-color-secondary);
        margin-bottom: 4px;
      }
      .entry {
        font-size: 12px;
        background: var(--el-fill-color-light);
        border-radius: 4px;
        padding: 2px 6px;
      }
      .chips {
        display: flex;
        flex-wrap: wrap;
        gap: 4px;

        .chip {
          --el-tag-border-color: color-mix(in srgb, var(--card-color) 35%, transparent);
          --el-tag-text-color: var(--card-color);
        }
      }
      .features {
        margin: 0;
        padding-left: 16px;
        font-size: 12px;
        color: var(--el-text-color-regular);

        li + li {
          margin-top: 2px;
        }
      }
    }
  }

  .section {
    margin-top: 20px;

    &__head {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 8px;
      margin-bottom: 12px;
    }
    &__title {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      font-weight: 600;
      font-size: 15px;

      .section__tip {
        font-weight: normal;
        font-size: 12px;
        color: var(--el-text-color-secondary);
      }
    }
    &__filters {
      display: inline-flex;
      gap: 8px;
      flex-wrap: wrap;
    }
  }

  .role-tag + .role-tag {
    margin-left: 4px;
  }

  .stat-card {
    --card-color: var(--el-color-primary);
    background: var(--el-bg-color);
    border: 1px solid var(--el-border-color-lighter);
    border-left: 3px solid var(--card-color);
    border-radius: 6px;
    padding: 10px 14px;
    margin-bottom: 16px;

    &.is-leader   { --card-color: #2b5bff; }
    &.is-academic { --card-color: #16a34a; }
    &.is-college  { --card-color: #9333ea; }
    &.is-major    { --card-color: #f59e0b; }
    &.is-expert   { --card-color: #06b6d4; }
    &.is-sysadmin { --card-color: #ef4444; }

    &__head {
      display: flex;
      justify-content: space-between;
      margin-bottom: 6px;

      .stat-card__name {
        font-weight: 600;
      }
      .stat-card__count {
        font-size: 12px;
        color: var(--el-text-color-secondary);
      }
    }
    &__users {
      display: flex;
      flex-wrap: wrap;
      gap: 4px 12px;
      font-size: 12px;
      color: var(--el-text-color-regular);
    }
  }

  .muted {
    color: var(--el-text-color-placeholder);
  }
}
</style>
