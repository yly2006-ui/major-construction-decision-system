package com.ruoyi.sztb.imp.domain.vo;

import java.util.ArrayList;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 一个指标的趋势序列（招生图 / 就业图的一行或一条曲线）
 *
 * 指标元信息取自 dim_indicator，数据点取自 imp_row_data。
 * 把两者拼在一起返回，是因为图需要的恰恰是「这一行叫什么、什么单位、越大越好还是越小越好、
 * 近 N 年是多少」这一整块 —— 拆成两个接口让前端自己对，只会把口径判断散到前端去。
 *
 * 下面这些字段是**前端渲染必须用、且不允许前端硬编码**的：
 * <ul>
 *   <li>{@code trendYears} —— 观察窗口年数（招生 5 / 就业 3），决定折线画几年；</li>
 *   <li>{@code direction} —— up 越大越好 / down 越小越好，决定曲线的"好"朝哪边；</li>
 *   <li>{@code refParamKey} + {@code refParamValue} —— 政策红线阈值（如去向落实率 60%），
 *       阈值走参数表不硬编码，前端按 refParamValue 画警戒线即可。</li>
 * </ul>
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "指标趋势序列")
public class ImpTrendVo
{
    /** 指标编码 */
    @Schema(description = "指标编码（dim_indicator.indicator_code）", example = "enroll.firstChoiceRate")
    private String indicatorCode;

    /** 指标名称 */
    @Schema(description = "指标名称", example = "第一志愿率")
    private String indicatorName;

    /** 单位 */
    @Schema(description = "单位", example = "%")
    private String unit;

    /** 指标方向 dict: eval_direction */
    @Schema(description = "指标方向，字典 eval_direction：up越大越好 / down越小越好", example = "up")
    private String direction;

    /** 趋势年数 */
    @Schema(description = "趋势观察年数（招生 5 / 就业 3），前端按它决定画几年", example = "5")
    private Integer trendYears;

    /** 口径说明 */
    @Schema(description = "口径说明（dim_indicator.caliber），用于图上或悬浮提示标注这一项怎么算的")
    private String caliber;

    /** 关联阈值参数键 */
    @Schema(description = "关联阈值参数键（如政策红线 redLine.employmentRate）；无关联时为 null", example = "redLine.employmentRate")
    private String refParamKey;

    /** 关联阈值参数的当前值 */
    @Schema(description = "关联阈值参数当前值（从 eval_param_def 取）；无关联或取不到时为 null", example = "60")
    private String refParamValue;

    /** 数据点（按年份升序） */
    @Schema(description = "数据点，按年份升序；该专业在此指标上无已入库数据时为空列表（不是 null）")
    private List<ImpTrendPointVo> points = new ArrayList<>();
}
