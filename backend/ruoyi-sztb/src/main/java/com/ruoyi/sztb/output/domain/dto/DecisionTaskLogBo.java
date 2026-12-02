package com.ruoyi.sztb.output.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 任务进度/复盘留痕新增入参（模块 07）
 *
 * <p>会议口径（2026-09-12）：复盘记录就是「他可以去新增，填报今天签了多少个企业、
 * 进度、佐证材料」。正文自由填写，不做自动完成度计算；留痕只追加、不修改历史。
 *
 * @author yly
 */
@Schema(description = "任务进度/复盘留痕新增入参")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTaskLogBo
{
    @Schema(description = "动作 dict: eval_task_action（progress 进度更新 / review 复盘 / confirm 专业确认 / finish 完成），必填", example = "review")
    @NotBlank(message = "留痕动作不能为空")
    private String action;

    @Schema(description = "说明/复盘正文：今天干了啥、签了几个企业等自由文本", example = "本周新签 2 家企业，累计 5 家；课程大纲已通过院务会，预计 3 月开课")
    @Size(max = 1500, message = "说明/复盘正文最长 1500 个字符")
    private String content;

    @Schema(description = "佐证附件ID（先在「系统支撑 → 附件管理」上传，业务类型选「任务佐证」）", example = "3")
    private Long evidenceFileId;
}
