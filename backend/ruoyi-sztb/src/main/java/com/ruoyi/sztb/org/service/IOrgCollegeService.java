package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.OrgCollegeCreate;
import com.ruoyi.sztb.org.domain.query.OrgCollegeQuery;
import com.ruoyi.sztb.org.domain.update.OrgCollegeUpdate;
import com.ruoyi.sztb.org.domain.vo.CollegeDeanOptionVo;
import com.ruoyi.sztb.org.domain.vo.CollegeDeptOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgCollegeVo;
import java.util.List;

/**
 * 学院组织服务（模块 01，T01-1）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateCollege / deleteCollege 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IOrgCollegeService {

    /**
     * 查询学院列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（collegeCode/collegeName 模糊，status 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<OrgCollegeVo> pageQuery(OrgCollegeQuery query);

    /**
     * 按ID查询学院详情
     *
     * @param collegeId 学院ID
     * @return 学院视图对象
     */
    R<OrgCollegeVo> detail(Long collegeId);

    /**
     * 新增学院
     *
     * 学院编码全局唯一（uk_college_code）；deptId 映射若依部门（行级权限挂接点）。
     *
     * @param create 学院新增参数
     * @return 操作结果
     */
    R<?> create(OrgCollegeCreate create);

    /**
     * 修改学院（学院编码不可修改）
     *
     * 仅更新传入的字段，未传字段保持原值；delFlag 不通过本接口改动。
     *
     * @param update 学院更新参数
     * @return 操作结果
     */
    R<?> updateCollege(OrgCollegeUpdate update);

    /**
     * 删除学院（逻辑删除，del_flag=2）
     *
     * 学院下有专业时不允许删除（先迁走或删除专业）。
     *
     * @param collegeId 学院ID
     * @return 操作结果
     */
    R<?> deleteCollege(Long collegeId);

    /**
     * 查询「部门ID」下拉候选
     *
     * 未删除的 sys_dept，排除树根与「专家库」；不分页、全量下发，供学院新增/修改表单渲染下拉。
     *
     * @return 部门下拉项（按 parent_id、order_num、dept_id 升序）
     */
    R<List<CollegeDeptOptionVo>> deptOptions();

    /**
     * 查询「学院管理员用户ID」下拉候选（按学院收窄）
     *
     * 账号身份只有一种：{@code college_admin} 角色（项目无独立院长角色，库列名 dean_user_id 是历史命名）。
     * 候选 = 已授该角色且未删除、并且<b>属于该学院</b>的账号 ——
     * 「属于」判据是 sys_user_ext.college_id：等于本院，或为空（尚未绑定）。
     * 别的学院的学院管理员不进候选；学院ID 必传，取不到有效学院时返回失败而不是退回全量。
     *
     * 该学院当前已填的 deanUserId 若不在候选里（账号已被改绑到别的学院、停用、或角色被调整过），
     * 会兜底并进列表末尾 —— 藏起来会让下拉框显示空白或一串数字ID。
     *
     * @param collegeId 学院ID（必传，不能为空）
     * @return 学院管理员下拉项（本学院已绑定的在前、未绑定的在后，兜底项排在最后）
     */
    R<List<CollegeDeanOptionVo>> deanOptions(Long collegeId);
}
