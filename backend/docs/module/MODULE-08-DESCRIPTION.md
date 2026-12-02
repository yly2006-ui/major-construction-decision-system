# 模块 08 支撑（横切两线）· 模块说明

> 生成日期：2026-09-18｜基线：commit `70284d8`（1.0 最小闭环版）
> 本文所有接口、表、参数、字典均逐一从当前代码提取核对。
> 代码位置：`ruoyi-sztb/src/main/java/com/ruoyi/sztb/support/`

## 一、模块定位

**不承载评审业务**，为模块 05/06/07 和 A 线（01-04）提供三件公共能力：**统一附件台账**（上传/受控下载/逻辑删除/SHA-256 幂等）、**统一审计日志**（只读查询，业务侧埋点写入）、**参数中心**（定义/值/版本化变更历史，超管自改自生效）。
URL 前缀约定：`/sztb/file|param|audit` = 本模块（两线共用）；`/sztb/org|batch|imp|fill` = A 线；`/sztb/expert|snapshot|output` = B 线 05/06/07。

## 二、数据模型（5 张表，实体在 `support/domain/entity/`）

| 实体 | 表 | 说明 |
| --- | --- | --- |
| BizFile | biz_file | 附件台账（file_hash SHA-256、biz_type/biz_id 业务挂载、逻辑删除），唯一键 (file_hash, biz_type, biz_id) 幂等 |
| BizAuditLog | biz_audit_log | 统一审计日志（module/action/biz 对象/前后镜像/敏感标记），只可追加 |
| EvalParamDef | eval_param_def | 参数定义（param_key/分组/值类型/默认值） |
| EvalParamValue | eval_param_value | 参数值（param_key × year_id × batch_id 维度，is_current 当前版本，param_version 版本化） |
| EvalParamLog | eval_param_log | 参数变更历史（旧值/新值/原因/审批人字段留表） |

## 三、接口清单（15 个，3 个 Controller）

### 3.1 审计日志 `/sztb/audit`（2，只读）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /list | sztb:audit:list | 审计分页列表（模块/动作/业务对象/操作人/敏感标记过滤，按时间倒序） |
| GET | /{id} | sztb:audit:query | 审计详情 |

写入侧不走 HTTP：业务 Service 统一调 `IBizAuditService.recordChange(module, action, bizType, bizId, detail, before, after, sensitive)`。

### 3.2 附件 `/sztb/file`（5）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | /upload | sztb:file:upload | 上传（大小/扩展名/前缀校验走参数；同 hash 同业务幂等） |
| GET | /list | sztb:file:list | 附件分页列表（业务类型/对象/前缀/文件名过滤，只返回未删除） |
| GET | /{fileId} | sztb:file:query | 附件详情 |
| GET | /download/{fileId} | sztb:file:download | 受控下载：登录 + 独立权限按钮（2026-09-19 安全修复：原无权限注解任何登录用户可枚举下载） |
| DELETE | /{fileId} | sztb:file:remove | 逻辑删除 |

参数：`file.maxSizeMb`（大小上限）、`file.allowExt`（允许扩展名）、`file.namePrefixRequired`（文件名前缀要求）。
说明：`sztb:file:download` 权限已按「持有 `sztb:file:query` 即可下载」授权给 review_expert / major_leader / dean / academic 四角色（sys_menu 2100）；物理文件缺失时返回 HTTP 404 + JSON（原实现 200+空体，2026-09-19 修复）。

### 3.3 参数中心 `/sztb/param`（8）
| HTTP | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| GET | /def/list | sztb:param:list | 参数定义分页列表 |
| GET | /def/{paramId} | sztb:param:query | 定义详情 |
| POST | /def | sztb:param:def:add | 新增定义 |
| PUT | /def | sztb:param:def:edit | 修改定义 |
| DELETE | /def/{paramId} | sztb:param:def:remove | 删除定义 |
| GET | /value/list | sztb:param:list | 参数值分页列表（当前版本） |
| GET | /value/history | sztb:param:query | 版本历史（param_key + 可选 year/batch） |
| POST | /value/change | sztb:param:edit | **变更参数值**（版本化：退役旧版本+插新版本，写 eval_param_log） |

**1.0 收口**：变更不做二级审批校验（会议没提）——超管自己改自己生效；`change_level` / `approve1_user_id` / `approve2_user_id` 字段留表不消费，变更照常写 eval_param_log + biz_audit_log（sensitive 标记仅作审计标签）。

## 四、当前生效参数清单（B 线业务消费的）

| 参数键 | 消费方 | 说明 |
| --- | --- | --- |
| weights.ruleScoreWeight / expertScoreWeight | 模块 06 | 规则分/专家均分加权比例（默认 0.4/0.6） |
| weights.facultyDim / courseDim / trainingDim / enterpriseDim / costDim | 模块 05/06 | 五维权重 |
| categoryThreshold.focusIn / upgradeIn / incubatingIn | 模块 06 | 三类分界阈值（字面量引用） |
| score.commentMinLength | 模块 05 | 评语最少字数 |
| snapshot.date | 模块 06 | 快照冻结日期 |
| file.maxSizeMb / allowExt / namePrefixRequired | 本模块附件 | 上传校验 |

已清理（2026-09-18 砍过度设计）：`redLine.*`(5)、`taskEscalate.*`(2)、`categoryThreshold.hysteresisEnabled`、`ability.starMinWarn`、`score.outlierLevel`。

## 五、模块协作

- 被依赖方：模块 05/06/07 的所有写操作（审计）、模块 05/06 的业务参数、全部模块的佐证/导出件（附件 biz_type 挂载）
- 对 A 线（01-04）：文件与审计同样开放（biz_type 区分来源）
- 依赖方：无（本模块在最底层，不反向调用业务模块）

## 六、1.0 收口与 2.0 预留

| 项 | 处置 |
| --- | --- |
| 参数变更二级审批（BR-SYS-04） | 不校验审批人；审批字段留表（见 3.3） |
| eval_param_def 敏感标记 | sensitive_flag 仅作审计标签 |
| 参数阶段键（task.prepareMonth 等） | 待定项——新增参数 = 改自研库设计稿 schema-v1.2，需库设计者（跃神）确认后再做 |
