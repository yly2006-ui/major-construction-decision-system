/**
 * v-hasPermi / v-hasRole 命中「无权限」时的统一隐藏实现。
 *
 * ★★★ 2026-10-10 事故：原先两处都写 `el.parentNode.removeChild(el)` —— 直接摘 DOM。
 *   这在「同一父级里还有 v-if 兄弟节点」时会打坏 Vue 的补丁锚点：
 *
 *   ```html
 *   <el-button v-if="status === 'open'">开始</el-button>       <!-- ① 有 v-if -->
 *   <el-button v-hasPermi="['xxx']">闭环</el-button>           <!-- ② 无权限 → mounted 里被摘掉 -->
 *   <el-button>升级</el-button>
 *   ```
 *
 *   ① 的条件从 true 变 false 时，Vue 要在 ② 的位置**插一个注释占位节点**，锚点取的是
 *   `新children[i+1].el`，也就是 ② 那个已经被摘掉、`parentNode === null` 的元素 ⇒
 *
 *   ```
 *   NotFoundError: Failed to execute 'insertBefore' on 'Node':
 *     The node before which the new node is to be inserted is not a child of this node.
 *     at processCommentNode → patch → patchKeyedChildren → … → patchElement
 *   TypeError: Cannot read properties of null (reading 'type')   （接着 unmountComponent 崩）
 *   ```
 *
 *   用户可见症状：点一下行内按钮 → 顶部红条「页面渲染出现异常…」（main.js 的
 *   app.config.errorHandler），且此后该 DOM 子树可能残留半渲染状态。
 *   实测复现：`views/imp/ticket/index.vue` 专业负责人（无 `sztb:dqTicket:close`）
 *   点「开始」→ 待处理变处理中 → 开始按钮 v-if 翻 false + 闭环按钮已被摘 ⇒ 必崩。
 *
 * ★ 修法：**别动 DOM 树**，只打一个 `data-perm-denied` 标记，由全局样式 `display:none`
 *   隐藏（见 `assets/styles/index.scss`）。`display:none` 与 `removeChild` 视觉等价
 *   （都不占布局），但 vnode 与真实 DOM 保持一致，锚点永远有效。
 *
 * ⚠ 别改回 `removeChild` / `el.remove()`。若某处确实需要「元素不存在」而非「不可见」，
 *   请把该处改成 `v-if="checkPermi([...])"`（见 `@/utils/permission`），
 *   让 Vue 自己管这棵树 —— 不要用指令裸摘节点。
 */
export const DENIED_ATTR = 'data-perm-denied'

/** 标记为「无权限」：由全局样式隐藏，不摘 DOM */
export function markPermissionDenied(el) {
  if (!el || typeof el.setAttribute !== 'function') return
  el.setAttribute(DENIED_ATTR, '1')
}
