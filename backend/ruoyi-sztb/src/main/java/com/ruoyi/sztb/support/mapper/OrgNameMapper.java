package com.ruoyi.sztb.support.mapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 主数据「ID → 名称」只读查询（模块 08）
 *
 * <p>B 线各业务表只落外键 ID（{@code major_id} / {@code college_id} / {@code batch_id} /
 * {@code expert_id} / {@code year_id}），名称一律存在主数据表里，不在业务表上。
 * 本 Mapper 是 B 线批量取名的唯一出口，供各模块列表/详情在转 VO 后一次性补齐展示名称。
 *
 * <p>六个名称源：A 线 {@code org_major} / {@code org_college} / {@code eval_batch} /
 * {@code eval_school_year}，B 线 05 的 {@code eval_expert}，以及共享企业库 {@code dim_sample_enterprise}。
 *
 * <p><b>跨线只读纪律</b>：涉及 A 线表时只 SELECT，绝不写（与 {@code DashboardMapper} 同一口径）。
 *
 * <p><b>不过滤 del_flag</b>：历史记录要能显示已被逻辑删除的专业/学院名称，
 * 一旦过滤，旧数据的名称会变成空白。名称是只读展示，不受逻辑删除影响。
 *
 * @author yly
 */
public interface OrgNameMapper
{
    /**
     * 批量取专业名称
     *
     * @param ids 专业ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT major_id AS id, major_name AS name FROM org_major WHERE major_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectMajorNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取学院名称
     *
     * @param ids 学院ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT college_id AS id, college_name AS name FROM org_college WHERE college_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectCollegeNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取批次名称
     *
     * @param ids 批次ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT batch_id AS id, batch_name AS name FROM eval_batch WHERE batch_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectBatchNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取专家姓名
     *
     * @param ids 专家ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT expert_id AS id, expert_name AS name FROM eval_expert WHERE expert_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectExpertNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取专家业务编号（{@code EXP-001} 这种可读编号，不是自增主键）
     *
     * @param ids 专家ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT expert_id AS id, expert_code AS name FROM eval_expert WHERE expert_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectExpertCodes(@Param("ids") Collection<Long> ids);

    /**
     * 批量取学年显示名
     *
     * @param ids 学年ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT year_id AS id, year_name AS name FROM eval_school_year WHERE year_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectYearNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取共享企业库的企业名称
     *
     * <p>注意调用方：专家企业关系的 {@code ent_id=0} 表示「企业未入库」，那种行没有企业库记录，
     * 名称走同表的 {@code ent_name_text} 手填文本，<b>不要拿 0 来查这里</b>。
     *
     * @param ids 企业ID集合（调用方保证非空且不含 0）
     * @return 每行含 {@code id} / {@code name}
     */
    @Select("<script>SELECT ent_id AS id, ent_name AS name FROM dim_sample_enterprise WHERE ent_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectEnterpriseNames(@Param("ids") Collection<Long> ids);

    /**
     * 批量取系统用户姓名（{@code sys_user.nick_name}）
     *
     * <p>各业务表的「操作人 / 责任人 / 审定人 / 审核人 / 变更人 / 上传人 / 分配人」都只落
     * 用户ID，展示时要能显示姓名，否则前端只能看到一串数字。
     *
     * <p><b>不过滤 {@code del_flag}</b>：与被停用/删除用户相关的历史留痕仍要显示姓名，
     * 一旦过滤，旧记录的责任人会变成空白（与专业/学院名称同一口径）。
     *
     * <p><b>跨模块只读纪律</b>：本表属系统模块 {@code sys_user}，此处只 SELECT，绝不写。
     *
     * @param ids 用户ID集合（调用方保证非空）
     * @return 每行含 {@code id} / {@code name}（取 {@code nick_name}，为空时回退 {@code user_name}）
     */
    @Select("<script>SELECT user_id AS id, IFNULL(NULLIF(nick_name, ''), user_name) AS name "
            + "FROM sys_user WHERE user_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<Map<String, Object>> selectUserNames(@Param("ids") Collection<Long> ids);

    /**
     * 取专业所属学院ID（{@code org_major.college_id}）
     *
     * <p>用于审定落库时回填 {@code eval_verdict.college_id}（冗余列，供台账按学院过滤）。
     *
     * @param majorId 专业ID
     * @return 学院ID，专业不存在返回 null
     */
    @Select("SELECT college_id FROM org_major WHERE major_id = #{majorId}")
    Long selectCollegeIdByMajorId(@Param("majorId") Long majorId);

    /**
     * 取用户绑定的专业（{@code sys_user_ext.major_id}）
     *
     * <p>供 A 线模块 04 册子台账做行级过滤：专业负责人只能看自己专业那一份。
     * 该表与 {@code sys_user} 一对一，一个用户至多一行，无需去重。
     *
     * @param userId 用户ID
     * @return 专业ID，无绑定或用户不存在返回 null
     */
    @Select("SELECT major_id FROM sys_user_ext WHERE user_id = #{userId}")
    Long selectMajorIdByUserId(@Param("userId") Long userId);

    /**
     * 取用户绑定的学院（{@code sys_user_ext.college_id}）
     *
     * <p>供 A 线模块 04 册子台账做行级过滤：学院管理员（102 college_admin）默认只看本院。
     * 教务处 / 校领导 / 超管该列为 null，表示不按学院收窄。
     *
     * @param userId 用户ID
     * @return 学院ID，无绑定或用户不存在返回 null
     */
    @Select("SELECT college_id FROM sys_user_ext WHERE user_id = #{userId}")
    Long selectCollegeIdByUserId(@Param("userId") Long userId);

    /**
     * 取某学院下的全部专业ID（{@code org_major.college_id}）
     *
     * <p>供 B 线无 {@code college_id} 冗余列的业务表（如 {@code eval_rule_score}）做学院级行级过滤：
     * 先反查本院专业集合，再按 {@code major_id} 收窄。
     *
     * @param collegeId 学院ID
     * @return 专业ID列表；学院无专业或入参为 null 时返回空列表
     */
    @Select("SELECT major_id FROM org_major WHERE college_id = #{collegeId}")
    List<Long> selectMajorIdsByCollegeId(@Param("collegeId") Long collegeId);

    /**
     * 取用户业务身份（{@code sys_user_ext.user_type}）
     *
     * <p>供 A 线模块 04 的流转留痕记录「谁以什么身份操作的」：同样是驳回，
     * 学院管理员与教务处点下去的意义不同，日志里只留 user_id 看不出来。
     * 取值见字典 {@code eval_user_type}（leader校领导 / office教务处 / college_admin学院管理员 /
     * prof专业负责人 / expert评审专家 / sysadmin超管）。
     *
     * @param userId 用户ID
     * @return 业务身份，无档案或用户不存在返回 null
     */
    @Select("SELECT user_type FROM sys_user_ext WHERE user_id = #{userId}")
    String selectUserTypeByUserId(@Param("userId") Long userId);
}
