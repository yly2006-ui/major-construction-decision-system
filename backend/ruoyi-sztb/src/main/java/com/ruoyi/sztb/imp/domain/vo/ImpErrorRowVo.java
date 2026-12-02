package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入失败行视图对象（展示用）
 *
 * 本表只有 create_time 一个时间列，属审计字段，故不下发（全项目查询 VO 的统一口径）；
 * 失败行归属的导入批次已经带了 upload_time，界面按批次展示即可。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入失败行视图对象")
public class ImpErrorRowVo {

    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 导入批次ID */
    @Schema(description = "导入批次ID", example = "1")
    private Long importId;

    /** 源文件行号 */
    @Schema(description = "源文件行号", example = "12")
    private Integer sourceRowNo;

    /** 原始行内容，JSON 字符串 */
    @Schema(description = "原始行内容（JSON 字符串，原样留存）")
    private String rawJson;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule", example = "enum")
    private String ruleCode;

    /** 错误说明 */
    @Schema(description = "错误说明（中文，可直接展示）", example = "专业编码在专业档案中不存在：090999")
    private String errorMsg;

    /** 生成的脏数据工单ID */
    @Schema(description = "脏数据工单ID（BR-DQ-03）；为空表示这条失败行还没派单")
    private Long ticketId;
}
