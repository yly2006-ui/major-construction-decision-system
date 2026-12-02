package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimSampleEnterpriseCreate;
import com.ruoyi.sztb.org.domain.query.DimSampleEnterpriseQuery;
import com.ruoyi.sztb.org.domain.update.DimSampleEnterpriseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimSampleEnterpriseVo;

/**
 * 样本企业库服务（模块 01，T01-5、BR-ENT-01）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 全校共享单库：教务处维护 + 批量导入 + 专业申报入库（source_type=apply）。
 * 本表无 del_flag 列，删除为物理删除（四级引用守卫 + 审计留痕）。
 *
 * 事务约定：create / updateEnterprise / deleteEnterprise 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimSampleEnterpriseService {

    /**
     * 查询企业列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（entCode/entName/uscc 模糊，entAttr/entStatus/sourceType 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimSampleEnterpriseVo> pageQuery(DimSampleEnterpriseQuery query);

    /**
     * 按ID查询企业详情
     *
     * @param entId 企业ID
     * @return 企业视图对象
     */
    R<DimSampleEnterpriseVo> detail(Long entId);

    /**
     * 新增企业
     *
     * entCode 留空时按 E-XXX 自动生成；uscc 必填且全局唯一（BR-ENT-01）。
     *
     * @param create 企业新增参数
     * @return 操作结果
     */
    R<?> create(DimSampleEnterpriseCreate create);

    /**
     * 修改企业（企业编码与统一社会信用代码不可修改）
     *
     * 仅更新传入的字段，未传字段保持原值；企业编码与统一社会信用代码不允许修改
     * （对外标识，被 COI 比对引用）；本表无 del_flag，删除标志不通过本接口改动。
     *
     * @param update 企业更新参数
     * @return 操作结果
     */
    R<?> updateEnterprise(DimSampleEnterpriseUpdate update);

    /**
     * 删除企业（物理删除，表无 del_flag 列）
     *
     * 被挂链、专家关系、岗位样本或产业证据引用时不允许删除；删除动作写审计日志留痕。
     *
     * @param entId 企业ID
     * @return 操作结果
     */
    R<?> deleteEnterprise(Long entId);
}
