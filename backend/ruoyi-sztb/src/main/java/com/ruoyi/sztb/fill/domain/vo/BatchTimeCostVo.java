package com.ruoyi.sztb.fill.domain.vo;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次耗时分布视图对象（模块 04 / T04-7）
 *
 * 按模块聚合批次内全体册子的净编辑耗时，给「这个模块是不是普遍难填」提供判据。
 * moduleLabel 是<b>派生字段，由服务层回填</b>。
 * <p>
 * avgNet 是 BigDecimal 而不是 Integer：均值必然带小数，先取整再返回会让
 * 「3.4 与 2.6 都显示成 3」这类差异被抹掉，而模块优化恰恰看的就是这点差异。
 * <p>
 * <b>只出分位数与均值，不出个人排行</b>——BR-FILL-07 明写耗时不入个人考核，
 * 所以本 Vo 里没有负责人维度，cnt 只是样本数（用于判断这个均值可不可信）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次耗时分布视图对象")
public class BatchTimeCostVo
{
    /** 模块 dict: eval_comp_code */
    @Schema(description = "模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表", example = "P05")
    private String moduleCode;

    /** 模块中文标签（由服务层回填） */
    @Schema(description = "模块中文标签（由服务层按字典回填，前端直接展示）", example = "产业图")
    private String moduleLabel;

    /** 平均净编辑时长（分钟） */
    @Schema(description = "平均净编辑时长（分钟，保留 1 位小数；不做取整，模块优化的差异就在小数位）", example = "183.4")
    private BigDecimal avgNet;

    /** 最大净编辑时长（分钟） */
    @Schema(description = "最大净编辑时长（分钟）", example = "520")
    private Integer maxNet;

    /** 最小净编辑时长（分钟） */
    @Schema(description = "最小净编辑时长（分钟）", example = "45")
    private Integer minNet;

    /** 样本数 */
    @Schema(description = "样本数（统计到的册子数；cnt 太小时均值参考价值低）", example = "38")
    private Long cnt;
}
