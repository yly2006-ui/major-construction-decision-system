package com.ruoyi.sztb.expert.domain.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家待申报 COI 的评审任务·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * <p>给「一屏多专业、一次提交」的 COI 申报页面用（2026-11 测试问题记录清单第 6 条）：
 * 只列该专家名下<b>问卷缺失或未提交</b>的任务，已提交的进不进这份清单都不该再出现在待办里。
 *
 * <p>同一行既带任务信息（分配编码 / 专业 / 批次），也带已有草稿的问卷情况
 * （{@code surveyId} 非空但 {@code surveySubmitTime} 为空 = 有草稿未交，前端可预填答案）。
 *
 * @author yly
 */
@Schema(description = "专家待申报 COI 的评审任务·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiPendingVo
{
    @Schema(description = "评审任务ID（批量申报时作为 assignId 回传）")
    private Long assignId;

    @Schema(description = "分配编码", example = "RA-000091")
    private String assignCode;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "计算机科学与技术")
    private String majorName;

    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 等")
    private String assignStatus;

    @Schema(description = "COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避")
    private String coiStatus;

    @Schema(description = "已有草稿的问卷ID，为空表示尚未建过问卷")
    private Long surveyId;

    @Schema(description = "草稿问卷的最后提交时间，为空表示未提交（本清单只含未提交）")
    private Date surveySubmitTime;

    @Schema(description = "草稿问卷的命中标志（1命中 0未命中），为空表示尚未建问卷")
    private String surveyHitFlag;

    @Schema(description = "草稿问卷的是否申报回避（1是 0否），为空表示尚未建问卷")
    private String surveyDeclareAvoid;

    /*
     * 以下四项是**已有草稿的答案**（无草稿时为 null）。
     * 必须带出去：批量页若拿不到草稿答案而按默认「否」回填后整批提交，
     * 会把专家上次填的「是」静默改成「否」，等于抹掉命中记录。
     * 字段名与问卷实体一致，同样要标 @JsonProperty，否则 Jackson 会把
     * qGraduate 降级成 qgraduate，前端取不到。
     */

    @JsonProperty("qGraduate")
    @Schema(description = "本校任职草稿答案（1是 0否），为空表示尚未建问卷")
    private String qGraduate;

    @JsonProperty("qEnterprise")
    @Schema(description = "合作企业任职草稿答案（1是 0否），为空表示尚未建问卷")
    private String qEnterprise;

    @JsonProperty("qProject")
    @Schema(description = "近三年横向课题草稿答案（1是 0否），为空表示尚未建问卷")
    private String qProject;

    @JsonProperty("qStudent")
    @Schema(description = "师生关系草稿答案（1是 0否），为空表示尚未建问卷")
    private String qStudent;
}
