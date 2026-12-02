package com.ruoyi.sztb.output.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 三张清单·新增/修改入参（业务字段，主键可空，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "三张清单·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListBo
{
    /** 主键 */
    @Schema(description = "三张清单ID", example = "1")
    private Long listId;

    @NotNull(message = "批次ID不能为空")
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    @NotNull(message = "学年ID不能为空")
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    @NotBlank(message = "listType不能为空")
    @Size(max = 24, message = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）最长24个字符")
    @Schema(description = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）", example = "key_build")
    private String listType;

    @NotBlank(message = "listVersion不能为空")
    @Size(max = 24, message = "清单版本号（报送版本带版本号+水印）最长24个字符")
    @Schema(description = "清单版本号（报送版本带版本号+水印）", example = "v20261220")
    private String listVersion;

    @Size(max = 24, message = "状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）最长24个字符")
    @Schema(description = "状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）", example = "locked")
    private String listStatus;

    @Schema(description = "条目数", example = "3")
    private Integer itemCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "公示时间（公示后进入归档）")
    private Date publishAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "锁定时间")
    private Date lockedAt;

    @Schema(description = "锁定人（教务处）")
    private Long lockedBy;

    @Size(max = 100, message = "报送水印文本最长100个字符")
    @Schema(description = "报送水印文本", example = "2026-2027学年专业建设评审·报送版")
    private String watermarkText;

    @Schema(description = "导出文件（Excel/PDF 报送格式）")
    private Long exportFileId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "生成时间")
    private Date generatedAt;
}
