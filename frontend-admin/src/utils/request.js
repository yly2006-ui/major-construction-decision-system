import axios from 'axios'
import { ElNotification , ElMessageBox, ElMessage, ElLoading } from 'element-plus'
import { getToken } from '@/utils/auth'
import errorCode from '@/utils/errorCode'
import { tansParams, blobValidate } from '@/utils/ruoyi'
import { getScopedYearId, needInjectYearId } from '@/utils/yearScope'
import cache from '@/plugins/cache'
import { saveAs } from 'file-saver'
import useUserStore from '@/store/modules/user'
// ★ 2026-10-07：401 重登改用路由跳转（原先 location.href 硬切 URL）。
//   request.js 是**模块级**被引入的，此处只引用 router 实例、不在模块顶层调 useRouter()，
//   不会触发「在 setup 之外调用」的问题；router 实例在 src/router/index.js 里已创建。
import router from '@/router'

let downloadLoadingInstance
// 是否显示重新登录
export let isRelogin = { show: false }

/**
 * 判断本次请求是否要求「静默」：
 * 业务页面在接口尚未就绪时会把失败交给降级逻辑处理，不希望弹出全局错误提示。
 * 用法：request({ url, method: 'get', headers: { silent: true } })
 */
function isSilent(config) {
  const headers = config && config.headers
  if (!headers) return false
  const value = typeof headers.get === 'function' ? headers.get('silent') : headers.silent
  return value === true || value === 'true'
}

/**
 * 构造带「后端业务码」的 Error。
 *
 * ★ 2026-10-05 新增：原先一律 `new Error(msg)`，把响应体里的 code 丢了，调用方
 *   想区分「403 无权限 / 500 服务端错误 / 601 警告」只能去匹配中文文案（脆弱且随文案漂移）。
 *   现在把业务码挂到 `error.code`（403/500/601…），调用方按码分支即可。
 * ⚠ 纯增益：reject 时机、全局提示行为、原有 message 都不变；不传 code 时行为同旧版。
 *
 * @param {string} msg 展示用文案（已由拦截器按 errorCode 归一）
 * @param {number} [code] 响应体里的业务状态码
 * @returns {Error} 挂有 code 的 Error
 */
function bizError(msg, code) {
  const err = new Error(msg)
  if (code !== undefined && code !== null) err.code = code
  return err
}

axios.defaults.headers['Content-Type'] = 'application/json;charset=utf-8'
// 创建axios实例
const service = axios.create({
  // axios中请求配置有baseURL选项，表示请求URL公共部分
  baseURL: import.meta.env.VITE_APP_BASE_API,
  // 超时
  // ★ 2026-10-05：10s → 30s。原值对远程库（生产库 ms_stu_pro409 跨网）偏紧，
  //   三张清单这类聚合查询经常在 10s 边界上超时 → 落 catch → 页面降级误报「无权限」。
  //   ⚠ 这是**全局**值，放宽会一并拖长真正失败请求的等待；单接口若有更严需求，
  //     在该接口的 request 调用里单独传 `timeout` 覆盖（axios 支持 per-request 覆盖）。
  timeout: 30000
})

// request拦截器
service.interceptors.request.use(config => {
  // 是否需要设置 token
  const isToken = (config.headers || {}).isToken === false
  // 是否需要防止数据重复提交
  const isRepeatSubmit = (config.headers || {}).repeatSubmit === false
  // 间隔时间(ms)，小于此时间视为重复提交
  const interval = (config.headers || {}).interval || 1000
  if (getToken() && !isToken) {
    config.headers['Authorization'] = 'Bearer ' + getToken() // 让每个请求携带自定义token 请根据实际情况自行修改
  }
  // 学年作用域：接口层声明 `yearScope: true` 时，自动带上顶部学年切换器选中的学年
  // - 调用方已传具体 yearId → 用调用方的（页面级筛选优先）
  // - 调用方显式传 `yearId: null` → 视为「全部学年」，不注入（null 也不会被拼进 URL）
  // - 选中学年为 null（未加载完 / 角色无学年接口权限）→ 不注入，后端按 is_current
  // ★ 必须放在「get 参数拼进 URL」之前：下面那段会把 params 清空并写进 config.url，
  //   放它后面注入将永远不会被拼进请求。
  if (config.yearScope === true && config.method === 'get') {
    const scopedYearId = getScopedYearId()
    if (scopedYearId != null) {
      const scopedParams = { ...(config.params || {}) }
      if (needInjectYearId(scopedParams)) {
        scopedParams.yearId = scopedYearId
        config.params = scopedParams
      }
    }
  }
  // FormData 上传兜底：上面第 27 行设的全局默认头是 application/json，
  // 而 axios 1.x 的 transformRequest 见到「FormData + JSON 头」会把 FormData 直接
  // 序列化成 JSON 字符串（文件字段丢成 {}），请求体不再是 multipart，
  // 后端 consumes=multipart/form-data 的接口就报 415。
  // 凡 data 是 FormData，内容类型必然是 multipart —— 强制纠正，避免各上传接口漏写头。
  // （浏览器环境下 axios 会把该头清空交给浏览器补 boundary，见 helpers/resolveConfig.js）
  if (typeof FormData !== 'undefined' && config.data instanceof FormData) {
    config.headers['Content-Type'] = 'multipart/form-data'
  }
  // get请求映射params参数
  if (config.method === 'get' && config.params) {
    let url = config.url + '?' + tansParams(config.params)
    url = url.slice(0, -1)
    config.params = {}
    config.url = url
  }
  if (!isRepeatSubmit && (config.method === 'post' || config.method === 'put')) {
    const requestObj = {
      url: config.url,
      data: typeof config.data === 'object' ? JSON.stringify(config.data) : config.data,
      time: new Date().getTime()
    }
    const requestSize = Object.keys(JSON.stringify(requestObj)).length // 请求数据大小
    const limitSize = 5 * 1024 * 1024 // 限制存放数据5M
    if (requestSize >= limitSize) {
      console.warn(`[${config.url}]: ` + '请求数据大小超出允许的5M限制，无法进行防重复提交验证。')
      return config
    }
    const sessionObj = cache.session.getJSON('sessionObj')
    if (sessionObj === undefined || sessionObj === null || sessionObj === '') {
      cache.session.setJSON('sessionObj', requestObj)
    } else {
      const s_url = sessionObj.url                // 请求地址
      const s_data = sessionObj.data              // 请求数据
      const s_time = sessionObj.time              // 请求时间
      if (s_data === requestObj.data && requestObj.time - s_time < interval && s_url === requestObj.url) {
        const message = '数据正在处理，请勿重复提交'
        console.warn(`[${s_url}]: ` + message)
        return Promise.reject(new Error(message))
      } else {
        cache.session.setJSON('sessionObj', requestObj)
      }
    }
  }
  return config
}, error => {
    console.log(error)
    Promise.reject(error)
})

// 响应拦截器
service.interceptors.response.use(res => {
    // 未设置状态码则默认成功状态
    const code = res.data.code || 200
    // 获取错误信息
    const msg = errorCode[code] || res.data.msg || errorCode['default']
    // 静默请求：不弹出全局提示，由调用方自行处理
    const silent = isSilent(res.config)
    // 二进制数据则直接返回
    if (res.request.responseType ===  'blob' || res.request.responseType ===  'arraybuffer') {
      return res.data
    }
    if (code === 401) {
      if (!isRelogin.show) {
        isRelogin.show = true
        ElMessageBox.confirm('登录状态已过期，您可以继续留在该页面，或者重新登录', '系统提示', { confirmButtonText: '重新登录', cancelButtonText: '取消', type: 'warning' }).then(() => {
          isRelogin.show = false
          useUserStore().logOut().then(() => {
            // ★ 2026-10-07：原为 `location.href = '/dashboard'`（整页重载 + 落错页面）。
            //   两条问题：
            //   ① 硬切 URL 会把 SPA 整个卸载重建（pinia / 已加载的 chunk 全丢），
            //      而这里的状态清理 logOut() 已经做完了，没必要再来一次冷启动；
            //   ② **落点应该是登录页**：会话已过期，跳 /dashboard 只会被路由守卫
            //      再弹回 /login（多绕一跳、白屏一闪）。直接去 /login 更短更准。
            //   ③ 换 hash 模式后硬编码 '/dashboard' 会和 base 拼错（见 router/index.js 注释）。
            //   改成路由跳转，路径由 router 自己拼，与 history / hash 模式都无关。
            router.replace('/login')
          })
      }).catch(() => {
        isRelogin.show = false
      })
    }
      return Promise.reject('无效的会话，或者会话已过期，请重新登录。')
    } else if (code === 500) {
      if (!silent) ElMessage({ message: msg, type: 'error' })
      return Promise.reject(bizError(msg, code))
    } else if (code === 601) {
      if (!silent) ElMessage({ message: msg, type: 'warning' })
      return Promise.reject(bizError(msg, code))
    } else if (code !== 200) {
      if (!silent) ElNotification.error({ title: msg })
      // 若依把 403（AccessDenied）放在 HTTP 200 的响应体里返回，
      // 所以「无权限」在本分支才判得出来 —— 把码带出去给页面分流降级文案
      return Promise.reject(bizError(msg, code))
    } else {
      return  Promise.resolve(res.data)
    }
  },
  error => {
    console.log('err' + error)
    let { message } = error
    if (message == "Network Error") {
      message = "后端接口连接异常"
    } else if (message.includes("timeout")) {
      message = "系统接口请求超时"
    } else if (message.includes("Request failed with status code")) {
      message = "系统接口" + message.slice(-3) + "异常"
    }
    if (!isSilent(error.config)) {
      ElMessage({ message: message, type: 'error', duration: 5 * 1000 })
    }
    return Promise.reject(error)
  }
)

// 通用下载方法
export function download(url, params, filename, config) {
  downloadLoadingInstance = ElLoading.service({ text: "正在下载数据，请稍候", background: "rgba(0, 0, 0, 0.7)", })
  return service.post(url, params, {
    transformRequest: [(params) => { return tansParams(params) }],
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    responseType: 'blob',
    ...config
  }).then(async (data) => {
    const isBlob = blobValidate(data)
    if (isBlob) {
      const blob = new Blob([data])
      saveAs(blob, filename)
    } else {
      const resText = await data.text()
      const rspObj = JSON.parse(resText)
      const errMsg = errorCode[rspObj.code] || rspObj.msg || errorCode['default']
      ElMessage.error(errMsg)
    }
    downloadLoadingInstance.close()
  }).catch((r) => {
    console.error(r)
    ElMessage.error('下载文件出现错误，请联系管理员！')
    downloadLoadingInstance.close()
  })
}

export default service
