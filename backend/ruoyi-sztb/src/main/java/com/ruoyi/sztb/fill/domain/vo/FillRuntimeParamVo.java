package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报运行时参数视图对象（模块 04）
 *
 * 这些值全部来自系统参数表，<b>由服务端下发、前端不得硬编码</b>：
 * 阈值一改要全局一致，写死在前端就会「同一条规则两个答案」。
 * <p>
 * 服务层若某项参数缺配置，取代码里的默认值并照样下发，不要下发 null——
 * 前端拿到 null 会退化成硬编码，等于把刚绕开的坑又踩回去。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报运行时参数")
public class FillRuntimeParamVo
{
    /** 挂起判定阈值（分钟） */
    @Schema(description = "挂起判定阈值（分钟，参数 ability.idleMinutes，默认 10）：距上次输入超过它就算挂起，"
            + "心跳上报的挂起秒数据此剔除", example = "10")
    private Integer idleMinutes;

    /** 低星提醒档位 */
    @Schema(description = "能力表低星提醒档位（参数 ability.tipBelowStar）：自评档位低于它则置软提醒，只提醒不拦截", example = "3")
    private Integer tipBelowStar;

    /** 每链条证据企业数下限 */
    @Schema(description = "每条链的证据企业数下限（BR-FILL-02，默认 3）", example = "3")
    private Integer chainEvidenceMin;

    /** 每链条龙头/配套企业数下限 */
    @Schema(description = "每条链含龙头或龙头配套企业的数量下限（BR-FILL-02，默认 1）", example = "1")
    private Integer chainDragonMin;

    /** 每岗位样本企业数下限 */
    @Schema(description = "每个岗位的样本企业数下限（BR-FILL-03，默认 3；不足只黄标不阻断提交）", example = "3")
    private Integer postSampleMin;

    /** 岗位数据来源类别数下限 */
    @Schema(description = "岗位「证据充分」所需的来源类别数下限（BR-FILL-03，默认 2）", example = "2")
    private Integer postSourceKinds;

    /** 填报耗时基准线（分钟） */
    @Schema(description = "填报耗时基准线（分钟，BR-FILL-08）：净编辑耗时超过它则置 help_flag 派帮扶工单", example = "600")
    private Integer elapsedBaseline;
}
