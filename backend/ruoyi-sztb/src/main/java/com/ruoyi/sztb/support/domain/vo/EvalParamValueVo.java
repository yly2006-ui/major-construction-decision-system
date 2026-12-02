package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数值·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "参数值·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamValueVo
{
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "参数ID")
    private Long paramId;

    @Schema(description = "参数键（冗余字段）")
    private String paramKey;

    @Schema(description = "学年ID，0 表示全局兜底")
    private Long yearId;

    @Schema(description = "学年名称（A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2026-2027 学年")
    private String yearName;

    @Schema(description = "批次ID，0 表示不绑定批次")
    private Long batchId;

    @Schema(description = "批次名称（A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "参数值")
    private String paramValue;

    @Schema(description = "参数版本号，服务端生成，供计算留痕与复算引用")
    private String paramVersion;

    @Schema(description = "生效开始时间")
    private Date effectiveFrom;

    @Schema(description = "生效结束时间，为空表示当前仍生效")
    private Date effectiveTo;

    @Schema(description = "是否当前生效（1是 0否），同一作用域下只有一条为 1")
    private String isCurrent;

    @Schema(description = "变更原因")
    private String changeReason;

    @Schema(description = "变更人用户ID")
    private Long changeUserId;

    @Schema(description = "变更人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "周八")
    private String changeUserName;

    @Schema(description = "变更时间")
    private Date changeTime;
}
