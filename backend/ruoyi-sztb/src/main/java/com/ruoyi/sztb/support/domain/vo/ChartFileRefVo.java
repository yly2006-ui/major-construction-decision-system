package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 表格单元格里挂的佐证附件（从 payload 的 files 数组里收集）
 *
 * <p>新表格的附件没有独立的 {@code biz_id}，只以 {@code fileId} 挂在某个企业条目上。
 * 快照与专家材料需要把「文件挂在哪张表、哪一行、哪个条目」一并留痕，
 * 因此单独建这个轻量 VO，而不是直接下发 {@code BizFile} 实体。
 *
 * @author yly
 */
@Schema(description = "表格单元格佐证附件引用")
@Getter
@Setter
@NoArgsConstructor
public class ChartFileRefVo
{
    @Schema(description = "附件ID（biz_file.file_id）")
    private Long fileId;

    @Schema(description = "文件名")
    private String fileName;

    @Schema(description = "扩展名（从文件名推导，供评审端预览判断）")
    private String fileExt;

    @Schema(description = "文件大小（字节）")
    private Long fileSize;

    @Schema(description = "所属表格：industry / post")
    private String sheetType;

    @Schema(description = "所属行ID（payload.rows[].rowId）")
    private String rowId;

    @Schema(description = "所属单元格键（enterprise/post/task/...）")
    private String cellKey;

    @Schema(description = "所属条目名称（企业名/岗位名等）")
    private String itemName;
}
