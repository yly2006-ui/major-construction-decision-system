/**
 * 03 数据导入与质量（A 线，5 张表）
 *
 * imp_batch / imp_row_data / imp_error_row / dq_ticket / dq_objection
 *
 * 核心规则：招生/就业 Excel 四步导入（上传→校验→差异确认→定格入库）；
 * 六类校验规则，失败行不出库，不覆盖既有数据；
 * 招生/就业指标 × 近 5 年 / 近 3 年统一落 imp_row_data 长表
 * （需求原文是「招生五指标、就业六维」，但 dim_indicator 里两类各只有 4 个指标种子，
 *   实际落库为 4×5 / 4×3；缺的那几个指标属模块 01 的种子缺口，不在本模块补）；
 * 脏数据工单闭环（有责任人、有时限）；口径异议专业发起、教务处 5 个工作日核复留痕；
 * 数据重导属敏感操作，需二级审批。
 *
 * <b>落地进度（2026-09-21）—— 5 张表全部落地：</b>
 * <pre>
 *   ✅ imp_batch / imp_row_data / imp_error_row   四步流程 + 校验 + 差异报告
 *   ✅ dq_ticket                                  脏数据工单：派单（责任人+时限）→ 处理 → 闭环，超时升级、闭环率
 *   ✅ dq_objection                               口径异议：专业发起 → 教务处 5 个工作日核复
 * </pre>
 *
 * <b>2026-09-29 补齐：六类校验至此全部落地。</b>
 * BR-DQ-02 的第六类「环比突变 &gt; 15% 人工复核勾选」由
 * {@link com.ruoyi.sztb.imp.validate.DqMutationCheck} 实现。当日拍板的两个口径：
 * <ol>
 *   <li><b>基准</b>取「同专业 + 同指标 + 同维度 + 上一数据年份」的值，
 *       本批自己的行与库中已入库的行都算基准；不按学年 / 数据类型过滤
 *       （data_year 是绝对年份，跨学年的上一期仍是上一期）。</li>
 *   <li><b>落点是软提醒</b>，进差异报告（imp_batch.diff_json 的 mutationWarnings），
 *       行照常入库。阈值走参数 imp.mutationThreshold（默认 15%）。
 *       所以它<b>不在这条规则链上</b>——改写 verdict 会把真实的大幅波动误判成失败行。</li>
 * </ol>
 *
 * <b>已知缺口（有据可查，不是漏写）：</b>
 * <ol>
 *   <li><b>BR-SYS-04 数据重导二级审批未实现</b> —— imp_batch 的 reimport_flag /
 *       second_approve_by / second_approve_time 三列留表不消费。1.0 的重导替代做法是先 reject 再重传。</li>
 *   <li><b>BR-DQ-04 红线预扫描未实现</b> —— **不只是「等数据」，是当前没有任何实现方**：
 *       2026-09-27 全仓库核对，除本模块自身外无一处代码读 imp_row_data
 *       （fill / output / snapshot / expert 均无引用）；B 线 IDashboardService 反而把
 *       redLineWarnCount 列进了 notInScope（「设计稿里的红线预扫描不在范围内」）。
 *       所以该表现在已有 32 行数据，红线仍然不会命中。归属 B 线，此处记录备查。</li>
 * </ol>
 *
 * <b>第二轮（2026-09-21）补上的 T03-4 / T03-5，1.0 范围内的收口：</b>
 * <ol>
 *   <li><b>工单 SLA 没有定时任务</b> —— eval_sla_task 的调度是 2.0 恢复点（见其 javadoc），
 *       所以「超时升级」是**人工动作**：先用 overdueFlag=1 筛出超时工单，再点升级。
 *       工单自己的时限（sla_due_at）是算准的，缺的只是自动触发。</li>
 *   <li><b>工作日不算法定节假日</b> —— 库中没有节假日日历表，SztbWorkdayUtil 只跳周六周日，
 *       春节、国庆这类长假会让到期日偏早。时限用于提醒与逾期清单，不阻断任何操作。</li>
 *   <li><b>dq_objection.submission_id 不做外键校验</b> —— 它指向模块 04 的 eval_submission。
 *       模块 04 现已落地（实体 com.ruoyi.sztb.fill.domain.entity.EvalSubmission），
 *       补校验的前置条件已具备，但本模块当前仍只存值不校验；字段可空。</li>
 *   <li><b>闭环率只是本模块的一个只读接口</b>（GET /sztb/imp/ticket/stats）——
 *       「进驾驶舱」的展示在 B 线模块 07，依赖方向与 BR-DQ-04 一致：B 线来读 A 线的表，
 *       A 线不主动推数据。</li>
 * </ol>
 *
 * 模块定位：本模块是「招生图（P07）/ 就业图（P08）的数据来源」—— 教务处把 Excel 导进来，
 * 落成 imp_row_data 长表，模块 04 填报只读它。所以这里的数据一旦入库就是证据链的一环：
 * 三张表**都没有 del_flag**，行带 source_row_no 可回溯到源文件行号。
 *
 * @author ocy
 */
package com.ruoyi.sztb.imp;
