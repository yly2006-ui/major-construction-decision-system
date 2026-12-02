package com.ruoyi.sztb.expert.domain.dto;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 利益冲突申报问卷·批量申报入参
 *
 * <p>背景：专家在同一批次里通常被派到多个专业，原先必须逐个任务打开一次问卷，
 * 四项关系重复填 N 遍（2026-11 测试问题记录清单第 6 条）。本入参让前端把多个任务
 * 的答案一屏收齐后 <b>一次提交</b>。
 *
 * <p><b>为什么不是「一套答案复制到所有专业」</b>：四项里只有「本校任职/曾在校任职」
 * 与专业无关；「合作企业关系」「与被评专业负责人师生关系」「与被评专业相关的横向课题」
 * 都指向具体被评专业，各专业答案本就可能不同。因此批量是「一次录入多个任务」，
 * 不是「一次答案套用多个任务」。
 *
 * <p>落库仍是<b>一个任务一份问卷</b>（uk_coi_assign），提交后各自锁定，
 * COI 作为评审留痕的证据链不因批量而合并。
 *
 * @author yly
 */
@Schema(description = "COI 利益冲突申报问卷·批量申报入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiSurveyBatchBo
{
    /** 待申报的任务与答案（复用单条入参，归属字段仍由服务端从分配单带出） */
    @NotEmpty(message = "至少选择一条评审任务")
    @Valid
    @Schema(description = "待申报的评审任务及各自四项答案：assignId 必传，qGraduate/qEnterprise/qProject/qStudent "
            + "四项必须明确选择是或否；declareAvoid=1 表示主动申报回避")
    private List<EvalCoiSurveyBo> items;
}
