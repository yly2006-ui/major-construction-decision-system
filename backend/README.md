# 高校专业建设年度评审决策平台（四图一表 · 1.0）

> 后端服务仓库。校方 ToB 项目：以「四图一表」为数据底座，跑通**学期评审闭环**——
> 数据导入 → 专业填报 → 专家评审 → 冻结快照 → 算规则分与审定 → 双闸门审核 → 出三张清单 → 派整改任务。
>
> 技术底座为 RuoYi-Vue 3.9.2 单体（MIT 协议）二次开发，业务代码集中在 `ruoyi-sztb` 模块。

---

## 一、技术栈

| 项 | 版本 / 说明 |
| --- | --- |
| 语言 / 编译级别 | Java 17（`maven.compiler.source/target` = 17） |
| 框架底座 | RuoYi-Vue 3.9.2（Spring Boot 3.5.16） |
| ORM | MyBatis-Plus 3.5.17 + PageHelper（分页） |
| 连接池 | Druid 1.2.28（`druid-spring-boot-3-starter`） |
| 映射转换 | MapStruct 1.5.5.Final（编译期生成实现类，规范见 `docs/backend-package-convention.md` §2.1/§2.2） |
| 接口文档 | Knife4j（OpenAPI3 · jakarta），启动后 `/doc.html` |
| 数据库 | MySQL（数据源见 `ruoyi-admin/src/main/resources/application-druid.yml`） |
| 构建 | Maven 多模块（`ruoyi-admin` / `framework` / `system` / `common` / `sztb` / `quartz` / `generator`） |
| CI | Jenkinsfile（`mvn clean package` + 镜像构建，推 `main` 触发平台部署） |

## 二、模块划分

`ruoyi-sztb` 内按业务线分包，两条线并行开发、互不越界，**八个业务模块均已实现**：

| 线 | 包 | 模块 | 状态 |
| --- | --- | --- | --- |
| **A 线** | `org` | 01 组织主数据（学院 / 专业 / 产业链 / 企业 / 课程 / 能力点 / 量表） | ✅ 已实现 |
| **A 线** | `batch` | 02 学年与批次（学年 / 批次 / 参评范围 / 阶段流转 / 快照守卫） | ✅ 已实现 |
| **A 线** | `imp` | 03 数据导入（导入批次 / 行数据 / 错误行 / 数据质检工单 / 异议处理） | ✅ 已实现 |
| **A 线** | `fill` | 04 填报四图一表（招生图 / 课程图 / 产业链图 / 能力自评 / 时间成本 / 册子提交与流转） | ✅ 已实现 |
| **B 线** | `expert` | 05 专家与评审（专家档案 / 企业关系 / 账号 / 评分 / COI） | ✅ 已实现 |
| **B 线** | `snapshot` | 06 快照与审定（冻结快照 / 规则分 / 审定 / 双闸门） | ✅ 已实现 |
| **B 线** | `output` | 07 输出与决策执行（三张清单 / 决策单 / 任务台账 / 驾驶舱） | ✅ 已实现 |
| **B 线** | `support` | 08 支撑（参数中心 / 附件 / 审计日志 / 用户与角色总览），横切两线共用 | ✅ 已实现 |

> 1.0 八个模块（01~08）已全部落地。`docs/module/` 目前只有 05~08 的模块说明，01~04 的说明文档待补。

> 跨线纪律：B 线只读 A 线的 `org_major` / `dim_*` / `eval_batch` / `eval_submission` 等表，
> 唯一例外是回填 `eval_submission.snapshot_id` 单字段；A 线只读 B 线的参数与附件表。详见 `docs/backend-package-convention.md` §四。

## 三、目录结构

```
ms-stu-pro409-backend/
├── ruoyi-admin/          # 启动模块、配置（application*.yml）
├── ruoyi-framework/      # 技术底座（MyBatis 配置、自动填充、权限、线程池）
├── ruoyi-system/         # 底座自带系统管理（用户/角色/菜单/字典/日志），不改
├── ruoyi-common/         # 公共工具与统一响应体（AjaxResult / BaseEntity）
├── ruoyi-sztb/           # ★ 业务模块：org / batch / imp / fill / expert / snapshot / output / support
│                         #   每个业务包内五层：domain · mapper · service · controller · convert
├── ruoyi-quartz/         # 定时任务（专家账号到期停用等）
├── ruoyi-generator/      # 代码生成器
├── docs/                 # 接口契约、包结构规范、模块说明、四图一表映射
│                         #   └ docs/tools/ 开发辅助脚本（导入模板生成器、POJO 批量生成脚本）
├── sql/                  # 数据库变更脚本（变更留档；重建/换环境时才需执行，见第四节）
└── Jenkinsfile           # CI（mvn clean package + 镜像构建，推 main 触发平台部署）
```

## 四、快速开始

```bash
# 0. 仅「重建数据库 / 搭新环境」时需要：按文件名日期顺序执行 sql/ 下的脚本
#    （菜单与角色授权不在代码里；日常开发共用远程库，无需执行）

# 1. 构建（离线，跳过测试）
mvn -o -DskipTests clean package

# 2. 启动（宿主会注入 SERVER__PORT 且该端口常被占用，务必显式指定端口）
java -jar ruoyi-admin/target/ruoyi-admin.jar --server.port=18080

# 3. 打开接口文档
#    http://localhost:18080/doc.html
```

**接口文档调试务必先配鉴权**：`/login` 取 token 后，在 Knife4j「文档管理 → 全局参数」加
`Authorization: Bearer <token>`，否则业务接口一律 401（不是权限配错）。

演示账号（密码 `admin123`，除非另注）：

| 角色 | 账号 | 说明 |
| --- | --- | --- |
| 超级管理员 | `admin` | 拥有全部权限 |
| 校领导 / 教务处 / 学院管理员 / 专业负责人 | `leader01` / `office01` / `college01` / `major01` | 双闸门与清单流程 |
| 评审专家 | `expert01` | 密码同校内账号 `admin123` |
| 评审专家（手机号登录） | `13905010002` ~ `13905010006` | 初始密码 `Expert@2026` |

> 角色已归一（2026-09-23）：原先存在两个同名「教务处」角色（`academic_office` 101 与
> `academic` 107），现已**停用 101**、教务处统一为 `107 academic`，并将该角色数据范围
> 修正为「全部数据」。详见 `sql/2026-09-23-role-101-107-merge.sql`。
>
> 角色再收敛（2026-09-27）：系统按设计指南为 **6 角色模型**，建库时实现侧多建的
> `dean`（院长，108）已退役——其 24 条 B 线菜单并入 `college_admin(102)` 后停用，
> 核实 0 引用后删除空壳。详见 `sql/patch-20260927-retire-dean-role.sql` / `patch-20260927-delete-role-108.sql`。
>
> 废弃角色清理收尾（2026-10-01）：底座自带的 `common`（2，全程未使用）与已停用的
> `academic_office`（101）核实零引用后**物理删除**，角色归一至此彻底收尾——现役角色
> 仅剩 6 角色模型内的 6 个。详见 `sql/2026-10-01-role-2-101-cleanup.sql`。

### 数据库变更脚本（`sql/`）

> **日常开发不用管这里。** 团队共用同一套远程数据库，变更都已经应用在上面了。

`sql/` 是**数据库变更留档**，只在下面这些场景才需要按文件名日期顺序执行：

- 重建数据库
- 搭建一套新环境（换机器 / 换库）
- 把这套系统复制给别人部署

**为什么必须留档**：菜单、角色授权、字典项 **都不在代码里，而在数据库**。目前有 270+ 条菜单
和多角色的授权矩阵，靠手工配不出来；缺了这些脚本，重建出来的环境会出现「菜单不显示」或
「接口 403」这类看起来像代码 bug 的问题。

| 脚本 | 作用 |
| --- | --- |
| `2026-09-21-review-progress-menu.sql` | 新增「评审进度」菜单并授权教务处 |
| `2026-09-23-verdict-dict-listclass-fix.sql` | 审定类别字典的标签颜色修正 |
| `2026-09-23-threelist-grant-leader.sql` | 三张清单授权校领导（设计稿要求「校领导/教务处」） |
| `2026-09-23-menu-parent-chain-fix.sql` | **菜单父链修复**：补目录级授权，解决多角色 B 线菜单整体不显示 |
| `2026-09-23-role-btn-perm-fix.sql` | 补按钮权限：专家 COI 提交、专业负责人附件上传 |
| `2026-09-23-role-101-107-merge.sql` | 归一两个重名「教务处」角色 |
| `patch-20260927-retire-dean-role.sql` | 废除冗余「院长」角色：菜单并入学院管理员，摘除用户挂靠并停用 |
| `patch-20260927-review-progress-dean.sql` | 评审进度接口授权学院角色（组件级调用，不开侧边栏入口） |
| `patch-20260927-delete-role-108.sql` | 物理删除已停用且零引用的 108 dean 空壳角色 |
| `2026-09-28-user-role-overview.sql` | 「用户与角色总览」页按钮权限 + 系统管理员补授学院/专业列表权限 |
| `2026-10-01-role-2-101-cleanup.sql` | 物理删除零引用的废弃角色 `common`(2) 与已停用的 `academic_office`(101)，角色归一收尾 |

每个脚本头部都写了「为什么需要 / 影响面 / 执行前自检」，尾部带**回滚语句**；均为增量脚本，
重复执行前先跑头部自检（`(role_id, menu_id)` 是联合主键，重复插入会报主键冲突）。

> 注意：`sql/` 只收录**上线后的增量变更**。RuoYi 系统表与业务表的建库 DDL 基线以远程库
> 现状为准，不在本仓库内——重建环境请先与团队确认基线导出方式，再依序重放上述脚本。

## 五、文档索引

| 想看什么 | 文件 |
| --- | --- |
| 接口契约（响应体 / 分页 / 错误码 / 上传下载 / 鉴权） | `docs/api-contract.md` |
| 包结构与命名规范、转换层规范与自检清单 | `docs/backend-package-convention.md` |
| 各模块业务规则（定位 / 数据模型 / 接口清单 / 核心流程 / 参数依赖 / 收口记录） | `docs/module/MODULE-0X-DESCRIPTION.md`（05/06/07/08） |
| 四图一表 ↔ 库表映射核对（甲方图表需求 → 表/字段落点） | `docs/four-maps-schema-mapping.md` |
| 数据库变更脚本（菜单 / 角色授权 / 字典修正） | `sql/` —— 变更留档，重建环境时执行（说明见第四节） |

> `B-LINE-PLAN.md` / `B-LINE-PLAN-LATEST.md` / `B-LINE-AUDIT-V2.md` / `MEETING-CHECKLIST-VERIFIED.md` /
> 审计报告（`AUDIT-B-LINE-*`）/ `MVP-VS-B-LINE-DIFF.md` / 各类 API 测试报告等属于**本地工作文档**
> （已加入 `.gitignore`，不进仓库），工程说明以 `docs/` 下文件为准。

## 六、权限体系与授权自查

`sys_menu` 是**三层结构**，授权一律落到 `sys_role_menu`：

| 类型 | 含义 | 例 |
| --- | --- | --- |
| `M` 目录 | 菜单分组容器，不绑权限串 | 评审决策 / 输出与决策执行 |
| `C` 页面 | 前端页面，绑权限串，**决定菜单里出不出现** | 三张清单 `sztb:list:list` |
| `F` 按钮 | 页面内按钮，绑权限串，**决定按钮能不能点** | 冻结快照 `sztb:snapshot:freeze` |

**改授权后必须过三层自查**（少一层就会出现「后端测着通、前端看不到或点不了」）：

1. **串存在性** —— 代码里 `@PreAuthorize` 用的权限串，`sys_menu` 里有没有对应菜单？
2. **角色覆盖** —— 对照前端页面清单的「可见角色」列，该给的角色都给了吗？
3. **父链完整性** —— 该角色有没有**父目录**的授权？底座 `getChildPerms(menus, 0)` 从 `parent_id=0`
   **递归**挂树，**父目录未授权则子菜单一律不显示**（权限串已授、接口直调通也没用）。

**验证要验两个接口**，别只验一个：

- `GET /getInfo` → `permissions` 管「接口能不能调」
- `GET /getRouters` → 管「菜单出不出来、按钮有没有」（**前端真正读的是它**）

> 反面教材：2026-09-23 只补了「三张清单」子菜单授权就以为完事，结果顶层目录 `2000 评审决策`
> 没授权给校领导，菜单照样不显示——补子菜单必须同时确认父链。

## 七、开发约定

1. **包结构**：业务代码放 `ruoyi-sztb` 对应模块包；技术底座放 `ruoyi-framework`；公共工具放 `ruoyi-common`；
   `ruoyi-system` / `ruoyi-quartz` / `ruoyi-generator` 保持原样不改。
2. **接口风格**：与底座一致——`/sztb/**` 路径、动词化（`/list`）、统一响应体 `R` + `PageResult`、
   HTTP 状态恒 200、`code` 表达业务结果；入参 `XxxQueryDto`（禁止实体当查询对象），响应 `XxxVo`。
3. **校验分层**：格式校验放 Bo 注解 + Controller `@Valid`；业务校验（状态机 / 幂等 / 查重 / 字典）留 Service。
4. **参数不硬编码**：阈值、权重、时限、上限一律读 `eval_param_*` 参数表。
5. **改动后自检**：`mvn -o -DskipTests clean package` 必须成功；转换器相关改动按
   `docs/backend-package-convention.md` §2.2 四条清单过一遍（编译期应当零告警）。
6. **分支策略**：`dev` 日常高频提交；`main` 只收「功能完整 + 编译通过 + 冒烟通过」的稳定版，
   推 `main` 会触发平台部署，按节奏低频合并。
7. **注释规范**：类头写清中文用途与 `@author`；涉及业务规则的方法注明 BR 编号，便于与需求文档对照。
