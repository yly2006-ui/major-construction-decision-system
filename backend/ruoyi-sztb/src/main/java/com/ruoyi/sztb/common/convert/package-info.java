/**
 * 转换层共享约定（MapStruct）
 *
 * <p>本包只放「跨模块共用」的映射约定，不放任何具体聚合的映射接口：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.common.convert.SztbMapperConfig} —— 全模块统一的
 *       {@code @MapperConfig}（组件模型 + 未映射告警策略）与转换层命名规范正文。</li>
 * </ul>
 *
 * <p>具体聚合的映射接口请写在各自业务模块的 {@code convert} 包下：
 * {@code com.ruoyi.sztb.expert.convert}（05）/ {@code snapshot.convert}（06）/
 * {@code output.convert}（07）/ {@code support.convert}（08）。
 *
 * @author yly
 */
package com.ruoyi.sztb.common.convert;
