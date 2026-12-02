# 前端开发规范（Vue 3）

> 适用范围：本仓库（专业建设「四图一表」前端管理端，基于 RuoYi-Vue3）。
>
> 本文档依据团队提供的《Vue 开发规范文档》编写，并**已按本项目实际技术栈与代码现状做适配修正**。凡与原始文档不一致处，一律以本文档为准，差异原因见[第五章](#五与原始参考文档的差异说明)。

---

## 零、项目技术栈与全局约定

### 0.1 技术栈

| 项 | 选型 |
|---|---|
| 基础框架 | RuoYi-Vue3 3.9.2 |
| Vue | 3.5.26 |
| UI 库 | Element Plus 2.13.1 |
| 状态管理 | Pinia 3.0.4 |
| 构建 | Vite 6.4.1 |
| 语言 | **JavaScript（不使用 TypeScript）** |
| 样式 | SCSS（sass-embedded） |

### 0.2 全局代码风格（硬性要求）

| 项 | 标准 |
|---|---|
| 缩进 | **2 个空格**，禁止使用 Tab |
| 分号 | **不写行尾分号** |
| 引号 | **单引号 `'`**（HTML 属性内部的双引号除外） |
| API 风格 | **`<script setup>` 组合式 API**，禁止使用选项式 API |
| 换行符 | LF |

> **注意**：仓库现存代码中，`src/views/system`、`src/views/monitor` 下有约 20 个页面使用了 3 空格缩进与双引号（历史遗留）。**新增和修改代码一律按上表执行**；改动这些存量文件时，若涉及大范围重排，请单独提交，避免与业务改动混在同一个 commit 里。

### 0.3 自动导入

项目已配置 `unplugin-auto-import`（见 `vite/plugins/auto-import.js`），以下内容**无需手写 import**：

- `vue`：`ref`、`reactive`、`computed`、`watch`、`onMounted`、`getCurrentInstance`、`toRefs` 等
- `vue-router`：`useRouter`、`useRoute`
- `pinia`：`defineStore`、`storeToRefs`
- 项目自定义：`useDict`（`@/utils/dict`）、`selectDictLabel`（`@/utils/ruoyi`）

```js
// 正确：直接使用
const list = ref([])
const { sys_normal_disable } = useDict('sys_normal_disable')

// 错误：多余的手写导入
import { ref } from 'vue'
```

### 0.4 组件名声明

项目使用 `unplugin-vue-setup-extend-plus`，组件名直接写在 `setup` 标签上：

```vue
<script setup name="Post">
```

---

## 一、命名规范

### 1.1 普通变量

- 命名方法：**小驼峰**，首单词小写，其余单词首字母大写，如 `myTeacher`
- 命名需贴合业务含义，见名知意
- 数组 / 复数变量末尾加 `s`，如 `friends`
- 作用域很小的临时变量可简写：`str`、`num`、`obj`、`arr`
- 循环变量简写：`i`、`j`、`n`、`m`

```js
let myTeacher = '我的老师'
let friends = []
let str = ''
for (let i = 0; i < list.length; i++) {}
```

### 1.2 常量

命名方法：**全大写 + 下划线分隔**。

```js
const MAX_LIMIT = 200
```

### 1.3 组件命名

- 文件 / 导入注册：**PascalCase 大驼峰**，由多个简洁单词组成（根组件 `App` 除外），如 `StudentDetail.vue`
- 模板中使用：**kebab-case 短横线分隔**，且标签必须闭合

```vue
<student-detail></student-detail>
```

### 1.4 方法命名

#### 4.1 统一规则

命名方法：**小驼峰**。方法按功能分三类，用前缀明确区分：

| 类别 | 前缀 | 使用场景 | 示例 |
|---|---|---|---|
| 页面交互事件 | `handle` | 点击、弹窗、开关、提交等用户操作 | `handleAdd`、`handleQuery` |
| 数据获取 | `get` | 获取列表、详情、单条数据 | `getList`、`getPost` |
| 工具 / 校验 | `check` / `format` / `calc` / `parse` | 数据校验、格式化、计算、解析 | `checkStudentValid`、`formatDate` |

**命名简化规则**：页面只涉及单一实体时，省略模块名，直接写 `handleAdd` / `handleDelete` / `handleUpdate`；涉及多实体时加模块名区分。

**页面交互事件**（统一 `handle` 开头）：

| 操作 | 命名 |
|---|---|
| 新增 | `handleAdd` |
| 修改 | `handleUpdate` |
| 删除 | `handleDelete` |
| 查询筛选 | `handleQuery` |
| 重置筛选 | `resetQuery` |
| 多选变化 | `handleSelectionChange` |
| 导出 | `handleExport` |
| 导入 | `handleImport` |
| 弹窗打开 / 关闭 | `handleOpenDialog` / `handleCloseDialog` |
| 状态切换 | `handleChangeStatus` |

**数据获取**（统一 `get` 开头）：

| 操作 | 命名 |
|---|---|
| 获取列表 | `getList` 或 `getPostList` |
| 获取详情 | `getDetail` 或 `getPostDetail` |
| 获取单条 | `getPost` |

**弹窗表单**：

| 操作 | 命名 |
|---|---|
| 提交表单 | `submitForm` |
| 重置表单 | `reset` |
| 取消 | `cancel` |

**工具 / 校验**（不以 `handle` 开头）：`checkXxx`、`formatXxx`、`calcXxx`、`parseXxx`。

> **本项目约定**：修改操作统一用 `handleUpdate`（**不是** `handleEdit`），提交用 `submitForm`（**不是** `handleSubmit`）。

#### 4.2 注释规范

- **函数 / 方法**：使用 `/** 说明 */` 单行块注释，写在函数上方
- **复杂逻辑**（含参数、多行分支）：使用 JSDoc 多行注释，说明 `@param`、`@return`
- **单行逻辑**：使用 `// 空格 注释内容`
- 注释与上方代码之间保留空行，与下方代码紧邻

```js
/** 查询岗位列表 */
function getList() {
  loading.value = true
  listPost(queryParams.value).then(response => {
    postList.value = response.rows
    total.value = response.total
    loading.value = false
  })
}

/**
 * 格式化日期
 * @param {String} dateStr 日期字符串
 * @return {String} 格式化后的日期
 */
function formatDate(dateStr) {
  return new Date(dateStr).toLocaleDateString()
}
```

#### 4.3 常用动词对照表

| 动词 | 释义 | 动词 | 释义 |
|---|---|---|---|
| get | 获取 | set | 设置 |
| add | 增加 | remove | 删除 |
| create | 创建 | destroy | 销毁 |
| start | 启动 | stop | 停止 |
| open | 打开 | close | 关闭 |
| load | 载入 | save | 保存 |
| import | 导入 | export | 导出 |
| view | 查看 | browse | 浏览 |
| edit / modify | 编辑 / 修改 | select | 选取 |
| copy | 复制 | paste | 粘贴 |
| insert | 插入 | delete | 删除 |
| clean | 清理 | clear | 清除 |
| sort | 排序 | search | 搜索 |
| increase | 增加 | decrease | 减少 |
| download | 下载 | upload | 上传 |
| submit | 提交 | reset | 重置 |

**通用要求**：方法名统一使用「动词 + 名词」，见名知意；参数小写命名；方法之间空一行；不写行尾注释。

### 1.5 页面命名及目录结构

- Vue 页面文件：**PascalCase 大驼峰**，以名词为主，如 `StudentDetail.vue`
- 目录划分：
  - 单页面模块：直接放在 `views` 目录，如 `index.vue`
  - 多页面模块：新建**小驼峰**文件夹分类存放

```
views
├─ studentManage/          # 业务模块文件夹：小驼峰
│  ├─ index.vue            # 列表主页
│  └─ detail.vue           # 详情页
└─ index/
   ├─ Home.vue
   ├─ NotFind.vue          # 404 页面
   └─ Empty.vue            # 空状态页
```

### 1.6 CSS 类名命名

命名方法：**kebab-case 短横线全小写**，格式为「功能 - 描述」，功能放前面。

```scss
/* 已勾选状态样式 */
.checked {}

/* 主要操作按钮 */
.btn-primary {}

/* 禁用状态按钮 */
.btn-invalid {}
```

### 1.7 后台列表页规范

#### 7.1 变量命名

**顶部筛选查询条件对象**：统一使用 `queryParams`，存放页面所有筛选字段。

**分页**：本项目采用**扁平化方案**，`pageNum`、`pageSize` 直接存进 `queryParams`（与若依保持一致），不再单独定义 `pagination` 对象。

```js
queryParams: {
  pageNum: 1,
  pageSize: 10,
  postCode: undefined,
  postName: undefined,
  status: undefined
}
```

**新增 / 编辑弹窗表单数据**：统一使用 `form`。

> 若页面存在多套表单，弹窗表单改用 `formData` 以增强区分度。**同一页面不要混用两种命名。**

**表单校验规则**：页面只有一套表单时直接命名 `rules`；存在多套表单（筛选 + 弹窗）时加业务前缀，如 `postRules`。

**表格数据源**：使用「业务名词 + List」，如 `postList`、`studentList`；通用临时表格可用 `tableData`。

**弹窗聚合状态**：本项目统一使用**扁平化**命名，不定义 `xxxDialog` 对象：

| 变量 | 说明 |
|---|---|
| `open` | 弹窗显示隐藏（Boolean） |
| `title` | 弹窗标题（String） |

**通用状态**：

| 变量 | 说明 |
|---|---|
| `loading` | 表格加载动画状态 |
| `showSearch` | 筛选区显示隐藏 |
| `ids` | 多选选中的主键数组 |
| `single` | 多选时「修改」按钮禁用状态 |
| `multiple` | 多选时「删除」按钮禁用状态 |
| `total` | 总记录数 |

#### 7.2 函数命名

| 用途 | 命名 |
|---|---|
| 获取表格接口数据 | `getList` |
| 列表查询 / 刷新 | `handleQuery` |
| 重置筛选条件 | `resetQuery` |
| 打开新增弹窗 | `handleAdd` |
| 打开编辑弹窗 | `handleUpdate(row)` |
| 删除数据 | `handleDelete(row)` |
| 多选变化 | `handleSelectionChange(selection)` |
| 弹窗表单提交 | `submitForm` |
| 表单重置 | `reset` |
| 取消 | `cancel` |
| 导出 | `handleExport` |

> 搜索、筛选切换、分页切换都复用 `handleQuery`，减少重复请求代码。点击重置、搜索按钮时重置页码为第 1 页；单纯切换分页不重置页码。

#### 7.3 Vue 页面模板结构顺序

所有列表页面的 DOM 区块按**固定顺序**书写：

1. 筛选搜索区域
2. 表格顶部工具栏（新增、批量操作按钮）
3. 表格主体
4. 分页组件
5. 新增 / 编辑弹窗

```vue
<!-- 筛选区 -->
<el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
  ...
</el-form>

<!-- 操作工具栏 -->
<el-row :gutter="10" class="mb8">
  ...
</el-row>

<!-- 表格 -->
<el-table v-loading="loading" :data="postList" @selection-change="handleSelectionChange">
  ...
</el-table>

<!-- 分页 -->
<pagination
  v-show="total > 0"
  :total="total"
  v-model:page="queryParams.pageNum"
  v-model:limit="queryParams.pageSize"
  @pagination="getList"
/>

<!-- 添加或修改岗位对话框 -->
<el-dialog :title="title" v-model="open" width="500px" append-to-body>
  ...
</el-dialog>
```

#### 7.4 Class 样式命名

延续 kebab-case。**本项目沿用若依的全局样式类，不另造一套**：

| Class | 用途 |
|---|---|
| `app-container` | 页面最外层容器（**必须**） |
| `mb8` | 工具栏行下边距 |
| `small-padding fixed-width` | 表格操作列 |

```scss
/* 页面容器 */
.app-container {}

/* 表格操作按钮组 */
.table-action {}
```

#### 7.5 开发小建议

1. 所有传给后端的查询参数统一收拢到 `queryParams`，不零散定义局部搜索变量
2. 筛选条件初始值统一风格：统一 `undefined`，不要与空字符串 `''` 混用
3. 表单变量名注意拼写，统一 `form`，避免笔误 `from`
4. 筛选表单和弹窗表单做好区分：筛选放 `queryParams`，弹窗提交表单用 `form`

---

## 二、结构化规范

### 2.1 项目目录结构

```
├─ public                  # 不参与编译的静态资源
│  └─ index.html
├─ src                     # 业务源码根目录
│  ├─ api                  # 接口请求层（按模块划分）
│  │  ├─ system/           # 系统模块接口
│  │  └─ ... 
│  ├─ assets               # 编译打包资源
│  │  ├─ icons/            # SVG 图标
│  │  ├─ images/           # 图片资源
│  │  └─ styles/           # SCSS 公共样式
│  ├─ components           # 全局公共组件
│  ├─ directive            # 全局自定义指令
│  ├─ layout               # 布局组件
│  ├─ plugins              # 全局插件
│  ├─ router               # 前端路由配置
│  ├─ store                # Pinia 状态管理
│  ├─ utils                # 工具函数
│  │  ├─ request.js        # axios 封装
│  │  ├─ auth.js           # token 操作
│  │  └─ ruoyi.js          # 通用工具
│  ├─ views                # 业务页面
│  ├─ App.vue              # 项目根组件
│  └─ main.js              # 项目入口文件
├─ vite                    # Vite 插件配置
├─ .gitignore
├─ package.json
└─ README.md
```

### 2.2 Vue 文件标准结构

严格按顺序书写：`template` → `script` → `style`。

#### 2.2.1 template

1. `template` 下有且仅有一个根 `div`（**必须**带 `class="app-container"`）
2. 组件使用 kebab-case 短横线
3. 多属性标签每个属性单独一行
4. 区块注释使用 `<!-- 空格 注释内容 -->`

```vue
<template>
  <div class="app-container">
    <student-detail
      :visible="detailDialogVisible"
      @close="handleCloseDetailDialog"
    ></student-detail>
  </div>
</template>
```

#### 2.2.2 script setup 内部顺序

> **本项目使用 `<script setup>` 组合式 API**，内部书写顺序固定如下：

```vue
<script setup name="Post">
// 1. import 导入（API 函数、组件、工具）
import { listPost, addPost, delPost, getPost, updatePost } from '@/api/system/post'

// 2. 实例与字典
const { proxy } = getCurrentInstance()
const { sys_normal_disable } = useDict('sys_normal_disable')

// 3. 响应式数据（ref）
const postList = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')

// 4. 聚合响应式数据（reactive + toRefs）
const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    postCode: undefined,
    postName: undefined,
    status: undefined
  },
  rules: {
    postName: [{ required: true, message: '岗位名称不能为空', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

// 5. 方法定义（get 类在前，handle 类在后，按调用顺序排列）
/** 查询岗位列表 */
function getList() { ... }

/** 表单重置 */
function reset() { ... }

/** 搜索按钮操作 */
function handleQuery() { ... }

/** 新增按钮操作 */
function handleAdd() { ... }

/** 提交按钮 */
function submitForm() { ... }

// 6. 初始化调用（放最后）
getList()
</script>
```

**要点**：

- 方法统一用 `function` 声明，**不使用箭头函数赋值给常量**（便于调试时识别函数名）
- 方法之间空一行
- 初始化调用（如 `getList()`）放在 `script` 末尾

#### 2.2.3 style

```vue
<style lang="scss" scoped>
/* 页面容器 */
.app-container {}
</style>
```

- **必须**加 `lang="scss"` 和 `scoped`
- 样式注释统一 `/* 空格 注释内容 */`

### 2.3 多特性元素排版 & 属性排序

#### 3.1 换行规范

**推荐**：每个属性单独一行。**不推荐**：全部写同一行。

```vue
<!-- 推荐 -->
<student-detail
  :visible="dialogVisible"
  @close="handleClose"
></student-detail>

<!-- 不推荐 -->
<student-detail :visible="dialogVisible" @close="handleClose"></student-detail>
```

#### 3.2 属性书写优先级（从前到后）

1. `class`
2. `id`、`ref`
3. `name`
4. `data-*`
5. `src` / `for` / `type` / `href` / `value` / `max-length` / `max` / `min` / `pattern`
6. `title`、`alt`、`placeholder`
7. `aria-*`、`role`
8. `required`、`readonly`、`disabled`
9. `is`
10. `v-for`
11. `:key`
12. `v-if`
13. `v-else-if`
14. `v-else`
15. `v-show`
16. `v-model`
17. `v-bind` / `:`
18. `v-on` / `@`

### 2.4 注释统一规范

1. 函数注释：`/** 空格 注释文字 */`，写在函数上方
2. 单行 JS 注释：`// 空格 注释文字`，**禁止** `//无空格`、**禁止**代码行尾注释
3. HTML 区块注释：`<!-- 空格 注释文字 -->`
4. CSS 注释：`/* 空格 注释文字 */`
5. 注释单独占一行，与下方代码对齐
6. 复杂逻辑、循环、判断、接口调用**必须**加注释

### 2.5 JS 编码基础规范

1. 变量用 `let`，固定不变的值用 `const`
2. 普通字符串用**单引号** `''`，动态拼接使用反引号 `` ` ``
3. 运算符、逗号、对象冒号后保留空格
4. 优先使用解构赋值
5. 优先使用扩展运算符拷贝数组
6. 模块导出区分：单个导出值用 `export default`；多个导出用 `export`，**禁止混用**

```js
// 正确：运算符两侧有空格
const sum = a + b
const isAdult = age >= 18
if (status === 1) {}

// 错误：运算符两侧无空格
const sum=a + b
if (status===1) {}

// 解构赋值
const arr = [1, 2, 3, 4]
const [first, second] = arr
const { id, name } = obj

// 扩展运算符
const itemsCopy = [...items]
```

### 2.6 Vue 指令规范

- 统一使用语法糖 `:` / `@`，不写完整的 `v-bind` / `v-on`
- `v-for` **必须**搭配唯一 `key`
- **禁止**同一元素同时写 `v-for` 和 `v-if`

```vue
<!-- 正确 -->
<div :class="{ 'show-left': true }" @click="handleOpenLeftDrawer"></div>

<!-- 错误 -->
<div v-bind:class="..." v-on:click="..."></div>
```

`v-for` + `v-if` 的两种正确写法：

```vue
<!-- 方案 1：用 computed 过滤数据 -->
<ul>
  <li v-for="user in activeUsers" :key="user.id">
    {{ user.name }}
  </li>
</ul>

<!-- 方案 2：v-if 写在外层容器 -->
<ul v-if="shouldShowUsers">
  <li v-for="user in users" :key="user.id"></li>
</ul>
```

### 2.7 Props 规范

props 必须完整定义类型、校验、默认值，**禁止简写为数组**。

> 本项目使用 `<script setup>`，请用 `defineProps` 的对象写法：

```js
const props = defineProps({
  status: {
    type: String,
    required: true,
    default: 'syncing',
    validator: (value) => {
      return ['syncing', 'synced', 'version-conflict', 'error'].includes(value)
    }
  }
})
```

### 2.8 异常处理规范

接口请求推荐统一捕获异常，可在 axios 全局拦截器统一处理报错，页面也可单独 `try/catch` 捕获。

```js
// Promise 链式调用
getPostList()
  .then(res => {
    postList.value = res.data
  })
  .catch(() => {
    proxy.$modal.msgError('加载列表失败，请重试')
  })
```

```js
// async / await
async function handleSearch() {
  try {
    const result = await getPostList(queryParams.value)
    postList.value = result.data
  } catch (err) {
    proxy.$modal.msgError('查询失败')
  }
}
```

> 提示：`src/utils/request.js` 已在响应拦截器中统一处理 `code !== 200` 与 401 登录过期，业务页面通常无需重复提示。

---

## 三、接口请求规范

### 3.1 API 文件组织

按业务模块划分，每个模块一个 JS 文件，放在 `src/api/` 下。

```
src/api/
├─ system/
│  ├─ post.js        # 岗位模块接口
│  ├─ user.js        # 用户模块接口
│  └─ role.js        # 角色模块接口
├─ monitor/
└─ tool/
```

### 3.2 接口函数命名规范

命名格式：**动词 + 模块名**。**本项目沿用若依命名**：

| 操作类型 | 命名 | 示例 |
|---|---|---|
| 查询列表 | `listXxx` | `listPost` |
| 查询详情 | `getXxx` | `getPost` |
| 新增 | `addXxx` | `addPost` |
| 修改 | `updateXxx` | `updatePost` |
| 删除 | `delXxx` | `delPost` |
| 导出 | — | 走 `proxy.download` |

**组件层 vs API 层命名区分**：

| 层级 | 命名规则 | 示例 |
|---|---|---|
| API 层 | `listXxx` / `getXxx` / `addXxx` / `updateXxx` / `delXxx` | `listPost` |
| 组件层 | `getList` / `handleAdd` / `handleUpdate` | `getList` |

> **注意**：修改用 `updateXxx`（**不是** `editXxx`），删除用 `delXxx`（**不是** `deleteXxx`）。

### 3.3 API 函数编写规范

每个接口函数必须包含：

1. JSDoc 注释说明功能
2. 参数类型说明
3. 返回值说明
4. 使用**单引号**

```js
import request from '@/utils/request'

/**
 * 获取岗位列表
 * @param {Object} query 查询参数
 * @returns {Promise}
 */
export function listPost(query) {
  return request({
    url: '/system/post/list',
    method: 'get',
    params: query
  })
}

/**
 * 新增岗位
 * @param {Object} data 岗位数据
 * @returns {Promise}
 */
export function addPost(data) {
  return request({
    url: '/system/post',
    method: 'post',
    data: data
  })
}
```

### 3.4 axios 封装规范

统一封装请求实例（`src/utils/request.js`），统一处理：

1. `baseURL` 配置
2. token 携带
3. 请求超时
4. 全局错误提示
5. 401 登录过期跳转逻辑

> 该文件为若依既有实现，业务开发**不要重复造轮子**，直接 import 使用即可。

### 3.5 接口调用规范

1. 在组件中导入 API 函数
2. 页面交互方法统一 `handle` 开头
3. 数据获取方法使用 `getList` / `getDetail` 命名
4. 统一通过 `proxy.$modal` 做提示，通过 `proxy.resetForm` 重置表单校验

---

## 四、标准列表页模板（可直接复制）

> 复制后替换：组件名 `Xxx`、API 模块名、字段名、字典名。

```vue
<template>
  <div class="app-container">
    <!-- 筛选区 -->
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch">
      <el-form-item label="名称" prop="xxxName">
        <el-input
          v-model="queryParams.xxxName"
          placeholder="请输入名称"
          clearable
          style="width: 200px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 操作工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button
          type="primary"
          plain
          icon="Plus"
          @click="handleAdd"
          v-hasPermi="['system:xxx:add']"
        >新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button
          type="success"
          plain
          icon="Edit"
          :disabled="single"
          @click="handleUpdate"
          v-hasPermi="['system:xxx:edit']"
        >修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button
          type="danger"
          plain
          icon="Delete"
          :disabled="multiple"
          @click="handleDelete"
          v-hasPermi="['system:xxx:remove']"
        >删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="xxxList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="名称" align="center" prop="xxxName" />
      <el-table-column label="操作" width="180" align="center" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['system:xxx:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['system:xxx:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <pagination
      v-show="total > 0"
      :total="total"
      v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize"
      @pagination="getList"
    />

    <!-- 添加或修改对话框 -->
    <el-dialog :title="title" v-model="open" width="500px" append-to-body>
      <el-form ref="xxxRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="名称" prop="xxxName">
          <el-input v-model="form.xxxName" placeholder="请输入名称" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="Xxx">
import { listXxx, addXxx, delXxx, getXxx, updateXxx } from '@/api/system/xxx'

const { proxy } = getCurrentInstance()

const xxxList = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    xxxName: undefined
  },
  rules: {
    xxxName: [{ required: true, message: '名称不能为空', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 查询列表 */
function getList() {
  loading.value = true
  listXxx(queryParams.value).then(response => {
    xxxList.value = response.rows
    total.value = response.total
    loading.value = false
  })
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 表单重置 */
function reset() {
  form.value = {
    xxxId: undefined,
    xxxName: undefined
  }
  proxy.resetForm('xxxRef')
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.xxxId)
  single.value = selection.length != 1
  multiple.value = !selection.length
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '添加'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const xxxId = row.xxxId || ids.value
  getXxx(xxxId).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改'
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['xxxRef'].validate(valid => {
    if (valid) {
      if (form.value.xxxId != undefined) {
        updateXxx(form.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          open.value = false
          getList()
        })
      } else {
        addXxx(form.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          open.value = false
          getList()
        })
      }
    }
  })
}

/** 删除按钮操作 */
function handleDelete(row) {
  const xxxIds = row.xxxId || ids.value
  proxy.$modal.confirm('是否确认删除编号为"' + xxxIds + '"的数据项？').then(function() {
    return delXxx(xxxIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
</script>
```

---

## 五、与原始参考文档的差异说明

本文档源自团队《Vue 开发规范文档》，以下 8 处**已按本项目实际情况修正**，落地时请以本文档为准：

| # | 原始文档 | 本项目实际 / 本文档 | 原因 |
|---|---|---|---|
| 1 | script 内部顺序为 `data` / `computed` / `watch` / `methods` | 改为 `<script setup>` 组合式顺序 | 项目 50 个页面全部使用组合式 API，0 个选项式 |
| 2 | 函数注释用 `// 注释` | 改为 `/** 注释 */` | 沿用若依既有风格，全项目一致 |
| 3 | 优先使用箭头函数 | 统一用 `function` 声明 | 沿用若依风格，便于调试识别函数名 |
| 4 | 弹窗状态命名 `xxxDialog`（`visible` / `mode`） | 改用扁平化的 `open` + `title` | 项目 12 个页面统一使用 `open`，0 个使用 `xxxDialog` |
| 5 | 修改方法命名 `handleEdit` | 改为 `handleUpdate` | 与若依既有页面保持一致 |
| 6 | API 命名 `editStudent` / `deleteStudent` | 改为 `updateXxx` / `delXxx` | 与 `src/api` 下全部既有接口保持一致 |
| 7 | Class 用 `.search-form` / `.table-toolbar` / `.dialog-form` | 改用 `.app-container` / `.mb8` | 项目 0 处使用前者，22 处用 `app-container`、24 处用 `mb8` |
| 8 | 缩进 / 引号未明确 | 明确为 **2 空格 + 单引号** | 原文档未规定缩进，且与《Vue阶段插件配置》中 `tabWidth: 4`、双引号相矛盾；仓库现状 2 空格 30 个文件、3 空格 20 个文件，故统一取 2 空格 |

### 另外两份参考文档的处理

| 文档 | 结论 |
|---|---|
| 《Vue阶段插件配置》 | **仅保留**「安装 Vue (Official) 与 Prettier - Code formatter 插件」这一条建议。其 `settings.json` 中的 Prettier 规则（`tabWidth: 4`、`semi: true`、`singleQuote: false`）**全部与本项目冲突，禁止使用** |
| 《Vue阶段代码模板配置》 | **不使用**。其 Vue2 模板（项目无选项式 API）、Vue3+TS 模板（项目无 TypeScript）均不适用；Vue3 setup 模板手写 `import { ref } from 'vue'`（项目已配自动导入），且缺少 `lang="scss"` |

---

## 附：提交前自查清单

- [ ] 缩进 2 空格，无 Tab
- [ ] 无行尾分号，字符串用单引号
- [ ] 使用 `<script setup name="Xxx">`
- [ ] 未手写 `import { ref } from 'vue'` 等自动导入内容
- [ ] 页面根元素带 `class="app-container"`
- [ ] DOM 顺序为：筛选区 → 工具栏 → 表格 → 分页 → 弹窗
- [ ] 方法命名：取数 `getXxx`、交互 `handleXxx`、提交 `submitForm`
- [ ] 修改方法用 `handleUpdate`，非 `handleEdit`
- [ ] API 用 `listXxx` / `getXxx` / `addXxx` / `updateXxx` / `delXxx`
- [ ] 函数上方有 `/** 注释 */`
- [ ] `v-for` 带 `:key`，无 `v-for` + `v-if` 同元素
- [ ] `<style lang="scss" scoped>`，样式注释用 `/* */`
