package com.ruoyi.sztb.support.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 系统用户「归属部门」定向更新（绑定学院时联动）
 *
 * <p><b>为什么单开一个 Mapper 而不复用 {@code ISysUserService#updateUser}</b>：
 * 若依那个 {@code updateUser} 会**先删后插** {@code sys_user_role} / {@code sys_user_post}
 * （见 {@code SysUserServiceImpl}），只为了改一个 {@code dept_id} 而调它，
 * 必须先把角色回填成 {@code roleIds} 再提交，否则会把账号已有角色**清空** ——
 * 专家模块 {@code EvalExpertAccountServiceImpl#renameLinkedSysUser} 正是踩过这个坑，
 * 才在那里写了「先查回完整用户、把已有角色映射回 roleIds」的规避代码。
 * 绑学院只改一列，用不着一整套读改写，一条定向 UPDATE 语义更清楚、也不会误伤角色。
 *
 * <p><b>为什么不把方法加到 {@code ruoyi-system} 的 {@code SysUserMapper}</b>：
 * 那是共享模块（B 线同样在改），为一个 A 线绑学院功能去动它，合并时要额外对齐。
 * 本仓已有先例：{@code OrgNameMapper} 直接以注解 SQL 读 {@code sys_user} / {@code org_college}
 * 等外模块表，本 Mapper 与之同类，只是方向相反（写而非读），故同样落在 {@code ruoyi-sztb} 侧。
 *
 * <p><b>写本表的唯一入口</b>：{@code UserCollegeBindServiceImpl}（单账号绑/解绑学院）与
 * {@code UserMajorBindServiceImpl#syncMajorCollege}（专业换学院时按专业批量搬）。绑定业务里
 * 「部门」都是派生字段（由 {@code org_college.dept_id} 反推），不接受前端传入，
 * 所以这里签名只收 ID，没有其它列可改。
 *
 * @author ocy
 */
public interface SysUserDeptMapper
{
    /**
     * 把用户的归属部门改为指定部门
     *
     * <p>{@code update_time} 与若依 {@code updateUser} 的写法保持一致（{@code sysdate()}），
     * {@code update_by} 不在这里写：调用方是业务绑定动作，操作人姓名由审计表留痕，
     * 不往 {@code sys_user} 上盖（避免把「谁改的部门」和「谁最后一次改了这个用户」混为一谈）。
     *
     * @param userId 用户ID（sys_user.user_id）
     * @param deptId 部门ID（sys_dept.dept_id，调用方保证非空且未删除）
     * @return 影响行数（用户不存在时为 0）
     */
    @Update("UPDATE sys_user SET dept_id = #{deptId}, update_time = sysdate() WHERE user_id = #{userId}")
    int updateUserDept(@Param("userId") Long userId, @Param("deptId") Long deptId);

    /**
     * 把某专业名下、且当前部门正好落在原学院映射部门上的账号，批量搬到新学院映射部门
     *
     * <p>专业换学院（{@code org_major.college_id} 变更）时的一次性联动，见
     * {@code UserMajorBindServiceImpl#syncMajorCollege}。<b>为何一条 JOIN UPDATE 而不是先查
     * userId 再逐个 {@link #updateUserDept}</b>：一是避免 N+1，二是「当前部门 = 原学院部门」
     * 这个判据必须和写入在同一条语句里求值 —— 分开做会在两次查询之间留竞态窗口，
     * 把刚被别处改过部门的账号也搬走（该判据的意义见 {@code UserCollegeBindServiceImpl#restoreDeptToRoot}：
     * 部门已被改成别处 = 那是别处的信息，不该被搬）。
     *
     * @param majorId   专业ID（org_major.major_id）
     * @param oldDeptId 原学院映射的部门ID（只搬当前部门等于它的账号）
     * @param newDeptId 新学院映射的部门ID
     * @return 影响行数
     */
    @Update("UPDATE sys_user u JOIN sys_user_ext e ON e.user_id = u.user_id "
            + "SET u.dept_id = #{newDeptId}, u.update_time = sysdate() "
            + "WHERE e.major_id = #{majorId} AND u.dept_id = #{oldDeptId}")
    int updateDeptByMajor(@Param("majorId") Long majorId,
                          @Param("oldDeptId") Long oldDeptId,
                          @Param("newDeptId") Long newDeptId);
}
