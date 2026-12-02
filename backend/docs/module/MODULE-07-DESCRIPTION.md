# 模块 07 输出与决策执行 · 模块说明

> 生成日期：2026-09-18｜基线：commit `70284d8`（1.0 最小闭环版）
> 本文所有接口、表、参数、字典均逐一从当前代码提取核对。
> 代码位置：`ruoyi-sztb/src/main/java/com/ruoyi/sztb/output/`

## 一、模块定位

把审定结论变成**可执行、可追踪的产出**：三张清单（重点强化/升级培育/限制撤销，报教育厅）→ 决策单（一审定一单，含上年对比，教务可调整）→ 行动任务台账（谁做/何时/进度/佐证，专业主任自填、自己勾完成）→ 报送导出登记。
2026-09-18 已按会议口径砍掉：解锁二级审批、跨学年续办、差异说明任务、乐观锁/自动状态机/逐条留痕。

## 二、数据模型（7 张表，实体在 `output/domain/entity/`）

| 实体 | 表 | 说明 |
| --- | --- | --- |
| OutThreeList | out_three_list | 清单主表（batch/list_type 三值/list_status：draft→locked），锁定时间/人/版本 |
| OutThreeListItem | out_three_list_item | 清单条目（成员专业+明细） |
| DecisionOrder | decision_order | 决策单（一审定一单，prev_order_id 跨学年对比链），状态 active/rolling/closed |
| DecisionTask | decision_task | 行动任务（owner/due_at/progress/evidence_file_id/task_status） |
| DecisionTaskLog | decision_task_log | **设计稿表（自研），1.0 无接口无逻辑**（任务进度留痕，2.0 预留） |
| EvalGapTask | eval_gap_task | **设计稿表（自研），1.0 无接口无逻辑**（差异说明任务，2.0 预留） |
| OutListUnlockLog | out_list_unlock_log | **设计稿表（自研），1.0 无接口无逻辑**（清单解锁审批，2.0 预留） |

## 三、接口清单（19 个，4 个 Controller）

### 3.1 三张清单 `/sztb/output/lists`（6）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:list:list | 清单分页列表（批次/学年/类型/状态精确） |
| GET | /{listId} | sztb:list:query | 清单详情（含条目列表、缺项清单 `missingFields`、是否可锁定 `canLock`） |
| POST | /generate/{batchId} | sztb:list:generate | **按批次生成三张清单**（取已审定结论；已生成报错不覆盖） |
| PUT | /{listId}/items/{itemId} | sztb:list:generate | 锁定前修正清单条目（方向 / 支持措施 / 处置方式 / 暂停招生年份，也可修正理由） |
| PUT | /{listId}/lock | sztb:list:lock | 锁定清单（先校验必填字段齐全，之后条目不可改） |
| PUT | /{listId}/export | sztb:list:export | 登记报送导出件（只登记 fileId，文件本体走附件接口） |

清单条目生成时自动带出专业、类别、加权分、排序、判定依据，并按产业图带出**建设/升级方向初稿**、按结论类别带出**拟支持措施**；**处置方式必须由教务处在锁定前选定**（限制招生/暂停招生/撤销），选「暂停招生」且年份为空时按学年自动带出暂停年份，选撤销/限制招生时清空年份。方向、支持措施、理由均可在锁定前通过 `PUT /{listId}/items/{itemId}` 修正，锁定后拒绝修改。

锁定前按清单类型校验必填：重点强化（方向+支持措施）、升级培育（方向）、限制撤销（处置方式，暂停招生时另需年份）；缺项时 `GET /{listId}` 返回 `missingFields`/`canLock=false`，锁定接口直接拒绝。**锁定即定稿，1.0 无解锁入口。**

清单生成规则：按审定 final_category 归类——focus→重点强化（key_build）、transform→升级培育（upgrade）、restructure→限制撤销（restrict）；培育观察（incubating）不进清单，**整批全是培育观察时生成接口直接报业务错「无清单可生成」（属正常口径非故障，批次阶段照常推进——阶段机不校验清单存在/锁定，清单是输出物不是闸门）**。类型标签按宣讲会口径订正（重点强化/升级培育/限制撤销）。

「锁」的口径（2026-10-09 与前端对齐）：① 三张清单的锁定 = `out_three_list.list_status='locked'`（lock 接口 CAS 写入，前端锁定按钮即此）；② 批次阶段 `list_lock` 只是阶段名（该时段做生成+锁定），进入仅写 `eval_batch.locked_at` 时间戳，不锁任何对象；③ 审定记录无锁，靠双闸门 `verdict_status='approved'` 定稿；④ 册子 `status='locked'` = 已过学院初审，与上述三者无关。

### 3.2 决策单 `/sztb/output/order`（6）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:order:list | 决策单分页列表 |
| GET | /{orderId} | sztb:order:query | 决策单详情 |
| GET | /byMajor/{majorId} | sztb:order:query | 某专业的决策单历史（跨学年对比用） |
| POST | /generate/{verdictId} | sztb:order:generate | **按审定记录生成决策单**（一审定一单幂等） |
| PUT | /{orderId}/adjust | sztb:order:adjust | 教务处调整结论类别（**理由必填**，类别走字典校验） |
| PUT | /{orderId}/close | sztb:order:close | 决策单闭环 |

决策单内容：结论/得分/上年对比（prev_order_id 链）/行动任务入口；会议原文"今年得分+去年对比""教务处有权限修改这些数据，觉得没问题就采纳"。

### 3.3 行动任务台账 `/sztb/output/task`（4）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:task:list | 任务分页列表（决策单/专业/学院/状态/责任主体/编码模糊） |
| GET | /{taskId} | sztb:task:query | 任务详情 |
| POST | / | sztb:task:add | 新增任务（编码留空自动生成 DT-xxxxxx） |
| PUT | /{taskId}/progress | sztb:task:progress | 更新进度/佐证/完成状态（**专业主任自填、自己勾 done，无强制校验**） |

会议原文锚点："行动任务就是谁负责、截止日期；他自己可以去判断他做完了勾起来+佐证"——因此 1.0 **不做**完成度硬校验、无自动状态机、无并发锁。

### 3.4 决策驾驶舱 `/sztb/dashboard`（3）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /kpis | sztb:dashboard:query | KPI 卡：**在招专业数与填报进度** + **行动任务概览**。1.0 只出有数据源的卡；「红线预警专业数」「SLA 达成率」依赖已砍功能，由 `notInScope` 显式标注；**无已到期任务时 `taskOnTimeRate` 返回 null**（不臆造 0%/100%） |
| GET | /list-summaries | sztb:dashboard:query | 三清单摘要（类型 / 状态 / 条目数 / 版本号） |
| GET | /review-progress-summary | sztb:dashboard:query | 评审进度（总数 / 已评 / 未评 + COI 三态分布） |

**驾驶舱归属**：实施指南 `dev-guide-backend-v1.md` §4.8 的 **T07-10**（属模块 07），BR-DQ-04。只读统计，不写数据、不写审计；跨线只读 A 线 `org_major` / `eval_submission`（遵守跨线只读纪律）。菜单 `2039`（挂一级目录，权限 `sztb:dashboard:query`）。

## 四、核心流程（ServiceImpl）

- **OutThreeListServiceImpl.generate(batchId)**：取该批次全部 `approved` 审定 → 按 final_category 分组 → 跨线只读 `eval_submission` + `fill_industry_map` + `dim_industry_chain` 生成方向初稿，按类别生成支持措施 → 每类建一张清单（幂等：已存在报错）→ 写条目（处置方式留空）→ 审计。lock：先校验必填缺项，再 draft→locked，写锁定时间/人；updateItem 在处置方式为暂停招生且年份为空时按学年自动带出年份。
- **DecisionOrderServiceImpl.generate(verdictId)**：一审定一单（幂等），冗余批次/专业/学年/结论；byMajor 提供跨学年历史链。
- **DecisionTaskServiceImpl**：insertTask（编码自动生成、冗余字段从决策单带出、round_no/escalate_level 默认值兜底——设计稿列（自研）不消费但留默认）；updateProgress（进度 0~100 校验、可选 evidenceFileId、可选 taskStatus=done 表示本人勾完成并记 finish_time；**无乐观锁、无自动 done、无留痕写入**）。

## 五、参数与字典依赖

- 参数：无直接引用（0 个）——1.0 该模块不做参数化控制
- 字典：eval_order_status（active/rolling/closed）等以字面量使用，未走 SztbDictTypes 常量

## 六、模块协作

- 上游：模块 06 的审定记录（approved 才能生成清单/决策单）；附件模块（佐证 evidence_file_id、导出件登记）
- 下游：无（本模块是 B 线业务终点；新学年评审时通过 byMajor 参考上年决策单）
- 横切：biz_audit_log 审计

## 七、1.0 收口与 2.0 预留（2026-09-18 砍除记录）

| 已砍（会议没提） | 现状 |
| --- | --- |
| 清单解锁二级审批（分管校领导+教务处）+ 申请人不能自审 | applyUnlock/approveUnlock 已删；out_list_unlock_log 表留库 |
| 任务跨学年续办（round_no+1/origin_task_id） | continueTask 接口已删；列留表不消费 |
| 差异说明任务（档位差≥2 生成、双推、核验流） | EvalGapTask 全链已删；表留库 |
| 行动任务乐观锁 + 进度 100 自动 done + decision_task_log 留痕 | 已删；进度改自填+自己勾 done |
| 清单公示状态 published | 留字段不驱动（会议"归档"是动词非状态） |
