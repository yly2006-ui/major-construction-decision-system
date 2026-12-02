package com.ruoyi.sztb.fill.validate;

/**
 * 填报校验结论的级别（模块 04）
 *
 * <p><b>这一个枚举就是「硬校验」与「软提醒」的分界线</b>：
 * <ul>
 *   <li>{@link #BLOCK} —— 硬校验。不通过则<b>阻断提交</b>，但<b>不阻断暂存</b>：
 *       四图一表都允许存草稿，专业可以边填边看红标，不必一次填完。</li>
 *   <li>{@link #WARN} —— 软提醒。永远不阻断提交，只把结论写进对应的 flag 列，
 *       前端渲染成黄标。BR-FILL-03 原文「不足黄色标记并影响评审证据分」即此意。</li>
 * </ul>
 *
 * <p>判据来自需求文档与库表注释：{@code fill_post_map.sample_ok_flag} 注释写「不足黄标」、
 * {@code edu_warn_flag} 写「软提醒不拦截」、{@code fill_ability_self.sys_tip_flag} 写「只提醒不拦截」、
 * {@code bias_warn_flag} 写「软提醒，不卡提交」。
 *
 * @author ocy
 */
public enum FillCheckLevel
{
    /** 硬校验：不通过阻断提交 */
    BLOCK,

    /** 软提醒：只标记不阻断 */
    WARN
}
