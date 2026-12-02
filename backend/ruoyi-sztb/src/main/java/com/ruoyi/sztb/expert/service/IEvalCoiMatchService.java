package com.ruoyi.sztb.expert.service;

import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;

/**
 * COI 冲突自动匹配服务（模块 05）
 *
 * <b>为什么要有这个服务</b>：COI 双防线的第一条是专家自己填问卷，但那终究是自我声明，
 * 专家漏报或故意不报时问卷上看不出来。本服务是第二条防线——不看专家填了什么，
 * 直接拿「专家的企业关系」与「被评专业产业图上的链上证据企业」做比对。
 *
 * <p><b>1.0 边界</b>（收口提交 {@code a378eaf}，2026-09-17 决策）：本服务当前<b>只用于
 * 分配前人工预检</b>，不在任何写链路被调用，命中不改变任何状态；
 * 「命中即锁定分配并转教务处重派，使『未申报后被发现的评审结果作废重评』可落地」
 * 属 <b>2.0 预留</b>，接入 {@code insertAssign} 后才成立。
 *
 * <p>匹配优先级：同一家企业（ent_id 相等，业务上等价于统一社会信用代码精确）
 * &gt; 企业名称完全相同 &gt; 曾用名完全相同。三档均为精确比对，不支持模糊查询。
 *
 * @author yly
 */
public interface IEvalCoiMatchService
{
    /**
     * 对「专家 × 提报册」执行一次冲突匹配
     *
     * @param expertId 专家ID
     * @param submissionId 提报册ID（被评对象）
     * @return 匹配结果（未命中时 hit=false，其余字段为空）
     */
    CoiMatchVo match(Long expertId, Long submissionId);
}
