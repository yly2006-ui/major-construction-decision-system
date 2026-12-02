package com.ruoyi.sztb.support.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 组织与批次名称查询服务（模块 08）
 *
 * <p>B 线业务表只存外键 ID，展示用名称统一由本服务批量取回，避免各模块各写一份 join。
 * 名称来源为 A 线 {@code org_major} / {@code org_college} 与 {@code eval_batch}，<b>只读</b>。
 *
 * <p><b>调用姿势</b>：先把本页所有 ID 收集去重，再一次性取回 Map，最后在内存里回填。
 * 不要在循环里逐条调用，否则就是 N+1。
 *
 * @author yly
 */
public interface IOrgNameService
{
    /**
     * 批量取专业名称
     *
     * @param majorIds 专业ID集合（可为 null 或空）
     * @return 专业ID → 专业名称；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> majorNames(Collection<Long> majorIds);

    /**
     * 批量取学院名称
     *
     * @param collegeIds 学院ID集合（可为 null 或空）
     * @return 学院ID → 学院名称；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> collegeNames(Collection<Long> collegeIds);

    /**
     * 批量取批次名称
     *
     * @param batchIds 批次ID集合（可为 null 或空）
     * @return 批次ID → 批次名称；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> batchNames(Collection<Long> batchIds);

    /**
     * 批量取专家姓名
     *
     * @param expertIds 专家ID集合（可为 null 或空）
     * @return 专家ID → 姓名；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> expertNames(Collection<Long> expertIds);

    /**
     * 批量取专家业务编号（{@code EXP-001} 这种可读编号，不是自增主键）
     *
     * @param expertIds 专家ID集合（可为 null 或空）
     * @return 专家ID → 业务编号；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> expertCodes(Collection<Long> expertIds);

    /**
     * 批量取学年显示名
     *
     * @param yearIds 学年ID集合（可为 null 或空）
     * @return 学年ID → 学年显示名；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> yearNames(Collection<Long> yearIds);

    /**
     * 批量取共享企业库的企业名称
     *
     * <p>专家企业关系里 {@code ent_id=0} 表示「企业未入库」，那种行没有企业库记录、
     * 名称走手填文本，<b>不要把 0 传进来</b>。
     *
     * @param entIds 企业ID集合（可为 null 或空）
     * @return 企业ID → 企业名称；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> enterpriseNames(Collection<Long> entIds);

    /**
     * 批量取系统用户姓名（{@code sys_user}，取 {@code nick_name}）
     *
     * <p>供各业务表的「操作人 / 责任人 / 审定人 / 审核人 / 变更人 / 上传人 / 分配人」回填展示名。
     * 这些字段在各表里都只落了用户ID，不补名前端就只能显示一串数字。
     *
     * @param userIds 用户ID集合（可为 null 或空）
     * @return 用户ID → 姓名；入参为空时返回空 Map（不是 null）
     */
    Map<Long, String> userNames(Collection<Long> userIds);

    /**
     * 取专业所属学院ID（{@code org_major.college_id}）
     *
     * @param majorId 专业ID
     * @return 学院ID，专业不存在或入参为 null 时返回 null
     */
    Long collegeIdOfMajor(Long majorId);

    /**
     * 取用户绑定的专业（{@code sys_user_ext.major_id}）
     *
     * <p>用于「专业负责人只能看自己专业那一份册子」的行级过滤。
     * 只有 {@code user_type=prof} 的用户会绑专业，其余身份为 null。
     *
     * @param userId 用户ID
     * @return 专业ID，无绑定或用户不存在时返回 null
     */
    Long majorIdOfUser(Long userId);

    /**
     * 取用户绑定的学院（{@code sys_user_ext.college_id}）
     *
     * <p>用于「学院管理员默认只看本院册子」的行级过滤。
     * 教务处 / 校领导 / 超管不绑学院，返回 null 表示不按学院收窄。
     *
     * <p><b>过滤方向是 fail-closed</b>：拿不准时返回 null 会让调用方收窄失败，
     * 因此调用方必须按「先看专业绑定、再看学院绑定、都没有才放开」的顺序判断，
     * 不能反过来把 null 当成「看全部」的唯一依据。
     *
     * @param userId 用户ID
     * @return 学院ID，无绑定或用户不存在时返回 null
     */
    Long collegeIdOfUser(Long userId);

    /**
     * 取某学院下的全部专业ID（{@code org_major.college_id}）
     *
     * <p>供「无 {@code college_id} 冗余列」的业务表（如 {@code eval_rule_score}）做学院级行级过滤：
     * 先反查本院专业集合，再按 {@code major_id} 收窄。
     *
     * @param collegeId 学院ID
     * @return 专业ID列表；学院无专业或入参为 null 时返回空列表
     */
    List<Long> majorIdsOfCollege(Long collegeId);
}
