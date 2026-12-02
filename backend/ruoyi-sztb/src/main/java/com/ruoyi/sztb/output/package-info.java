/**
 * 07 输出与决策执行（B 线，7 张表）
 *
 * out_three_list / out_three_list_item / out_list_unlock_log
 * decision_order / decision_task / decision_task_log / eval_gap_task
 *
 * 核心规则：三张清单（重点强化/升级培育/限制撤销）生成与锁定，锁定后不可改。
 * 决策单台账 + 跨学年对比（decision_order.prev_order_id 链）。
 *
 * <p>以下能力当前未驱动，相关表与实体已建好但无调用方：
 * 「解锁申请 → 二级审批」（out_list_unlock_log）、SLA 超时升级、
 * 差异说明任务（eval_gap_task）。
 *
 * @author yly
 */
package com.ruoyi.sztb.output;
