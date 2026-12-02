# 后端接口契约（v1）

> 对应前置任务 **P6**（`backend-division-v1` 第 6 节）
> 约定时间：2026-09-17 ｜ 适用于所有自研接口（A 线 / B 线）
> 前端按本契约对接；后端按本契约实现。

---

## 一、全局约定

| 项 | 约定 |
| --- | --- |
| 基础路径 | `http://<host>:8080`，接口前缀统一 `/sztb/{领域}/...` |
| 认证方式 | 请求头 `Authorization: Bearer <token>`；token 由 `POST /login` 获取 |
| 请求编码 | `application/json;charset=UTF-8`（上传除外，见第六节） |
| 时间格式 | `yyyy-MM-dd HH:mm:ss`，**东八区**（已配 `spring.jackson.time-zone=GMT+8`） |
| 字段命名 | camelCase（数据库下划线 → JSON 驼峰） |
| 枚举取值 | **统一小写**（`submitted` / `locked` / `industry_evidence`）；已定的大写编码（`P05`、`L1`、`L2`、`L3`）保持大写 |
| 空值 | 未赋值字段返回 `null`，不返回空字符串占位 |
| 在线接口文档 | Knife4j：`http://<host>:8080/doc.html` |

---

## 二、统一响应体

### 2.1 普通接口 —— `AjaxResult`

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": { }
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `code` | int | 200 成功；401 未认证；403 无权限；500 业务失败 |
| `msg` | string | 提示信息，中文；失败时必须是**能直接展示给用户**的话 |
| `data` | object/array | 业务数据，失败时可缺省 |

### 2.2 分页列表 —— `R<PageResult>`（嵌套在 `data` 内）

```json
{
  "code": 200,
  "msg": "查询成功",
  "data": {
    "total": 128,
    "rows": [ ]
  }
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `data.total` | long | 总条数 |
| `data.rows` | array | 当前页数据 |

> ⚠️ **注意与若依原生的区别**：若依 `TableDataInfo` 是 `{code,msg,total,rows}` **平铺**形态，
> 本项目 B 线 Controller 统一用 `getDataTable()` 取 total 后**包成 `R.ok(PageResult)` 返回**（`total`/`rows` 嵌在 `data` 里）。
> 前端对接以本节为准，不要按若依默认的平铺结构解析。
> （历史说明：本节 2026-09-17 版曾误写成平铺形态，2026-09-19 按实际响应订正。）
>
> 前端判成功只看 `code == 200`，不要依赖 HTTP 状态码（若依异常也返回 200 + code）。

---

## 三、状态码与错误信息

| code | 场景 | 示例 msg |
| --- | --- | --- |
| 200 | 成功 | 操作成功 |
| 401 | 未登录 / token 失效 | 认证失败，无法访问系统资源 |
| 403 | 已登录但无权限 | 没有权限，请联系管理员授权 |
| 500 | 业务校验失败（`ServiceException`） | 附件大小超出上限：20MB |
| 500 | 系统异常 | 系统异常，请联系管理员（细节写日志，不外泄堆栈） |

**后端规范**：业务校验失败一律 `throw new ServiceException("中文提示")`，不要返回 `AjaxResult.error("xxx")` 混用；`AjaxResult.error` 仅用于无需异常语义的简单分支。

---

## 四、分页与排序

**请求参数**（放在 query 上，与查询字段平级）：

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `pageNum` | int | 否 | 页码，默认 1 |
| `pageSize` | int | 否 | 每页条数，默认 10 |
| `orderByColumn` | string | 否 | 排序字段（数据库列名），需防注入白名单校验 |
| `isAsc` | string | 否 | `asc` / `desc` |

**响应**：见 `TableDataInfo`。

> 后端实现：统一用 `BaseController.startPage()` + 若依 `PageHelper`（**当前未启用 MP 分页插件**，见 `MYBATIS-PLUS.md` 第五节）。

---

## 五、接口命名与动作约定（与若依一致，前端不用另学）

| 动作 | 方法与路径 | 权限串示例 |
| --- | --- | --- |
| 列表 | `GET /sztb/{领域}/{资源}/list` | `sztb:file:list` |
| 详情 | `GET /sztb/{领域}/{资源}/{id}` | `sztb:file:query` |
| 新增 | `POST /sztb/{领域}/{资源}` | `sztb:file:add` |
| 修改 | `PUT /sztb/{领域}/{资源}` | `sztb:file:edit` |
| 删除 | `DELETE /sztb/{领域}/{资源}/{ids}` | `sztb:file:remove` |
| 导出 | `POST /sztb/{领域}/{资源}/export` | `sztb:file:export` |

**领域前缀分配**：

| 前缀 | 归属 |
| --- | --- |
| `/sztb/org`、`/sztb/batch`、`/sztb/imp`、`/sztb/fill` | A 线（模块 01-04） |
| `/sztb/expert` | B 线 05 专家与评审 |
| `/sztb/snapshot` | B 线 06 快照与审定 |
| `/sztb/output` | B 线 07 输出与决策执行 |
| `/sztb/file`、`/sztb/param`、`/sztb/audit` | B 线 08 支撑（两线共用） |

### Swagger 响应模型约定（两线统一，2026-09-17 补，**新接口必须照做**）

若依的 `AjaxResult` 继承自 `HashMap`，springdoc 推断不出真实结构，会把所有返回 `AjaxResult` 的接口
响应示例退化成 `{"error":true,"success":true,"warn":true,"empty":true}`——前端照着写必出事。
已用 `SztbOpenApiConfig`（`ruoyi-sztb/support/config`）统一修正，**写新接口时照下面两条做**：

1. **详情类接口**（返回单个实体）在 `@Operation` 之后加：

```java
@ApiResponse(responseCode = "200", description = "成功",
        content = @Content(schema = @Schema(ref = "#/components/schemas/AjaxResultOfExpert")))
```

2. **分页列表接口**（`startPage()` + `getDataTable()`）在 `@Operation` 之后加：

```java
@ApiResponse(responseCode = "200", description = "成功",
        content = @Content(schema = @Schema(ref = "#/components/schemas/TableDataInfoOfExpert")))
```

> 命名规则：`AjaxResultOf<实体名>`（data 是单个实体）、`AjaxResultOf<实体名>List`（data 是数组）、
> `TableDataInfoOf<实体名>`（rows 是数组）。这些模型由 `SztbOpenApiConfig` 按实体自动生成，
> **新增实体时把类补进它的 `ENTITIES` 列表**即可，不用手写模型。
>
> ⚠️ 两个已知的坑：①**分组文档不会应用全局 `OpenApiCustomizer`**——分组必须用
> `GroupedOpenApi.addOpenApiCustomizer(...)` 挂载（见 `SztbOpenApiConfig`，yml 里的
> `springdoc.group-configs` 已因此搬到 Java）；②改完代码打包必须 `clean package`，
> 不然 fat jar 里内嵌的还是旧业务 jar（详见各模块开工纪要）。

### 列表接口参数约定（两线统一，2026-09-17 补）

**查询条件直接以实体字段作为 query 参数，禁止包成 JSON 字符串。**

```java
// ✅ 标准写法：实体字段平铺成 query 参数；分页由 startPage() 从 pageNum/pageSize 读取
@GetMapping("/list")
public TableDataInfo list(DimAnchorScale query)
{
    startPage();
    return getDataTable(dimAnchorScaleService.selectAnchorScaleList(query));
}
```

```java
// ❌ 不要这样：query={"scaleId":1,...} & pageQuery={"pageNum":0,...}
@GetMapping("/list")
public TableDataInfo list(String query, String pageQuery) { ... }
```

传 JSON 字符串的三个实际坏处：

1. **Knife4j / Swagger 里前端只看到两个裸字符串**，字段名、类型、示例全丢，联调只能靠猜；
2. `@Validated` / `@NotBlank` 一类的参数校验**完全失效**；
3. 前端要手动 `JSON.stringify`，`x-www-form-urlencoded` 下还得转义，容易出错。

**分页**：由 `startPage()` 从请求参数 `pageNum` / `pageSize` 读取（PageHelper），返回统一 `TableDataInfo{ code, msg, rows, total }`。
确实需要「实体 + 额外条件」时，拆独立 Bo 类**平铺字段**，或给实体参数加 `@ParameterObject`，**不要传 JSON 字符串**。

> 说明：本项目跟若依保持一致，**不是纯 RESTful**（路径用 `/list` 这类动词、结果统一用 `code` 包装、HTTP 状态码恒 200）。
> 与框架风格保持一致比追求纯 RESTful 更重要，**不要为了 RESTful 去改框架既有约定**。

### 调试时的鉴权（Knife4j 401 的常见原因）

`/doc.html`、`/v3/api-docs/**`、`/swagger-ui/**` 是匿名白名单，所以文档页能打开；
但 `/sztb/**` 落在 `anyRequest().authenticated()` 上 —— **Knife4j 点「发送」不会自动带 token，必然返回 401**：

```json
{ "msg": "请求访问：/sztb/xxx，认证失败，无法访问系统资源", "code": 401 }
```

解决：先 `POST /login`（`admin` / `admin123`）拿到 `token`，再在 Knife4j「文档管理 → 全局参数」新增 header：

```
Authorization: Bearer <token>     ← Bearer 与 token 之间有一个空格
```

token 过期后要重新登录换取（有效期见 `application.yml` 的 `token.expireTime`）。
**不要为了联调方便给业务接口加 `@Anonymous`**，那会绕过鉴权。

---

## 六、附件上传 / 下载契约（**P7 已实现，可直接对接**）

### 6.1 上传

```
POST /sztb/file/upload
Content-Type: multipart/form-data
Authorization: Bearer <token>
```

| 参数 | 位置 | 必填 | 说明 |
| --- | --- | --- | --- |
| `file` | form | 是 | 文件本体 |
| `bizType` | form | 是 | 业务类型，字典 `eval_file_biz_type`：`industry_evidence` 产业证据 / `post_evidence` 岗位佐证 / `ability_evidence` 能力表佐证 / `industry_map_evidence` 产业图佐证 / `objection` 异议附件 / `import_src` 导入源文件 / `decision_evidence` 任务佐证 / `list_export` 清单导出 / `ticket_evidence` 工单佐证 |
| `bizPrefix` | form | 否 | 业务前缀，字典 `eval_file_prefix`：`产业图` / `岗位图` / `能力表` / `产业证据` |
| `bizId` | form | 否 | 业务对象ID；业务单据尚未生成时可先不传，保存时回填 |

**响应**：

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "fileId": 10001,
    "fileName": "产业图_调研纪要.pdf",
    "fileUrl": "/sztb/file/download/10001",
    "fileExt": "pdf",
    "fileSize": 204800,
    "mimeType": "application/pdf",
    "bizPrefix": "产业图",
    "bizType": "industry_evidence",
    "bizId": 88,
    "snapFlag": "0",
    "uploaderUserId": 1,
    "uploadTime": "2026-09-19 11:41:19"
  }
}
```

**响应字段就是全部（2026-09-19 收敛）**：上例即 `BizFileVo` 的完整字段集，列表 / 详情 / 上传三个接口返回结构一致。

以下字段**属于服务端内部状态，刻意不下发**，前端不要去找、更不要依赖：

| 未下发字段 | 原因 |
| --- | --- |
| `filePath` | 服务器磁盘相对路径，内部寻址用；前端下载一律走 `fileUrl` |
| `fileHash` | SHA-256 内容指纹，暴露后可被用来判断"两份文件内容是否相同" |
| `delFlag` | 逻辑删除标志。列表/详情查询已按 `del_flag=0` 过滤，**前端能看到的记录永远是"存在"**，无判断价值 |
| `virusScanFlag` | 恒为 `0`（未扫描）。若下发极易被前端误当作"已查杀"展示，故直接不给（详见下方说明） |

即：**过滤做在查询侧（行）与 VO 侧（列）两层**——已删除的记录查不出来，内部字段也不出现在响应里。

`snapFlag` 保留，前端据此判断删除按钮是否可用（`1` 表示已定格、禁止删除）。

⚠️ **注意它不等于库里的 `biz_file.snap_flag`**（2026-09-19 订正）：那一列在 1.0 里**没有任何业务写入点**
（上传时置 `0` 之后再没人改过它），照它判断会导致"删除按钮永远可点"。服务端改为按**附件所属提报册的真实定格状态**
实时重算后再下发：册子 `status='snapshot'` 或 `snapshot_id` 非空即下发 `1`。

判定只对「册子类」附件生效——`bizType` 为 `industry_evidence` / `post_evidence` / `ability_evidence` /
`industry_map_evidence` 这 4 类时，`bizId` 才指向提报册；其余 5 类（`objection` / `import_src` /
`decision_evidence` / `list_export` / `ticket_evidence`）挂在别的业务对象上，不受快照约束，恒下发 `0`。

**前端拿到 `snapFlag=1` 只是"提示"，不是"守卫"**：后端 `DELETE /sztb/file/{fileId}` 走同一套判定同步拦截，
绕过前端直接调接口同样会被拒（`code=500 附件已进入快照，禁止删除，只能标记失效（T08-4）`）。

**字典取值来源（P0 对齐项，2026-09-19 补）**

`bizType` / `bizPrefix` 的**合法取值一律来自字典接口，前端不得写死**：

| 用途 | 取字典接口（需登录态） | 返回值交给上传参数 |
| --- | --- | --- |
| 业务类型下拉 | `GET /system/dict/data/type/eval_file_biz_type` | 先取 `dict_value` 作参数值，下拉显示 `dict_label` |
| 业务前缀下拉 | `GET /system/dict/data/type/eval_file_prefix` | 同上 |

- **注意 `eval_file_prefix` 的 `dict_value` 是中文**（`产业图` / `岗位图` / `能力表` / `产业证据`）——虽不符合"枚举统一小写"的全局约定，但后端是按 `dict_value` 精确校验并拼进 `fileName` 的，前端必须照传，**不要自行转拼音或英文**。
- 未过 `system:dict:*` 权限的登录用户也可调 `GET /system/dict/data/type/{dictType}`（该接口在若依里未加权限注解）——前端下拉可直接用，不必为它单独配权限。
- 前端若已配若依通用字典工具（按 `dict_type` 取并缓存），直接复用；`dict_type` 填 `eval_file_biz_type` / `eval_file_prefix` 即可，无需新增后端接口。
- 上传时若传非字典值，后端返回 `附件业务类型非法：xxx` / `附件业务前缀非法：xxx`（见下方失败示例）。

**约束（全部参数化，改参数即改行为，不用改代码）**：

| 规则 | 参数键 | 默认值 |
| --- | --- | --- |
| 单件大小上限 | `file.maxSizeMb` | 20（MB） |
| 扩展名白名单 | `file.allowExt` | `pdf,jpg,png,xlsx` |
| 文件名前缀强制 | `file.namePrefixRequired` | 1（强制；前缀取字典标签，形如 `产业图_原名.pdf`） |

**失败示例**：

```json
{ "code": 500, "msg": "附件大小超出上限：20MB" }
{ "code": 500, "msg": "不允许的附件格式：docx，仅支持 pdf、jpg、png、xlsx" }
{ "code": 500, "msg": "附件业务类型非法：xxx" }
```

**幂等**：同一 `bizType + bizId` 下内容完全相同（SHA-256 一致）时，直接返回已有记录，不重复存盘。
幂等复用属于「未发生状态变更」，不写审计日志。

**幂等与唯一约束（2026-09-17 补）**：`biz_file` 已加唯一键 `uk_bf_hash_biz(file_hash, biz_type, biz_id)`，
用于兜住"并发上传同一文件时两个请求同时通过幂等检查"的竞态：

- 正常路径仍是应用层先查重复 → 命中直接复用；
- 并发冲突时由数据库唯一键拦住后落库的那个请求，应用层捕获冲突 → 补偿删除本次已落盘文件 →
  复用先落库的记录，对调用方表现为幂等成功；
- **逻辑删除时会把 `file_hash` 置空**。原因：唯一键包含 `file_hash`，若不置空，那条 `del_flag=2`
  的历史行仍占位，同一文件删除后重新上传会撞唯一键。置空后该行退出唯一约束
  （MySQL 唯一索引允许多个 NULL），删后可正常重传；
- `biz_id` 为空的附件（业务对象尚未保存、还没回填 ID）不参与该约束——多个 NULL 在唯一索引中互不冲突。

**关于 `virusScanFlag`（不下发，但需求项仍然挂着）**：取值域为 `1` 通过 / `0` 未扫描 / `2` 异常。
需求文档《非功能性需求 · 安全》一节原文要求：
「统一身份认证对接；角色+行级双重授权；**附件防病毒扫描**；审计日志防篡改（仅追加）」。
同一条需求里的「审计日志防篡改」已实现（`biz_audit_log` 只追加、不暴露删除），
但**「附件防病毒扫描」当前尚未接入任何查杀引擎，`biz_file.virus_scan_flag` 恒写 `0`（未扫描）**。

该字段**已于 2026-09-19 从响应中移除**：既然它恒为 `0`、且前端不应把它当安全凭证展示，
那么"给字段 + 靠文档警告"就是自相矛盾的设计，直接从 VO 里去掉。
字段本身仍在表里保留（未来接入查杀引擎时继续写入），只是不再对外暴露。

⚠️ 这是**尚未实现的需求项**，不是"需求没要求"——也正因为没实现，更不能把它下发出去让前端误读。

**若依自带能力已核查（2026-09-17）**：RuoYi 3.9.2 **没有任何查杀/扫描组件**，无法直接复用——
`FileUploadUtils` 只做三项校验（文件名长度 ≤100、大小 ≤50MB 硬编码、扩展名白名单），
`FileTypeUtils` 的文件头识别仅覆盖 GIF/JPG/BMP/PNG 且识别失败兜底返回 "JPG"，
整个 `ruoyi-common`/`ruoyi-framework`/`ruoyi-admin` 下无 virus/scan 相关类。

因此本模块的策略是：**上传安全校验（大小 / 扩展名 / 业务字典）全部参数化自研**，
防病毒查杀**暂未接入**。若要落地，需引入外部引擎（如 ClamAV，经 clamd TCP 扫描），
属新增中间件，改动点是 `BizFileServiceImpl` 上传流程中的扫描环节。

> **当前决策（2026-09-17）**：1.0 阶段**暂缓**该项，优先完成后端业务功能。
> 属"已知未实现"，非遗漏；接入时改动面仅限上传流程一处。

**审计留痕**：上传与删除会各写一条 `biz_audit_log`（动作 `file.upload` / `file.delete`），
与业务操作在同一事务内提交——业务回滚则审计一并回滚，不会出现"记了日志但操作没发生"的情况。
审计写入失败会导致整个上传/删除失败，这是刻意的：宁可操作失败，也不留无审计的变更。

### 6.2 下载（受控）

```
GET /sztb/file/download/{fileId}      # 需登录，返回二进制流
```

- 前端不要用 `/profile/**` 直链（该路径匿名可访问，且附件需鉴权）；
- 需在前端展示时统一用 `fileUrl` 字段。

### 6.3 列表 / 详情 / 删除

```
GET    /sztb/file/list?bizType=post_evidence&bizId=88&pageNum=1&pageSize=10
GET    /sztb/file/{fileId}
DELETE /sztb/file/{fileId}            # 逻辑删除；附件所属提报册已定格的拒绝删除
```

---

## 七、参数读取契约（后端内部约定）

前端**不直接读参数表**，涉及阈值/权重/时限的取值一律走后端参数服务：

```java
evalParamService.getValue("file.maxSizeMb")
evalParamService.getDecimal("categoryThreshold.focusIn", new BigDecimal("0.75"))
evalParamService.getBool("snapshot.autoFreezeEnabled", true)
evalParamService.getList("file.allowExt")
```

取值优先级：**批次级 > 学年级 > 全局**（`eval_param_value` 中 `batch_id=0 / year_id=0` 为全局兜底），无配置时回退 `eval_param_def.default_value`。接口 `/sztb/param/**` 的管理端增删改属 T08-1/T08-2，已实现（`GET/POST/PUT/DELETE /sztb/param/def`、`GET /sztb/param/value/list|history`、`POST /sztb/param/value/change`）。

> **【1.0 收口｜2026-09-12 会议口径】参数变更不做二级审批校验**：`change_level=2` 的敏感参数同样由超管改、改完即生效；`ParamValueChangeBo.approve1UserId / approve2UserId` 与 `eval_param_log.approve1_user_id / approve2_user_id` 字段保留、传了照常落库，属 2.0 预留。参数变更仍**版本化**（旧版退役 + 插新版）并写 `eval_param_log` / `biz_audit_log`。
> 同时 `categoryThreshold.hysteresisEnabled` 已置 0（滞回带 1.0 停用），阈值参数 `categoryThreshold.focusIn/focusOut` 保留可读，属 2.0 预留。

---

## 八、防重复提交与其他

- 新增/提交类接口加 `@RepeatSubmit`（若依注解），前端按钮也做 loading 防抖；
- 批量删除用逗号分隔 ID：`DELETE /sztb/file/1,2,3`；
- 导出统一返回 Excel 流 + `Content-Disposition` 文件名（含业务前缀与日期）；
- 枚举字典前端统一走 `GET /system/dict/data/type/{dictType}`（若依现成接口）取值，不要在前端硬编码枚举文案。
