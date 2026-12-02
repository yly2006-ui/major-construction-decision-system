/**
 * 02 学年与批次（A 线，5 张表）
 *
 * eval_school_year / eval_batch / eval_batch_stage_log / eval_batch_stage_apply / eval_batch_major
 *
 * 核心规则：学年主时钟 is_current 切换；批次七阶段状态机
 * （prepare→filling→snapshot→reviewing→verdict→list_lock→archived）只能顺推；
 * 逆向迁移走审批流制（eval_batch_stage_apply 申请单：提交生成 pending → 审批通过才真正迁移），
 * 最终迁移仍写 eval_batch_stage_log 留痕；同年同类型批次只能有一个进行中（BR-ACAD-03）；
 * 新学年结转五类结果、观察期状态与未完成决策单任务。
 *
 * @author ocy
 */
package com.ruoyi.sztb.batch;
