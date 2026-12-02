package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiBatchResultVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiPendingVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiSurveyVo;

/**
 * COI 利益冲突申报问卷服务（模块 05）
 *
 * COI 双防线的第一道：专家评分前必须申报四项关系。
 * 四项中任一为「是」即命中，hit_flag 由服务端推导，命中项自动生成明细。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalCoiSurveyService
{
    /**
     * 查询 COI 问卷列表
     *
     * @param query 查询条件（assignId / expertId / majorId / batchId / hitFlag 精确）
     * @return 问卷列表（不含命中明细）
     */
    List<EvalCoiSurvey> selectSurveyList(EvalCoiSurvey query);

    /**
     * 按ID查询 COI 问卷（含命中明细）
     *
     * @param surveyId 问卷ID
     * @return 问卷，不存在返回 null
     */
    EvalCoiSurvey selectSurveyById(Long surveyId);

    /**
     * 按评审任务ID查询 COI 问卷（含命中明细）
     *
     * @param assignId 评审任务ID
     * @return 问卷，不存在返回 null
     */
    EvalCoiSurvey selectSurveyByAssignId(Long assignId);

    /**
     * 新增 COI 问卷
     *
     * 四项 q_* 强制填写；专家/专业/批次从分配单带出，不接受前端传值；
     * hit_flag 由四项推导；为每个「是」的项生成命中明细。
     *
     * @param survey 问卷（assignId 必填）
     * @return 影响行数
     */
    int insertSurvey(EvalCoiSurvey survey);

    /**
     * 修改 COI 问卷（仅未提交时允许）
     *
     * 会整体重建命中明细。
     *
     * @param survey 问卷（surveyId 必填）
     * @return 影响行数
     */
    int updateSurvey(EvalCoiSurvey survey);

    /**
     * 提交 COI 问卷
     *
     * 提交后问卷锁定不可再改，并据 hit_flag 联动分配单的 COI 状态。
     *
     * @param surveyId 问卷ID
     * @return 影响行数
     */
    int submitSurvey(Long surveyId);

    /**
     * 删除 COI 问卷（级联删除命中明细）
     *
     * 已提交的问卷属于评审留痕，不允许删除。
     *
     * @param surveyId 问卷ID
     * @return 影响行数
     */
    int deleteSurveyById(Long surveyId);

    /**
     * 为 COI 问卷响应补齐展示用名称（专家 / 批次 / 专业）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} /
     * {@code org_major}。本方法把本页所有 ID 去重后一次性取回名称再回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的问卷响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalCoiSurveyVo> rows);

    /**
     * 查询专家名下待申报 COI 的评审任务（问卷缺失或未提交）
     *
     * <p>供「一屏多专业、一次提交」的批量申报页面用。已提交问卷的任务不在清单内。
     * 专家端登录账号只能查本人（归属校验与单条详情同口径）；教务处等未绑定专家账号的
     * 管理端可显式传 {@code expertId} 查指定专家。
     *
     * @param expertId 专家ID；传 null 表示当前登录账号绑定的专家
     * @return 待申报任务列表（含批次名/专业名，已批量补名）
     */
    List<EvalCoiPendingVo> selectPendingList(Long expertId);

    /**
     * 批量申报并提交 COI 问卷（一次录入多个任务）
     *
     * <p><b>不合并问卷</b>：落库仍是一个任务一份问卷，各自提交后锁定、各自写审计，
     * COI 作为评审留痕的证据链不因批量而丢失。
     *
     * <p>整批在一个事务内：先在写库前把归属与四项校验一次性做全（任一非法则整批不落库），
     * 再逐条建问卷/补草稿并提交；已提交过的任务按 {@code skipped} 返回而不报错。
     *
     * @param surveys 待申报问卷（assignId + 四项答案 + 可选 declareAvoid/hits）
     * @return 逐条处理结果（与入参顺序一致，按 assignId 去重后的顺序）
     */
    List<EvalCoiBatchResultVo> batchDeclare(List<EvalCoiSurvey> surveys);
}
