/**
 * 07 输出与决策执行（B 线）· 转换层
 *
 * <p>一个聚合（实体）一个映射接口，接口名 = 实体名 + {@code Convert}：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.output.convert.OutThreeListConvert} —— out_three_list 三张清单</li>
 *   <li>{@link com.ruoyi.sztb.output.convert.OutThreeListItemConvert} —— out_three_list_item 清单条目（只读）</li>
 *   <li>{@link com.ruoyi.sztb.output.convert.DecisionOrderConvert} —— decision_order 决策指令单</li>
 *   <li>{@link com.ruoyi.sztb.output.convert.DecisionTaskConvert} —— decision_task 整改任务</li>
 * </ul>
 *
 * <p>本模块未纳入映射接口的实体：{@code decision_task_log} / {@code out_list_unlock_log} /
 * {@code eval_gap_task}（当前无对外增改入参，也不产生 Vo 需求）。
 *
 * @author yly
 */
package com.ruoyi.sztb.output.convert;
