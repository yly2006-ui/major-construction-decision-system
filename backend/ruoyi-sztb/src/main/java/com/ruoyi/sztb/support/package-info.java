/**
 * 08 支撑：参数/附件/审计（B 线，6 张表，横切 A/B 两线共用）
 *
 * eval_param_def / eval_param_value / eval_param_log / biz_file / biz_audit_log / sys_user_ext
 *
 * 核心规则：阈值/权重一律读 eval_param_* 禁止硬编码；
 * 附件上限 20MB、白名单校验、自动业务前缀，进快照后禁止物理删除；
 * 审计日志只可追加（应用账号仅 INSERT/SELECT）。
 *
 * @author yly
 */
package com.ruoyi.sztb.support;
