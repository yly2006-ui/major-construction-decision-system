package com.ruoyi.sztb.fill.domain.vo;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报耗时埋点视图对象（模块 04 / T04-7，展示用，不含审计字段）
 *
 * moduleLabel 是<b>派生字段，由服务层回填</b>（查 eval_comp_code 字典）。
 * <p>
 * eval_time_cost 表里只有 create_time / update_time 两列，都属审计语义，
 * 按全项目查询 VO 的统一口径不下发——前端要看的「什么时候开始填、什么时候交」
 * 由 openAt / firstSaveAt / submitAt 三个业务时间给出，比审计时间准确得多。
 * <p>
 * <b>BR-FILL-07 明写「不入个人考核」</b>：本表汇总口径只出均值与分位数，不出个人排行；
 * 本 Vo 是按册子×模块的明细，定位是「这份册子哪个模块最花时间」，不是「谁最慢」。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报耗时埋点视图对象")
public class TimeCostVo
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 模块 dict: eval_comp_code */
    @Schema(description = "模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表", example = "P05")
    private String moduleCode;

    /** 模块中文标签（由服务层回填） */
    @Schema(description = "模块中文标签（由服务层按字典回填，前端直接展示）", example = "产业图")
    private String moduleLabel;

    /** 首次打开时间 */
    @Schema(description = "首次打开时间")
    private Date openAt;

    /** 首次暂存时间 */
    @Schema(description = "首次暂存时间")
    private Date firstSaveAt;

    /** 提交时间 */
    @Schema(description = "提交时间")
    private Date submitAt;

    /** 暂存次数 */
    @Schema(description = "暂存次数（疑难度代理指标）", example = "12")
    private Integer saveCount;

    /** 净编辑时长（分钟） */
    @Schema(description = "净编辑时长（分钟，已剔除无操作挂起，BR-FILL-07）", example = "180")
    private Integer netMinutes;

    /** 挂起剔除时长（分钟） */
    @Schema(description = "被剔除的挂起时长（分钟）", example = "45")
    private Integer idleMinutes;
}
