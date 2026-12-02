package com.ruoyi.sztb.imp.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 口径异议核复参数（模块 03 / T03-5、BR-DQ-05）
 *
 * 核复只出结论：采纳（accepted）或不采纳（rejected）。
 * **pending 不是合法入参** —— 核复动作的语义就是把待核复结束掉，
 * 允许传回 pending 等于允许「核复了但没结论」。
 *
 * 核复人（replyUserId）与核复时间由服务端取当前登录用户与当前时刻，不接受前端传入。
 *
 * @author ocy
 */
@Data
@Schema(description = "口径异议核复参数")
public class DqObjectionReply
{
    /** 核复结论 dict: eval_objection_status */
    @NotBlank(message = "核复结论不能为空")
    @Size(max = 20, message = "核复结论长度不能超过 20 个字符")
    @Schema(description = "核复结论，字典 eval_objection_status：accepted采纳 / rejected不采纳", example = "accepted")
    private String replyStatus;

    /** 核复说明 */
    @NotBlank(message = "核复说明不能为空")
    @Size(max = 1000, message = "核复说明长度不能超过 1000 个字符")
    @Schema(description = "核复说明（采纳或不采纳都要写明依据）", example = "经核对，升学人数确应计入对口就业，下周随下一批数据修正")
    private String replyContent;
}
