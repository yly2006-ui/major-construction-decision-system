<template>
  <el-dropdown class="navbar-year" trigger="click" @command="handleCommand" popper-class="navbar-year-popper">
    <div class="navbar-year-trigger" :title="triggerTitle">
      <el-icon>
        <Calendar />
      </el-icon>
      <span class="navbar-year-text">{{ yearStore.yearLabel }}</span>
      <el-icon>
        <ArrowDown />
      </el-icon>
    </div>
    <template #dropdown>
      <el-dropdown-menu>
        <!-- 降级提示：角色无 sztb:schoolYear:list 或接口异常时只能只读 -->
        <el-dropdown-item v-if="yearStore.unavailable" disabled>
          <span class="navbar-year-warn">学年列表不可用（接口无权限或异常）</span>
        </el-dropdown-item>
        <el-dropdown-item v-else-if="!yearStore.options.length" disabled>
          <span class="navbar-year-warn">暂无学年档案</span>
        </el-dropdown-item>
        <el-dropdown-item v-for="y in yearStore.options" :key="y.yearId" :command="y.yearId"
          :class="{ 'is-current': y.yearId === yearStore.selectedYearId }">
          <span class="navbar-year-option">{{ y.label }}</span>
          <el-tag v-if="y.isCurrent" size="small" type="primary" effect="plain" class="navbar-year-tag">当前</el-tag>
          <el-tag v-else-if="y.yearStatus === 'closed'" size="small" type="info" effect="plain"
            class="navbar-year-tag">已归档</el-tag>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Calendar, ArrowDown } from '@element-plus/icons-vue'
import useYearStore from '@/store/modules/year'

const route = useRoute()
const router = useRouter()
const yearStore = useYearStore()

/**
 * 学年下拉：数据源是后端的学年档案（GET /sztb/batch/schoolYear/option），
 * **不再前端硬编码「近 10 年」** —— 只有库里真有的学年才可选，选中的 yearId 才能查到数据。
 *
 * 切换后做什么：只改 store 状态 + 重挂当前路由（见 handleCommand）。
 * 页面侧无需写任何监听：请求拦截器会把新 yearId 自动带给所有声明了 `yearScope: true`
 * 的接口（/sztb/batch/**、/sztb/imp/import/list、/sztb/output/**、/sztb/dashboard/**）。
 */

const triggerTitle = computed(() =>
  yearStore.unavailable ? '学年列表不可用，当前按服务端学年统计' : '切换学年（影响全站数据页）'
)

// 挂载即加载（幂等，多处调用只发一次请求）
yearStore.ensureLoaded()

function handleCommand(yearId) {
  const changed = yearStore.switchYear(yearId)
  if (!changed) return
  const hit = yearStore.options.find((o) => o.yearId === yearId)
  ElMessage.success(`已切换到 ${hit ? hit.label : yearId} 学年`)
  // ★ 让「所有数据页」按新学年重新取数：借若依自带的 /redirect/:path 重挂当前路由，
  //   页面把自己 onMounted 里的取数逻辑原样跑一遍即可，无需各自监听学年变化。
  //   用 route.fullPath 保证查询条件与分页不被丢掉。
  router.replace({ path: '/redirect' + route.fullPath })
}
</script>

<style lang="scss" scoped>
.navbar-year {
  flex-shrink: 0;
}

.navbar-year-trigger {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid #e2e8f4;
  border-radius: 6px;
  background: #ffffff;
  cursor: pointer;
  transition: border-color 0.2s, box-shadow 0.2s;
  user-select: none;

  &:hover {
    border-color: #bcd0ff;
    box-shadow: 0 1px 6px rgba(59, 124, 255, 0.12);
  }
}


.navbar-year-text {
  font-size: 13px;
  color: #9aa6b8;
  line-height: 3;
  white-space: nowrap;
}

.navbar-year-option {
  margin-right: 6px;
}

.navbar-year-tag {
  margin-left: 2px;
}

.navbar-year-warn {
  font-size: 12px;
  color: #f56c6c;
}

/* 适配暗色主题 */
html.dark {
  .navbar-year-trigger {
    background: transparent;
    border-color: #3a3a3a;
  }

  .navbar-year-text {
    color: #6f9bff;
  }
}
</style>
