package com.ruoyi.sztb.support.service;

import com.ruoyi.sztb.support.domain.vo.UserMajorBindVo;

/**
 * 账号绑定专业服务（专业负责人）
 *
 * <p>给一个已存在的若依账号绑定/改绑专业，写入 {@code sys_user_ext}。
 * 这是该表<b>全仓唯一的写路径</b>——此前所有对它的访问都是 SELECT。
 *
 * <p><b>为什么必须走接口而不是让前端在若依用户页填</b>：若依原生建号只写
 * {@code sys_user} / {@code sys_user_post} / {@code sys_user_role}，{@code SysUser}
 * 实体里根本没有专业字段；而判权只看 {@code sys_user_ext} 的绑定值，
 * 「有 role 但 major_id 为空」的账号会被判成 unrestricted → <b>全校可见</b>。
 *
 * <p><b>本服务不提供解绑</b>：把 {@code major_id} 单独置 null 会让账号变 unrestricted，
 * 那是提权不是降权。离职/离岗请走若依停用（{@code sys_user.status='1'}），
 * 停用后登录即被拒，{@code sys_user_ext} 那行留着无害。
 *
 * <p>别拿学院侧的 {@code IUserCollegeBindService#unbindCollege}（2026-10-11 新增）类推这里：
 * 那边敢解绑是因为把 {@code college_admin} 角色一并回收了；专业侧若照搬（清 {@code major_id}
 * + 回收 {@code major_leader} 角色），等于在用户页一步抹掉专业负责人的全部归属，
 * 而专业负责人的常规移交流程是「改绑到下一任」而非解绑 —— 在需求方明确要之前不做。
 *
 * @author ocy
 */
public interface IUserMajorBindService
{
    /**
     * 绑定/改绑专业（首绑与改绑同一个方法：{@code user_id} 是主键，天然 upsert）
     *
     * <p>事务内依次：校验用户与专业有效 → 由专业反推学院 → upsert 绑定行 →
     * 确保 {@code major_leader} 角色已授 → 写审计。任何一步失败整体回滚。
     *
     * <p>幂等：重复绑同一专业返回成功且不改库；角色已有时不重复授。
     *
     * @param userId  用户ID（sys_user.user_id），必须存在、未删除且未停用
     * @param majorId 专业ID（org_major.major_id），必须存在且未删除
     * @return 绑定后的最终状态（含反推的学院与名称回填）
     * @throws com.ruoyi.common.exception.ServiceException 用户/专业无效，
     *         或该账号已有<b>其他</b>业务身份（如评审专家）时拒绝
     */
    UserMajorBindVo bindMajor(Long userId, Long majorId);

    /**
     * 专业所属学院变更后，把它名下绑定账号的「学院」整批跟上（模块 01 改专业时调用）
     *
     * <p><b>为什么需要这个动作</b>：{@code sys_user_ext.college_id} 是
     * {@code org_major.college_id} 的<b>冗余副本</b>（{@code SysUserExt} 类注释写明它
     * 「由专业反推填入」、不参与判权）。{@link #bindMajor} 只在这条绑定建成的那一刻
     * 把副本写对一次，此后专业换学院它不会自己变 —— 库上无外键、无 CHECK、无触发器，
     * 没有任何东西在兜底。暴露点不是判权（{@code byMajor} 优先、{@code college_id} 不参与），
     * 而是「用户与角色总览页」的 JOIN 会一直显示负责人还在原学院。
     *
     * <p>联动两处，口径与绑学院（{@code UserCollegeBindServiceImpl}）保持一致：
     * <ol>
     *   <li>{@code sys_user_ext.college_id} —— 该专业名下<b>所有</b>绑定行无条件改成新学院
     *       （包括副本本来是空的脏行）；</li>
     *   <li>{@code sys_user.dept_id} —— <b>仅当</b>账号当前部门正好落在原学院映射部门上时
     *       才搬到新学院映射部门；部门已被改成别处的（换岗、人工调整）保留不动。
     *       任一侧学院没有映射部门就不搬。</li>
     * </ol>
     *
     * <p>不写审计：这是模块 01 改专业的一次派生副作用，专业编辑本身已由
     * {@code OrgMajorServiceImpl} 记了留痕（before/after 含 college_id），
     * 再为每个受影响的账号各记一行会把留痕页刷成噪声。次数与明细走日志。
     *
     * <p>幂等：新旧学院相同 → 直接返回 0，不碰任何行。
     *
     * @param majorId      专业ID（org_major.major_id）
     * @param oldCollegeId 变更前的学院ID（用于定位「原学院映射部门」，可空）
     * @param newCollegeId 变更后的学院ID
     * @return 实际改动的业务绑定行数（部门搬了几行只进日志，不参与返回值语义）
     */
    int syncMajorCollege(Long majorId, Long oldCollegeId, Long newCollegeId);
}
