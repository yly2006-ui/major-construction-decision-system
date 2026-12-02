package com.ruoyi.sztb.support.domain.vo;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 产业图 / 岗位图表格填报的只读块（B 线跨模块读取 A 线 fill_chart_sheet）
 *
 * <p><b>为什么原样透传 payloadJson</b>：表格的列顺序、单元格结构、附件挂载点都由
 * 前端定义（见 atlasPayload.js），后端只负责把 A 线存的原文交给下游。
 * 若在这里再解析成行/列对象，B 线就会多出第二份「表格结构真相」，
 * 后续列名一变，两处都要改。
 *
 * <p><b>present=false 的语义</b>：该册子没填过这张表，不是接口错误。
 * 下游（专家材料、快照）应据此回落到老的四图数据或返回空态，而不是报 500。
 *
 * @author yly
 */
@Schema(description = "产业图/岗位图表格填报只读块")
@Getter
@Setter
@NoArgsConstructor
public class ChartSheetBlockVo
{
    @Schema(description = "表格ID；未填过时为 null")
    private Long sheetId;

    @Schema(description = "册子ID")
    private Long submissionId;

    @Schema(description = "表格类型：industry=产业图 / post=岗位图")
    private String sheetType;

    @Schema(description = "该册子是否填过这张表")
    private boolean present;

    @Schema(description = "乐观锁版本；未填过时为 0")
    private Integer version;

    @Schema(description = "A 线保存时算的内容摘要 sha256(payload_json)")
    private String payloadHash;

    @Schema(description = "行数（payload.rows 长度）")
    private Integer rowCount;

    @Schema(description = "最后保存人")
    private String updateBy;

    @Schema(description = "最后保存时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    @Schema(description = "表格结构版本（payload.schema，如 chart-sheet/v1）")
    private String schema;

    @Schema(description = "整张表的 JSON 原文，前端用 atlasPayload.fromPayload 解析")
    private String payloadJson;

    @Schema(description = "读取告警（JSON 解析失败、rows 不是数组等），正常时为空列表")
    private List<String> warnings = new ArrayList<>();

    /**
     * 追加一条读取告警
     *
     * @param warning 中文告警
     */
    public void addWarning(String warning)
    {
        if (warnings == null)
        {
            warnings = new ArrayList<>();
        }
        warnings.add(warning);
    }
}
