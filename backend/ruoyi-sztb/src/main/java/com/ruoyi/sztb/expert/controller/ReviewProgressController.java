package com.ruoyi.sztb.expert.controller;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.expert.domain.vo.BatchReviewProgressVo;
import com.ruoyi.sztb.expert.service.IReviewProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 批次评审进度（模块 05 · 页面 P11a）
 *
 * <p>给教务处看的运营视图：某个批次下评审任务推进到哪、谁还没交、谁已经逾期。
 * 与驾驶舱的「评审进度摘要」是两回事——那边是全局/学年概览给大屏，
 * 这边是单批次逐条催办。路径与权限串按 {@code dev-guide-frontend-v1.md} §4.5 第 17 行的约定。
 *
 * @author yly
 */
@Tag(name = "评审进度", description = "批次评审进度：总任务 / 已完成 / 待评 / 逾期 + 逾期专家 + 任务明细（模块 05 · P11a）")
@RestController
@RequestMapping("/sztb/review")
public class ReviewProgressController
{
    @Autowired
    private IReviewProgressService reviewProgressService;

    @Operation(summary = "批次评审进度",
            description = "按批次统计评审推进：overall（总数/已完成/待评/逾期）+ overdueExperts（逾期未提交，含专家姓名，供催办）"
                    + " + perTask（任务明细，含 expertName/majorName 已回填，上限 500 条）。"
                    + "**行级数据范围**：教务处/校领导/超管返回全校；院长/学院管理员按登录人绑定的学院过滤，只返回本院任务（2026-09-27）。"
                    + "⚠️ overdue 是 pending 的子集，三者**不要相加**：total = done + pending，overdue ⊂ pending。"
                    + "明细需要翻页时改走 /sztb/expert/assign/list?batchId=xxx（支持分页 + 四类名称回填）。")
    @PreAuthorize("@ss.hasPermi('sztb:review:progress')")
    @GetMapping("/progress/{batchId}")
    public R<BatchReviewProgressVo> progress(@Parameter(description = "批次ID") @PathVariable Long batchId)
    {
        return R.ok(reviewProgressService.selectByBatch(batchId));
    }
}
