/**
 * 学年作用域（year scope）桥接模块
 *
 * 目的：让「顶部学年切换器选中的学年」能被 `utils/request.js` 的请求拦截器读到，
 * 从而对**声明了 `yearScope: true` 的接口**自动注入 `yearId`
 * —— 新增数据页时无需再手工搬运年份参数。
 *
 * 为什么要单独一个叶子模块：
 *   request.js 需要读学年 store，而 store 又经 api 层依赖 request.js
 *   （store/modules/year → api/sztb/batch/schoolYear → utils/request），
 *   两边直接互相 import 会形成循环依赖。这里用「注册回调」把依赖降为单向：
 *     request.js → yearScope.js  ←  store/modules/year.js
 *   两边都只依赖这个叶子模块，谁也不 import 谁。
 *
 * 注入规则（见 request.js 拦截器）：
 *   - 接口未声明 yearScope            → 完全不注入，行为与改造前一致；
 *   - 声明了且调用方没传 yearId        → 注入当前选中学年的 yearId；
 *   - 调用方传了具体 yearId            → 用调用方的（页面级筛选优先）；
 *   - 调用方显式传 `yearId: null`      → 视为「全部学年」，不注入（null 也不会拼进 URL）。
 */

/** @type {(() => number|null)|null} 由学年 store 注册；返回 null 表示不注入 */
let yearIdResolver = null

/**
 * 注册 yearId 取值器（由 `store/modules/year.js` 在模块加载时调用）
 *
 * @param {() => (number|null)} fn 返回当前选中学年的后端主键，null 表示「不限定学年」
 */
export function registerYearIdResolver(fn) {
  yearIdResolver = fn
}

/**
 * 取当前学年作用域下的 yearId
 *
 * 未注册 / store 尚未就绪 / 学年列表不可用时一律返回 null（= 不注入），
 * 由后端按 `eval_school_year.is_current` 决定，绝不臆造年份。
 *
 * @returns {number|null}
 */
export function getScopedYearId() {
  if (typeof yearIdResolver !== 'function') return null
  try {
    const v = yearIdResolver()
    return v == null ? null : v
  } catch (e) {
    // store 尚未初始化（如登录前的请求）——静默跳过，不影响请求本身
    return null
  }
}

/**
 * 判断一个已存在的查询参数是否「没有显式指定学年」
 *
 * 三种情况视为需要注入：未声明 yearId、值为 undefined。
 * **值为 null 视为显式「全部学年」，不注入。**
 *
 * @param {Object} params 已存在的查询参数对象
 * @returns {boolean}
 */
export function needInjectYearId(params) {
  if (!params || typeof params !== 'object') return true
  if (!Object.prototype.hasOwnProperty.call(params, 'yearId')) return true
  return params.yearId === undefined
}
