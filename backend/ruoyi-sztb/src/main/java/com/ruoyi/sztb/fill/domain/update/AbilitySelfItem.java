package com.ruoyi.sztb.fill.domain.update;

import java.util.List;
import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 能力表单维自评条目（模块 04 / T04-4）
 *
 * 能力表五维是「整表覆盖写」语义：前端一次提交五条（或部分维度），
 * 服务层按 (submissionId, dimCode) upsert，所以单维不做独立接口，
 * 本类也就<b>独立成类而不是 {@link AbilitySelfBatchUpdate} 的静态内部类</b>——
 * 它同时要作为校验组、Swagger 模型与 MapStruct 源类型被单独引用，
 * 挂在内部类上会让 import 路径变成 {@code AbilitySelfBatchUpdate.AbilitySelfItem}，
 * 与同包其他入参的写法不一致。
 * <p>
 * submissionId 不在这里：它由外层 {@link AbilitySelfBatchUpdate} 携带并回填到每一维，
 * 避免五条入参各带一份册子ID、出现「同一请求里两条指向不同册子」的脏数据。
 * <p>
 * sysTipFlag / sysTipText / confirmFlag 是服务端派生的软提醒字段，不在入参中。
 *
 * @author ocy
 */
@Data
@Schema(description = "能力表单维自评条目")
public class AbilitySelfItem
{
    /** 维度 dict: eval_ability_dim */
    @NotBlank(message = "自评维度不能为空")
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / "
            + "enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 自评档位 1-5 */
    @NotNull(message = "自评档位不能为空")
    @Min(value = 1, message = "自评档位最小为 1 档")
    @Max(value = 5, message = "自评档位最大为 5 档")
    @Schema(description = "自评档位 1-5（对应 dim_anchor_scale 的锚点档位）", example = "3")
    private Integer anchorLevel;

    /** 量表版本号 */
    @NotBlank(message = "量表版本号不能为空")
    @Size(max = 24, message = "量表版本号长度不能超过 24 个字符")
    @Schema(description = "量表版本号（BR-DICT-05 必须存版本，事后换量表才能复算当时评分），如 AS-1.0", example = "AS-1.0")
    private String scaleVersion;

    /** 结构化说明 */
    @Size(max = 2000, message = "结构化说明长度不能超过 2000 个字符")
    @Schema(description = "结构化说明（BR-FILL-04 每档要有说明 + 佐证）")
    private String descText;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id），单份兼容字段；传了 evidenceFileIds 时忽略本字段")
    private Long evidenceFileId;

    /** 佐证附件ID列表（一维多份） */
    @Schema(description = "佐证附件ID列表（一维多份，biz_file.file_id）。传了本字段时以它为准，"
            + "evidenceFileId 退化为单份兼容")
    private List<Long> evidenceFileIds;
}
