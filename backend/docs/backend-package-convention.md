# 后端包结构与命名约定（v1）

> 对应前置任务 **P5**（`backend-division-v1` 第 6 节）
> 约定时间：2026-09-17 ｜ 适用范围：`ms-stu-pro409-backend` 全体后端开发
> 目的：两人并行开发不打架——"公共件放哪、业务放哪、谁的表谁碰"一次说清

---

## 一、模块归属总表（最重要的一张表）

| 代码类型 | 放在哪 | 说明 |
| --- | --- | --- |
| **业务代码**（domain / mapper / service / controller） | `ruoyi-sztb` 模块，按业务线与模块分包 | A、B 线各自的表、接口都在这里，只是包不同 |
| **技术底座**（ORM、拦截器、自动填充、权限、线程池） | `ruoyi-framework/config` | 例：`MyBatisConfig`、`SztbMetaObjectHandler` |
| **公共工具**（与业务无关的工具类、常量） | `ruoyi-common` | 例：统一响应体 `AjaxResult`、`BaseEntity` |
| **若依自带系统管理**（用户/角色/菜单/字典/日志） | `ruoyi-system` | **一行都不改**，只调用其提供的服务 |
| **定时任务 / 代码生成器** | `ruoyi-quartz` / `ruoyi-generator` | **不改**（定时任务的 Job 类写进业务模块，注册到 quartz 执行即可） |
| **配置与启动** | `ruoyi-admin` | application.yml、数据源配置；只在此加"对 sztb 模块的依赖" |

**判断口诀**：只有一个人用 → 放业务模块；两个人都要用 → 放 framework/common。

---

## 二、`ruoyi-sztb` 内部分包规则

```
com.ruoyi.sztb
├── expert      # 05 专家与评审（B 线）
├── snapshot    # 06 快照与审定（B 线）
├── output      # 07 输出与决策执行（B 线）
├── support     # 08 参数/附件/审计（B 线，横切两线共用）
│
├── org         # 01 组织与主数据（A 线）
├── batch       # 02 学年与批次（A 线）
├── imp         # 03 数据导入与质量（A 线）
└── fill        # 04 填报四图一表（A 线）
```

> A 线包名（`org/batch/imp/fill`）由 A 线开发者确认；若已按别的名字建包，以实际为准，**但要在此文档登记一次**，避免两边重复建包。

每个业务包内部统一五层（前四层与若依生成器产出保持一致，第五层为转换层）：

```
com.ruoyi.sztb.expert
├── domain       # 实体（继承 BaseEntity；MP 注解 @TableName/@TableId）
├── mapper       # 接口继承 BaseMapper<T>，免写 XML；复杂 SQL 才写 XML
├── service      # IXxxService 接口
│   └── impl     # XxxServiceImpl
├── controller   # XxxController，路径统一 /sztb/**，继承 BaseController
└── convert      # MapStruct 映射：一个聚合一个 XxxConvert（规范见 2.1）
```

**命名规则**（表 → 类的映射，两边必须一致）：

| 对象 | 规则 | 示例 |
| --- | --- | --- |
| 表名 | 全小写下划线 | `eval_snapshot` |
| 实体类 | 表名转大驼峰 + 无后缀 | `EvalSnapshot` |
| Mapper | 实体名 + `Mapper` | `EvalSnapshotMapper` |
| Service 接口 | `I` + 实体名 + `Service` | `IEvalSnapshotService` |
| Service 实现 | 实体名 + `ServiceImpl` | `EvalSnapshotServiceImpl` |
| Controller | 实体名 + `Controller` | `EvalSnapshotController` |
| 主键字段 | `表名_id` → `xxxId` | `snapshot_id` → `snapshotId` |
| 转换接口 | 实体名 + `Convert` | `EvalSnapshotConvert` |

### 2.1 转换层规范（MapStruct）

> 登记时间：2026-09-19 ｜ 覆盖范围：B 线 05~08 模块全部映射接口
> 变更说明：原先每个模块只有一个大转换接口（`OutputConvert` / `ExpertConvert` /
> `SnapshotConvert` / `SupportConvert`），一个接口里塞了 4~9 个聚合的映射方法，读写方向混杂、
> 列表方法还要在方法名里重复实体名。现按「一聚合一接口」拆分，下列约定为唯一口径。

**（1）结构与命名**

| 项 | 约定 |
| --- | --- |
| 所在包 | 各业务模块 `convert` 子包：`com.ruoyi.sztb.{expert\|snapshot\|output\|support}.convert` |
| 接口名 | 实体名 + `Convert`（如 `EvalVerdictConvert`），一个聚合一个接口，不合并多个聚合 |
| 共享配置 | `com.ruoyi.sztb.common.convert.SztbMapperConfig`，统一声明组件模型与未映射策略 |
| 注解 | `@Mapper(config = SztbMapperConfig.class)`，不再逐个写 `componentModel = "spring"` |
| 包注释 | 每个 `convert` 包一份 `package-info.java`，列出本包聚合清单与「只读聚合」说明 |

**（2）方法命名（四类，全模块统一）**

| 方法名 | 方向 | 用途 |
| --- | --- | --- |
| `toEntity(Bo)` | Bo → 实体 | 写入路径：新增 / 修改入参 |
| `toEntityList(List<Bo>)` | Bo 列表 → 实体列表 | 批量写入路径（仅批量场景声明，如专家批量建号） |
| `toQueryEntity(QueryDto)` | QueryDto → 实体 | 查询路径：仅作 MP 的 WHERE 条件载体，不落库 |
| `toVo` / `toVoList` | 实体 → 响应 | 输出路径：单条 / 列表 |

> 列表方法统一叫 `toVoList`：拆分到一聚合一接口后，同一接口内不再有泛型擦除导致的
> `toVoList(List<A>)` 与 `toVoList(List<B>)` 签名冲突，因此方法名不再重复实体名
> （旧写法 `toOutThreeListItemVoList`、`toScoreVoList` 等一律废弃）。

**（3）职责边界**

- 只做字段搬运；状态机、幂等、查重、字典校验、权限判断一律留在 Service，转换层不查库、不调 Service。
- 字段名对齐即自动映射，不写冗余 `@Mapping`；只有字段名不一致或需常量/表达式时才显式声明，并在方法
  javadoc 里说明理由（例：`WfVerdictAuditConvert` 的 `finalCategory` / `adjustReason` 走
  `formalCheckJson`，由 Service 解析，转换层不拆）。
- 实体与入参/响应字段名保持一致，审计字段（`create_by` 等）不进 Bo/VO，由 MyBatis-Plus 自动填充。
- 无对外增改入参的聚合（留痕、明细、条目类）只写 `toVo` / `toVoList`，不硬凑 `toEntity`。
- **跨聚合嵌套映射必须用 `uses` 显式声明**：VO 里嵌了另一个聚合的明细时（如
  `EvalScoreVo.dims` 是 `List<EvalScoreDimVo>`、`EvalCoiSurveyVo.hits` 是 `List<EvalCoiHitVo>`），
  在注解上写 `@Mapper(config = SztbMapperConfig.class, uses = EvalScoreDimConvert.class)`，
  复用那个聚合自己的转换器。**不要**在 `toVo` 里手写 for 循环搬字段，也**不要**指望 MapStruct 自己跨接口找方法——
  拆分转换层前这种嵌套靠「同一个大接口里的 `toVo` 重载」隐式生效，一聚合一接口后会退化成
  在本地另生成一份重复的子映射方法（能跑通，但字段映射变成两份，改一处漏一处）。
  对应的两个聚合转换器（`EvalScoreDimConvert`、`EvalCoiHitConvert`）因此没有独立端点，
  它们是被 `uses` 引用的嵌套转换器，不是死代码。
- **有意不全映射的要写出来**：写入路径（`toEntity` / `toEntityList`）与查询路径（`toQueryEntity`）只搬入参
  带过来的字段，其余字段由服务端补全，因此这三个方法统一加
  `@BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)`；**输出路径不打标注**，继续受全局
  `WARN` 约束。理由与写法见 `SztbMapperConfig` 类注释「四、映射策略」。

### 2.2 改完转换器后的自检清单（四条都要过）

1. `mvn -o -DskipTests clean package` → `BUILD SUCCESS`，且 `target/generated-sources/annotations` 下的
   `*ConvertImpl` 数量**等于接口数量**（少一个就会启动报「找不到 Bean」）。
2. 构建日志里搜 `Unmapped target properties` → 应为 **0 条**。出现即代表真丢字段（多半是 VO 加了字段、
   转换器忘了搬），不是「可忽略的噪音」。
3. 生成物里**不应出现** `protected XxxVo aToB(Xxx)` 这类私有子映射方法——一旦出现，说明跨聚合映射漏写了
   `uses`，同一个字段的搬运代码被生成了两份。
4. 动过实体/VO 字段后，至少跑一次对应的读接口（列表 + 详情），确认返回值里字段有值而不是 `null`。

---

## 三、注释与代码风格（老师会看的部分）

1. **类头 javadoc**：写清中文用途 + `@author`（本人缩写）+ 表名。示例：

   ```java
   /**
    * 快照对象 eval_snapshot
    *
    * @author yly
    */
   ```

2. **方法 javadoc**：所有 public 方法写 `@param` / `@return`；涉及业务规则的，把规则编号写上（如 `BR-VERDICT-01`），评审时能直接对上需求文档。
3. **大括号换行**（若依风格）：类、方法、if/for 的左大括号**另起一行**，不用 K&R 风格。
4. **缩进 4 空格**，禁止 Tab。
5. **日志**：`private static final Logger log = LoggerFactory.getLogger(Xxx.class);`；异常必须 `log.error(msg, e)` 带堆栈。
6. **常量**：禁止魔法值。参数键、状态值、字典类型统一放 `support/constant` 下（如 `SztbParamKeys`）。
7. **枚举值统一小写**（`submitted`、`locked`），已定的大写编码（`P05`、`L1`）除外。

---

## 四、边界纪律（避免互相踩）

1. **谁的表谁写代码**：改别人的表结构，先在群里说；`schema` 变更走 `patch-*.sql` 脚本，不手工改线上库。
2. **B 线只读 A 线的这些表**（不得写）：

   | 表 | 用途 |
   | --- | --- |
   | `org_major` | 评审对象、清单条目归属 |
   | `dim_industry_chain` / `dim_chain_link` | 产业图评审对照 |
   | `dim_sample_enterprise` | **COI 冲突比对基准** |
   | `dim_anchor_scale` | 评分沿用量表版本 |
   | `eval_batch` | 评审窗口、每专业评委数、专家占比 |
   | `eval_submission` | 被评对象（**B 线可回填 `snapshot_id` 这一个字段**） |
   | `fill_chart_sheet` | 2026-11-01 表格填报模式：专家材料、清单方向、COI 预检只读表格原文（B 线只读） |

   > `eval_submission.snapshot_id` 是唯一允许 B 线写 A 线表的地方（T06-2 两阶段写入），除此之外一律只读。

3. **A 线只读 B 线的这些表**（不得写）：

   | 表 | 用途 |
   | --- | --- |
   | `eval_param_def` / `eval_param_value` | 阈值、权重等参数 |
   | `biz_file` | 附件元数据 |
   | `eval_snapshot` | 批次最新快照版本号（2026-10-05 登记，见下） |

   > `eval_snapshot` 这条是为 `eval_batch.snapshot_version`（前端批次列表「快照版本」列）补的：
   > 该列**没有任何写入方** —— B 线冻结快照时按第 2 条不得回写 A 线表，A 线自己也造不出
   > （版本号 = `v + 年份 + 参数 snapshot.date`，只有冻结那刻才知道），于是列恒为空、前端恒显示「—」。
   > 现改为 A 线在批次列表/详情展示时按 `batch_id` 批量取回该批次最新一条快照的版本号兜底补齐，
   > 读取点 `batch.mapper.EvalBatchSnapshotRefMapper`，只 SELECT。
   > 手写代码 `FillExpertScopeMapper`（读 B 线 `eval_expert_account` / `eval_review_assign`）
   > 属同类跨线只读，**待一并登记**。
4. **参数不硬编码**：阈值、权重、时限、白名单、上限一律读 `eval_param_*`（需求 2.4 明文要求）。
5. **不越界改模块**：`ruoyi-system`、`ruoyi-quartz`、`ruoyi-generator` 保持原样；确需改动（如给 `BaseEntity` 加 MP 注解）→ 改完立刻在群里说一声，对方拉取。
6. **共用远程库**：手工测试数据在名称或 `remark` 里加自己缩写（`[YLY]`），联调完清掉。

---

## 五、与本约定配套的文件

| 文件 | 内容 |
| --- | --- |
| `docs/api-contract.md` | 接口契约（响应体、分页、错误码、上传下载）—— 前置任务 P6 |
| `MYBATIS-PLUS.md` | MyBatis-Plus 底座改动记录与用法（本地文档，不进仓库） |
| `GIT-RULES.md` | 提交白名单/黑名单（本地文档，不进仓库） |
| `backend-division-v1.md` | 分工方案与逐模块任务清单 |
