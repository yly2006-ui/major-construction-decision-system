package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 指标字典更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；indicatorCode 不可变更（传了必须与原值一致）。
 * 审计字段由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@Schema(description = "指标字典更新参数")
public class DimIndicatorUpdate {

    /** 指标ID */
    @NotNull(message = "指标ID不能为空")
    @Schema(description = "指标ID", example = "1")
    private Long indicatorId;

    /** 指标编码，如 enroll.complete_rate */
    @Size(max = 48, message = "指标编码长度不能超过 48 个字符")
    @Schema(description = "指标编码（uk_indicator_code 唯一），如 enroll.complete_rate", example = "enroll.complete_rate")
    private String indicatorCode;

    /** 指标名称 */
    @Size(max = 100, message = "指标名称长度不能超过 100 个字符")
    @Schema(description = "指标名称", example = "报到率")
    private String indicatorName;

    /**
     * 所属页面 dict: eval_comp_code
     *
     * **不传或传空串一律视为「不修改」**，保留原值。该字段由 indicatorCode 前缀决定，
     * 前端已不再编辑；传空串不会清空，也不会让指标从图上消失。
     */
    @Size(max = 16, message = "所属页面长度不能超过 16 个字符")
    @Schema(description = "所属页面，字典 eval_comp_code：P05产业图 / P06岗位图 / P07招生图 / P08就业图 / P09能力表。留空或空串表示不修改", example = "P07")
    private String pageCode;

    /** 口径定义（BR-DICT-02 同一指标口径唯一） */
    @Size(max = 500, message = "口径定义长度不能超过 500 个字符")
    @Schema(description = "口径定义（BR-DICT-02 同一指标口径唯一）", example = "实际报到人数/录取人数")
    private String caliber;

    /** 单位 */
    @Size(max = 20, message = "单位长度不能超过 20 个字符")
    @Schema(description = "单位", example = "%")
    private String unit;

    /** 数据来源 dict: eval_data_source */
    @Size(max = 20, message = "数据来源长度不能超过 20 个字符")
    @Schema(description = "数据来源，字典 eval_data_source：auto系统直取 / import导入 / manual人工填报", example = "import")
    private String dataSource;

    /** 正向/逆向 dict: eval_direction */
    @Size(max = 12, message = "方向长度不能超过 12 个字符")
    @Schema(description = "方向，字典 eval_direction：up越大越好 / down越小越好", example = "up")
    private String direction;

    /** 趋势年数（招生5年/就业3年） */
    @Schema(description = "趋势年数（招生5年/就业3年）", example = "5")
    private Integer trendYears;

    /** 关联阈值参数键（指向 eval_param_def.param_key） */
    @Size(max = 64, message = "关联阈值参数键长度不能超过 64 个字符")
    @Schema(description = "关联阈值参数键（eval_param_def.param_key，如 redLine.employmentMatchRate）", example = "redLine.employmentMatchRate")
    private String refParamKey;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
