/**
 * 「这份册子当前能不能改」—— **服务端权威判定**的前端落点
 *
 * ★ 判定口径唯一来源是后端 `SubmissionDetailVo#editable` / `#editableError`
 *   （`GET /sztb/fill/submission/detail/{submissionId}`）。服务端按
 *   「行级归属 → 批次阶段 → 册子状态」三道合一得出，见 `ISubmissionService#editableError`。
 *
 * ★★ **前端不得再拿册子 status 自己算一遍**。填报工作台与专业画像的四图子页是两个入口，
 *   各算一遍必然漂移 —— 实锤 2026-10-08/09：批次推进到快照时，工作台按
 *   「批次阶段 = filling」判「当前没有需要你填报的批次」，产业图按「册子 status = draft」
 *   判「可编辑」且真能落库，**同一份册子给出两个答案**（测试陈惠娟报的那条）。
 *
 * ★ 服务端的编辑边界画在**评审期（reviewing）**而非快照定格（snapshot），
 *   理由见 `SubmissionServiceImpl#stageEditableError`：定格是按册子发生的，
 *   若把边界提前到 snapshot，漏填的专业会陷入「不可编辑 → 提交不了 → 初审不了 →
 *   定格不了 → 批次被快照守卫永久卡住」的死结。所以**快照阶段仍允许改**，
 *   工作台的阶段闸必须跟着放到 `['filling','snapshot']`（见 `my-major.vue#WORKBENCH_GATE_STAGES`）。
 *
 * ★ 取值三态：
 *   · `true`  —— 服务端明确允许改；
 *   · `false` —— 服务端明确拒绝，`editableError` 给出可直接展示的中文原因
 *                （如「批次已进入评审及之后阶段（当前阶段：verdict），填报内容不再接受修改……」）；
 *   · `null`  —— **未知**：详情还没回来，或该角色无 `sztb:submission:query` 取不到详情。
 *     调用方一律按**只读**处理（fail-closed）——宁可让人看只读，也别放出一个
 *     必然被服务端写守卫拒掉的编辑态。
 *
 * 用法（页面里三行）：
 * ```js
 * const { editable, editableError, applyDetail, reset } = createEditState()
 * // 详情回包后：applyDetail(res.data)
 * // 切换册子 / 重新初始化：reset()
 * const canEdit = computed(() => editable.value === true && canWriteX.value)
 * ```
 */
export function createEditState() {
  /** 服务端下发的可编辑标记：true / false / null(未知) */
  const editable = ref(null)
  /** 服务端给出的不可编辑原因（可编辑时为 ''） */
  const editableError = ref('')

  /** 详情接口回包后同步；字段缺失按「未知」处理（不乐观默认 true） */
  function applyDetail(detail) {
    if (!detail) return
    editable.value = detail.editable === true ? true : detail.editable === false ? false : null
    editableError.value = detail.editableError || ''
  }

  /** 切换册子 / 重新进入页面前清空，避免上一份册子的结论残留 */
  function reset() {
    editable.value = null
    editableError.value = ''
  }

  return { editable, editableError, applyDetail, reset }
}
