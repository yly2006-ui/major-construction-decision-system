package com.ruoyi.sztb.imp.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入批次对象 imp_batch（模块 03 / T03-1、BR-DQ-01、BR-DQ-02）
 *
 * 一个导入批次 = 一次「招生 / 就业 Excel 进系统」的全过程留痕，走四步流程：
 * 1 上传 → 2 校验 → 3 差异确认 → 4 定格入库（step 与 status 一一对应）。
 *
 * 约束：
 * 1. step 与 status 必须同步推进，取值对应关系见 ImpBatchServiceImpl 的常量；
 *    「失败行不出库」由 status 把关：只有 stored 的批次，其行才在 imp_row_data 里；
 * 2. 「不覆盖既有数据」（BR-DQ-02 原文）—— 同 (import_id, major_id, indicator_id,
 *    data_year, dim_key) 键重复即整批拒绝，**本轮没有 UPDATE 任何既有行的代码路径**；
 * 3. reimport_flag / second_approve_by / second_approve_time 三列属 BR-SYS-04
 *    「数据重导属敏感操作，需二级审批」，**1.0 留表不消费**：没有任何代码写它们，
 *    重导的替代做法是先 reject 再重新上传（见 sql/sztb-schema-m03-imp-ref.sql 收口说明）；
 * 4. 本表**没有 del_flag 列** —— 导入批次是证据链的一环，不软删；要作废走 reject。
 *
 * 审计字段（create_by / create_time / update_by / update_time）继承 BaseEntity，
 * 由 SztbMetaObjectHandler 自动填充。注意 upload_time / confirm_time / store_time
 * 是**业务时间**（四个步骤各自的时点），与本行的创建/更新时间不是一回事。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入批次")
@TableName("imp_batch")
public class ImpBatch extends BaseEntity
{
    /** 导入批次ID */
    @Schema(description = "导入批次ID", example = "1")
    @TableId(value = "import_id", type = IdType.AUTO)
    private Long importId;

    /** 评审批次ID */
    @Schema(description = "评审批次ID（eval_batch.batch_id）；导入须发生在批次填报期内", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID（eval_school_year.year_id）；时效性校验以它的起始年为基准", example = "1")
    private Long yearId;

    /** 数据类型 dict: eval_imp_data_type */
    @Schema(description = "数据类型，字典 eval_imp_data_type：enroll招生 / employ就业 / third_party三方评价 / hr人事基础 / course课程 / faculty师资 / equipment实训设备 / fund经费", example = "enroll")
    private String dataType;

    /** 源文件 biz_file.file_id */
    @Schema(description = "源文件ID（biz_file.file_id），服务端据此解析 Excel", example = "10001")
    private Long fileId;

    /** 源文件名（冗余自 biz_file.file_name，便于离线核对） */
    @Schema(description = "源文件名（服务端从 biz_file 带出，不接受前端传入）", example = "招生数据_2026.xlsx")
    private String fileName;

    /** 模板版本号 */
    @Schema(description = "模板版本号；甲方模板未定期间由上传方自行标注", example = "v1")
    private String templateVer;

    /** 总行数（不含表头） */
    @Schema(description = "总行数（不含表头）", example = "120")
    private Integer totalRows;

    /** 通过行数 */
    @Schema(description = "通过行数（= 落 imp_row_data 的行数）", example = "115")
    private Integer okRows;

    /** 失败行数 */
    @Schema(description = "失败行数（= 落 imp_error_row 的行数，这些行不进 imp_row_data）", example = "5")
    private Integer failRows;

    /** 状态 dict: eval_imp_status */
    @Schema(description = "状态，字典 eval_imp_status：uploaded已上传 / validating校验中 / diff_confirm待差异确认 / stored已入库 / rejected已驳回", example = "diff_confirm")
    private String status;

    /** 四步流程进度（1上传 2校验 3差异确认 4入库） */
    @Schema(description = "四步流程进度：1上传 / 2校验 / 3差异确认 / 4入库", example = "3")
    private Integer step;

    /** 差异报告摘要（校验统计），JSON 字符串 */
    @Schema(description = "差异报告摘要（校验统计 + 命中规则分布 + 样例错误），JSON 字符串")
    private String diffJson;

    /** 上传人 */
    @Schema(description = "上传人用户ID", example = "1")
    private Long uploaderUserId;

    /** 上传时间 */
    @Schema(description = "上传时间", example = "2026-10-08 09:12:00")
    private Date uploadTime;

    /** 差异确认人（教务处） */
    @Schema(description = "差异确认人用户ID（教务处）", example = "1")
    private Long confirmUserId;

    /** 确认时间 */
    @Schema(description = "确认时间", example = "2026-10-08 15:30:00")
    private Date confirmTime;

    /** 入库时间 */
    @Schema(description = "入库时间（定格入库时点）", example = "2026-10-08 15:30:00")
    private Date storeTime;

    /** 是否重新导入覆盖（1是） */
    @Schema(description = "是否重新导入覆盖（1是 0否）；BR-SYS-04 敏感操作标记，1.0 恒为 0", example = "0")
    private String reimportFlag;

    /** 数据重导的二级审批人 */
    @Schema(description = "数据重导的二级审批人用户ID（BR-SYS-04）；1.0 留表不消费，恒为 null", example = "1")
    private Long secondApproveBy;

    /** 数据重导二级审批时间 */
    @Schema(description = "数据重导二级审批时间（BR-SYS-04）；1.0 留表不消费，恒为 null")
    private Date secondApproveTime;
}
