# 四图一表 ↔ 库表映射核对

> 来源：甲方《专业布局思考——四图一表核心分析框架》PDF（10 页）+ 甲方给的 4 张示意图
> （集成电路/机器人 两张「专业与产业映射图」案例、招生 5 指标、就业 6 维度）
> 提出时间：2026-09-18 口述「每个专业填报完成后要能输出这么一些图表」
> 口径基准：`db-design-v1/schema-v1.2.sql`（58 张业务表，当前 v1.2）
> 核对时间：2026-09-19 ｜ 核对人：yly
>
> **结论速览：库表已支持，不需要新增关联表。**只有 2 处**字段级**待确认（都不是加表）、
> 1 处字典口径要对齐、B 线 1 处待补（快照 payload 不含四图内容）。

---

## 一、四图一表是什么（甲方原文口径）

| # | 图 | 甲方原话 | 甲方图的列结构 |
| --- | --- | --- | --- |
| 1 | **产业图** | 判断学校面向哪里（决定未来面向，但不能直接决定开设什么专业） | 产业链 → 典型企业 → 核心岗位 → 典型工作任务 → 知识模块 → 技能模块 → 核心课程 |
| 2 | **岗位图** | 判断企业真正需要什么人（岗位名称决定培养方向，岗位任务才决定课程/实训/能力标准） | 产业链（上/中/下游）→ 典型企业 → 岗位链 → 典型项目 → 技术能力链 → 课程链 |
| 3 | **招生图** | 判断专业有没有市场接受度，看近 3~5 年**五项指标** | ①招生计划完成率 ②第一志愿率 ③新生报到率 ④生源质量 ⑤转专业情况 |
| 4 | **就业图** | 验证专业是否真正有效，看**六个维度** + 政策红线 | ①专业对口就业率 ②进入重点企业比例 ③本地产业留存率 ④岗位稳定性 ⑤企业评价 ⑥职业成长空间；红线：去向落实率＜60%、对口就业率＜50% |
| 表 | **学校能力表** | 判断能不能做成（产业和岗位决定值不值得做，学校能力决定能不能做成） | 五维：师资 / 课程 / 实训 / 企业合作 / 成本 |

---

## 二、产业图逐列核对（7 列，全部有落点 ✅）

| 甲方图的列 | 库表落点 | 说明 |
| --- | --- | --- |
| 产业链 | `fill_industry_map.chain_id` → `dim_industry_chain` | 专业册子最多挂 2 条链（`seq_no`，BR-FILL-01） |
| 环节（甲方图里是产业阶段） | `fill_industry_map.link_id` → `dim_chain_link` | 受控环节序列（研发设计/原材料/零部件/制造/封装测试/系统集成/应用服务/数字化运营…），`link_order` 排序；另有 `school_position`（切入位置六分类）、`growth_link_id`（增长环节）、`tech_scenario`（技术场景）、`trend_text`（三年趋势研判） |
| 典型企业 | `fill_industry_evidence`（`ent_id` + `ent_role` + 佐证附件 `file_id`）→ `dim_sample_enterprise` | 链上证据企业 ≥3 家且龙头/配套 ≥1（BR-FILL-02）；企业挂链另有全局关系表 `dim_enterprise_chain` |
| 核心岗位 | `fill_post_map`（`chain_id` / `link_id` 已归位到链+环节） | 岗位必须属于已选链（BR-FILL-03）；`edu_req` 学历需求五档、`sample_count` 岗位样本企业数 |
| 典型工作任务 | `fill_post_map.post_task_desc` | 甲方原文就是「岗位任务才能决定课程/实训/能力标准」 |
| 知识模块 | `dim_capability_point.cap_type`（字典 `eval_cap_type`：**知识**/技能/素养） | 经 `fill_post_course_map.cap_id` 挂到岗位 |
| 技能模块 | 同上，`cap_type = 技能` | 一个字段区分「知识模块 / 技能模块」两列 |
| 核心课程 | `fill_post_course_map.course_id` → `dim_course`（`course_type` 通识/学科基础/专业核心/实践） | 同一行还带 `support_level`（强/中/缺）+ `gap_action`（缺口动作） |

> **三级映射**就是为这张图设计的：岗位 →（能力点）→ 课程，见 `dim_capability_point` 注释「三维映射的中间级」、
> `dim_course` 注释「三维映射的第三级」、`fill_post_course_map` 注释「岗位→能力点→课程三级映射」。

## 三、岗位图逐列核对（6 列，5 列有落点 + 1 列待确认）

| 甲方图的列 | 库表落点 | 状态 |
| --- | --- | --- |
| 产业链（上/中/下游） | `dim_chain_link`（环节序列，`link_order` 排序） | ✅ 口径待对齐，见第五节 |
| 典型企业 | `fill_post_enterprise`（`post_id` + `ent_id`，每岗样本 ≥3 家达标） | ✅ |
| 岗位链 | `fill_post_map` 多行（同一册子下按环节排列即成为「链」） | ✅ |
| **典型项目** | ⚠️ **无独立字段**；语义最接近 `fill_post_map.post_task_desc`（典型工作任务） | ⚠️ 待确认（见第五节，最多加 1 列，不加表） |
| 技术能力链 | `dim_capability_point`（经 `fill_post_course_map.cap_id`） | ✅ |
| 课程链 | `dim_course`（经 `fill_post_course_map.course_id`） | ✅ 分层口径待对齐 |

## 四、招生图 / 就业图：有落点，且不用建表

| 要素 | 落点 | 说明 |
| --- | --- | --- |
| 指标定义（11 项） | `dim_indicator` | `indicator_code` 举例就是 `enroll.complete_rate`；`page_code` 字典 `eval_comp_code` 直接分 **P05产业图 / P06岗位图 / P07招生图 / P08就业图 / P09能力表**；`caliber` 口径定义（BR-DICT-02 同指标口径唯一）；`trend_years` 注释写明「招生 5 年 / 就业 3 年」；`ref_param_key` 指向阈值参数 |
| 逐年指标值（3~5 年趋势） | `imp_row_data`（长表：指标 × 年份 × 维度） | `indicator_id` + `data_year` + `dim_key` + `value_num`；`compare_value`/`compare_year` 存省均等对标值；`quality_tag` 数据质量标签；索引注释原文「生成招生图/就业图趋势」 |
| 政策红线（去向落实率<60%、对口就业率<50%） | `dim_indicator.ref_param_key` → `eval_param_def`（`redLine.*`）+ `eval_rule_score.red_line_hit / red_line_items` | ⚠️ `redLine.*` 相关逻辑属 1.0 收口项（不启用），字段留表 |

## 五、企业 ↔ 产业的关联（本次专门核对的点）

**有，而且是两层**：

1. **全局主数据层**：`dim_enterprise_chain` —— 企业 × 产业链 × 环节三元关联
   （`ent_id` + `chain_id` + `link_id`（0=仅到链）+ `ent_role` 龙头/龙头配套/一般；
   唯一键 `uk_ec_ent_chain_link`；注释写明用途是「BR-CHAIN-04 证据企业数实时统计依据」）。
2. **专业填报层**：`fill_industry_evidence` —— 某专业册子在所选链上的**证据企业**
   （`map_id` + `ent_id` + `ent_role` + 佐证附件），是产业图「典型企业」列的直接来源。

⚠️ **曾经有、v1.2 被移除的一张**：`dim_major_enterprise`（专业-企业关联）。
校方 2026-09-15 决定「专业和企业的关联可以先不用」，59→58 表；连带影响已在
`scope-1.0-mapping.md` 标注：BR-ENT-02 无落地；BR-ENT-03「关联企业集」改为
**「岗位样本（`fill_post_enterprise`）∪ 产业证据（`fill_industry_evidence`）」两路聚合**；
BR-REV-04 COI 自动匹配仍可运行，但「签过协议、未进入上述两路」的企业匹配不出冲突，靠专家自报问卷兜底。

**所以：只有当甲方明确要求「产业图里要展示与该专业签过协议的企业」时，才需要恢复这张表**；
按现口径走两路聚合即可。

## 六、要不要改库表 —— 逐条结论

**不需要新增关联表。** 产业图涉及的 6 条关联路径全部已存在：

| 关联 | 承载表 |
| --- | --- |
| 专业册子 ↔ 产业链 | `fill_industry_map` |
| 专业册子 ↔ 证据企业 | `fill_industry_evidence` |
| 企业 ↔ 产业链/环节 | `dim_enterprise_chain` |
| 岗位 ↔ 产业链/环节 | `fill_post_map.chain_id` / `link_id` |
| 岗位 ↔ 样本企业 | `fill_post_enterprise` |
| 岗位 ↔ 能力点 ↔ 课程 | `fill_post_course_map`（三级映射） |
| 指标 ↔ 逐年数值 | `dim_indicator` + `imp_row_data` |

**需要确认的 3 处（都是口径/字段级，不是加表）**：

1. 岗位图的「**典型项目**」与「典型工作任务」是否同一份数据？若是 → 复用 `post_task_desc`（零改动）；
   若要分开 → `fill_post_map` 加 1 列（如 `project_desc`）。
2. 甲方图里「上/中/下游」与受控环节序列的对应关系：库里环节是受控节点 + `link_order`
   （研发设计→…→应用服务），要不要在字典里显式标出上/中/下游分层？
3. 岗位图「课程链」的 基础/核心/拓展 三层，与 `dim_course.course_type`（通识/学科基础/专业核心/实践）
   要不要对齐成同一套字典值？

## 七、B 线（模块 05-08）需要动的地方 —— 3 处，都不大

| # | 事项 | 位置 | 说明 |
| --- | --- | --- | --- |
| 1 | **快照 payload 不含四图一表** | `EvalSnapshotServiceImpl.freeze`（约 L130-163） | 现在只装 `submission` + `scoreSummaries` + `params` 三块。若甲方要求「审定/评审端能按快照看到四图」或要按快照复算，需把 `fill_industry_map / fill_industry_evidence / fill_post_map / fill_post_enterprise / fill_post_course_map / fill_ability_self` 打包进 payload（多拼几个 Map，改动小；注意 payload 参与 SHA-256 存证，改动后旧快照 hash 不可比） |
| 2 | **BR-GEN-01/02 未实现** | `eval_rule_score.enroll_level / employ_level` | 字段与实体都在，但全项目**没有任何代码写它们**（`fillDimLevels` 只填五维），现恒为 null。若招生图/就业图要参与判定，这是 B 线 06 的真实缺口；若 1.0 不动，请写进收口记录 |
| 3 | **跨线只读白名单没跟上代码** | `docs/backend-package-convention.md` §四 | 清单写的 B 线只读表只有 `org_major / dim_* / eval_batch / eval_submission`，但代码实际已在读 `fill_post_enterprise`、`fill_industry_evidence`（COI 用）→ 应补登记，避免被问「为什么读我的填报表」 |

**不需要动的**：四张图的**生成与展示**属 A 线填报模块（页面 P05 产业图 / P06 岗位图 / P07 招生图 /
P08 就业图 / P09 能力表）；能力表五维自评与校评已有完整落点（`fill_ability_self` + `dim_anchor_scale` + `eval_score_dim`），
B 线规则分已消费。招生/就业原始数据由教务 Excel 走导入域（`imp_*`）落库，B 线不写。
