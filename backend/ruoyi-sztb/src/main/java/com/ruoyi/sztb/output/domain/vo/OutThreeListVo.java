package com.ruoyi.sztb.output.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 三张清单·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "三张清单·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListVo
{
    @Schema(description = "三张清单ID")
    private Long listId;

    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "学年ID")
    private Long yearId;

    @Schema(description = "学年名称（关联 A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2026-2027 学年")
    private String yearName;

    @Schema(description = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）")
    private String listType;

    @Schema(description = "清单版本号（报送版本带版本号+水印）")
    private String listVersion;

    @Schema(description = "状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）")
    private String listStatus;

    @Schema(description = "条目数")
    private Integer itemCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "公示时间（公示后进入归档）")
    private Date publishAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "锁定时间")
    private Date lockedAt;

    @Schema(description = "锁定人（教务处用户ID，展示请用 lockedByName）")
    private Long lockedBy;

    @Schema(description = "锁定人姓名（关联 sys_user，仅展示用，由 Service 批量补名）", example = "吴敏")
    private String lockedByName;

    @Schema(description = "报送水印文本")
    private String watermarkText;

    @Schema(description = "导出文件（Excel/PDF 报送格式）")
    private Long exportFileId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "生成时间")
    private Date generatedAt;
}
