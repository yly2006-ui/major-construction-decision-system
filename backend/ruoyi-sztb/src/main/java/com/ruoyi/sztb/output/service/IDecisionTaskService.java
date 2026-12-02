package com.ruoyi.sztb.output.service;

import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.entity.DecisionTaskLog;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskOwnerOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskVo;
import java.util.List;

/**
 * 行动任务台账服务（模块 07）
 *
 * <p><b>不强制校验「任务是否真完成」</b>：进度与佐证由专业主任自填、自己勾完成，
 * 院长与教务处可查看但不强制审核。无乐观锁重试、无自动状态机、无跨学年续办。
 *
 * <p><b>进度/复盘留痕</b>：新增、进度更新、复盘正文、佐证上传均写一条
 * {@code decision_task_log}（只追加、不修改），供专业主任复盘与院系/教务处追溯。
 * 会议口径（2026-09-12）：复盘记录就是「他可以去新增，填报今天签了多少个企业、
 * 进度、佐证材料」——正文自由填写，不做自动完成度计算。
 *
 * <p><b>任务甘特图</b>：{@code ganttByOrder} 提供按截止日期排序的时间条数据
 * （条起点 = 任务创建时间，条终点 = 截止时间），只做展示层，
 * 不做依赖编排 / 关键路径 / 资源平衡。
 *
 * @author yly
 */
public interface IDecisionTaskService
{

    /**
     * 查询任务列表（决策单/专业/学院/状态/责任主体精确）
     *
     * @param query
     * @return 结果
     */
    List<DecisionTask> selectList(DecisionTask query);

    /**
     * 按任务ID查询
     *
     * @param taskId
     * @return 结果
     */
    DecisionTask selectById(Long taskId);

    /**
     * 按任务ID查询，并复核当前登录人的行级可见范围
     *
     * <p>与 {@link #selectList} 同一套口径（学院管理员＝本院、专业负责人＝本专业或其本人名下，
     * 教务处 / 校领导 / 超管不受限）。供详情这类「按 ID 直取」的接口使用 ——
     * 这类接口没有列表条件可加，不复核的话改一下 URL 里的 ID 就能看到别学院的任务。
     *
     * <p>查不到、或当前用户不可见时都抛 {@code ServiceException}，不返回 null，调用方不必再判空。
     *
     * @param taskId 任务ID
     * @return 任务实体（已确认当前用户可见）
     */
    DecisionTask selectVisibleById(Long taskId);

    /**
     * 新增行动任务（编码留空自动生成 DT-xxxxxx；截止时间为必填——
     * 会议口径「我要求你三个月内给干掉，那我就截止一个三个月后的一个日期」）
     *
     * @param task
     * @return 影响条数
     */
    int insertTask(DecisionTask task);

    /**
     * 查询「责任人用户ID」下拉候选（新增行动任务表单用）
     *
     * <p><b>候选按责任主体分层</b>，不平铺全校账号：
     * <ul>
     *   <li>{@code ownerType=major}：出该专业绑定的专业负责人账号（{@code sys_user_ext.major_id} 命中，
     *       且持 {@code major_leader} 角色），需传 {@code majorId}；</li>
     *   <li>{@code ownerType=college}：出该学院的院长账号（{@code sys_user_ext.college_id} 命中
     *       <b>或</b> {@code org_college.dean_user_id} 指向），需传 {@code collegeId}。</li>
     * </ul>
     *
     * <p>责任主体取 {@code eval_decision_owner_type}，但<b>只认学院与专业两层</b>——教务处是任务下发方、
     * 不是执行方，与 {@code insertTask} 的校验同一口径。
     *
     * <p>缺定位ID时直接报错而不下发全量：宁可让调用方补参，也不放出一份全校账号名单。
     * 候选为空是正常结果（该专业/学院还没绑账号），此时责任人留空即可，服务端不校验。
     *
     * @param ownerType 责任主体（major 专业 / college 学院）
     * @param majorId 专业ID（ownerType=major 时必传）
     * @param collegeId 学院ID（ownerType=college 时必传）
     * @return 候选账号列表（按 userId 升序）；无人命中时返回空列表
     */
    List<DecisionTaskOwnerOptionVo> ownerOptions(String ownerType, Long majorId, Long collegeId);

    /**
     * 更新进度/佐证/完成状态（专业主任自填；并发用「原进度 + 原状态」条件更新保证幂等）
     *
     * @param taskId
     * @param progress
     * @param evidenceFileId
     * @param taskStatus 可选，传 done 表示本人勾选完成
     * @param note 复盘正文（今天干了啥、签了几个企业等自由文本），只写入留痕、不落任务主表
     * @return 影响条数
     */
    int updateProgress(Long taskId, Integer progress, Long evidenceFileId, String taskStatus, String note);

    /**
     * 新增一条进度/复盘留痕（只追加，不修改历史）
     *
     * <p>对应会议原话「他可以去新增，填报上去进度、佐证材料」。
     * 动作取字典 eval_task_action（progress 进度更新 / review 复盘 / confirm 专业确认 / finish 完成）。
     *
     * @param taskId 任务ID
     * @param action 动作
     * @param content 说明/复盘正文
     * @param evidenceFileId 佐证附件ID
     * @return 影响条数
     */
    int addTaskLog(Long taskId, String action, String content, Long evidenceFileId);

    /**
     * 查询任务的留痕列表（按操作时间倒序，只追加不修改）
     *
     * <p>返回前会批量回填 {@code operatorUserName}（{@code operatorUserId} → 姓名），
     * 否则前端只能显示「用户 #1」。查不到姓名时该字段为 null，不臆造占位文案。
     *
     * @param taskId 任务ID
     * @return 留痕列表
     */
    List<DecisionTaskLog> selectLogs(Long taskId);

    /**
     * 任务甘特图数据：按决策单取任务时间条
     *
     * <p>条起点 = 任务创建时间，条终点 = 截止时间；已定截止日的排前、未定的沉底。
     * 只做展示层，不做依赖编排 / 关键路径 / 资源平衡。
     *
     * @param orderId 决策单ID
     * @return 任务列表（按截止时间升序）
     */
    List<DecisionTask> ganttByOrder(Long orderId);

    /**
     * 为任务响应补齐展示用名称（专业 / 学院）
     *
     * <p>B 线业务表只存外键 ID，名称在 A 线 {@code org_major} / {@code org_college}。
     * 本方法把本页所有 ID 去重后一次性取回名称再原地回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的任务响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<DecisionTaskVo> rows);
}
