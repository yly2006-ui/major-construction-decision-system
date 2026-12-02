package com.ruoyi.sztb.support.service;

import com.ruoyi.sztb.support.domain.vo.UserCollegeBindVo;

/**
 * 账号绑定学院服务（学院管理员）
 *
 * <p>给一个已存在的若依账号绑定/改绑学院，<b>一次写两头</b>：
 * <ol>
 *   <li>{@code sys_user_ext.college_id} —— 业务侧归属，A 线模块 03/04 行级判权的输入；</li>
 *   <li>{@code sys_user.dept_id} —— 若依侧归属，用户管理页与部门树看的是这一列。</li>
 * </ol>
 * 部门<b>不单独收</b>，由 {@code org_college.dept_id} 反推 —— 与绑专业接口
 * 「学院由 {@code org_major.college_id} 反推」同一原则：一致性靠构造保证，不靠事后校验。
 *
 * <p><b>为什么这一步必须走接口</b>：若依原生建号/改号只写 {@code sys_user} 一侧，
 * 而判权只认 {@code sys_user_ext.college_id}（{@code FillPermissionSupport#currentScope}）。
 * 于是「角色勾了学院管理员、部门也选对了，但 {@code college_id} 是空的」这种账号
 * 在业务上等于没归属。库里已有实例：222/223/224/225 四个学院管理员，
 * 部门填得都对，{@code sys_user_ext} 整行缺失。
 *
 * <p><b>为什么过去不提供解绑、现在又能提供了</b>：当初的顾虑是「把 {@code college_id}
 * 单独置空」会让账号落到「两条绑定都为空」的分支 —— 那正是教务处/校领导的
 * unrestricted 语义（全校可见），是提权不是降权。2026-10-11 起解绑改为<b>成套回收</b>：
 * 置空归属的同时回收 {@code college_admin} 角色 —— 没有角色的普通账号进不了业务页面，
 * unrestricted 分支对它不可达，提权路径被堵死。见 {@link #unbindCollege(Long)}。
 *
 * @author ocy
 */
public interface IUserCollegeBindService
{
    /**
     * 绑定/改绑学院（首绑与改绑同一个方法：{@code user_id} 是主键，天然 upsert）
     *
     * <p>事务内依次：校验用户有效 → 校验学院有效且已映射部门 → upsert 绑定行 →
     * 联动写 {@code sys_user.dept_id} → 确保 {@code college_admin} 角色已授 → 写审计。
     * 任何一步失败整体回滚。
     *
     * <p>幂等：重复绑同一学院返回成功且不改库；角色已有时不重复授。
     *
     * @param userId    用户ID（sys_user.user_id），必须存在、未删除且未停用
     * @param collegeId 学院ID（org_college.college_id），必须存在、未删除且已映射若依部门
     * @return 绑定后的最终状态（含反推的部门与名称回填）
     * @throws com.ruoyi.common.exception.ServiceException 用户/学院无效，
     *         或该账号已有<b>其他</b>业务身份（专业负责人 / 评审专家等）时拒绝
     */
    UserCollegeBindVo bindCollege(Long userId, Long collegeId);

    /**
     * 解除账号的学院管理员绑定（2026-10-11 新增）
     *
     * <p>与 bindCollege 配对的逆向动作，<b>四处联动、一个事务</b>：
     * <ol>
     *   <li>{@code sys_user_ext.college_id} 置空、{@code user_type} 回落 {@code 'staff'}
     *       （该列 {@code NOT NULL DEFAULT 'staff'}，无身份在库里的表示就是 staff，不能写 null）；</li>
     *   <li>还原 {@code sys_user.dept_id} 到部门树根节点 —— 与 bind 联动写部门对称，
     *       否则用户管理页（读 dept）仍把他算在学院里、学院管理页（读绑定）已经没有他；</li>
     *   <li>回收 {@code college_admin} 角色（sys_user_role 删行）—— 这是堵提权的关键：
     *       单独置空归属列会让账号落进 unrestricted（全校可见）分支，而把角色一并拿走后，
     *       账号不再持有任何业务菜单/权限，unrestricted 对它不可达；</li>
     *   <li>清掉 {@code org_college.dean_user_id} 指向该账号的残留引用（可能不止一个学院），
     *       避免出现「学院页还挂着他的名字、判权却已无归属」的左右不一致。</li>
     * </ol>
     * 写审计、任何一步失败整体回滚，均与 bindCollege 同纪律。
     *
     * <p>幂等：账号本就未绑定、未持角色、也无 dean 引用时，返回成功且不改库
     * （出参 {@code unbound=false}）。停用中的账号也允许解绑 —— 「先停用再清理」是合法路径。
     *
     * @param userId 用户ID（sys_user.user_id），必须存在且未删除；允许已停用
     * @return 解绑后的最终状态（{@code collegeId=null}、{@code unbound} 标记是否真的动了库）
     * @throws com.ruoyi.common.exception.ServiceException 用户不存在，
     *         或该账号业务身份不是学院管理员/无身份（专业负责人、评审专家等）时拒绝
     */
    UserCollegeBindVo unbindCollege(Long userId);
}
