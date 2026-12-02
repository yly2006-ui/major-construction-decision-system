<template>
  <div class="login">
    <div class="login-card">
      <!-- 品牌区：图标 + 主标题（沿用 RuoYi 的 VITE_APP_TITLE）+ 副标题 -->
      <div class="brand">
        <div class="brand-logo">
          <svg viewBox="0 0 128 128" width="22" height="22" aria-hidden="true">
            <path d="M0 54.857h36.571V128H0V54.857zM91.429 27.43H128V128H91.429V27.429zM45.714 0h36.572v128H45.714V0z" fill="#fff" />
          </svg>
        </div>
        <h3 class="brand-title">{{ title }}</h3>
        <p class="brand-sub">专业建设 · 年度评审 · 决策支持</p>
      </div>

      <el-form
        ref="loginRef"
        :model="loginForm"
        :rules="loginRules"
        class="login-form"
        size="large"
        label-position="top"
        hide-required-asterisk
      >
        <el-form-item label="账号" prop="username">
          <el-input
            v-model="loginForm.username"
            type="text"
            auto-complete="off"
            placeholder="请输入账号"
          >
            <template #prefix><svg-icon icon-class="user" class="input-icon" /></template>
          </el-input>
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="loginForm.password"
            type="password"
            show-password
            auto-complete="off"
            placeholder="请输入密码"
            @keyup.enter="handleLogin"
          >
            <template #prefix><svg-icon icon-class="password" class="input-icon" /></template>
          </el-input>
        </el-form-item>
        <el-form-item prop="code" v-if="captchaEnabled" label="验证码">
          <div class="code-row">
            <el-input
              v-model="loginForm.code"
              auto-complete="off"
              placeholder="请输入验证码"
              @keyup.enter="handleLogin"
            >
              <template #prefix><svg-icon icon-class="validCode" class="input-icon" /></template>
            </el-input>
            <div class="login-code">
              <img :src="codeUrl" @click="getCode" class="login-code-img" alt="验证码" />
            </div>
          </div>
        </el-form-item>

        <div class="login-options">
          <el-checkbox v-model="loginForm.rememberMe">记住我</el-checkbox>
          <a class="link-forgot" @click="handleForgot">忘记密码？</a>
        </div>

        <el-button class="login-btn" :loading="loading" @click.prevent="handleLogin">
          <span v-if="!loading">登 录</span>
          <span v-else>登 录 中...</span>
        </el-button>
        <div class="login-register" v-if="register">
          <router-link class="link-type" :to="'/register'">立即注册</router-link>
        </div>
      </el-form>

     

      <div class="login-footer">  </div>
    </div>
  </div>
</template>

<script setup>
import { getCodeImg } from "@/api/login"
import Cookies from "js-cookie"
import { encrypt, decrypt } from "@/utils/jsencrypt"
import useUserStore from '@/store/modules/user'

const title = import.meta.env.VITE_APP_TITLE
const userStore = useUserStore()
const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()

const loginForm = ref({
  username: "",
  password: "",
  rememberMe: false,
  code: "",
  uuid: ""
})

const loginRules = {
  username: [{ required: true, trigger: "blur", message: "请输入您的账号" }],
  password: [{ required: true, trigger: "blur", message: "请输入您的密码" }],
  code: [{ required: true, trigger: "change", message: "请输入验证码" }]
}

const codeUrl = ref("")
const loading = ref(false)
// 验证码开关
const captchaEnabled = ref(true)
// 注册开关
const register = ref(false)
const redirect = ref(undefined)

watch(route, (newRoute) => {
    redirect.value = newRoute.query && newRoute.query.redirect
}, { immediate: true })

function handleLogin() {
  proxy.$refs.loginRef.validate(valid => {
    if (valid) {
      loading.value = true
      // 勾选了需要记住密码设置在 cookie 中设置记住用户名和密码
      if (loginForm.value.rememberMe) {
        Cookies.set("username", loginForm.value.username, { expires: 30 })
        Cookies.set("password", encrypt(loginForm.value.password), { expires: 30 })
        Cookies.set("rememberMe", loginForm.value.rememberMe, { expires: 30 })
      } else {
        // 否则移除
        Cookies.remove("username")
        Cookies.remove("password")
        Cookies.remove("rememberMe")
      }
      // 调用action的登录方法
      userStore.login(loginForm.value).then(() => {
        const query = route.query
        const otherQueryParams = Object.keys(query).reduce((acc, cur) => {
          if (cur !== "redirect") {
            acc[cur] = query[cur]
          }
          return acc
        }, {})
        router.push({ path: redirect.value || "/", query: otherQueryParams })
      }).catch(() => {
        loading.value = false
        // 重新获取验证码
        if (captchaEnabled.value) {
          getCode()
        }
      })
    }
  })
}

function getCode() {
  getCodeImg().then(res => {
    captchaEnabled.value = res.captchaEnabled === undefined ? true : res.captchaEnabled
    if (captchaEnabled.value) {
      codeUrl.value = "data:image/gif;base64," + res.img
      loginForm.value.uuid = res.uuid
    }
  })
}

function getCookie() {
  const username = Cookies.get("username")
  const password = Cookies.get("password")
  const rememberMe = Cookies.get("rememberMe")
  loginForm.value = {
    username: username === undefined ? loginForm.value.username : username,
    password: password === undefined ? loginForm.value.password : decrypt(password),
    rememberMe: rememberMe === undefined ? false : Boolean(rememberMe)
  }
}

getCode()
getCookie()
</script>

<style lang='scss' scoped>
$login-primary: #0a57f0;
$login-text: #1f2937;
$login-text-sub: #6b7280;
$login-muted: #9ca3af;
$login-border: #e5e7eb;

.login {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100%;
  padding: 24px;
  box-sizing: border-box;
  overflow-y: auto;
  // 背景：白 → 浅蓝的垂直渐变，底部叠三团柔光（中蓝 / 左绿 / 右紫）
  background:
    radial-gradient(1100px 380px at 50% 112%, rgba(10, 87, 240, 0.18), rgba(10, 87, 240, 0) 72%),
    radial-gradient(820px 300px at 8% 108%, rgba(0, 180, 42, 0.12), rgba(0, 180, 42, 0) 72%),
    radial-gradient(820px 300px at 92% 108%, rgba(114, 46, 209, 0.10), rgba(114, 46, 209, 0) 72%),
    linear-gradient(180deg, #ffffff 0%, #f9fbff 42%, #e9f1fe 100%);
  background-attachment: fixed;
}

.login-card {
  width: 400px;
  max-width: 100%;
  padding: 32px 32px 20px;
  box-sizing: border-box;
  background: #ffffff;
  border: 1px solid #eaeff7;
  border-radius: 16px;
  box-shadow: 0 16px 48px rgba(15, 23, 42, 0.08), 0 2px 8px rgba(15, 23, 42, 0.04);
}

/* ============ 品牌区 ============ */
.brand {
  text-align: center;
  margin-bottom: 24px;
}
.brand-logo {
  width: 42px;
  height: 42px;
  margin: 0 auto 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: linear-gradient(135deg, #3b7bf5 0%, $login-primary 100%);
  box-shadow: 0 6px 16px rgba(10, 87, 240, 0.28);
}
.brand-title {
  margin: 0 0 6px;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 0.3px;
  color: $login-text;
  // 标题来自 VITE_APP_TITLE，长度不可控 —— 防超长文本撑破卡片
  overflow-wrap: anywhere;
}
.brand-sub {
  margin: 0;
  font-size: 12px;
  letter-spacing: 0.5px;
  color: $login-text-sub;
}

/* ============ 表单 ============ */
.login-form {
  :deep(.el-form-item) {
    margin-bottom: 16px;
  }
  // label 置于输入框上方（全局 `label{font-weight:700}` 需覆盖）
  :deep(.el-form-item__label) {
    padding: 0 0 6px;
    font-size: 13px;
    font-weight: 500;
    line-height: 1.4;
    color: $login-text;
  }
  :deep(.el-input__wrapper) {
    border-radius: 8px;
    padding: 1px 12px;
    box-shadow: 0 0 0 1px $login-border inset;
    &:hover {
      box-shadow: 0 0 0 1px #c7d7f2 inset;
    }
    &.is-focus {
      box-shadow: 0 0 0 1px $login-primary inset;
    }
  }
  :deep(.el-input__inner) {
    height: 40px;
  }
  .input-icon {
    width: 14px;
    height: 14px;
    color: $login-muted;
  }
}

.code-row {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  .el-input {
    flex: 1;
  }
}
.login-code {
  flex: 0 0 auto;
  height: 40px;
  img {
    display: block;
    height: 40px;
    border-radius: 8px;
    cursor: pointer;
  }
}
.login-code-img {
  height: 40px;
}

.login-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18px;
  :deep(.el-checkbox__label) {
    font-size: 13px;
    color: $login-text;
  }
}
.link-forgot {
  font-size: 13px;
  color: $login-primary;
  cursor: pointer;
  user-select: none;
  &:hover {
    text-decoration: underline;
  }
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 4px;
  border: none;
  border-radius: 8px;
  color: #fff;
  background: $login-primary;
  box-shadow: 0 6px 16px rgba(10, 87, 240, 0.24);
  &:hover,
  &:focus {
    color: #fff;
    background: #0a4bd6;
  }
  &.is-loading {
    letter-spacing: 1px;
  }
}
.login-register {
  margin-top: 10px;
  text-align: right;
  font-size: 13px;
}


/* ============ 页脚 ============ */
.login-footer {
  margin-top: 18px;
  text-align: center;
  font-size: 12px;
  color: $login-muted;
}

/* ============ 暗色主题 ============ */
html.dark .login {
  background:
    radial-gradient(1100px 380px at 50% 112%, rgba(10, 87, 240, 0.30), rgba(10, 87, 240, 0) 72%),
    linear-gradient(180deg, #101215 0%, #141822 42%, #0f1626 100%);
}
html.dark .login-card {
  background: #1d1e1f;
  border-color: #333639;
  box-shadow: 0 16px 48px rgba(0, 0, 0, 0.5);
}
html.dark .brand-title {
  color: #e5eaf3;
}
html.dark .login-form :deep(.el-form-item__label),
html.dark .login-options :deep(.el-checkbox__label) {
  color: #e5eaf3;
}
html.dark .login-form :deep(.el-input__wrapper) {
  box-shadow: 0 0 0 1px #434343 inset;
}
html.dark .demo-box {
  background: #262727;
  border-color: #333639;
  .demo-user {
    color: #e5eaf3;
  }
  .demo-item:hover {
    background: #303133;
  }
}
</style>
