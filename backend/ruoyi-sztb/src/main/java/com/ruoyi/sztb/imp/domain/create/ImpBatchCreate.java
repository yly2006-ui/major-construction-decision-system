package com.ruoyi.sztb.imp.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 导入批次新增参数（上传并解析）
 *
 * 这是模块 03 唯一的写入口：传一个已上传到 biz_file 的 Excel，服务端解析 → 校验 → 落库。
 *
 * 三件事不由前端传入：
 * 1. file_name 由服务端从 biz_file 带出（它是源文件名的冗余副本，前端传容易与附件对不上）；
 * 2. import_id 自增；uploader_user_id / upload_time 取当前登录用户与当前时刻；
 * 3. status / step / total_rows / ok_rows / fail_rows / diff_json 都是解析结果，服务端写。
 *
 * @author ocy
 */
@Data
@Schema(description = "导入批次新增参数")
public class ImpBatchCreate {

    /** 评审批次ID */
    @Schema(description = "评审批次ID（eval_batch.batch_id）；导入须发生在批次填报期内（stage=filling）", example = "1")
    private Long batchId;

    /** 学年ID */
    @NotNull(message = "学年不能为空")
    @Schema(description = "学年ID（eval_school_year.year_id）；时效性校验以它的起始年为基准", example = "1")
    private Long yearId;

    /** 数据类型 dict: eval_imp_data_type */
    @NotBlank(message = "数据类型不能为空")
    @Size(max = 24, message = "数据类型长度不能超过 24 个字符")
    @Schema(description = "数据类型，字典 eval_imp_data_type：enroll招生 / employ就业 / third_party三方评价 / hr人事基础 / course课程 / faculty师资",
            example = "enroll")
    private String dataType;

    /** 源文件 biz_file.file_id */
    @NotNull(message = "源文件不能为空")
    @Schema(description = "源文件ID（先走 POST /sztb/file/upload 上传，bizType 传 import_src；再拿返回的 fileId 调本接口）",
            example = "10001")
    private Long fileId;

    /** 模板版本号 */
    @Size(max = 24, message = "模板版本号长度不能超过 24 个字符")
    @Schema(description = "模板版本号；甲方模板未定期间由上传方自行标注，可不传", example = "v1")
    private String templateVer;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
