<template>
  <el-breadcrumb class="app-breadcrumb" separator="/">
    123
    <transition-group name="breadcrumb">
      <el-breadcrumb-item v-for="(item, index) in levelList" :key="item.path">
        <span v-if="item.redirect === 'noRedirect' || index == levelList.length - 1" class="no-redirect">{{ item.meta.title }}</span>
        <a v-else @click.prevent="handleLink(item)">{{ item.meta.title }}</a>
      </el-breadcrumb-item>
    </transition-group>
  </el-breadcrumb>
</template>

<script setup>
import usePermissionStore from '@/store/modules/permission'
import useUserStore from '@/store/modules/user'
import { landingInfoForRole } from '@/utils/roleMenu'

const route = useRoute()
const router = useRouter()
const permissionStore = usePermissionStore()
const userStore = useUserStore()
const levelList = ref([])

/**
 * ★ 2026-10-08：面包屑的**根节点**不再写死「决策驾驶舱」。
 *
 * 【问题】原实现（RuoYi 默认）在所有非驾驶舱页面的面包屑前面强行插一个
 *   `{ path: '/dashboard', title: '决策驾驶舱' }`。对**专业负责人 / 学院管理员**
 *   这个根节点是假的 —— 驾驶舱不在他们的菜单里、他们也没有 `sztb:dashboard:query`，
 *   可这个"决策驾驶舱"既是可点击链接（点了会被送到别人的工作台），
 *   又会让 404 / 建设中这类页面看起来"属于驾驶舱"。
 *
 * 【口径】与 404 页、占位页、「登录后落哪」共用同一数据源
 *   （`roleMenu#landingInfoForRole`）：学院管理员 → 专业台账、专业负责人 → 专业填报、
 *   教务处 → 批次管理、校领导 → 决策驾驶舱（他自己的落点就是驾驶舱，行为不变）。
 */
const home = computed(() => landingInfoForRole(userStore.roles))

function getBreadcrumb() {
  // only show routes with meta.title
  let matched = []
  const pathNum = findPathNum(route.path)
  // multi-level menu
  if (pathNum > 2) {
    const reg = /\/\w+/gi
    const pathList = route.path.match(reg).map((item, index) => {
      if (index !== 0) item = item.slice(1)
      return item
    })
    getMatched(pathList, permissionStore.defaultRoutes, matched)
  } else {
    matched = route.matched.filter((item) => item.meta && item.meta.title)
  }
  // 判断是否为首页：根节点用**本角色的落地页**（见 script 里 home 的注释）
  if (!isHome(matched[0])) {
    matched = [{ path: home.value.path, meta: { title: home.value.label } }].concat(matched)
  }
  levelList.value = matched.filter(item => item.meta && item.meta.title && item.meta.breadcrumb !== false)
}
function findPathNum(str, char = "/") {
  let index = str.indexOf(char)
  let num = 0
  while (index !== -1) {
    num++
    index = str.indexOf(char, index + 1)
  }
  return num
}
function getMatched(pathList, routeList, matched) {
  let data = routeList.find(item => item.path == pathList[0] || (item.name += '').toLowerCase() == pathList[0])
  if (data) {
    matched.push(data)
    if (data.children && pathList.length) {
      pathList.shift()
      getMatched(pathList, data.children, matched)
    }
  }
}
/**
 * 判据：当前页是否**已经是**该角色的落地页（是则不再叠一层根节点）。
 *   · 校领导的落地页就是驾驶舱 → 命中 `path` 分支，不会出现「决策驾驶舱 / 决策驾驶舱」；
 *   · 无 meta.title 的页面（404 / 建设中）matched[0] 为空 → 一律补根节点，
 *     文案即该角色的落地页名（专业负责人看到的是「专业填报」，不再是「决策驾驶舱」）。
 */
function isHome(route) {
  if (!route) return false
  const path = route.path || ''
  if (path && path === home.value.path) return true
  // 兼容旧判据：路由 name 为 Dashboard 也算首页
  const name = route.name
  return Boolean(name) && String(name).trim() === 'Dashboard'
}
function handleLink(item) {
  const { redirect, path } = item
  if (redirect) {
    router.push(redirect)
    return
  }
  router.push(path)
}

watchEffect(() => {
  // if you go to the redirect page, do not update the breadcrumbs
  if (route.path.startsWith('/redirect/')) {
    return
  }
  getBreadcrumb()
})
getBreadcrumb()
</script>

<style lang='scss' scoped>
.app-breadcrumb.el-breadcrumb {
  display: inline-block;
  font-size: 14px;
  line-height: 50px;

  .no-redirect {
    color: #97a8be;
    cursor: text;
  }
}
</style>