package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策驾驶舱 · 评审进度摘要（模块 07 · T07-10）
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·评审进度摘要")
@Getter
@Setter
@NoArgsConstructor
public class ReviewProgressVo
{
    @Schema(description = "评审任务总数")
    private Integer total;

    @Schema(description = "已提交评分的任务数")
    private Integer scored;

    @Schema(description = "待评任务数（= total - scored - blocked）。"
            + "**注意这里刻意排除了 blocked**：冲突锁定（assign_status='coi_locked'）的任务既没提交、"
            + "也不该被催办，若算进待评会让「已评 + 待评 + 锁定 + 回避」四类相加超过 total。")
    private Integer pending;

    @Schema(description = "冲突锁定任务数（assign_status='coi_locked'，等待教务处重派或豁免，不能评分）。"
            + "**与 coiHit 不是一回事**：coiHit 是 COI 判定结果（coi_status='hit'），本项是任务被实际锁定的状态。"
            + "锁定有两个写入源（主动回避申报 / 管理端冲突确认），由 coiLockedAvoid 与"
            + "（blocked-coiLockedAvoid）即 coiLockedConflict 拆分。"
            + "四段互斥可加和：scored + pending + coiLockedConflict + coiLockedAvoid = total。")
    private Integer blocked;

    @Schema(description = "冲突锁定中源于**管理端冲突日志确认**的任务数（coi_locked 且关联问卷均未申报回避）。"
            + "= blocked - coiLockedAvoid。与 scored/pending/coiLockedAvoid 四段互斥，加和恒等于 total，"
            + "可直接用于进度环四段绘制")
    private Integer coiLockedConflict;

    @Schema(description = "冲突锁定中源于**专家主动申报回避**的任务数（coi_locked 且存在已提交的"
            + " declare_avoid=1 问卷）。与 scored/pending/coiLockedConflict 四段互斥，加和恒等于 total。"
            + "注意与 coiAvoid 区分：coiAvoid 是问卷维度申报总数（含已被重派/豁免处置过的历史申报），"
            + "本项是任务维度「当前正被回避锁定」的数")
    private Integer coiLockedAvoid;

    @Schema(description = "COI 命中（已申报回避并锁定，不能评分）")
    private Integer coiHit;

    @Schema(description = "COI 无冲突（可正常评分）")
    private Integer coiCleared;

    @Schema(description = "COI 未申报（不能进入评分）")
    private Integer coiUnfilled;

    @Schema(description = "专家主动申报回避数（COI 问卷 declare_avoid=1 且已提交）。"
            + "**与 coiHit 是两个独立维度，不是它的子集**：coiHit 是「四项命中判定」（问卷四项任一为是），"
            + "本项是专家「主动勾选申请回避」——四点全否但自认有其他关系时也会申报，反之亦然。")
    private Integer coiAvoid;
}
