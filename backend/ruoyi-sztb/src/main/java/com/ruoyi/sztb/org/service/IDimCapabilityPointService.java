package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimCapabilityPointCreate;
import com.ruoyi.sztb.org.domain.query.DimCapabilityPointQuery;
import com.ruoyi.sztb.org.domain.update.DimCapabilityPointUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCapabilityPointVo;

/**
 * 能力点主数据服务（模块 01，T01-6）
 *
 * 1.0 由专业负责人在填报时自主新增（source_type=manual），不做校级预置。
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateCapPoint / deleteCapPoint 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimCapabilityPointService {

    /**
     * 查询能力点列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（capName 模糊，majorId/capType/status 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimCapabilityPointVo> pageQuery(DimCapabilityPointQuery query);

    /**
     * 按ID查询能力点详情
     *
     * @param capId 能力点ID
     * @return 能力点视图对象
     */
    R<DimCapabilityPointVo> detail(Long capId);

    /**
     * 新增能力点
     *
     * majorId 留空按暂未归属（0）处理，sourceType 留空默认 manual；
     * 「专业+能力点名」联合唯一（uk_cap_major_name）。
     *
     * @param create 能力点新增参数
     * @return 操作结果
     */
    R<?> create(DimCapabilityPointCreate create);

    /**
     * 修改能力点（名称或专业变更时查重）
     *
     * 仅更新传入的字段，未传字段保持原值；delFlag 不通过本接口改动。
     *
     * @param update 能力点更新参数
     * @return 操作结果
     */
    R<?> updateCapPoint(DimCapabilityPointUpdate update);

    /**
     * 删除能力点（逻辑删除，del_flag=2）
     *
     * 能力点被三维映射引用时不允许删除。
     *
     * @param capId 能力点ID
     * @return 操作结果
     */
    R<?> deleteCapPoint(Long capId);
}
