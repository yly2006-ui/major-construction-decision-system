package com.ruoyi.sztb.imp.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入批次查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入批次查询参数")
public class ImpBatchQuery {

    /** 评审批次ID */
    @Schema(description = "评审批次ID（精确查询）", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID（精确查询）", example = "1")
    private Long yearId;

    /** 数据类型 dict: eval_imp_data_type */
    @Schema(description = "数据类型，字典 eval_imp_data_type：enroll招生 / employ就业 / third_party三方评价 / hr人事基础 / course课程 / faculty师资",
            example = "enroll")
    private String dataType;

    /** 状态 dict: eval_imp_status */
    @Schema(description = "状态，字典 eval_imp_status：uploaded / validating / diff_confirm / stored / rejected",
            example = "stored")
    private String status;

    /** 四步流程进度 */
    @Schema(description = "四步流程进度：1上传 / 2校验 / 3差异确认 / 4入库", example = "4")
    private Integer step;

    /** 源文件ID */
    @Schema(description = "源文件ID（精确查询）", example = "10001")
    private Long fileId;

    /** 源文件名（模糊查询） */
    @Schema(description = "源文件名（模糊查询）", example = "招生数据")
    private String fileName;
}
