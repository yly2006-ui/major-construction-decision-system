package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数值变更请求对象
 *
 * 用于「参数设置」页提交一次参数变更。
 *
 * <p>审批人字段（{@code approve1UserId} / {@code approve2UserId}）**非必填、不校验**：
 * 参数变更由超管自行生效，不做二级审批；字段传了会原样落 {@code eval_param_log}，
 * 但当前不参与任何放行判断。
 *
 * @author yly
 */
@Schema(description = "参数值变更请求")
@Getter
@Setter
@NoArgsConstructor
public class ParamValueChangeBo
{
    /** 参数键 */
    @Schema(description = "参数键", example = "redLine.employmentMatchRate")
    private String paramKey;

    /** 生效学年ID（空/0 表示全局） */
    @Schema(description = "生效学年ID，空或 0 表示全局", example = "0")
    private Long yearId;

    /** 生效批次ID（空/0 表示不绑定批次） */
    @Schema(description = "生效批次ID，空或 0 表示不绑定批次", example = "0")
    private Long batchId;

    /** 新的参数值 */
    @Schema(description = "新的参数值，须符合该参数的 value_type", example = "0.6")
    private String paramValue;

    /** 变更理由 */
    @Schema(description = "变更理由", example = "评审标准调整")
    private String changeReason;

    /** 二级审批人1（预留字段；不校验，可空） */
    @Schema(description = "二级审批人1（预留字段：不做二级审批校验，可空）", example = "2")
    private Long approve1UserId;

    /** 二级审批人2（预留字段；不校验，可空） */
    @Schema(description = "二级审批人2（预留字段：不做二级审批校验，可空）", example = "3")
    private Long approve2UserId;
}
