package com.ruoyi.sztb.org.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.OrgMajorCreate;
import com.ruoyi.sztb.org.domain.query.OrgMajorQuery;
import com.ruoyi.sztb.org.domain.update.OrgMajorUpdate;
import com.ruoyi.sztb.org.domain.vo.MajorOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgMajorVo;

/**
 * 专业档案服务（模块 01，T01-2）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateMajor / deleteMajor 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IOrgMajorService {

    /**
     * 查询专业列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（majorCode/majorName 模糊，collegeId/majorStatus/evalFlag 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<OrgMajorVo> pageQuery(OrgMajorQuery query);

    /**
     * 查询专业下拉选项（按当前用户可见范围收窄）
     *
     * 与 pageQuery 的区别是**收窄**：pageQuery 是台账列表 + 全仓的名称字典，给全量；
     * 本方法是筛选 / 表单候选，只给当前用户能操作的那些（专业负责人本专业、学院管理员
     * 本院、教务处 / 校领导 / 超管全量，归属解析不出来时给空）。口径与理由见
     * {@code OrgPermissionSupport}。
     *
     * 不分页：全校专业量级是几十，下拉一次取全量后由前端内存过滤。
     *
     * @return 可见范围内的专业选项，按 sortNo、majorId 升序
     */
    R<List<MajorOptionVo>> majorOptions();

    /**
     * 按ID查询专业详情
     *
     * @param majorId 专业ID
     * @return 专业视图对象
     */
    R<OrgMajorVo> detail(Long majorId);

    /**
     * 新增专业
     *
     * majorStatus 默认 active（在招）；evalFlag 默认 1（参评）；暂停招生 ≠ 不建档（T01-2）；
     * 专业编码全局唯一（uk_major_code）。
     *
     * @param create 专业新增参数
     * @return 操作结果
     */
    R<?> create(OrgMajorCreate create);

    /**
     * 修改专业（国家专业目录编码不可修改）
     *
     * 仅更新传入的字段，未传字段保持原值；delFlag 不通过本接口改动。
     *
     * @param update 专业更新参数
     * @return 操作结果
     */
    R<?> updateMajor(OrgMajorUpdate update);

    /**
     * 删除专业（逻辑删除，del_flag=2）
     *
     * 已进入批次参评范围的专业不允许删除。
     *
     * @param majorId 专业ID
     * @return 操作结果
     */
    R<?> deleteMajor(Long majorId);
}
