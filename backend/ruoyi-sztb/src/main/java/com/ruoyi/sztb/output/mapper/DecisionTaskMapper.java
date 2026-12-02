package com.ruoyi.sztb.output.mapper;

import java.util.Date;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskOwnerOptionVo;

/**
 * 决策单行动任务 Mapper（模块 07）
 *
 * @author yly
 */
public interface DecisionTaskMapper extends BaseMapper<DecisionTask>
{
    /**
     * 条件更新进度：仅当任务仍处于「读到的原进度 + 原状态」时才写入（并发幂等）
     *
     * 用于 updateProgress：专业负责人 / 学院 / 教务处都可能更新同一任务的进度，
     * 先读后写存在竞态窗口，并发下会出现「终值不确定」且 finish_time 被后写覆盖。
     * 把读到的 (progress, task_status) 作为 WHERE 条件，判断与写入压进同一条 SQL。
     *
     * 注意：本方法覆盖 updateProgress 的全部字段组合（三个可选字段各自按「传了才改」拼装），
     * evidenceFileId 为 null 时不改该列；taskStatus 为 null 时不改状态与 finish_time。
     *
     * <p><b>finish_time 的三个方向（2026-10-13 修订）：</b>
     * <ul>
     *   <li>状态<b>跃迁到</b> {@code done}：调用方传 {@code finishTime} 写入
     *       （已是 done 的重复提交不传，不刷新完成时间）；</li>
     *   <li>状态改到<b>人工终态</b> {@code closed} / {@code cancelled}：属收尾动作，完成时间<b>保留</b>
     *       —— 归档既被驾驶舱算作「按期完成」，就必须留着完成时间；</li>
     *   <li>状态<b>回退</b>到未完成态（{@code pending} / {@code in_progress}）：置 {@code clearFinishTime=true}
     *       显式清空，否则会留下「状态已回退、却还挂着完成时间」的脏行
     *       （列表上表现为「进行中 + 完成时间」并存）。</li>
     * </ul>
     * 写入与清空由调用方保证互斥，同时为真时以清空为准（写在前面，后面的 {@code <if>} 覆盖）。
     *
     * @param taskId 任务ID
     * @param progress 新进度（null=不变）
     * @param taskStatus 新状态（null=不变）
     * @param finishTime 完成时间（仅状态跃迁到 done 时传值，否则 null）
     * @param clearFinishTime 是否清空完成时间（状态回退到未完成态时 true；收尾到终态时 false）
     * @param evidenceFileId 佐证附件ID（null=不变）
     * @param expectProgress 预期原进度
     * @param expectStatus 预期原状态
     * @return 影响行数（1=更新成功，0=已被他人变更）
     */
    @Update("<script>"
            + "update decision_task "
            + "<set>"
            + "  <if test='progress != null'>progress = #{progress},</if>"
            + "  <if test='taskStatus != null'>task_status = #{taskStatus},</if>"
            + "  <if test='clearFinishTime'>finish_time = null,</if>"
            + "  <if test='finishTime != null'>finish_time = #{finishTime},</if>"
            + "  <if test='evidenceFileId != null'>evidence_file_id = #{evidenceFileId},</if>"
            + "  update_time = now() "
            + "</set>"
            + "where task_id = #{taskId} "
            + "  and progress = #{expectProgress} "
            + "  and task_status = #{expectStatus}"
            + "</script>")
    int updateProgressIfMatch(@Param("taskId") Long taskId,
                              @Param("progress") Integer progress,
                              @Param("taskStatus") String taskStatus,
                              @Param("finishTime") Date finishTime,
                              @Param("clearFinishTime") boolean clearFinishTime,
                              @Param("evidenceFileId") Long evidenceFileId,
                              @Param("expectProgress") Integer expectProgress,
                              @Param("expectStatus") String expectStatus);

    /**
     * 查询行动任务「责任人用户ID」下拉候选（新增任务表单用）
     *
     * <p>跨读若依核心表 {@code sys_user} / {@code sys_user_role} / {@code sys_role} 与业务扩展表
     * {@code sys_user_ext}（只 SELECT，不为核心表建实体，与 {@code OrgCollegeMapper#selectDeanOptions}
     * 同一姿势）。判据取<b>角色</b>而不是 {@code sys_user_ext.user_type}：本表的绑定允许为空
     * （库里有多个持角色但无 ext 行的账号，见 E 组实测），拿它当「是不是这个角色」用会把这些账号全漏掉。
     *
     * <p><b>两个分支由调用方二选一传参</b>（服务层按责任主体翻译好，本 SQL 不掺中文/身份字面量）：
     * <ul>
     *   <li>{@code majorId} 非空：专业层责任人 = 该专业绑定的专业负责人（{@code ext.major_id} 命中）；</li>
     *   <li>{@code collegeId} 非空：学院层责任人 = 该学院的院长。<b>两个来源取并集</b>——
     *       {@code ext.college_id} 命中的绑定账号，<b>或</b> {@code org_college.dean_user_id}
     *       指向的那个账号。少任何一边都会漏人：库里有学院只在 {@code dean_user_id} 上挂了院长
     *       （该账号没有 ext 行），也有学院只把 {@code college_admin} 账号绑到了 {@code ext.college_id}
     *       而 {@code dean_user_id} 为空。</li>
     * </ul>
     *
     * <p>不过滤 {@code u.status}：停用账号也可能是该专业/学院当前的人，藏起来会让下拉框显示空白，
     * 状态原样下发、由前端置灰（同 {@code OrgCollegeMapper#selectDeanOptions} 口径）。
     *
     * <p>列别名逐个写死：本库 {@code mapUnderscoreToCamelCase} 是注释掉的（默认 false），
     * 不写别名就全字段为 null。
     *
     * @param roleKey   角色标识（{@code sys_role.role_key}），由服务层按责任主体给出
     * @param majorId   专业ID，null 表示不按专业过滤
     * @param collegeId 学院ID，null 表示不按学院过滤
     * @return 去重后的候选账号（按 user_id 升序）；无人命中时返回空列表
     */
    @Select("<script>"
            + "select distinct u.user_id as userId, "
            + "ifnull(nullif(u.nick_name, ''), u.user_name) as nickName, "
            + "u.user_name as userName, u.status as status "
            + "from sys_user u "
            + "join sys_user_role ur on ur.user_id = u.user_id "
            + "join sys_role r on r.role_id = ur.role_id and r.del_flag = '0' "
            + "left join sys_user_ext ext on ext.user_id = u.user_id "
            + "where u.del_flag = '0' and r.role_key = #{roleKey} "
            + "<if test='majorId != null'>and ext.major_id = #{majorId} </if>"
            + "<if test='collegeId != null'>and (ext.college_id = #{collegeId} "
            + "or u.user_id = (select c.dean_user_id from org_college c "
            + "where c.college_id = #{collegeId} and c.del_flag = '0')) </if>"
            + "order by u.user_id"
            + "</script>")
    List<DecisionTaskOwnerOptionVo> selectOwnerOptions(@Param("roleKey") String roleKey,
                                                       @Param("majorId") Long majorId,
                                                       @Param("collegeId") Long collegeId);
}
