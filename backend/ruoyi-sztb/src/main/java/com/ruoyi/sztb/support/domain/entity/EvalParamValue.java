package com.ruoyi.sztb.support.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数值对象 eval_param_value
 *
 * 取值优先级：批次级（batch_id>0） > 学年级（year_id>0 且 batch_id=0） > 全局（year_id=0 且 batch_id=0）。
 *
 * 版本化：变更不原地改值，而是旧版本 is_current 置 0、插入新版本，
 * 因此唯一键是 (param_key, year_id, batch_id, param_version)。
 *
 * @author yly
 */
@Schema(description = "参数值（版本化）")
@TableName("eval_param_value")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamValue extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 参数ID */
    @Schema(description = "参数ID", example = "1")
    private Long paramId;

    /** 参数键（冗余，便于按 key 直查） */
    @Schema(description = "参数键（冗余字段）", example = "redLine.employmentMatchRate")
    private String paramKey;

    /** 学年ID（0 表示全局兜底） */
    @Schema(description = "学年ID，0 表示全局兜底", example = "0")
    private Long yearId;

    /** 批次ID（0 表示不绑定批次） */
    @Schema(description = "批次ID，0 表示不绑定批次", example = "0")
    private Long batchId;

    /** 参数值 */
    @Schema(description = "参数值", example = "0.5")
    private String paramValue;

    /** 参数版本 */
    @Schema(description = "参数版本号，服务端生成，供计算留痕与复算引用", example = "v20260917094015a6ef")
    private String paramVersion;

    /** 生效开始时间 */
    @Schema(description = "生效开始时间", example = "2026-09-17 09:38:30")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveFrom;

    /** 生效结束时间（空表示长期有效） */
    @Schema(description = "生效结束时间，为空表示当前仍生效")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTo;

    /** 是否当前生效（1 是 0 否） */
    @Schema(description = "是否当前生效（1是 0否），同一作用域下只有一条为 1", example = "1")
    private String isCurrent;

    /** 变更原因 */
    @Schema(description = "变更原因", example = "评审标准调整")
    private String changeReason;

    /** 变更人ID */
    @Schema(description = "变更人用户ID", example = "1")
    private Long changeUserId;

    /** 变更时间 */
    @Schema(description = "变更时间", example = "2026-09-17 09:38:30")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date changeTime;
}
