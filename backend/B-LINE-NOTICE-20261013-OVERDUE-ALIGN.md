# 行动任务「逾期」口径对齐 + 脏数据回填 · 通知（2026-10-13）

> 致前端（shimuheng）｜来自 B 线（yly）
> 针对你 2026-10-13 01:22 推的 `0d53bac`（后端）与 `b99d49b`（前端）做的两处收尾。
> 结论先讲：**你那边可以不动**，但第三节有个可选的对齐点，建议看一眼。

---

## 一、后端口径统一：驾驶舱的「逾期」没跟上列表

你那一版把 `overdue` 做成了**派生筛选**（这个方向是对的 —— 原来走列等值，而库里根本没这一列，用户点「逾期」永远查不到行）。
但**驾驶舱统计用的判据没同步**，于是同一个「逾期」在列表和大屏上不是一套口径：

| 位置 | 改前 | 改后 |
|---|---|---|
| 列表 `DecisionTaskServiceImpl#selectList`（你写的） | `due_at < now AND task_status NOT IN ('done','closed','cancelled')` | **不变** |
| 驾驶舱 `DashboardMapper#countTasksOverdue` | `NOT IN ('done','closed')` | **`NOT IN ('done','closed','cancelled')`** ← 与列表同源 |
| 驾驶舱 `DashboardMapper#countTasksDue`（分母） | `due_at < now` | **`due_at < now AND task_status != 'cancelled'`** |

改动文件：`ruoyi-sztb/.../output/mapper/DashboardMapper.java`（两处 SQL + 三处 javadoc）。
`selectList` 里那句注释「与 DashboardMapper 的逾期口径同源」**改前是不成立的**，现在成立 ✅。

**为什么必须一起动分母**：驾驶舱「按期完成率」= `countTasksOnTime / countTasksDue`，三个数是一组闭环
（分子 + 逾期 = 分母）。原口径下，一条「已取消 + 已过截止日」的任务会被算进逾期、却不计入分母，
大屏就会出现「完成率 1/2、逾期 2 条」这种对不上账的组合。现在「已取消」整条退出这三个统计 ——
任务作废之后，既谈不上「按期完成」，也谈不上「逾期」。

**实测**（改后当场查库）：分母 `2` = 分子 `1` + 逾期 `1` ✅

---

## 二、顺手回填了一条数据：`#17` 的完成时间

你截图里那个「已归档、完成时间却空白」的行就是 `decision_task#17`（DT-2026-009）。
代码你已经修好了，但**那条数据本身没回填**，所以列表上现象还在。

已按**审计日志的原值**回填：`finish_time = 2026-10-13 00:18:32`

- 证据链：`biz_audit_log` id `2421`（00:18:33）的 `after_json.finishTime = "2026-10-13 00:18:32"`；
  id `2424`（00:40:54）归档时该字段被清掉（`before_json` 还有、`after_json` 没了）。
- 没有用 `NOW()` 顶替 —— 那会把「00:18 完成」记成执行脚本的时刻。
- 脚本留档：`sql/patch-20261013-backfill-task17-finish-time.sql`（带执行条件，可重复执行）。

回填后全表体检：**已无「终态却无完成时间」的行** ✅

---

## 三、你那边要不要改？（可选，不强制）

后端现在两处（列表筛选 / 驾驶舱统计）已经完全同源，**前端不改也不会出问题**。

但还剩一处**残留差异**，你可以权衡：

- 你的 `utils/taskStatus.js#isTaskOverdue` 判逾期用的是 **`due_at < now && progress < 100`**（进度口径）；
- 后端两处用的是 **`task_status`**（状态口径）。

两者在「库状态与进度同步」时结果完全一样 —— 你提交进度时会把派生状态回传，所以正常路径就是同步的。
差异只在**历史 / 脏数据**下露头，例如库里 `task_status='done'` 但 `progress=80`：
前端会把它显示成「已逾期」，而用户点「逾期」筛选时后端筛不到它（两边对不上）。

要对齐的话，把判定依据换成库状态即可，其余派生逻辑不动：

```js
// 现在（进度口径）
export function isTaskOverdue(dueAt, progress, now = Date.now()) {
  const n = Number(progress)
  if (Number.isFinite(n) && n >= 100) return false
  const due = toTimestamp(dueAt)
  return due !== null && due < now
}

// 对齐后（状态口径，与后端同源）
export function isTaskOverdue(dueAt, dbStatus, now = Date.now()) {
  if (isTaskFinal(dbStatus)) return false          // 已归档 / 已取消不算逾期
  if (dbStatus === TASK_STATUS.DONE) return false  // 已完成不算逾期
  const due = toTimestamp(dueAt)
  return due !== null && due < now
}
```

`deriveTaskStatus` 里的调用点相应改成传 `dbStatus`。
**取舍**：改完之后，若某条任务在库里还是 `in_progress` 而进度已到 100（一次提交内的瞬时态），
过期时会短暂显示「已逾期」—— 提交后即恢复正常。不改则维持现状，差异只在脏数据下出现。

要不要动由你定，两种我都能接受。

---

## 四、本次没动的（避免超出范围，单独挂待办）

1. **后端不拦 `overdue` 回写**：你前端 `toWritableTaskStatus()` 归一了，但后端 `updateProgress`
   仍然接受 `taskStatus=overdue` 落库（且它不属于终态，会走「回退」分支清空完成时间）。
   建议后端也加一道 fail-closed —— 目前只能靠调用方守规矩。
2. **只传 `progress` 时，留痕/审计动作按「结果状态」判定**：`newStatus` 会取库里原值，
   所以对一条已 `closed` 的任务只改进度，留痕会被记成 `archive`。你已经通过「终态行隐藏填报按钮 +
   不回传状态」把前端路径规避了，但 API 层仍可触发。
3. 你的 `utils/taskStatus.js` 注释 L26–29 还写着「按逾期筛选不一定筛得到」，
   而同一晚的 commit 里已说明「筛选走后端派生条件」——两处说法相反，注释可顺手更新。

---

## 五、验证记录（本次）

| 项 | 结果 |
|---|---|
| 全量打包 | `mvn -o -DskipTests clean package` → BUILD SUCCESS（ruoyi-sztb SUCCESS） |
| 数据回填 | `#17` `finish_time = 2026-10-13 00:18:32`；全表无「终态却无完成时间」的行 |
| 口径闭环 | 分母 2 = 分子 1 + 逾期 1 ✅ |
| 列表 / 大屏同源 | 两处均为 `task_status NOT IN ('done','closed','cancelled')` ✅ |
