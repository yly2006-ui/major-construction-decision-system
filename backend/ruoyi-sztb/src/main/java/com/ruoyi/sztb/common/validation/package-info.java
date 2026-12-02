/**
 * 校验分组共享约定（Bean Validation）
 *
 * <p>本包只放「跨模块共用」的校验分组标记，不放任何具体业务模块的 Bo：
 * <ul>
 *   <li>{@link com.ruoyi.sztb.common.validation.ValidateGroups.Create} —— 新增场景（归属字段必传）；</li>
 *   <li>{@link com.ruoyi.sztb.common.validation.ValidateGroups.Update} —— 修改场景（主键必传、归属字段由服务端回填）。</li>
 * </ul>
 *
 * <p>背景：Bo 复用新增/修改两个入口时，若把归属字段一律标 {@code @NotNull}，
 * {@code @Valid} 会先于 Service 拦截，导致「服务端随后 set null 的字段反而被强制要求传入」。
 * 详见 {@link com.ruoyi.sztb.common.validation.ValidateGroups} 正文。
 *
 * @author yly
 */
package com.ruoyi.sztb.common.validation;
