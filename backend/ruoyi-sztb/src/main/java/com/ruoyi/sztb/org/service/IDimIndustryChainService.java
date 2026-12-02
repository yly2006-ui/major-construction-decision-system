package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimIndustryChainCreate;
import com.ruoyi.sztb.org.domain.query.DimIndustryChainQuery;
import com.ruoyi.sztb.org.domain.update.DimIndustryChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndustryChainVo;

/**
 * 产业链库服务（模块 01，BR-CHAIN-01）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateChain / deleteChain 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * 删除为逻辑删除（del_flag=2），删除前做三级引用守卫（环节 / 企业挂链 / 申请单），
 * 删除动作写审计日志留痕；删除后链编码不可复用。
 *
 * @author ocy
 */
public interface IDimIndustryChainService {

    /**
     * 查询产业链列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（chainCode/chainName 模糊，gbId/chainAttr/chainStatus/sourceType 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimIndustryChainVo> pageQuery(DimIndustryChainQuery query);

    /**
     * 按ID查询产业链详情
     *
     * @param chainId 产业链ID
     * @return 产业链视图对象
     */
    R<DimIndustryChainVo> detail(Long chainId);

    /**
     * 新增产业链
     *
     * chainCode 留空时按 IC-XXX 自动生成；gbId 必填（行业代码从行业分类表带入）；
     * 「链名+行业代码」联合唯一（uk_chain_name_gb，BR-CHAIN-01）。
     *
     * @param create 产业链新增参数
     * @return 操作结果
     */
    R<?> create(DimIndustryChainCreate create);

    /**
     * 修改产业链（链编码不可修改）
     *
     * 仅更新传入的字段，未传字段保持原值；链编码不允许修改（对外标识）。
     *
     * @param update 产业链更新参数
     * @return 操作结果
     */
    R<?> updateChain(DimIndustryChainUpdate update);

    /**
     * 删除产业链（逻辑删除，del_flag=2）
     *
     * 链下有环节、被企业挂接或由申请单落地时不允许删除；删除动作写审计日志留痕。
     * 删除后链编码不可复用（DB 唯一键不区分 del_flag）。
     *
     * @param chainId 产业链ID
     * @return 操作结果
     */
    R<?> deleteChain(Long chainId);
}
