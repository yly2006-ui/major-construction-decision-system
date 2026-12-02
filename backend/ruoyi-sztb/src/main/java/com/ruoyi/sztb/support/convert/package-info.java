/**
 * 08 参数 / 附件 / 审计（横切，A、B 两线共用）· 转换层
 *
 * <p>一个聚合（实体）一个映射接口，接口名 = 实体名 + {@code Convert}：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.support.convert.EvalParamDefConvert} —— eval_param_def 参数定义</li>
 *   <li>{@link com.ruoyi.sztb.support.convert.EvalParamValueConvert} —— eval_param_value 参数值（版本化）</li>
 *   <li>{@link com.ruoyi.sztb.support.convert.BizFileConvert} —— biz_file 业务附件</li>
 *   <li>{@link com.ruoyi.sztb.support.convert.BizAuditLogConvert} —— biz_audit_log 业务留痕</li>
 * </ul>
 *
 * <p>本模块未纳入映射接口的实体：{@code eval_param_log}（参数变更历史，只由服务端写入，
 * 对外历史查询直接读 {@code eval_param_value} 版本链）。本模块只读聚合占一半
 * （biz_file / biz_audit_log 无增改入参），因此这些接口没有 {@code toEntity(Bo)}。
 *
 * @author yly
 */
package com.ruoyi.sztb.support.convert;
