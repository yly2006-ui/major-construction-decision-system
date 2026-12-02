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
import com.ruoyi.sztb.org.domain.create.DimIndustryChainCreate;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.query.DimIndustryChainQuery;
import com.ruoyi.sztb.org.domain.update.DimIndustryChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndustryChainVo;
import com.ruoyi.sztb.org.mapper.DimGbIndustryMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.org.mapping.DimIndustryChainMapping;
import com.ruoyi.sztb.org.service.IDimIndustryChainService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 产业链库服务实现
 *
 * 删除为逻辑删除（del_flag=2），删除前做三级引用守卫（环节/挂链/申请单），
 * 删除动作写审计日志留痕。链编码与「链名+行业代码」不可复用：查重不过滤 del_flag。
 *
 * @author ocy
 */
@Service
public class DimIndustryChainServiceImpl implements IDimIndustryChainService {

    private static final Logger log = LoggerFactory.getLogger(DimIndustryChainServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认属性标签：一般 */
    private static final String CHAIN_ATTR_NORMAL = "normal";

    /** 默认链状态：生效 */
    private static final String CHAIN_STATUS_ACTIVE = "active";

    /** 默认来源：教务处建 */
    private static final String SOURCE_OFFICE = "office";

    /** 链编码前缀 */
    private static final String CODE_PREFIX = "IC-";

    /** 自动生成编码时的最大尝试次数 */
    private static final int CODE_GENERATE_MAX_TRY = 1000;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_CHAIN = "dim_industry_chain";

    /** 名称列长度上限 */
    private static final int NAME_MAX_LENGTH = 100;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimGbIndustryMapper gbIndustryMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimIndustryChainVo> pageQuery(DimIndustryChainQuery query) {
        LambdaQueryWrapper<DimIndustryChain> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimIndustryChain::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getChainCode()), DimIndustryChain::getChainCode, query.getChainCode());
        lqw.like(StringUtils.isNotEmpty(query.getChainName()), DimIndustryChain::getChainName, query.getChainName());
        lqw.eq(query.getGbId() != null, DimIndustryChain::getGbId, query.getGbId());
        lqw.eq(StringUtils.isNotEmpty(query.getChainAttr()), DimIndustryChain::getChainAttr, query.getChainAttr());
        lqw.eq(StringUtils.isNotEmpty(query.getChainStatus()), DimIndustryChain::getChainStatus, query.getChainStatus());
        lqw.eq(StringUtils.isNotEmpty(query.getSourceType()), DimIndustryChain::getSourceType, query.getSourceType());
        lqw.orderByDesc(DimIndustryChain::getChainId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimIndustryChain> list = chainMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimIndustryChainVo> dimIndustryChainVos = DimIndustryChainMapping.INSTANCE.to(list);
        TableDataInfo<DimIndustryChainVo> table = new TableDataInfo<>(dimIndustryChainVos , total);
        return table;
    }

    @Override
    public R<DimIndustryChainVo> detail(Long chainId) {
        if (chainId == null)return R.fail("查询失败，产业链ID不能为空");
        DimIndustryChain chain = selectExisting(chainId);
        if (chain == null)return R.fail("查询失败，没有此产业链");
        return R.ok(DimIndustryChainMapping.INSTANCE.to(chain));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimIndustryChainCreate create) {
        DimIndustryChain chain = DimIndustryChainMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        chain.setChainId(null);

        String invalid = validateChain(chain);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        // 行业代码由行业分类表带入，保证与 gb_id 一致（已逻辑删除的行业视为不存在）
        DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                .eq(DimGbIndustry::getGbId, chain.getGbId())
                .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        chain.setGbCode(gb.getGbCode());

        // 编码留空则自动生成；填了则必须唯一
        String chainCode = StringUtils.trim(chain.getChainCode());
        if (StringUtils.isEmpty(chainCode)) {
            chainCode = generateChainCode();
            // 生成失败（IC-XXX 已用尽）返回 null，转业务失败
            if (chainCode == null)return R.fail("新增失败，链编码已用尽，请手工指定编码");
        } else if (chainMapper.countByCode(chainCode) > 0) {
            // 查重含已逻辑删除的行（DB 唯一键不区分 del_flag），链编码不可复用
            return R.fail(StringUtils.format("新增失败，链编码已存在：{}", chainCode));
        }
        // 链名+行业代码联合唯一（BR-CHAIN-01，查重同样含已逻辑删除的行）
        if (chainMapper.countByNameGb(StringUtils.trim(chain.getChainName()), chain.getGbCode()) > 0)
            return R.fail(StringUtils.format("新增失败，同行业下已存在同名产业链：{}/{}",
                    chain.getChainName(), chain.getGbCode()));
        chain.setChainCode(chainCode);

        if (StringUtils.isEmpty(chain.getChainAttr()))chain.setChainAttr(CHAIN_ATTR_NORMAL);
        if (StringUtils.isEmpty(chain.getChainStatus()))chain.setChainStatus(CHAIN_STATUS_ACTIVE);
        if (StringUtils.isEmpty(chain.getSourceType()))chain.setSourceType(SOURCE_OFFICE);
        if (chain.getLinkCount() == null)chain.setLinkCount(0);
        if (chain.getMajorCount() == null)chain.setMajorCount(0);
        chain.setDelFlag(DEL_FLAG_NORMAL);

        boolean save = chainMapper.insert(chain) > 0;
        if (!save)throw new ServiceException("新增产业链失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_ADD, BIZ_TYPE_CHAIN,
                chain.getChainId(), chain.getChainCode(), null, chain, false);
        log.info("产业链已新增：chainId={}, chainCode={}", chain.getChainId(), chain.getChainCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateChain(DimIndustryChainUpdate update) {
        DimIndustryChain existing = selectExisting(update.getChainId());
        if (existing == null)return R.fail("编辑失败，没有此产业链");
        // 链编码不允许修改（对外标识）
        if (StringUtils.isNotEmpty(update.getChainCode())
                && !update.getChainCode().equals(existing.getChainCode()))
            return R.fail("编辑失败，链编码不允许修改，如需变更请新建产业链");

        DimIndustryChain chain = DimIndustryChainMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值
        chain.setChainCode(existing.getChainCode());
        if (StringUtils.isEmpty(chain.getChainName()))chain.setChainName(existing.getChainName());
        if (chain.getGbId() == null)chain.setGbId(existing.getGbId());

        String invalid = validateChain(chain);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // gb_id 变更时同步行业代码（冗余列，联合唯一用）
        if (!chain.getGbId().equals(existing.getGbId())) {
            DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                    .eq(DimGbIndustry::getGbId, chain.getGbId())
                    .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                    .last("limit 1"));
            chain.setGbCode(gb.getGbCode());
            if (chainMapper.countByNameGb(StringUtils.trim(chain.getChainName()), chain.getGbCode()) > 0)
                return R.fail(StringUtils.format("编辑失败，同行业下已存在同名产业链：{}/{}",
                        chain.getChainName(), chain.getGbCode()));
        } else {
            chain.setGbCode(existing.getGbCode());
        }

        boolean edit = chainMapper.updateById(chain) > 0;
        if (!edit)throw new ServiceException("编辑产业链失败");

        DimIndustryChain updated = selectExisting(update.getChainId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_EDIT, BIZ_TYPE_CHAIN,
                chain.getChainId(), existing.getChainCode(), existing, updated, false);
        log.info("产业链已编辑：chainId={}, chainCode={}", chain.getChainId(), chain.getChainCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteChain(Long chainId) {
        DimIndustryChain existing = selectExisting(chainId);
        if (existing == null)return R.fail("删除失败，没有此产业链");

        // 防孤儿：三级引用守卫
        long linkCount = chainMapper.countLink(chainId);
        if (linkCount > 0)
            return R.fail(StringUtils.format("删除失败，该链下仍有 {} 个环节，请先删除环节", linkCount));
        long entCount = chainMapper.countEntChain(chainId);
        if (entCount > 0)
            return R.fail(StringUtils.format("删除失败，该链被 {} 家企业挂接，不允许删除", entCount));
        long applyCount = chainMapper.countApplyRef(chainId);
        if (applyCount > 0)
            return R.fail(StringUtils.format(
                    "删除失败，该链由 {} 条申请单审批落地，不允许删除（审批留痕需保留）", applyCount));

        DimIndustryChain chain = new DimIndustryChain();
        chain.setChainId(chainId);
        chain.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = chainMapper.updateById(chain) > 0;
        if (!remove)throw new ServiceException("删除产业链失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_DELETE, BIZ_TYPE_CHAIN,
                chainId, existing.getChainCode(), existing, null, false);
        log.info("产业链已逻辑删除：chainId={}, chainCode={}", chainId, existing.getChainCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的产业链
     *
     * @param chainId 产业链ID
     * @return 产业链，不存在或已删除返回 null
     */
    private DimIndustryChain selectExisting(Long chainId) {
        if (chainId == null)return null;
        return chainMapper.selectOne(new LambdaQueryWrapper<DimIndustryChain>()
                .eq(DimIndustryChain::getChainId, chainId)
                .eq(DimIndustryChain::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 产业链字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、字典）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param chain 产业链
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateChain(DimIndustryChain chain) {
        if (chain == null)return "产业链不能为空";
        if (StringUtils.isEmpty(chain.getChainName()))return "链名不能为空";
        if (chain.getChainName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("链名长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        if (chain.getGbId() == null)return "行业分类不能为空";
        // 逻辑外键：行业分类必须存在（已逻辑删除的视为不存在）
        DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                .eq(DimGbIndustry::getGbId, chain.getGbId())
                .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (gb == null)return StringUtils.format("行业分类不存在：{}", chain.getGbId());
        if (StringUtils.isNotEmpty(chain.getChainAttr())
                && sztbDictMapper.existsDictValue(SztbDictTypes.CHAIN_ATTR, chain.getChainAttr()) == null)
            return StringUtils.format("属性标签非法：{}", chain.getChainAttr());
        if (StringUtils.isNotEmpty(chain.getChainStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.CHAIN_STATUS, chain.getChainStatus()) == null)
            return StringUtils.format("链状态非法：{}", chain.getChainStatus());
        if (StringUtils.isNotEmpty(chain.getSourceType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.CHAIN_SOURCE, chain.getSourceType()) == null)
            return StringUtils.format("来源非法：{}", chain.getSourceType());
        return null;
    }

    /**
     * 生成下一个可用的链编码（IC-001 起，跳过已占用的）
     *
     * 注意：countByCode 统计含已逻辑删除的行（DB 唯一键不区分 del_flag），
     * 因此已删除的链编码保持占用、不会被重新分配——预期行为。
     *
     * @return 可用编码；IC-XXX 已用尽时返回 null，由调用方转业务失败
     */
    private String generateChainCode() {
        for (int i = 1; i <= CODE_GENERATE_MAX_TRY; i++) {
            String candidate = CODE_PREFIX + String.format("%03d", i);
            if (chainMapper.countByCode(candidate) == 0) {
                return candidate;
            }
        }
        return null;
    }
}
