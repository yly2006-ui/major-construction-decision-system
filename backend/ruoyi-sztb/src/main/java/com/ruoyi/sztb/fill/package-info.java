/**
 * 04 填报（四图一表）（A 线，9 张表）
 *
 * eval_submission / eval_submission_log / eval_time_cost / fill_industry_map
 * fill_industry_evidence / fill_post_map / fill_post_enterprise / fill_post_course_map
 * fill_ability_self
 *
 * 核心规则：产业图 ≥2 条链且不设上限（2026-10-12 起，原为 ≤2 条）、
 * 六分类切入位置单选、趋势研判 ≤500 字；
 * 岗位图每岗样本企业 ≥3 家、每链证据企业 ≥3 家且含龙头/配套 ≥1 家（BR-FILL-01/02/03）；
 * 能力表五维自评按锚点量表选档 + 说明 + 佐证；岗位→能力点→课程三级映射；
 * 提交即锁（eval_submission 是交接给 B 线的唯一点）；退回需填理由；耗时埋点剔除挂起。
 *
 * =====================================================================
 * 落地进度（2026-09-23）
 * =====================================================================
 *
 * 批次 1（T04-1 ~ T04-6）：册子生成、产业图、岗位图、能力表、三级映射、提交即锁与退回。
 * 批次 2（T04-7 / T04-8）：耗时埋点、四类软提醒。
 *
 * 表结构：9 张表已在 schema-v1.2.sql 建好并存在于共享开发库，本模块只写代码，不写建表 SQL。
 * 结构内省参考见 sql/sztb-schema-m04-fill-ref.sql；菜单权限见 sql/sztb-seed-a-line-m04.sql。
 *
 * =====================================================================
 * 状态机（本模块最需要先看懂的一段）
 * =====================================================================
 *
 * <pre>
 * draft ──submit──> college_audit ──collegePass──> locked ──(B线冻结)──> snapshot
 *   ↑                     │
 *   │                  collegeReject
 *   └──── unlock ──── rejected ──(编辑后) submit ──> college_audit
 * </pre>
 *
 * <b>submit 直落 college_audit，而不是 submitted</b>——这是本模块的一处刻意取舍：
 * 字典 eval_submission_action 的 7 个动作里<b>没有「开始审核」</b>，college_audit 只能由 submit 到达；
 * BR-FILL-05 原文也写「提交后进入学院审核中」。submitted 是 briefing 遗留值，
 * 本模块永不写入，但读取白名单包含它（B 线 javadoc 亦将 submitted 归入「尚未通过院审」）。
 * B 线 {@code EvalSnapshotServiceImpl} 只判 locked，两种取法对它都安全。
 *
 * 动作取值：本模块写 save / submit / college_pass / college_reject / unlock。
 * <b>lock 与 snapshot 本轮不做</b>——lock（教务处在截止日强制锁）无需求归属且会绕过院审；
 * snapshot 由 B 线冻结快照时写入，A 线只需保证 locked 可达。
 *
 * collegePass 落 locked 后，B 线 {@code EvalSnapshotServiceImpl.freeze} 才允许冻结快照，
 * 因此这条路径是 A→B 交接链路的必经环节，不能省。
 *
 * =====================================================================
 * 与 B 线的边界
 * =====================================================================
 *
 * 1. eval_submission 属 A 线。B 线 snapshot 包另有一个同名只读映射
 *    （{@code com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission}，只映射 9 个字段），
 *    其 javadoc 明写「本表属 A 线，B 线一律只读」，唯一例外是冻结快照时回填 snapshot_id。
 *    因此本包建立完整实体符合既定边界，不是重复。
 *
 * 2. B 线已在读 fill_industry_map（COI 自动匹配）与 fill_post_course_map
 *    （课程/能力点删除守卫）——<b>这两张表的列名与语义已冻结，不要改名或改语义</b>。
 *    按预期，本模块删除 fill_post_course_map 行会解开对应的课程删除守卫。
 *
 * 3. 快照 payload 目前不含四图一表（{@code EvalSnapshotServiceImpl} 只装
 *    submission + scoreSummaries + params）。若甲方要求「审定/评审端按快照看四图」，
 *    需要把本模块的 6 张 fill_* 表打包进 payload。<b>本轮 A 线只提供
 *    GET /sztb/fill/submission/package/{id} 供 B 线调用，未改 B 线 freeze</b>——
 *    payload 参与 SHA-256 存证，改动后旧快照 hash 不可比，必须与 B 线一起决定是否重算。
 *
 * =====================================================================
 * 已知缺口（有据可查，不是遗漏）
 * =====================================================================
 *
 * 1. <b>BR-FILL-06（自评与校评档位差 ≥2 生成差异说明任务）本模块不做</b>。
 *    校评发生在快照定格之后，A 线在填报时物理上算不出档位差；
 *    eval_gap_task 实体在 B 线 output 包，其 javadoc 亦写明「当前无任何调用方」。
 *    A 线的职责边界是保证 fill_ability_self.scale_version 落库（BR-DICT-05 量表版本化），
 *    使 B 线日后可复算。参数 score.dimGapWarn=2 已在库，等 B 线消费。
 *
 * 2. <b>BR-FILL-08（超基准线派发数据治理帮扶工单）只做了一半</b>：1.0 只落
 *    eval_submission.help_flag 并在台账可筛，<b>不真的派工单</b>——
 *    现有 dq_ticket 是数据导入口径，语义不符，没有可落的表。
 *    另：参数 ability.elapsedBaseline 库中默认 480 分钟（=1 人·天），
 *    而 BR-FILL-08 写的是「≤2 人·天/专业」（=960 分钟），差一倍，阈值偏松会漏派帮扶，
 *    待甲方给准数。
 *
 * 3. <b>耗时埋点的净编辑时长口径是设计决定，需求文档未定义公式</b>。
 *    eval_time_cost 没有 last_heartbeat 之类的时间戳列，服务端无状态可存，
 *    故采用「前端累加、随暂存上报增量」：编辑器内判定活跃秒数与挂起秒数
 *    （阈值 = 参数 ability.idleMinutes，默认 10 分钟，由服务端下发，前端不得硬编码），
 *    暂存请求带上两个增量，服务端按 (submission_id, module_code) upsert 累加。
 *    另因该表无 create_by 无法追责，服务层对单次增量与总量做了 clamp 防刷。
 *
 * 4. <b>bias_warn_flag（岗位与切入环节偏离）的口径是设计决定</b>。
 *    库里没有「环节 → 切入位置六分类」的映射表，无法做真正的语义匹配。
 *    1.0 取可实现的替代口径：岗位落在的环节既不是切入环节也不是增长环节即判偏离。
 *    待甲方确认是否要建映射表。
 *
 * 5. <b>fill_industry_map.link_id 的必填性</b>：库中该列可空，但按原型口径在提交校验里
 *    当必填处理（BR-FILL-01 原文只强调了 school_position 必填）。待甲方确认。
 *
 * 6. 同理 fill_post_map 的 chain_id / link_id / edu_req 在库中均可空，
 *    必填性全部由服务层校验兜住，不能指望数据库约束。
 *
 * =====================================================================
 * 几个容易踩的结构性坑
 * =====================================================================
 *
 * - <b>fill_industry_evidence 与 fill_post_enterprise 都没有 submission_id</b>，
 *   按册子统计必须 join 父表（fill_industry_map / fill_post_map），不能假设直取。
 * - <b>eval_submission_log 不可继承 BaseEntity</b>：没有任何审计四字段，
 *   只有 NOT NULL 的 operate_time，必须显式赋值。同模块 03 的 imp_error_row 踩过的坑。
 * - <b>eval_time_cost 不可继承 BaseEntity</b>：只有 create_time / update_time，
 *   既无 create_by / update_by 也无 remark，且两列在库中无默认值、无自动填充，必须显式赋值。
 * - <b>fill_post_course_map.course_id 是 NOT NULL DEFAULT 0，0 表示「暂无对应课程」</b>。
 *   原设计允许可空，但可空会让唯一键对 NULL 行失效（MySQL 唯一索引不约束 NULL）。
 *   因此入参不要用 null 表达「暂无课程」，要用 0；前端下拉必须给 value=0 的选项。
 * - 9 张表都没有 del_flag，本模块不做逻辑删除。
 * - eval_submission 除 uk_sub_batch_major 外还有 <b>uk_sub_code</b> 唯一键，
 *   册子编码生成必须逐号试探，不能只算 max+1（历史册子清理后序号会断档）。
 *
 * =====================================================================
 * 行级权限
 * =====================================================================
 *
 * 不走若依的 {@code @DataScope}（它挂在 org_college.dept_id 上，角色数据权限一配错即越权），
 * 而是在台账 list 里按「先看专业绑定、再看学院绑定、都没有才放开」的顺序手工收窄：
 * 专业负责人（sys_user_ext.major_id 非空）只看自己专业那一份；
 * 学院用户（college_id 非空）看本院；教务处/校领导两者皆空，看全部。
 * 方向是 fail-closed——拿不准时少给看，不给多看。
 *
 * @author ocy
 */
package com.ruoyi.sztb.fill;
