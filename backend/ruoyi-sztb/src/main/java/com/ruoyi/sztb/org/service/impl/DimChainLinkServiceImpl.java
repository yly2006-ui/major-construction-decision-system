package com.ruoyi.sztb.org.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.org.domain.create.DimChainLinkCreate;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.query.DimChainLinkQuery;
import com.ruoyi.sztb.org.domain.update.DimChainLinkUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainLinkVo;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.org.mapping.DimChainLinkMapping;
import com.ruoyi.sztb.org.service.IDimChainLinkService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 产业链环节服务实现
 *
 * 删除为逻辑删除（del_flag=2），删除前做引用守卫（企业挂链），
 * 删除动作写审计日志留痕。
 *
 * @author ocy
 */
@Service
public class DimChainLinkServiceImpl implements IDimChainLinkService {

    private static final Logger log = LoggerFactory.getLogger(DimChainLinkServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_LINK = "dim_chain_link";

    /** 环节名长度上限 */
    private static final int NAME_MAX_LENGTH = 50;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimChainLinkVo> pageQuery(DimChainLinkQuery query) {
        DimChainLinkQuery condition = query == null ? new DimChainLinkQuery() : query;
        LambdaQueryWrapper<DimChainLink> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL);
        lqw.eq(condition.getChainId() != null, DimChainLink::getChainId, condition.getChainId());
        lqw.like(StringUtils.isNotEmpty(condition.getLinkName()), DimChainLink::getLinkName, condition.getLinkName());
        lqw.eq(StringUtils.isNotEmpty(condition.getStatus()), DimChainLink::getStatus, condition.getStatus());
        lqw.orderByAsc(DimChainLink::getLinkOrder);
        lqw.orderByAsc(DimChainLink::getLinkId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimChainLink> list = chainLinkMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimChainLinkVo> dimChainLinkVos = DimChainLinkMapping.INSTANCE.to(list);
        TableDataInfo<DimChainLinkVo> table = new TableDataInfo<>(dimChainLinkVos , total);
        return table;
    }

    @Override
    public R<DimChainLinkVo> detail(Long linkId) {
        if (linkId == null)return R.fail("查询失败，环节ID不能为空");
        DimChainLink chainLink = selectExisting(linkId);
        if (chainLink == null)return R.fail("查询失败，没有此环节");
        return R.ok(DimChainLinkMapping.INSTANCE.to(chainLink));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimChainLinkCreate create) {
        DimChainLink chainLink = DimChainLinkMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        chainLink.setLinkId(null);
        if (chainLink.getLinkOrder() == null)chainLink.setLinkOrder(0);
        if (StringUtils.isEmpty(chainLink.getStatus()))chainLink.setStatus(STATUS_NORMAL);
        chainLink.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateChainLink(chainLink);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        // 同链内环节名唯一（uk_link_chain_name）
        if (chainLinkMapper.countByChainName(chainLink.getChainId(), StringUtils.trim(chainLink.getLinkName())) > 0)
            return R.fail(StringUtils.format("新增失败，该链下已存在同名环节：{}", chainLink.getLinkName()));

        boolean save = chainLinkMapper.insert(chainLink) > 0;
        if (!save)throw new ServiceException("新增环节失败");

        syncChainLinkCount(chainLink.getChainId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_LINK_ADD, BIZ_TYPE_LINK,
                chainLink.getLinkId(), chainLink.getLinkName(), null, chainLink, false);
        log.info("环节已新增：linkId={}, chainId={}, linkName={}", chainLink.getLinkId(), chainLink.getChainId(),
                chainLink.getLinkName());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateChainLink(DimChainLinkUpdate update) {
        if (update.getLinkId() == null)return R.fail("编辑失败，环节ID不能为空");
        DimChainLink existing = selectExisting(update.getLinkId());
        if (existing == null)return R.fail("编辑失败，没有此环节");
        // 环节不允许变更所属产业链，如需调整请删除后重建
        if (update.getChainId() != null && !update.getChainId().equals(existing.getChainId()))
            return R.fail("编辑失败，环节不允许变更所属产业链，如需调整请删除后重建");

        DimChainLink chainLink = DimChainLinkMapping.INSTANCE.to(update);
        // 部分更新：校验必需字段按原值补齐，未传字段沿用原值
        chainLink.setChainId(existing.getChainId());
        if (StringUtils.isEmpty(chainLink.getLinkCode()))chainLink.setLinkCode(existing.getLinkCode());
        if (StringUtils.isEmpty(chainLink.getLinkName()))chainLink.setLinkName(existing.getLinkName());

        String invalid = validateChainLink(chainLink);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // 环节名变更时查重（uk_link_chain_name）
        if (!chainLink.getLinkName().equals(existing.getLinkName())
                && chainLinkMapper.countByChainName(chainLink.getChainId(),
                        StringUtils.trim(chainLink.getLinkName())) > 0)
            return R.fail(StringUtils.format("编辑失败，该链下已存在同名环节：{}", chainLink.getLinkName()));

        boolean edit = chainLinkMapper.updateById(chainLink) > 0;
        if (!edit)throw new ServiceException("编辑环节失败");

        DimChainLink updated = selectExisting(update.getLinkId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_LINK_EDIT, BIZ_TYPE_LINK,
                chainLink.getLinkId(), existing.getLinkName(), existing, updated, false);
        log.info("环节已编辑：linkId={}, chainId={}, linkName={}", chainLink.getLinkId(), chainLink.getChainId(),
                chainLink.getLinkName());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteChainLink(Long linkId) {
        DimChainLink existing = selectExisting(linkId);
        if (existing == null)return R.fail("删除失败，没有此环节");

        // 防孤儿：环节被企业挂接时不允许删除
        long entCount = chainLinkMapper.countEntChainRef(existing.getChainId(), linkId);
        if (entCount > 0)
            return R.fail(StringUtils.format("删除失败，该环节被 {} 家企业挂接，不允许删除", entCount));

        DimChainLink chainLink = new DimChainLink();
        chainLink.setLinkId(linkId);
        chainLink.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = chainLinkMapper.updateById(chainLink) > 0;
        if (!remove)throw new ServiceException("删除环节失败");

        syncChainLinkCount(existing.getChainId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_LINK_DELETE, BIZ_TYPE_LINK,
                linkId, existing.getLinkName(), existing, null, false);
        log.info("环节已逻辑删除：linkId={}, linkName={}", linkId, existing.getLinkName());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的环节
     *
     * @param linkId 环节ID
     * @return 环节，不存在或已删除返回 null
     */
    private DimChainLink selectExisting(Long linkId) {
        if (linkId == null)return null;
        return chainLinkMapper.selectOne(new LambdaQueryWrapper<DimChainLink>()
                .eq(DimChainLink::getLinkId, linkId)
                .eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 环节字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、同链重名所需的必填项）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param chainLink 环节
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateChainLink(DimChainLink chainLink) {
        if (chainLink == null)return "环节不能为空";
        if (chainLink.getChainId() == null)return "所属产业链不能为空";
        // 逻辑外键：产业链必须存在（dim_industry_chain 删除为逻辑删除，已删除的视为不存在）
        DimIndustryChain chain = chainMapper.selectOne(new LambdaQueryWrapper<DimIndustryChain>()
                .eq(DimIndustryChain::getChainId, chainLink.getChainId())
                .eq(DimIndustryChain::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (chain == null)return StringUtils.format("所属产业链不存在：{}", chainLink.getChainId());
        if (StringUtils.isEmpty(chainLink.getLinkCode()))return "环节编码不能为空";
        if (StringUtils.isEmpty(chainLink.getLinkName()))return "环节名称不能为空";
        if (chainLink.getLinkName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("环节名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        // 链段层级可空（未配置），填了必须是字典里的值
        if (StringUtils.isNotEmpty(chainLink.getStageLevel())
                && sztbDictMapper.existsDictValue(SztbDictTypes.CHAIN_STAGE, chainLink.getStageLevel()) == null)
            return StringUtils.format("链段层级非法：{}", chainLink.getStageLevel());
        return null;
    }

    /**
     * 同步产业链的环节数冗余计数（BR-CHAIN-02）
     *
     * 只统计未删除的环节（del_flag=0），避免软删后冗余计数虚高。
     *
     * @param chainId 产业链ID
     */
    private void syncChainLinkCount(Long chainId) {
        Long linkCount = chainLinkMapper.selectCount(new LambdaQueryWrapper<DimChainLink>()
                .eq(DimChainLink::getChainId, chainId)
                .eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL));
        DimIndustryChain update = new DimIndustryChain();
        update.setChainId(chainId);
        update.setLinkCount(linkCount == null ? 0 : linkCount.intValue());
        chainMapper.updateById(update);
    }
}
