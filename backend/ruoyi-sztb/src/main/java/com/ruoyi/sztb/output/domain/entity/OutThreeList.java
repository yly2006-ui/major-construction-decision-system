package com.ruoyi.sztb.output.domain.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 三张清单 out_three_list（模块 07）
 *
 * 审定完成后按结论生成三张清单（重点强化 / 升级培育 / 限制撤销），锁定后不可改；
 * 解锁需二级审批（out_list_unlock_log 留痕）。锁定后用于公示与报送（带版本号+水印）。
 *
 * @author yly
 */
@Schema(description = "三张清单")
@TableName("out_three_list")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeList extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "三张清单ID", example = "1")
    @TableId(value = "list_id", type = IdType.AUTO)
    private Long listId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销） */
    @Schema(description = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）", example = "key_build")
    private String listType;

    /** 清单版本号（报送版本带版本号+水印） */
    @Schema(description = "清单版本号（报送版本带版本号+水印）", example = "v20261220")
    private String listVersion;

    /** 状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁） */
    @Schema(description = "状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）", example = "locked")
    private String listStatus;

    /** 条目数 */
    @Schema(description = "条目数", example = "3")
    private Integer itemCount;

    /** 公示时间（公示后进入归档） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "公示时间（公示后进入归档）")
    private Date publishAt;

    /** 锁定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "锁定时间")
    private Date lockedAt;

    /** 锁定人（教务处） */
    @Schema(description = "锁定人（教务处）")
    private Long lockedBy;

    /** 报送水印文本 */
    @Schema(description = "报送水印文本", example = "2026-2027学年专业建设评审·报送版")
    private String watermarkText;

    /** 导出文件（Excel/PDF 报送格式） */
    @Schema(description = "导出文件（Excel/PDF 报送格式）")
    private Long exportFileId;

    /** 生成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "生成时间")
    private Date generatedAt;
}
