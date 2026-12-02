package com.ruoyi.sztb.fill.domain.vo;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 产业图 / 岗位图表格视图对象（模块 04 · 2026-11-01 甲方需求）
 *
 * <p><b>库中还没有这一行时也返回本对象</b>（{@code sheetId} 为 null、{@code version} 为 0、
 * {@code payloadJson} 为 null），而不是返回 404 或 null：前端打开页面就必须知道
 * 「是新建还是续填」，让它在 null 上多写一个分支没必要，version=0 本身就是最清楚的信号。
 *
 * <p>{@code payloadJson} 原样透传、服务端不改写：表格的列顺序、单元格顺序、
 * 附件挂载点都由前端定义，后端一旦参与重排，前后端就会各有一份「真相」。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图/岗位图表格视图对象")
public class ChartSheetVo
{
    /** 表格ID（null=该册子还没填过这张表） */
    @Schema(description = "表格ID（null=该册子还没填过这张表）", example = "1")
    private Long sheetId;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 表格类型：industry=产业图 / post=岗位图 */
    @Schema(description = "表格类型：industry=产业图 / post=岗位图", example = "industry")
    private String sheetType;

    /** 整张表的 JSON（未填过时为 null） */
    @Schema(description = "整张表的 JSON（未填过时为 null）", example = "{\"columns\":[],\"rows\":[]}")
    private String payloadJson;

    /** 行数 */
    @Schema(description = "行数", example = "5")
    private Integer rowCount;

    /** 乐观锁版本（0=还没保存过；保存时必须原样回传） */
    @Schema(description = "乐观锁版本（0=还没保存过；保存时必须原样回传）", example = "3")
    private Integer version;

    /** 最后保存人 */
    @Schema(description = "最后保存人", example = "王晨")
    private String updateBy;

    /** 最后保存时间 */
    @Schema(description = "最后保存时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;
}
