package com.ruoyi.sztb.imp.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 导入批次驳回参数
 *
 * 驳回是四步流程之外的出口：差异报告出来之后，教务处如果认为这批数据不能用
 * （编码错太多、来源不对等），就驳回并重传。驳回后该批次的失败行不会再被引用，
 * 同一份文件也允许重新上传（countByFileYearType 排除 rejected）。
 *
 * 理由必填 —— 数据导入是证据链的一环，作废一批数据必须说清为什么。
 *
 * 注意：imp_batch 表**没有驳回理由列**，理由落在 biz_audit_log 的 after_json
 * 与操作日志里（见 ImpBatchServiceImpl#reject 的说明）。
 *
 * @author ocy
 */
@Data
@Schema(description = "导入批次驳回参数")
public class ImpBatchReject {

    /** 驳回理由 */
    @NotBlank(message = "驳回理由不能为空")
    @Size(max = 500, message = "驳回理由长度不能超过 500 个字符")
    @Schema(description = "驳回理由（必填）", example = "专业编码错误过多，请核对后重新导出模板")
    private String reason;
}
