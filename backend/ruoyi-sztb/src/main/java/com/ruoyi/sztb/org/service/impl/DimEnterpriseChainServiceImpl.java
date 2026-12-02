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
import com.ruoyi.sztb.org.domain.create.DimEnterpriseChainCreate;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimEnterpriseChain;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.domain.query.DimEnterpriseChainQuery;
import com.ruoyi.sztb.org.domain.update.DimEnterpriseChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimEnterpriseChainVo;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimEnterpriseChainMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.org.mapping.DimEnterpriseChainMapping;
import com.ruoyi.sztb.org.service.IDimEnterpriseChainService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 企业-产业链-环节关联服务实现
 *
 * 全库不建物理外键，本服务承担逻辑外键校验：
 * 企业、产业链必须存在；环节必须属于所选链（uk_link_chain_link 语义）。
 *
 * 删除为逻辑删除（del_flag=2，审计留痕）。
 *
 * @author ocy
 */
@Service
public class DimEnterpriseChainServiceImpl implements IDimEnterpriseChainService {

    private static final Logger log = LoggerFactory.getLogger(DimEnterpriseChainServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 仅到链、未指定环节 */
    private static final long LINK_ID_CHAIN_ONLY = 0L;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_ENT_CHAIN = "dim_enterprise_chain";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimEnterpriseChainMapper entChainMapper;

    @Autowired
    private DimSampleEnterpriseMapper enterpriseMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimEnterpriseChainVo> pageQuery(DimEnterpriseChainQuery query) {
        LambdaQueryWrapper<DimEnterpriseChain> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimEnterpriseChain::getDelFlag, DEL_FLAG_NORMAL);
        lqw.eq(query.getEntId() != null, DimEnterpriseChain::getEntId, query.getEntId());
        lqw.eq(query.getChainId() != null, DimEnterpriseChain::getChainId, query.getChainId());
        lqw.eq(query.getLinkId() != null, DimEnterpriseChain::getLinkId, query.getLinkId());
        lqw.orderByDesc(DimEnterpriseChain::getId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimEnterpriseChain> list = entChainMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimEnterpriseChainVo> entChainVos = DimEnterpriseChainMapping.INSTANCE.to(list);
        TableDataInfo<DimEnterpriseChainVo> table = new TableDataInfo<>(entChainVos , total);
        return table;
    }

    @Override
    public R<DimEnterpriseChainVo> detail(Long id) {
        if (id == null)return R.fail("查询失败，关联ID不能为空");
        DimEnterpriseChain entChain = selectExisting(id);
        if (entChain == null)return R.fail("查询失败，没有此挂链关系");
        return R.ok(DimEnterpriseChainMapping.INSTANCE.to(entChain));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimEnterpriseChainCreate create) {
        DimEnterpriseChain entChain = DimEnterpriseChainMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        entChain.setId(null);
        // linkId=0 表示仅到链、未指定环节（默认值，避免唯一键对 NULL 失效）
        if (entChain.getLinkId() == null)entChain.setLinkId(LINK_ID_CHAIN_ONLY);
        entChain.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateEntChain(entChain);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 「企业 + 链 + 环节」三元组唯一（uk_ec_ent_chain_link）
        if (entChainMapper.countByUnique(entChain.getEntId(), entChain.getChainId(), entChain.getLinkId()) > 0)
            return R.fail("新增失败，该企业已挂接此链此环节（uk_ec_ent_chain_link），请勿重复挂接");

        boolean save = entChainMapper.insert(entChain) > 0;
        if (!save)throw new ServiceException("新增企业挂链失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENT_CHAIN_ADD, BIZ_TYPE_ENT_CHAIN,
                entChain.getId(), StringUtils.format("ent{}_chain{}_link{}", entChain.getEntId(),
                        entChain.getChainId(), entChain.getLinkId()),
                null, entChain, false);
        log.info("企业挂链已新增：id={}, entId={}, chainId={}, linkId={}", entChain.getId(), entChain.getEntId(),
                entChain.getChainId(), entChain.getLinkId());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateEntChain(DimEnterpriseChainUpdate update) {
        DimEnterpriseChain existing = selectExisting(update.getId());
        if (existing == null)return R.fail("编辑失败，没有此挂链关系");

        DimEnterpriseChain entChain = DimEnterpriseChainMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值，把校验必需字段按原值补齐后再校验
        if (entChain.getEntId() == null)entChain.setEntId(existing.getEntId());
        if (entChain.getChainId() == null)entChain.setChainId(existing.getChainId());
        if (entChain.getLinkId() == null)entChain.setLinkId(existing.getLinkId());

        String invalid = validateEntChain(entChain);
        if (invalid != null)return R.fail("编辑失败，" + invalid);
        // 三元组变更时查重（uk_ec_ent_chain_link）
        boolean changed = !entChain.getEntId().equals(existing.getEntId())
                || !entChain.getChainId().equals(existing.getChainId())
                || !entChain.getLinkId().equals(existing.getLinkId());
        if (changed && entChainMapper.countByUnique(entChain.getEntId(), entChain.getChainId(),
                entChain.getLinkId()) > 0)
            return R.fail("编辑失败，该企业已挂接此链此环节（uk_ec_ent_chain_link），请勿重复挂接");

        boolean edit = entChainMapper.updateById(entChain) > 0;
        if (!edit)throw new ServiceException("编辑企业挂链失败");

        DimEnterpriseChain updated = selectExisting(update.getId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENT_CHAIN_EDIT, BIZ_TYPE_ENT_CHAIN,
                entChain.getId(), StringUtils.format("ent{}_chain{}_link{}", existing.getEntId(),
                        existing.getChainId(), existing.getLinkId()),
                existing, updated, false);
        log.info("企业挂链已编辑：id={}, entId={}, chainId={}, linkId={}", entChain.getId(), entChain.getEntId(),
                entChain.getChainId(), entChain.getLinkId());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteEntChain(Long id) {
        DimEnterpriseChain existing = selectExisting(id);
        if (existing == null)return R.fail("删除失败，没有此挂链关系");

        DimEnterpriseChain entChain = new DimEnterpriseChain();
        entChain.setId(id);
        entChain.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = entChainMapper.updateById(entChain) > 0;
        if (!remove)throw new ServiceException("删除企业挂链失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENT_CHAIN_DELETE, BIZ_TYPE_ENT_CHAIN,
                id, StringUtils.format("ent{}_chain{}_link{}", existing.getEntId(), existing.getChainId(),
                        existing.getLinkId()),
                existing, null, false);
        log.info("企业挂链已逻辑删除：id={}, entId={}, chainId={}", id, existing.getEntId(),
                existing.getChainId());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的挂链关系
     *
     * @param id 关联ID
     * @return 挂链关系，不存在或已删除返回 null
     */
    private DimEnterpriseChain selectExisting(Long id) {
        if (id == null)return null;
        return entChainMapper.selectOne(new LambdaQueryWrapper<DimEnterpriseChain>()
                .eq(DimEnterpriseChain::getId, id)
                .eq(DimEnterpriseChain::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 挂链关系字段校验（含逻辑外键：企业/链必须存在，环节必须属于所选链）
     *
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截；
     * 此处只做与库内数据相关的校验（逻辑外键、字典）。
     *
     * @param entChain 挂链关系
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateEntChain(DimEnterpriseChain entChain) {
        if (entChain == null)return "挂链关系不能为空";
        if (entChain.getEntId() == null)return "企业不能为空";
        if (entChain.getChainId() == null)return "产业链不能为空";
        // 逻辑外键：企业必须存在（dim_sample_enterprise 无 del_flag 列，仅判存在性）
        DimSampleEnterprise ent = enterpriseMapper.selectById(entChain.getEntId());
        if (ent == null)
            return StringUtils.format("企业不存在：{}", entChain.getEntId());
        // 逻辑外键：产业链必须存在（dim_industry_chain 删除为逻辑删除，已删除的视为不存在）
        DimIndustryChain chain = chainMapper.selectOne(new LambdaQueryWrapper<DimIndustryChain>()
                .eq(DimIndustryChain::getChainId, entChain.getChainId())
                .eq(DimIndustryChain::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (chain == null)
            return StringUtils.format("产业链不存在：{}", entChain.getChainId());
        // 逻辑外键：环节必须属于所选链（uk_link_chain_link 语义；dim_chain_link 删除为逻辑删除，
        // 已删除的环节视为不存在）
        if (entChain.getLinkId() != null && entChain.getLinkId() != LINK_ID_CHAIN_ONLY) {
            DimChainLink link = chainLinkMapper.selectOne(new LambdaQueryWrapper<DimChainLink>()
                    .eq(DimChainLink::getLinkId, entChain.getLinkId())
                    .eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL)
                    .last("limit 1"));
            if (link == null)
                return StringUtils.format("环节不存在：{}", entChain.getLinkId());
            if (!entChain.getChainId().equals(link.getChainId()))
                return StringUtils.format("环节 {} 不属于所选产业链 {}（环节属于链 {}）", entChain.getLinkId(),
                        entChain.getChainId(), link.getChainId());
        }
        if (StringUtils.isNotEmpty(entChain.getEntRole())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_ATTR, entChain.getEntRole()) == null)
            return StringUtils.format("链上角色非法：{}", entChain.getEntRole());
        return null;
    }
}
