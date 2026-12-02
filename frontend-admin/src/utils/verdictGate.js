/**
 * 双闸门「闸门顺序」判据 —— 前端**单一真源**
 *
 * 【判据从哪来】
 *   镜像后端 `EvalVerdictServiceImpl#submitGateAudit` 的状态校验（**只判状态、不判角色**）：
 *     · college 层（学院初审）→ 只认 `draft`（待审）/ `college_audit`（学院审核中）
 *     · office  层（教务处审定）→ 只认 `office_audit`（教务处审定中）
 *       而该状态**只能由学院初审通过后产生** ⇒「office 层可提交」⇔「学院初审已通过」，
 *       这就是「教务处审定必须在学院初审之后」那条顺序铁律的落点。
 *     · `approved` / `published`（已审定 / 已发布）→ 任何闸门都拒。
 *   ⚠ 后端硬校验同样只判状态（实测越级提交被拒），所以这里只做「提前说清」，
 *     最终仍以后端为准（并发下状态可能已被他人变更）。
 *
 * 【为什么抽成公共函数而不是各页自己写】
 *   双闸门有**两个入口页**，必须同一句话、同一判据：
 *     · `views/division/index.vue`     划分结果审定（静态路由 /division/index）
 *     · `views/snapshot/gate/index.vue` 双闸门审核（后端动态路由 /gate，菜单「双闸门审核」）
 *   各自 if-else 必然漂移 —— 历史上就出现过「A 页按角色锁死、B 页两级全开」的缺口。
 *   ⚠ 「角色 ↔ 闸门」的收窄是另一件事，见 `roleMenu.js#gateLayerForRole`（两者配合使用：
 *     gateLayerForRole 定「你能选哪层」，本函数定「这层现在能不能提交」）。
 *
 * @param {string} status 审定状态（字典 eval_verdict_status）
 * @param {'college'|'office'|string} gate 待提交的闸门（字典 eval_gate_type）
 * @param {(status: string) => string} [labelOf] 状态值 → 中文（提示语里报「当前是哪一步」，
 *        比裸英文状态值好读）；不传则回落原样显示状态值
 * @returns {string} `''` = 可以提交；否则为**阻断原因**（可直接展示给用户）
 */
export function gateBlockReason(status, gate, labelOf) {
  const label = typeof labelOf === 'function' ? labelOf : (s) => s || '未知'

  if (status === 'approved' || status === 'published') {
    return '该审定已完成，不能再提交任何闸门审核'
  }

  if (gate === 'office') {
    if (status === 'office_audit') return ''
    // 学院那层还没过 —— 顺序铁律的直接后果
    if (status === 'draft' || status === 'college_audit') {
      return `学院还没审定：教务处审定必须在学院初审通过之后，请先由学院管理员完成「学院初审」`
    }
    return `当前状态不能提交教务处审定`
  }

  // 默认按 college 层判（gate 为空 / 未识别时也走这里，与调用方的默认闸门一致）
  if (status === 'draft' || status === 'college_audit') return ''
  if (status === 'office_audit') {
    return '学院初审已通过（该记录已进入教务处审定），学院这一层不能重复提交'
  }
  return `当前状态不能提交学院初审`
}
