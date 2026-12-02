package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimEnterpriseChainCreate;
import com.ruoyi.sztb.org.domain.query.DimEnterpriseChainQuery;
import com.ruoyi.sztb.org.domain.update.DimEnterpriseChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimEnterpriseChainVo;

/**
 * 企业-产业链-环节关联服务（模块 01，BR-CHAIN-04）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 服务层逻辑外键校验：环节必须属于所选链（uk_link_chain_link 语义），
 * 全库不建物理外键，由本服务兜底。
 *
 * 事务约定：create / updateEntChain / deleteEntChain 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimEnterpriseChainService {

    /**
     * 查询挂链关系列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（entId/chainId/linkId 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimEnterpriseChainVo> pageQuery(DimEnterpriseChainQuery query);

    /**
     * 按ID查询挂链关系详情
     *
     * @param id 关联ID
     * @return 挂链关系视图对象
     */
    R<DimEnterpriseChainVo> detail(Long id);

    /**
     * 新增挂链关系（linkId=0 表示仅到链、未指定环节）
     *
     * 企业、产业链必须存在；「企业+链+环节」三元组唯一（uk_ec_ent_chain_link）；
     * 环节必须属于所选链（逻辑外键校验）。
     *
     * @param create 挂链关系新增参数
     * @return 操作结果
     */
    R<?> create(DimEnterpriseChainCreate create);

    /**
     * 修改挂链关系
     *
     * 仅更新传入的字段，未传字段保持原值；三元组变更时查重；
     * 环节必须属于所选链（逻辑外键校验）。
     *
     * @param update 挂链关系更新参数（id 必填）
     * @return 操作结果
     */
    R<?> updateEntChain(DimEnterpriseChainUpdate update);

    /**
     * 删除挂链关系（逻辑删除，del_flag=2，审计留痕）
     *
     * @param id 关联ID
     * @return 操作结果
     */
    R<?> deleteEntChain(Long id);
}
