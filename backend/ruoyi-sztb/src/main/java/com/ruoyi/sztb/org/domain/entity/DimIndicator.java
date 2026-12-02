package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 指标字典对象 dim_indicator（模块 01 / BR-DICT-02）
 *
 * 全系统指标口径的唯一登记处：同一指标口径唯一，导入校验、红线扫描均按
 * indicator_code 引用。
 *
 * 约束：
 * 1. indicator_code 全局唯一（uk_indicator_code），如 enroll.complete_rate；
 * 2. ref_param_key 指向 eval_param_def.param_key（B 线参数表，只读引用），
 *    如 redLine.employmentMatchRate；
 * 3. page_code/component_code 字典 eval_comp_code（P05产业图…P09能力表）；
 * 4. direction 字典 eval_direction（up越大越好 down越小越好）；
 * 5. trend_years 控制趋势年数（招生 5 年 / 就业 3 年）。
 *
 * 删除为逻辑删除（del_flag=2），删除前做引用守卫（导入行数据）并写审计留痕。
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "指标字典")
@TableName("dim_indicator")
public class DimIndicator extends BaseEntity
{
    /** 指标ID */
    @Schema(description = "指标ID", example = "1")
    @TableId(value = "indicator_id", type = IdType.AUTO)
    private Long indicatorId;

    /** 指标编码，如 enroll.complete_rate */
    @Schema(description = "指标编码（uk_indicator_code 唯一），如 enroll.complete_rate", example = "enroll.complete_rate")
    private String indicatorCode;

    /** 指标名称 */
    @Schema(description = "指标名称", example = "报到率")
    private String indicatorName;

    /** 所属页面/组件 dict: eval_comp_code（P05产业图 P06岗位图 P07招生图 P08就业图 P09能力表） */
    @Schema(description = "所属页面/组件，字典 eval_comp_code：P05产业图 / P06岗位图 / P07招生图 / P08就业图 / P09能力表", example = "P07")
    private String pageCode;

    /**
     * 所属组件 dict: eval_comp_code
     *
     * <b>已废弃，接口不收也不返回</b>（前端 2026-10-05 改版后不再使用）。
     * 字段与库列一并保留，只为不改动表结构、兼容历史数据；除本类外无任何读取方。
     */
    @Schema(description = "所属组件（已废弃，接口不收也不返回）", example = "P07")
    private String componentCode;

    /** 口径定义（BR-DICT-02 同一指标口径唯一） */
    @Schema(description = "口径定义（BR-DICT-02 同一指标口径唯一）", example = "实际报到人数/录取人数")
    private String caliber;

    /** 单位 */
    @Schema(description = "单位", example = "%")
    private String unit;

    /** 数据来源 dict: eval_data_source（auto系统直取 import导入 manual人工填报） */
    @Schema(description = "数据来源，字典 eval_data_source：auto系统直取 / import导入 / manual人工填报", example = "import")
    private String dataSource;

    /** 正向/逆向 dict: eval_direction（up越大越好 down越小越好） */
    @Schema(description = "方向，字典 eval_direction：up越大越好 / down越小越好", example = "up")
    private String direction;

    /** 趋势年数（招生5年/就业3年） */
    @Schema(description = "趋势年数（招生5年/就业3年）", example = "5")
    private Integer trendYears;

    /** 关联阈值参数键（指向 eval_param_def.param_key） */
    @Schema(description = "关联阈值参数键（eval_param_def.param_key，如 redLine.employmentMatchRate）", example = "redLine.employmentMatchRate")
    private String refParamKey;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
