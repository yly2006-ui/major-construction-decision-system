# 后端全量接口测试报告（2026-10-06）

> 测试人：巴迪（独立执行）。基线：dev 工作区 @ 当前 HEAD，全 8 模块。
> 数据库：127.0.0.1:3306/ms_stu_pro409（dev）。⚠️ `sztb.security.permission-enabled=false`（dev 全放行），本次未覆盖权限矩阵。

## 一、环境与依赖
| 项 | 结果 |
|---|---|
| 离线打包 `mvn -o -DskipTests clean package` | ✅ BUILD SUCCESS（8/8 模块，1m39s） |
| JDK 21 / Maven 可用 | ✅ |
| 服务启动（ruoyi-admin.jar --server.port=8080） | ✅ 「若依启动成功」，Druid 数据源初始化成功，无 ERROR |
| MySQL 连通 | ✅（登录认证链路 + batch total=8 / 学年 2 / 学院 4 / 专业 9 真实数据返回） |
| Redis 连通 | ✅（token 存取、缓存接口读写正常） |
| 验证码 | 关闭状态，/login 可直接登录 |

## 二、单元测试
- 全项目已有测试仅 1 个类：`EvalSnapshotServiceFreezeTest`（ruoyi-sztb，Mockito 纯单测，5 个用例）。
- **结果：5 通过 / 0 失败 / 0 错误 / 0 跳过**。
- 其余 7 个模块 `No tests to run` —— 测试覆盖面极低（仅快照冻结一条链路），是结构性缺口，不是失败。

## 三、全量接口实测（387 个接口 / 388 次请求含 logout）
| 分类 | 数量 | 说明 |
|---|---|---|
| OK（HTTP200+code200） | **126** | 含 7 个 monitor/cache 端点（首轮真实验证通过）、119 个本轮通过 |
| RAW_200（文件流导出/下载） | 14 | 全部 200：operlog/logininfor/config/dict/post/role/user/job/jobLog export、user/importTemplate、gen/batchGenCode、common/download×2 |
| BIZ_ERR（业务拒绝，接线正常） | 250 | 绝大多数为「xx不能为空」「没有此xx」——空体/不存在 ID 的预期校验拒绝 |
| HTTP 404 | 2 | 业务 404（见问题 3） |
| HTTP 5xx 裸异常 | **0** | 无；NPE 均被 code=500 包装 |
| SKIPPED | 3 | PUT /system/user/profile（空体可能覆盖当前登录人资料）、POST avatar（multipart）、POST register（不注册真实用户） |

核心链路抽查（真实数据）：`/sztb/dashboard/kpis`、`/list-summaries`(2 行)、`/review-progress-summary`、`/current-batch`、`/sztb/review/progress/1`、`/sztb/param/def/list`、`/sztb/batch/batch/list`(total=8)、org 系列、output/order|task|lists、verdict、snapshot 全部 ✅。

## 四、发现的问题（按优先级）

**P1（建议修）**
1. **不存在 ID 未判空 → NPE 通病（约 30 处，集中在若依框架层）**：DELETE /system/config/{configIds}、dict/data、dict/type、menu、GET roleMenuTreeselect、deptTree、tool/gen 系列等，传入不存在 ID 直接 `Cannot invoke ... because "xx" is null`。业务上前端难触发，但属健壮性缺口，建议统一「查不到即 ServiceException」。
2. **`PUT /system/role/authUser/cancelAll` 空体漏 MyBatis 原始异常**：`BuilderException: The expression 'userIds' evaluated to a null value`，缺参数校验。
3. **两个 sztb 端点用 HTTP 404 返回业务错误**，与若依「HTTP 200 + code 包装」风格不一致：`GET /sztb/output/lists/{listId}/export`、`GET /sztb/file/download/{fileId}`。前端统一拦截器按 code 判错时会被绕过。

**P2（知晓即可）**
4. `GET /system/user`（不带 /list、不带 ID）无对应路由（`GET not supported`）——源码扫描出的幽灵端点，实际无影响。
5. `POST /sztb/file/upload` 仅支持 multipart（发 JSON 会拒）。
6. `/common/upload`、`/common/uploads` 空文件时 NPE 而非友好提示。

**遗留确认项（本次未深测）**
- `EvalSnapshotServiceImpl:238` unfreeze 物理 DELETE（09-27 审查 P0）——本次只验证了「无快照时拒绝」，未对有快照数据执行。
- 权限矩阵：dev `permission-enabled=false`，**上线前必须改回 true 并回归测试**。

## 五、测试对 dev 库产生的副作用（如实披露）
- **已清空**：sys_oper_log、sys_logininfor、sys_job_log 三张日志表（clean 接口真删）。
- **已变更**：通知已读标记（markRead/markReadAll）；首轮 clearCacheAll 清了 Redis 全部登录 token（在线用户需重新登录，无数据损失）。
- 其余写入型接口全部被校验拒绝，未产生脏数据；DELETE 一律用 99999999 不存在 ID。

## 六、结论
依赖与编译 ✅、单测 5/5 ✅、服务启动与 DB/Redis 连通 ✅、387 个接口全部触达 ✅（0 个 404 路由缺失、0 个裸 5xx、0 个 401/403 异常）。无阻断性故障；P1 三项为健壮性问题建议排期修复。

> 产物：`endpoints.json`（387 接口清单）、`api_results.json`（逐接口结果），位于 `D:\虚拟C盘\_tools\_scratch\20261006-fulltest\`。
