package com.ruoyi.sztb.org.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 指标字典新增参数
 *
 * 主键 indicator_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * 跨表校验（字典是否命中）在 service 层完成，此处只拦截必填与长度。
 *
 * @author ocy
 */
@Data
@Schema(description = "指标字典新增参数")
public class DimIndicatorCreate {

    /** 指标编码，如 enroll.complete_rate */
    @NotBlank(message = "指标编码不能为空")
    @Size(max = 48, message = "指标编码长度不能超过 48 个字符")
    @Schema(description = "指标编码（uk_indicator_code 唯一），如 enroll.complete_rate", example = "enroll.complete_rate")
    private String indicatorCode;

    /** 指标名称 */
    @NotBlank(message = "指标名称不能为空")
    @Size(max = 100, message = "指标名称长度不能超过 100 个字符")
    @Schema(description = "指标名称", example = "报到率")
    private String indicatorName;

    /**
     * 所属页面 dict: eval_comp_code
     *
     * 一般情况下**不用传**：服务端按 indicatorCode 的前缀自动判定（enroll.* → P07 招生图、
     * employ.* → P08 就业图、industry.* → P05、post.* → P06、ability.* → P09、
     * verdict.* → P10、review.* → P11、batch.* → P11a）。传了则以传的为准，但仍需命中字典。
     * 留空且前缀认不出来时不报错，该指标不会出现在任何图上。
     */
    @Size(max = 16, message = "所属页面长度不能超过 16 个字符")
    @Schema(description = "所属页面，字典 eval_comp_code：P05产业图 / P06岗位图 / P07招生图 / P08就业图 / P09能力表。**可留空**，留空时按指标编码前缀自动判定", example = "P07")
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
