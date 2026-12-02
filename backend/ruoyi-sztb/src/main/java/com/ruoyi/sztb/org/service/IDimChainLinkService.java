package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimChainLinkCreate;
import com.ruoyi.sztb.org.domain.query.DimChainLinkQuery;
import com.ruoyi.sztb.org.domain.update.DimChainLinkUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainLinkVo;

/**
 * 产业链环节服务（模块 01，BR-CHAIN-02）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateChainLink / deleteChainLink 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * 查询只返回未删除的行（del_flag=0），删除为逻辑删除（del_flag=2，引用守卫 + 审计留痕）。
 *
 * @author ocy
 */
public interface IDimChainLinkService {

    /**
     * 查询环节列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（chainId 精确、linkName 模糊、status 精确），按 link_order 升序返回
     * @return 当前页数据与总数
     */
    TableDataInfo<DimChainLinkVo> pageQuery(DimChainLinkQuery query);

    /**
     * 按ID查询环节详情
     *
     * @param linkId 环节ID
     * @return 环节视图对象
     */
    R<DimChainLinkVo> detail(Long linkId);

    /**
     * 新增环节
     *
     * 同链内环节名唯一（uk_link_chain_name）；序号不传按 0、状态不传按 0正常；
     * 新增后同步维护产业链的环节数冗余计数。
     *
     * @param create 环节新增参数
     * @return 操作结果
     */
    R<?> create(DimChainLinkCreate create);

    /**
     * 修改环节（不允许变更所属产业链）
     *
     * 仅更新传入的字段，未传字段保持原值。
     *
     * @param update 环节更新参数
     * @return 操作结果
     */
    R<?> updateChainLink(DimChainLinkUpdate update);

    /**
     * 删除环节（逻辑删除，del_flag=2）
     *
     * 环节被企业挂接时不允许删除；删除后同步维护产业链的环节数冗余计数（只统计未删除的环节），
     * 删除动作写审计日志留痕。
     *
     * @param linkId 环节ID
     * @return 操作结果
     */
    R<?> deleteChainLink(Long linkId);
}
