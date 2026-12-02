package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数定义·新增/修改入参
 *
 * <p>字段与实体一致，去掉审计字段（delFlag/createBy/createTime/updateBy/updateTime/params），
 * 主键 paramId 可空：新增时为空，修改时必填。
 *
 * <p><b>校验分组</b>：本 Bo 同时服务 {@code POST}（新增）与 {@code PUT}（修改），
 * 两者必填项不同：
 * <ul>
 *   <li>{@code Create}：{@code paramGroup/paramKey/paramName/valueType} 必传；</li>
 *   <li>{@code Update}：只传 {@code paramId} + 要改的字段，其余字段服务端从库回填
 *       （支持部分更新，如「只改默认值」），故三个名称类字段不标必填。</li>
 * </ul>
 * 控制器用 {@code @Validated(ValidateGroups.Create.class / Update.class)} 分流。
 * 若不分流、一律标 {@code @NotBlank}，{@code @Valid} 会先于 Service 拦截，
 * 部分更新请求必返 500。
 *
 * @author yly
 */
@Schema(description = "参数定义·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamDefBo
{
    @NotNull(message = "参数ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "参数ID，新增时为空，修改时必填", example = "1")
    private Long paramId;

    @NotBlank(message = "paramGroup不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 32, message = "参数组最长32个字符")
    @Schema(description = "参数组，字典 eval_param_group：redLine红线 / weights权重 / categoryThreshold类别分界 等；修改时可不传，不传则不改", example = "redLine")
    private String paramGroup;

    @NotBlank(message = "paramKey不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 64, message = "参数键最长64个字符")
    @Schema(description = "参数键，全局唯一，新增后不可修改", example = "redLine.employmentMatchRate")
    private String paramKey;

    @NotBlank(message = "paramName不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 100, message = "参数名称最长100个字符")
    @Schema(description = "参数名称；修改时可不传，不传则不改", example = "就业匹配率红线")
    private String paramName;

    @NotBlank(message = "valueType不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 16, message = "值类型最长16个字符")
    @Schema(description = "值类型，字典 eval_param_value_type：decimal整数 / ratio比率 / text文本 / date日期 / bool布尔 / json；修改时可不传，不传则不改", example = "ratio")
    private String valueType;

    @Size(max = 200, message = "默认值最长200个字符")
    @Schema(description = "默认值，参数值与定义都未配置时的兜底", example = "0.5")
    private String defaultValue;

    @Size(max = 20, message = "单位最长20个字符")
    @Schema(description = "单位", example = "比率")
    private String unit;

    @Size(max = 300, message = "口径说明最长300个字符")
    @Schema(description = "口径说明")
    private String description;

    @Schema(description = "变更敏感级别：1普通 / 2敏感（预留标记：当前不做二级审批校验）", example = "1")
    private String changeLevel;

    @Schema(description = "状态：0正常 / 1停用", example = "0")
    private String status;
}
