package com.ruoyi.sztb.expert.service;

import com.ruoyi.sztb.expert.domain.vo.BatchReviewProgressVo;

/**
 * 批次评审进度服务（模块 05 · 页面 P11a）
 *
 * <p>纯只读：只看评审任务的推进情况，不写任何数据、不写审计。
 *
 * @author yly
 */
public interface IReviewProgressService
{
    /**
     * 按批次统计评审进度
     *
     * <p>返回总体四项（总数 / 已完成 / 待评 / 逾期）+ 逾期专家清单 + 任务明细。
     *
     * @param batchId 批次ID
     * @return 评审进度
     * @throws com.ruoyi.common.exception.ServiceException 批次不存在时抛出
     */
    BatchReviewProgressVo selectByBatch(Long batchId);
}
