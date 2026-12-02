package com.ruoyi.sztb.org.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.vo.CollegeDeanOptionVo;
import com.ruoyi.sztb.org.domain.vo.CollegeDeptOptionVo;
import org.springframework.stereotype.Repository;

/**
 * 学院组织 Mapper
 *
 * 说明：删除守卫查询查 org_major（A 线表）——学院下有专业时不允许删除；
 * 下拉候选查询跨读若依核心表 sys_dept / sys_user（只 SELECT，不为核心表建实体，
 * 与 support/mapper/UserRoleBindingMapper 同一姿势）。
 *
 * 自定义 SQL 见 resources/mapper/org/OrgCollegeMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface OrgCollegeMapper extends BaseMapper<OrgCollege>
{
    /**
     * 统计指定学院编码是否已存在（含已逻辑删除的，因为唯一键不区分 del_flag）
     *
     * @param collegeCode 学院编码
     * @return 条数
     */
    long countByCode(@Param("collegeCode") String collegeCode);

    /**
     * 统计该学院下有多少个专业（删除守卫）
     *
     * @param collegeId 学院ID
     * @return 条数
     */
    long countMajor(@Param("collegeId") Long collegeId);

    /**
     * 查询学院「部门ID」下拉候选（未删除的 sys_dept，排除树根）
     *
     * 不走 ISysDeptService.selectDeptList：那条链上带 @DataScope，会按登录人的数据权限
     * 悄悄收窄候选，而学院映射部门是全校共用主数据，下拉必须给全量（同 /options/chain 的口径）。
     *
     * 「专家库」由调用方（服务层）按部门名再滤一道，本 SQL 不掺中文字面量。
     *
     * @return 部门下拉项（按 parent_id、order_num、dept_id 升序）；无候选时返回空列表
     */
    List<CollegeDeptOptionVo> selectDeptOptions();

    /**
     * 查询指定学院的「学院管理员用户ID」下拉候选（已授 college_admin 角色、未删除、且属于该学院）
     *
     * 候选口径见 resources/mapper/org/OrgCollegeMapper.xml 的同名 select 注释：
     * 只出「已绑定本学院」与「尚未绑定任何学院」两种账号，别的学院的学院管理员不再出现。
     *
     * 同一用户不会重复出现：sys_user_role 的主键是 (user_id, role_id)，角色不会重复授。
     *
     * @param collegeId 学院ID（sys_user_ext.college_id 的比对值）
     * @return 学院管理员下拉项（本学院已绑定的在前，未绑定的在后，各按 user_id 升序）；无候选时返回空列表
     */
    List<CollegeDeanOptionVo> selectDeanOptions(@Param("collegeId") Long collegeId);
}
