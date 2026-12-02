# 模块 05 专家与评审 · 模块说明

> 生成日期：2026-09-18｜基线：commit `70284d8`（1.0 最小闭环版）
> 本文所有接口、表、参数、字典均逐一从当前代码提取核对，非设计稿转抄。
> 代码位置：`ruoyi-sztb/src/main/java/com/ruoyi/sztb/expert/`

## 一、模块定位

负责评审体系"人"的部分：**专家库 → 专家账号 → 专家企业关系（COI 输入）→ 评审任务分配 → COI 问卷/冲突处置 → 五维评分**。
对应宣讲会 1.0 口径：专家账号**批量创建**临时账号、**通用密码登录**（非实名绑定）、COI 不自动查库"只能靠自觉"（自报单为唯一防线，自动匹配接口保留但 1.0 不入写链路）、评分提交后锁定。

## 二、数据模型（9 张表，实体在 `expert/domain/entity/`）

| 实体 | 表 | 说明 |
| --- | --- | --- |
| EvalExpert | eval_expert | 专家档案主数据（编码/姓名/单位/类型/状态/来源），逻辑删除，已参与评审的拒绝删除 |
| EvalExpertAccount | eval_expert_account | 评审端登录账号，随批次建号，`account_status`（created/enabled/disabled），`expire_at` 到期停用 |
| EvalExpertRelation | eval_expert_relation | 专家×企业关系（任职/兼职/持股/合作），COI 比对的输入数据 |
| EvalReviewAssign | eval_review_assign | 评审任务分配单（专家×专业×轮次），`is_final_flag` 终评标志，COI/评分都挂它下面 |
| EvalCoiSurvey | eval_coi_survey | COI 申报问卷（四项强制申报），提交后锁定 |
| EvalCoiHit | eval_coi_hit | COI 命中明细（问卷下多条） |
| EvalConflictLog | eval_conflict_log | 冲突处置日志（锁定/重派/豁免），只可追加 |
| EvalScore | eval_score | 评分主单（total_level 总档、状态机 draft→submitted） |
| EvalScoreDim | eval_score_dim | 五维评分明细（faculty/course/training/enterprise/cost × anchor_level） |

## 三、接口清单（39 个，8 个 Controller）

### 3.1 专家档案 `/sztb/expert`（5）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:expert:list | 分页列表（编码/姓名/单位模糊，类型/状态/来源精确） |
| GET | /{expertId} | sztb:expert:query | 详情 |
| POST | / | sztb:expert:add | 新增（编码留空自动生成） |
| PUT | / | sztb:expert:edit | 修改 |
| DELETE | /{expertId} | sztb:expert:remove | 逻辑删除 |

### 3.2 专家账号 `/sztb/expert/account`（6）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:expertAccount:list | 分页列表（登录名模糊） |
| GET | /{id} | sztb:expertAccount:query | 详情 |
| POST | / | sztb:expertAccount:add | 单条新增 |
| POST | /batch | sztb:expertAccount:batchAdd | **批量新增**（整批全成功或全回滚，错误回报"第 N 条（字段=值）：原因"，有条数上限） |
| PUT | / | sztb:expertAccount:edit | 修改 |
| DELETE | /{id} | sztb:expertAccount:remove | 删除 |

配套定时任务 `ExpertAccountTask.expireOverdueAccounts`（sys_job job_id=100）：把 `expire_at` 已过期的 created/enabled 账号停用。

### 3.3 专家企业关系 `/sztb/expert/relation`（5）
标准 CRUD（list/getInfo/add/edit/remove），权限 `sztb:expertRelation:*`。

### 3.4 评审任务分配 `/sztb/expert/assign`（5）
标准 CRUD，权限 `sztb:assign:*`。分配单是 COI/评分的挂载点；`is_final_flag=1` 的分配才计入专家均分。

### 3.5 COI 问卷 `/sztb/expert/coi/survey`（7）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:coi:list | 问卷分页列表 |
| GET | /{surveyId} | sztb:coi:query | 问卷详情 |
| GET | /byAssign/{assignId} | sztb:coi:query | 按评审任务查问卷 |
| POST | / | sztb:coi:add | 新增问卷（四项强制申报） |
| PUT | / | sztb:coi:edit | 修改（提交前） |
| POST | /{surveyId}/submit | sztb:coi:edit | **提交**（锁定不可改） |
| DELETE | /{surveyId} | sztb:coi:remove | 删除 |

### 3.6 COI 冲突处置 `/sztb/expert/coi/conflict`（3）
日志查询（list/getInfo）+ 新增处置记录（锁定/重派/人工豁免）。权限 `sztb:coi:*`。日志只可追加。

### 3.7 COI 自动匹配 `/sztb/expert/coi/match`（1）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /{expertId}/{submissionId} | — | 预检专家与被评专业是否命中企业关系冲突 |

**1.0 收口**：匹配结果**不进入写链路**（不自动锁分配），只作查询参考；真正防线是专家自报问卷。2.0 可恢复自动拦截。
> 会前应答：会议原文"1.0 这个数据很难界定，只能靠自觉"，未提预检接口——本接口只读、不入写链路，属可逆开关；若被指"会议没提预检"，回答"已自收口标注，2.0 直接接写链路"。

### 3.8 专家评分 `/sztb/expert/score`（7）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:score:list | 评分分页列表 |
| GET | /{scoreId} | sztb:score:query | 详情（含五维明细） |
| GET | /byAssign/{assignId} | sztb:score:query | 按分配单查评分 |
| POST | / | sztb:score:add | 新增（**COI 问卷未提交则拒绝评分**） |
| PUT | / | sztb:score:edit | 修改（提交前） |
| POST | /{scoreId}/submit | sztb:score:submit | **提交**（锁定不可改，写签名时间） |
| DELETE | /{scoreId} | sztb:score:remove | 删除 |

评分规则：五维（师资/课程/培养/企业/成本）按锚点档位打分；总分校验五维权重之和（参数 `weights.*Dim`）；评语最少长度走 `score.commentMinLength`。

## 四、参数与字典依赖

- 参数：`score.commentMinLength`（评语最少字数）、`weights.facultyDim / courseDim / trainingDim / enterpriseDim / costDim`（五维权重）
- 字典：eval_expert_type、eval_expert_status、eval_data_source、eval_login_mode、eval_expert_account_status、eval_assign_status、eval_coi_status、eval_coi_source、eval_match_type、eval_conflict_action、eval_expert_ent_rel、eval_ability_dim

## 五、模块协作

- 上游：模块 03（A 线）的批次/专业/提报册（assign/score 挂 submissionId）
- 下游：模块 06 读 `eval_score(submitted)` + `eval_score_dim` 计算规则分与专家均分；`eval_review_assign.is_final_flag` 决定哪些评分计入终评
- 横切：所有写操作经模块 08 的 `IBizAuditService` 写审计日志

## 六、1.0 收口与 2.0 预留

| 项 | 1.0 处置 | 会前应答口径 |
| --- | --- | --- |
| COI 自动匹配拦截 | 接口保留、不入写链路（见 3.7），2.0 恢复 | 会议"只能靠自觉"未提预检接口；本接口**只读**、可逆开关，2.0 接写链路即恢复，不算过度 |
| 账号实名绑定 | 通用密码，未做绑定（会议口径） | 会议原文"一期通用密码登录，二期统一认证" |
| eval_score.outlier_z | 设计稿字段（自研），留表不消费 | 该列来自自研库设计稿 schema-v1.2，**非自加**，按"不动自研库设计稿 schema-v1.2"保留 |
