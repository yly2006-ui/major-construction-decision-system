<template>
  <div class="navbar" :class="'nav' + settingsStore.navType">
    <hamburger id="hamburger-container" :is-active="appStore.sidebar.opened" class="hamburger-container" @toggleClick="toggleSideBar" />
    <breadcrumb v-if="settingsStore.navType == 1" id="breadcrumb-container" class="breadcrumb-container" />
    <top-nav v-if="settingsStore.navType == 2" id="topmenu-container" class="topmenu-container" />
    <!-- 学年切换器：navType=3（默认）时挨着 logo 展示（见下方 template）；
         其余导航模式下放这里 —— 它影响全站数据页，不能只在某一种布局里才看得到。 -->
    <year-select v-if="settingsStore.navType != 3" class="navbar-year-select-wrap" />
    <template v-if="settingsStore.navType == 3">
      <!-- ★ 2026-10-08：Logo 与学年选择器**固定在左侧不滚动**，只有菜单段可横向滚。
           顶栏最小需要宽度 ≈ 1748px（Logo 200 + 学年 174 + 菜单 1256），
           1366 视口下菜单那 1256px 放不下 —— 原来三段都是 .navbar 直接子元素，
           父级 `.navbar { height:50px; overflow:hidden }` 把超出部分**无声裁掉**
           （降级成「顶栏塌掉、标题被切」而不是出滚动条）。
           现在：Logo / 学年仍是 .navbar 直接子元素（flex-shrink:0，恒定可见），
           菜单段 .topbar-container 自己承担 overflow-x: auto。
           ⚠ 不要把 Logo / 学年也包进来一起滚 —— 那是「整个顶栏都在滚」的错手感，
             标识和学年切换器必须始终可见。 -->
      <logo v-show="settingsStore.sidebarLogo" :collapse="false"></logo>
      <year-select class="navbar-year-select-wrap" />
      <top-bar id="topbar-container" class="topbar-container" />
    </template>

    <div class="right-menu">
      <!-- 说明：为还原设计稿，右上角仅保留「用户信息」，如需恢复工具入口可解除下方注释 -->
      <template v-if="false && appStore.device !== 'mobile'">
        <header-search id="header-search" class="right-menu-item" />

        <el-tooltip content="源码地址" effect="dark" placement="bottom">
          <ruo-yi-git id="ruoyi-git" class="right-menu-item hover-effect" />
        </el-tooltip>

        <el-tooltip content="文档地址" effect="dark" placement="bottom">
          <ruo-yi-doc id="ruoyi-doc" class="right-menu-item hover-effect" />
        </el-tooltip>

        <screenfull id="screenfull" class="right-menu-item hover-effect" />

        <el-tooltip content="主题模式" effect="dark" placement="bottom">
          <div class="right-menu-item hover-effect theme-switch-wrapper" @click="toggleTheme">
            <svg-icon v-if="settingsStore.isDark" icon-class="sunny" />
            <svg-icon v-if="!settingsStore.isDark" icon-class="moon" />
          </div>
        </el-tooltip>

        <el-tooltip content="布局大小" effect="dark" placement="bottom">
          <size-select id="size-select" class="right-menu-item hover-effect" />
        </el-tooltip>

        <el-tooltip content="消息通知" effect="dark" placement="bottom">
          <header-notice id="header-notice" class="right-menu-item hover-effect" />
        </el-tooltip>
      </template>

      <el-dropdown @command="handleCommand" class="avatar-container right-menu-item hover-effect" trigger="hover">
        <div class="avatar-wrapper">
          <span class="user-avatar-circle">
            <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
              <path d="M12 12.2a4.1 4.1 0 1 0 0-8.2 4.1 4.1 0 0 0 0 8.2Zm0 1.8c-3.6 0-6.6 2-6.6 4.4 0 .6.5 1 1.1 1h11c.6 0 1.1-.4 1.1-1 0-2.4-3-4.4-6.6-4.4Z" />
            </svg>
          </span>
          <span class="user-meta">
            <span class="user-nickname">{{ userName }}</span>
            <span v-if="userRole" class="user-role">{{ userRole }}</span>
          </span>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <router-link to="/user/profile">
              <el-dropdown-item>个人中心</el-dropdown-item>
            </router-link>
            <el-dropdown-item command="setLayout" v-if="settingsStore.showSettings">
                <span>布局设置</span>
            </el-dropdown-item>
            <el-dropdown-item command="lockScreen">
                <span>锁定屏幕</span>
            </el-dropdown-item>
            <el-dropdown-item divided command="logout">
              <span>退出登录</span>
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup>
import { ElMessageBox } from 'element-plus'
import Breadcrumb from '@/components/Breadcrumb'
import TopNav from './TopNav'
import TopBar from './TopBar'
import Logo from './Sidebar/Logo'
import YearSelect from './YearSelect'
import Hamburger from '@/components/Hamburger'
import Screenfull from '@/components/Screenfull'
import SizeSelect from '@/components/SizeSelect'
import HeaderSearch from '@/components/HeaderSearch'
import RuoYiGit from '@/components/RuoYi/Git'
import RuoYiDoc from '@/components/RuoYi/Doc'
import useAppStore from '@/store/modules/app'
import useUserStore from '@/store/modules/user'
import useLockStore from '@/store/modules/lock'
import useSettingsStore from '@/store/modules/settings'
import { displayRoleLabel } from '@/utils/roleMenu'
import HeaderNotice from './HeaderNotice'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()
const lockStore = useLockStore()
const settingsStore = useSettingsStore()

// 顶部右侧用户信息（昵称 + 角色名）
const userName = computed(() => userStore.nickName || '教务处处长')
/**
 * 角色名：若依登录态下发的 roles 是 roleKey 数组（如 ["school_leader"]），
 * 直接渲染会变成 ["school_leader"] 这样的原始 JSON。
 * 统一走 roleMenu 的映射表翻成中文（school_leader → 校领导），
 * 映射表未覆盖的 roleKey 回落原样显示；无可用角色时返回空，该行不渲染。
 */
const userRole = computed(() => displayRoleLabel(userStore.roles))

function toggleSideBar() {
  appStore.toggleSideBar()
}

function handleCommand(command) {
  switch (command) {
    case "setLayout":
      setLayout()
      break
    case "lockScreen":
      lockScreen()
      break
    case "logout":
      logout()
      break
    default:
      break
  }
}

function logout() {
  ElMessageBox.confirm('确定注销并退出系统吗？', '提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(() => {
    userStore.logOut().then(() => {
      // ★ 2026-10-07：原为 `location.href = '/dashboard'`（切 URL，整页重载）。
      //   三个问题：
      //   ① 硬切 URL ⇒ SPA 冷启动，pinia / 已加载 chunk 全部丢弃；
      //   ② 退出后落点是 **登录页** 而不是驾驶舱 —— 跳 /dashboard 只会被路由守卫
      //      （permission.js 的「无 token」分支）再弹回 /login，多绕一跳、还可能白屏一闪；
      //      而且这一步正好会命中守卫里那段针对「退出→登录」的角色落地页判据
      //      （backFromLogin / enteredFromRoot），是历史 bug 的高发区，没必要去踩；
      //   ③ 换 hash 模式后 '/dashboard' 这条硬编码路径不再与 base 直接拼接（见
      //      router/index.js 的注释），写死会漏掉 base。
      //   改用路由跳转：路径交给 router 拼，history / hash 两种模式都正确。
      router.replace('/login')
    })
  }).catch(() => { })
}

const emits = defineEmits(['setLayout'])
function setLayout() {
  emits('setLayout')
}

function lockScreen() {
  const currentPath = route.fullPath
  lockStore.lockScreen(currentPath)
  router.push('/lock')
}

async function toggleTheme(event) {
  const x = event?.clientX || window.innerWidth / 2
  const y = event?.clientY || window.innerHeight / 2
  const wasDark = settingsStore.isDark

  const isReducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches
  const isSupported = document.startViewTransition && !isReducedMotion

  if (!isSupported) {
    settingsStore.toggleTheme()
    return
  }

  try {
    const transition = document.startViewTransition(async () => {
      await new Promise((resolve) => setTimeout(resolve, 10))
      settingsStore.toggleTheme()
      await nextTick()
    })
    await transition.ready

    const endRadius = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y))
    const clipPath = [`circle(0px at ${x}px ${y}px)`, `circle(${endRadius}px at ${x}px ${y}px)`]
    document.documentElement.animate(
      {
        clipPath: !wasDark ? [...clipPath].reverse() : clipPath
      }, {
        duration: 650,
        easing: "cubic-bezier(0.4, 0, 0.2, 1)",
        fill: "forwards",
        pseudoElement: !wasDark ? "::view-transition-old(root)" : "::view-transition-new(root)"
      }
    )
    await transition.finished
  } catch (error) {
    console.warn("View transition failed, falling back to immediate toggle:", error)
    settingsStore.toggleTheme()
  }
}
</script>

<style lang='scss' scoped>
.navbar.nav3 {
  .hamburger-container {
    display: none !important;
  }
}

.navbar {
  height: 50px;
  overflow: hidden;
  position: relative;
  background: var(--navbar-bg);
  border-bottom: 1px solid var(--mju-border, #e5e7eb);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  display: flex;
  align-items: center;
  // padding: 0 8px;
  box-sizing: border-box;

  .hamburger-container {
    line-height: 46px;
    height: 100%;
    cursor: pointer;
    transition: background 0.3s;
    -webkit-tap-highlight-color: transparent;
    display: flex;
    align-items: center;
    flex-shrink: 0;
    margin-right: 8px;

    &:hover {
      background: rgba(0, 0, 0, 0.025);
    }
  }

  .breadcrumb-container {
    flex-shrink: 0;
  }

  .navbar-year-select-wrap {
    margin-left: 18px;
    margin-right: 6px;
    /* ★ 学年选择器必须恒定可见：不许被菜单挤压缩窄（与 Logo 同口径） */
    flex-shrink: 0;
  }

  .topmenu-container {
    position: absolute;
    left: 50px;
  }

  /* 顶栏里**唯一**可横向滚的区域：菜单段（从「系统管理」到最后一项）。
     Logo / 学年 / 右侧用户区都在本元素之外，恒定可见、不跟着滚。 */
  .topbar-container {
    /* flex:1 + min-width:0 → 占满剩余宽度，内部溢出才滚动。
       不能写 flex:0 0 auto（那会让菜单撑成内容宽、把顶栏整体挤爆）。 */
    flex: 1;
    min-width: 0;
    display: flex;
    align-items: center;
    overflow-x: auto;
    overflow-y: hidden;
    height: 50px;

    /* ★ 滚动条做「浮层式」：父级 .navbar 是 height:50px + overflow:hidden 的
       固定高盒子，若滚动条占据 6px 布局空间（非 overlay），实际可视区只剩 44px，
       菜单 hover 胶囊 / 激活下划线会被滚动条挡住甚至裁掉。
       故配 padding-bottom + 负 margin 把它挪回 50px 盒子里。
       ⚠ 不要再加 `&::-webkit-scrollbar { display:none }` —— 那正是改动前
         「顶栏能滚但没有任何提示」的成因。 */
    scrollbar-width: thin;
    scrollbar-color: #c1c1c1 transparent;

    &::-webkit-scrollbar {
      height: 6px;
    }

    &::-webkit-scrollbar-track {
      background: transparent;
    }

    &::-webkit-scrollbar-thumb {
      background: #c1c1c1;
      border-radius: 3px;

      &:hover {
        background: #a8a8a8;
      }
    }

    padding-bottom: 6px;
    margin-bottom: -6px;
    margin-left: 8px;
  }

  .right-menu {
    height: 100%;
    line-height: 50px;
    display: flex;
    align-items: center;
    margin-left: auto;

    &:focus {
      outline: none;
    }

    .right-menu-item {
      display: inline-block;
      padding: 0 8px;
      height: 100%;
      font-size: 18px;
      color: #5a5e66;
      vertical-align: text-bottom;
      padding-right: 30px;

      &.hover-effect {
        cursor: pointer;
        transition: background 0.3s;

        &:hover {
          background: rgba(0, 0, 0, 0.025);
        }
      }

      &.theme-switch-wrapper {
        display: flex;
        align-items: center;

        svg {
          transition: transform 0.3s;
          
          &:hover {
            transform: scale(1.15);
          }
        }
      }
    }

    .avatar-container {
      margin-right: 0px;
      // padding-right: 0px;
      height: 100%;
      display: flex;
      align-items: center;

      .avatar-wrapper {
        display: flex;
        align-items: center;
        gap: 8px;
        padding: 0 4px;

        .user-avatar-circle {
          display: inline-flex;
          align-items: center;
          justify-content: center;
          width: 32px;
          height: 32px;
          border-radius: 50%;
          background: #22c55e;
          color: #ffffff;
          flex-shrink: 0;

          svg {
            width: 18px;
            height: 18px;
          }
        }

        .user-meta {
          display: flex;
          flex-direction: column;
          line-height: 1.25;

          .user-nickname {
            font-size: 13px;
            font-weight: 700;
            color: var(--navbar-text);
          }

          .user-role {
            font-size: 12px;
            color: #8a94a6;
          }
        }
      }
    }
  }
}
</style>
