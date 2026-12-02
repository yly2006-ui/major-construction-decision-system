import { createApp } from 'vue'

import Cookies from 'js-cookie'

import ElementPlus from 'element-plus'
import { ElMessage } from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import locale from 'element-plus/es/locale/lang/zh-cn'

import '@/assets/styles/index.scss' // global css

import App from './App'
import store from './store'
import router from './router'
import directive from './directive' // directive

// 注册指令
import plugins from './plugins' // plugins
import { download } from '@/utils/request'

// svg图标
import 'virtual:svg-icons-register'
import SvgIcon from '@/components/SvgIcon'
// 全局注册 Element Plus 图标（elementIcons 插件内部已全量注册，勿再在下方重复注册，
// 否则每个图标都会触发一次「has already been registered」告警；2026-09-23）
import elementIcons from '@/components/SvgIcon/svgicon'

import './permission' // permission control

import { useDict } from '@/utils/dict'
import { getConfigKey } from "@/api/system/config"
import { parseTime, resetForm, addDateRange, handleTree, selectDictLabel, selectDictLabels } from '@/utils/ruoyi'
import { seqIndex } from '@/utils/tableIndex'

// 分页组件
import Pagination from '@/components/Pagination'
// 自定义表格工具组件
import RightToolbar from '@/components/RightToolbar'
// 富文本组件
import Editor from "@/components/Editor"
// 文件上传组件
import FileUpload from "@/components/FileUpload"
// 图片上传组件
import ImageUpload from "@/components/ImageUpload"
// 图片预览组件
import ImagePreview from "@/components/ImagePreview"
// 字典标签组件
import DictTag from '@/components/DictTag'

const app = createApp(App)

// ★ 2026-10-10：全局错误兜底。
//   此前没有 errorHandler，组件挂载/渲染阶段的异常只会在控制台留一条
//   不起眼的堆栈；配合 Vue 3.5 路由异步组件的已知问题，一次挂载异常就会
//   让目标页永久空白（详见 src/permission.js 顶部「路由级错误自愈」注释）。
//   这里做两件事：① 打上可检索的统一前缀，避免「有报错但没人看懂」；
//   ② 给用户一句能听懂的提示。自动恢复不在这里做 —— 导航类的由
//   router.onError 精准处理，其余错误不盲目刷新（防循环、防掩盖真 bug）。
let lastErrMsgAt = 0
app.config.errorHandler = (err, instance, info) => {
  const msg = String((err && err.message) || err || '')
  console.error(`[全局异常] ${info}:`, err)
  const now = Date.now()
  if (now - lastErrMsgAt > 3000) {
    lastErrMsgAt = now
    ElMessage.error('页面渲染出现异常，若内容异常请刷新重试；已记录日志便于排查')
  }
}

// 全局方法挂载
app.config.globalProperties.useDict = useDict
app.config.globalProperties.download = download
app.config.globalProperties.parseTime = parseTime
app.config.globalProperties.resetForm = resetForm
app.config.globalProperties.handleTree = handleTree
app.config.globalProperties.addDateRange = addDateRange
app.config.globalProperties.getConfigKey = getConfigKey
app.config.globalProperties.selectDictLabel = selectDictLabel
app.config.globalProperties.selectDictLabels = selectDictLabels
// ★ 2026-11-03：列表「序号」统一口径 —— 模板里 `:index="seqIndex(queryParams)"`。
//   见 `src/utils/tableIndex.js` 顶部注释：不再展示内部主键，跨页连续编号。
app.config.globalProperties.seqIndex = seqIndex

// 全局组件挂载
app.component('DictTag', DictTag)
app.component('Pagination', Pagination)
app.component('FileUpload', FileUpload)
app.component('ImageUpload', ImageUpload)
app.component('ImagePreview', ImagePreview)
app.component('RightToolbar', RightToolbar)
app.component('Editor', Editor)

app.use(router)
app.use(store)
app.use(plugins)
app.use(elementIcons)
app.component('svg-icon', SvgIcon)

directive(app)

// 使用element-plus 并且设置全局的大小
app.use(ElementPlus, {
  locale: locale,
  // 支持 large、default、small
  size: Cookies.get('size') || 'default'
})

app.mount('#app')
