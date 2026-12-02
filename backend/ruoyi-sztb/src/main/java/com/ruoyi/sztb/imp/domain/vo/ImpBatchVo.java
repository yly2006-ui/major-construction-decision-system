package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入批次视图对象（展示用，不含审计字段）
 *
 * uploadTime / confirmTime / storeTime 是**业务时间**（四步流程各自的时点），
 * 不是审计字段，因此照常下发；createBy / createTime / updateBy / updateTime 不下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入批次视图对象")
public class ImpBatchVo {

    /** 导入批次ID */
    @Schema(description = "导入批次ID", example = "1")
    private Long importId;

    /** 评审批次ID */
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 数据类型 dict: eval_imp_data_type */
    @Schema(description = "数据类型，字典 eval_imp_data_type", example = "enroll")
    private String dataType;

    /** 源文件 biz_file.file_id */
    @Schema(description = "源文件ID", example = "10001")
    private Long fileId;

    /** 源文件名 */
    @Schema(description = "源文件名", example = "招生数据_2026.xlsx")
    private String fileName;

    /** 模板版本号 */
    @Schema(description = "模板版本号", example = "v1")
    private String templateVer;

    /** 总行数 */
    @Schema(description = "总行数（不含表头）", example = "120")
    private Integer totalRows;

    /** 通过行数 */
    @Schema(description = "通过行数", example = "115")
    private Integer okRows;

    /** 失败行数 */
    @Schema(description = "失败行数", example = "5")
    private Integer failRows;

    /** 状态 dict: eval_imp_status */
    @Schema(description = "状态，字典 eval_imp_status：uploaded / validating / diff_confirm / stored / rejected", example = "diff_confirm")
    private String status;

    /** 四步流程进度 */
    @Schema(description = "四步流程进度：1上传 / 2校验 / 3差异确认 / 4入库", example = "3")
    private Integer step;

    /** 差异报告摘要，JSON 字符串 */
    @Schema(description = "差异报告摘要（校验统计 + 命中规则分布 + 样例错误），JSON 字符串")
    private String diffJson;

    /** 上传人 */
    @Schema(description = "上传人用户ID", example = "1")
    private Long uploaderUserId;

    /** 上传时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "上传时间", example = "2026-10-08 09:12:00")
    private Date uploadTime;

    /** 差异确认人 */
    @Schema(description = "差异确认人用户ID（教务处）", example = "1")
    private Long confirmUserId;

    /** 确认时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "确认时间", example = "2026-10-08 15:30:00")
    private Date confirmTime;

    /** 入库时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "入库时间", example = "2026-10-08 15:30:00")
    private Date storeTime;

    /** 是否重新导入覆盖 */
    @Schema(description = "是否重新导入覆盖（1是 0否）；BR-SYS-04 敏感操作标记，1.0 恒为 0", example = "0")
    private String reimportFlag;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
