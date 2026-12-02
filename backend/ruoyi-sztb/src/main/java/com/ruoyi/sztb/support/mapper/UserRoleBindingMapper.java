package com.ruoyi.sztb.support.mapper;

import com.ruoyi.sztb.support.domain.vo.UserRoleBindingVo;
import java.util.List;
import org.apache.ibatis.annotations.Select;

/**
 * 用户 ↔ 角色绑定关系查询（支撑管理 · 用户与角色总览页）
 *
 * <p>跨表只读：读若依系统表（{@code sys_user} / {@code sys_user_role} / {@code sys_role}）
 * 与业务扩展表 {@code sys_user_ext}、主数据 {@code org_college} / {@code org_major}。
 * <b>只 SELECT、绝不写</b>，也不为系统表建实体。
 *
 * <p><b>行语义</b>：一行 = 一个 (用户, 角色) 组合；一人多角色出多行，
 * 聚合（人数统计 / 一人多角色合并成标签组）交给前端做——这里保持查询最简单、
 * 不在 SQL 里做 GROUP_CONCAT 之类的串接（分页与解析都不友好）。
 *
 * <p><b>超管口径</b>：{@code admin}（userId=1）通常没有 sys_user_role 显式授权行，
 * 内连接后自然不出现，符合总览页「业务角色显式授权」的口径（见 UserRoleBindingVo 类注释）。
 *
 * @author yly
 */
public interface UserRoleBindingMapper
{
    /**
     * 查全部用户 × 角色绑定行（含学院 / 专业绑定名称回填）
     *
     * <p>用户量级 = 演示 20 人 / 生产数百人以内，一次全量取回由前端聚合即可，
     * 不做分页（总览页的卡统计与反向统计都要求全量口径）。
     *
     * @return 绑定关系行列表（按用户ID、角色ID排序）；无人授角色时返回空列表
     */
    @Select("SELECT"
            + " u.user_id AS userId,"
            + " u.user_name AS userName,"
            + " IFNULL(NULLIF(u.nick_name, ''), u.user_name) AS displayName,"
            + " r.role_id AS roleId,"
            + " r.role_key AS roleKey,"
            + " r.role_name AS roleName,"
            + " ext.college_id AS collegeId,"
            + " c.college_name AS collegeName,"
            + " ext.major_id AS majorId,"
            + " m.major_name AS majorName,"
            + " u.status AS status,"
            + " u.create_time AS createTime"
            + " FROM sys_user u"
            + " JOIN sys_user_role ur ON ur.user_id = u.user_id"
            + " JOIN sys_role r ON r.role_id = ur.role_id AND r.del_flag = '0'"
            + " LEFT JOIN sys_user_ext ext ON ext.user_id = u.user_id"
            + " LEFT JOIN org_college c ON c.college_id = ext.college_id AND c.del_flag = '0'"
            + " LEFT JOIN org_major m ON m.major_id = ext.major_id AND m.del_flag = '0'"
            + " WHERE u.del_flag = '0'"
            + " ORDER BY u.user_id, r.role_id")
    List<UserRoleBindingVo> listBindings();
}
