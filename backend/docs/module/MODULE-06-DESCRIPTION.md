# 模块 06 快照与审定 · 模块说明

> 生成日期：2026-09-18｜基线：commit `70284d8`（1.0 最小闭环版）
> 本文所有接口、表、参数、字典均逐一从当前代码提取核对。
> 代码位置：`ruoyi-sztb/src/main/java/com/ruoyi/sztb/snapshot/`

## 一、模块定位

评审决策的**算分与定性**环节：提报册冻结快照（形成不可改的评审基线）→ 计算规则分（五维**自评**加权）→ 生成审定记录（自评规则分×专家均分加权，对照分界线划三类）→ 双闸门审核（院长初审 → 教务处审定）→ 得出最终类别。
2026-09-18 已按会议口径砍掉过度设计，当前只保留最小闭环：**freeze/unfreeze + calcRuleScore + generateVerdict（纯 L3 加权分划类）+ 双闸门 + adjust 留因**。

## 二、数据模型（7 张表，实体在 `snapshot/domain/entity/`）

| 实体 | 表 | 说明 |
| --- | --- | --- |
| EvalSubmission | eval_submission | 提报册（A 线数据，本模块以它为快照/算分输入） |
| EvalSnapshot | eval_snapshot | 快照（一册可多版本，`snapshot_version` 唯一键），冻结时把权重/分界参数一并写进 param_json |
| EvalRuleScore | eval_rule_score | 规则分留痕（一册一条），五维档位 + rule_level |
| EvalVerdict | eval_verdict | 审定记录（一批次一专业一条），状态机 draft → college_audit → office_audit → approved |
| WfVerdictAudit | wf_verdict_audit | 闸门审核留痕（只可追加） |
| EvalEvidenceCheck | eval_evidence_check | **设计稿表（自研），1.0 无接口无逻辑**（佐证抽验，2.0 预留） |
| EvalSlaTask | eval_sla_task | **设计稿表（自研），1.0 无接口无逻辑**（SLA 超时升级，2.0 预留） |

## 三、接口清单（11 个，2 个 Controller）

### 3.1 快照 `/sztb/snapshot`（4）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | /freeze/{submissionId} | sztb:snapshot:freeze | 冻结快照（生成版本号、快照参数 JSON；已冻结再冻结报错；2026-09-19 核对订正，原写作 :edit） |
| DELETE | /freeze/{submissionId} | sztb:snapshot:unfreeze | 解除冻结（会议口径：教务可回退，写审计 sensitive=true；同上订正） |
| GET | /list | sztb:snapshot:list | 快照分页列表 |
| GET | /{snapshotId} | sztb:snapshot:query | 快照详情（含载荷） |

冻结时会一并快照的参数键（`SNAPSHOT_PARAM_KEYS`）：`weights.ruleScoreWeight / weights.expertScoreWeight / weights.*Dim×5 / categoryThreshold.focusIn / upgradeIn / incubatingIn / snapshot.date`（若配置）。

> **2026-09-19 起这些定格参数参与计算**：`calcRuleScore` / `generateVerdict` 的权重与划类阈值优先读快照 `payload_json.params`，无该键才回落实时参数——冻结后改参数不再影响已冻结册子的划类结果（B4-2 落地）。

> **2026-10-01 起 payload 增封五维自评**：`freeze` 会把 `fill_ability_self` 的五维档位（dimCode / anchorLevel / scaleVersion）封进 `payload_json.selfAssessments`——它是规则分的唯一原料（2026-09-26 口径），此前未进 payload 导致 `rule_level` 留痕无法复算。封**原料**不封**成品**：专家均分、规则分仍是冻结后的下游计算；自评为空不阻断冻结（记空数组，下游 calcRuleScore 兜底报错）。注意：此变更改变 payload 结构，变更后冻结的快照 hash 与旧结构不可比（属预期）。

### 3.2 规则分与审定 `/sztb/verdict`（8）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | /rule/calc/{submissionId} | sztb:verdict:calc | 计算规则分（一册一条留痕；五维取能力表自评 fill_ability_self，2026-09-26 口径拍板；权限原写作 :list） |
| GET | /rule/list | sztb:verdict:list | 规则分分页列表 |
| POST | /generate/{submissionId} | sztb:verdict:generate | 生成审定记录（同上订正） |
| GET | /list | sztb:verdict:list | 审定分页列表 |
| GET | /options/orderCandidate | sztb:verdict:list | **可生成决策单的审定记录下拉**（2026-10-08 加：给模块 07「生成决策单」表单的审定记录ID选择器用；候选 = approved 且 final_category 非空，与生成接口前置校验对齐；默认只出未生成过决策单的，includeGenerated=true 全量并带 orderId/orderCode 供置灰） |
| GET | /{verdictId} | sztb:verdict:list | 审定详情 |
| POST | /gate/audit | sztb:verdict:gateAudit | 提交闸门审核（同上订正） |
| GET | /gate/{verdictId} | sztb:verdict:list | 闸门留痕（最新在前） |

### 3.3 加权分公式口径（2026-09-19 钉死）

实现为**归一化口径**：`((规则分-1)/4 × ruleScoreWeight + (专家均分-1)/4 × expertScoreWeight) × 5`，域 [0,5]，阈值 `categoryThreshold.*`（0~1 比率）×5 与之配套。
⚠️ dev-guide 转述的 BR-VERDICT-01 是「直加」口径（规则分×40%+专家均分×60%，域 [1,5]），两者数学不等价、划类边界不同——**直加/归一化待甲方确认后二选一定死**；若改直加只需改 `weightedScore` 一处公式并重标定阈值。

### 3.4 「教务可采纳或改分」的 1.0 收口（2026-09-19 复核钉死）

会议原文「教务处有权限去修改这些数据……他就可以采纳此审定」的上下文是**改审定类别/采纳**，全程未出现"存改后具体分数"概念。1.0 收口为：**office pass 只支持调整 `final_category`（必填理由，adjust_flag/adjust_reason 留痕），不提供改加权分数值入口**（eval_verdict 无 final_score 列，与设计稿一致）。若甲方坚持要改数值分，2.0 再加 adjustedScore 列 + 按调后分重划类——不要把这当"漏做改分"报。

## 四、核心流程（`EvalVerdictServiceImpl`）

### 4.1 计算规则分 calcRuleScore
1. 校验：册子已冻结、未生成过规则分；
2. 五维档位 = **专业负责人能力表自评 `fill_ability_self` 的锚点档位直取**（2026-09-26 会议拍板，旧口径「专家评分明细均值」已废；五维必须齐全、anchor_level 1-5 校验；无自评报「该册子尚无五维自评数据」）——因此**规则分不再依赖专家是否已评分，冻结后即可计算**；
3. `rule_level` = 五维自评档位按 `weights.*Dim` 加权（不校验权重和、不静默归一化——配错如实反映，会议口径"公式待定超管配"）；`scale_version` 取自评行（全册一致，不一致报错）；
4. 写 `eval_rule_score` + 审计。

### 4.2 生成审定 generateVerdict
1. 校验：已冻结、已有规则分、未生成过审定、存在有效终评评分（`eval_review_assign.is_final_flag='1'`）；
2. `expert_avg` = 终评 total_level 算术平均；`weighted_score` = 规则分/专家均分按 `weights.ruleScoreWeight`(默认0.4) / `weights.expertScoreWeight`(默认0.6) 归一化加权后 ×5；
3. **纯 L3 划类**：加权分对照 `categoryThreshold.focusIn / upgradeIn / incubatingIn`（×5 还原档位）→ focus / transform / incubating / restructure；
4. `sys_suggest = final_category = l3_category`，`list_type` 映射（focus→key_build、transform→upgrade、restructure→restrict、incubating→不进清单）；
5. 写 `eval_verdict`（status=draft）+ 审计。

### 4.3 双闸门 submitGateAudit
1. 校验闸门类型/审核结果字典合法；**只接受 college（学院初审）与 office（教务处审定）两层**；
2. college 通过 → office_audit；office 通过 → approved（最终类别默认采纳系统建议；调整类别走 `formalCheckJson` 携带 `{"finalCategory":"xx","adjustReason":"xx"}`，**调整必填理由**，写 adjust_flag/adjust_reason）；不通过 → 打回 college_audit；
3. 写 `wf_verdict_audit` 留痕 + 审计。

## 五、参数与字典依赖

- 参数：`snapshot.date`、`weights.ruleScoreWeight / expertScoreWeight`、`weights.*Dim×5`、`categoryThreshold.focusIn / upgradeIn / incubatingIn`（字面量引用）
- 字典：eval_gate_type（college/office…）、eval_audit_result（pass/reject）

## 六、模块协作

- 上游：模块 05 的评分（eval_score/eval_score_dim）、模块 03 的批次（batch_id）/提报册
- 下游：模块 07 按已审定（approved）记录生成三张清单与决策单
- 横切：biz_audit_log 审计

## 七、1.0 收口与 2.0 预留（2026-09-18 砍除记录）

| 已砍（会议没提） | 现状 |
| --- | --- |
| L1 红线预扫描 + redLine.* 参数 | 代码/参数已删；eval_rule_score.red_line_*、eval_verdict.l1_* 设计稿列（自研）留表不消费 |
| L2 战略需求占位 | 无逻辑；l2_* 列留表 |
| 兄弟学院交叉审核 | college_cross 分支已删，字典值留（设计稿字典（自研））。⚠️ **已知表现（2026-09-19 核对）**：前端「闸门」下拉直接读 `eval_gate_type` 字典，所以**仍显示 3 项**；选「兄弟学院交叉审核」会被 `EvalVerdictServiceImpl#submitGateAudit` 拦下并报「1.0 仅支持 college（学院初审）/ office（教务处审定）两层闸门」。这不是缺陷，是「字典按设计稿保留 + 代码按 1.0 口径只认两层」，**应由前端按 1.0 口径过滤下拉**（或 UI 上把该项标为 2.0 未启用）；线上库实测 `wf_verdict_audit` 里 `college_cross` 从未被使用过 |
| 滞回带 | applyHysteresis/进出线方法已删；hysteresis_note 列留表 |
| 离群专家 z 值 | buildOutlierJson 已删；expert_outlier_json 留空 |
| 权重和≠1 硬抛错 | 已删（配错如实计算） |
| 佐证抽验（BR-VERDICT-08） | 接口/服务已删，表留库 |
| SLA 超时升级（BR-VERDICT-05） | 接口/服务已删，表留库，无定时扫描 |
