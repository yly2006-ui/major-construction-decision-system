# 高校专业建设年度评审决策平台（四图一表）

面向高校的专业建设评审系统，以「四图一表」为数据底座，覆盖 **数据导入 → 专业填报 → 专家评审 → 快照冻结 → 规则算分 → 双闸门审定 → 清单输出 → 整改任务** 的完整评审闭环。

> 团队协作项目，本人承担核心全栈开发：前端页面与交互、后端业务模块、接口联调和部署脚本。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5、MyBatis-Plus、Druid、MapStruct、Knife4j（OpenAPI3）、MySQL |
| 前端 | Vue 3、Element Plus、Pinia、Vue Router、Axios、ECharts、Vite |
| 工程 | Maven 多模块、Jenkinsfile CI、Dockerfile |

## 目录结构

```
.
├── backend/                 # Spring Boot 多模块后端
│   ├── ruoyi-admin/         # 启动模块与配置（application*.yml）
│   ├── ruoyi-common/        # 公共工具、统一响应体
│   ├── ruoyi-framework/     # 权限、拦截器、线程池等基础设施
│   ├── ruoyi-system/        # 系统管理（用户 / 角色 / 菜单 / 字典）
│   ├── ruoyi-sztb/          # ★ 专业建设业务模块（8 个业务域）
│   ├── ruoyi-quartz/        # 定时任务
│   ├── ruoyi-generator/     # 代码生成
│   ├── sql/                 # 数据库建表与初始化脚本
│   └── docs/                # 接口契约、模块说明、包结构规范
└── frontend-admin/          # Vue 3 管理端
    └── src/views/           # 组织、批次、填报、评审、快照、输出、驾驶舱等页面
```

## 功能模块

| 业务域 | 说明 |
| --- | --- |
| 组织主数据 | 学院、专业、产业链、企业、课程、能力点、量表 |
| 学年与批次 | 学年、评审批次、参评范围、阶段流转、快照守卫 |
| 数据导入 | 导入批次、行数据、错误行、数据质检工单、异议处理 |
| 四图一表填报 | 招生图、课程图、产业链图、能力自评、时间成本、册子提交 |
| 专家与评审 | 专家档案、企业关系、账号、评分、利益冲突（COI） |
| 快照与审定 | 冻结快照、规则分计算、人工审定、双闸门 |
| 输出与决策 | 三张清单、决策单、整改任务台账、驾驶舱 |
| 支撑中心 | 参数中心、附件、审计日志、用户与角色总览 |

## 快速开始

后端：

```bash
cd backend
mvn -DskipTests clean package
java -jar ruoyi-admin/target/ruoyi-admin.jar --server.port=18080
# 接口文档：http://localhost:18080/doc.html
```

前端：

```bash
cd frontend-admin
npm install
npm run dev
```

数据库脚本位于 `backend/sql`，按文件名日期顺序执行即可完成初始化。

## 环境变量

配置中的密码、密钥均通过环境变量注入，本地运行时需要先设置（示例见 `.env.example`）：

| 变量 | 说明 |
| --- | --- |
| `MYSQL_HOST` / `MYSQL_PASSWORD` | 数据库地址与密码 |
| `JWT_SECRET` | 登录令牌签名密钥 |
| `DRUID_PASSWORD` | Druid 监控台登录密码 |
| `MAIL_PASSWORD` | 邮件服务授权码 |
| `NACOS_PASSWORD` | 注册配置中心密码（如启用） |
