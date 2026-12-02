package com.ruoyi.sztb.org.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.ruoyi.sztb.org.domain.create.DimSampleEnterpriseCreate;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.domain.query.DimSampleEnterpriseQuery;
import com.ruoyi.sztb.org.domain.update.DimSampleEnterpriseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimSampleEnterpriseVo;
import com.ruoyi.sztb.org.mapper.DimGbIndustryMapper;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.org.mapping.DimSampleEnterpriseMapping;
import com.ruoyi.sztb.org.service.IDimSampleEnterpriseService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 样本企业库服务实现
 *
 * 全校共享单库：教务处维护 + 批量导入 + 专业申报入库（source_type=apply）。
 * 本表无 del_flag 列：删除为物理删除，删除前做四级引用守卫（挂链/专家关系/岗位样本/产业证据），
 * 删除动作写审计日志留痕。
 *
 * @author ocy
 */
@Service
public class DimSampleEnterpriseServiceImpl implements IDimSampleEnterpriseService {

    private static final Logger log = LoggerFactory.getLogger(DimSampleEnterpriseServiceImpl.class);

    /** 未删除（用于校验已加 del_flag 的逻辑外键表，如 dim_gb_industry） */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 默认企业属性：一般 */
    private static final String ENT_ATTR_NORMAL = "normal";

    /** 默认企业状态：正常 */
    private static final String ENT_STATUS_ACTIVE = "active";

    /** 默认来源：教务处维护 */
    private static final String SOURCE_OFFICE = "office";

    /** 企业编码前缀 */
    private static final String CODE_PREFIX = "E-";

    /** 自动生成编码时的最大尝试次数 */
    private static final int CODE_GENERATE_MAX_TRY = 1000;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_ENT = "dim_sample_enterprise";

    /** 企业名长度上限 */
    private static final int NAME_MAX_LENGTH = 200;

    /** 统一社会信用代码格式：18 位数字与大写字母 */
    private static final String USCC_PATTERN = "^[0-9A-Z]{18}$";

    /** 别名数组格式非法时的提示（alias_names 是 json 列，只收 JSON 数组） */
    private static final String ALIAS_FORMAT_HINT = "别名格式非法，应为 JSON 数组，如 [\"某某软件公司\"]";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimSampleEnterpriseMapper enterpriseMapper;

    @Autowired
    private DimGbIndustryMapper gbIndustryMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimSampleEnterpriseVo> pageQuery(DimSampleEnterpriseQuery query) {
        LambdaQueryWrapper<DimSampleEnterprise> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(query.getEntCode()), DimSampleEnterprise::getEntCode, query.getEntCode());
        lqw.like(StringUtils.isNotEmpty(query.getEntName()), DimSampleEnterprise::getEntName, query.getEntName());
        lqw.like(StringUtils.isNotEmpty(query.getUscc()), DimSampleEnterprise::getUscc, query.getUscc());
        lqw.eq(StringUtils.isNotEmpty(query.getEntAttr()), DimSampleEnterprise::getEntAttr, query.getEntAttr());
        lqw.eq(StringUtils.isNotEmpty(query.getEntStatus()), DimSampleEnterprise::getEntStatus, query.getEntStatus());
        lqw.eq(StringUtils.isNotEmpty(query.getSourceType()), DimSampleEnterprise::getSourceType, query.getSourceType());
        lqw.orderByDesc(DimSampleEnterprise::getEntId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        // 本表无 del_flag 列，物理行即全量，无需过滤删除标志。
        List<DimSampleEnterprise> list = enterpriseMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimSampleEnterpriseVo> dimSampleEnterpriseVos = DimSampleEnterpriseMapping.INSTANCE.to(list);
        TableDataInfo<DimSampleEnterpriseVo> table = new TableDataInfo<>(dimSampleEnterpriseVos , total);
        return table;
    }

    @Override
    public R<DimSampleEnterpriseVo> detail(Long entId) {
        if (entId == null)return R.fail("查询失败，企业ID不能为空");
        DimSampleEnterprise enterprise = selectExisting(entId);
        if (enterprise == null)return R.fail("查询失败，没有此企业");
        return R.ok(DimSampleEnterpriseMapping.INSTANCE.to(enterprise));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimSampleEnterpriseCreate create) {
        DimSampleEnterprise enterprise = DimSampleEnterpriseMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        enterprise.setEntId(null);

        String invalid = validateEnterprise(enterprise);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        // 行业代码由行业分类表带入，保证与 gb_id 一致（已逻辑删除的行业视为不存在）
        if (enterprise.getGbId() != null) {
            DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                    .eq(DimGbIndustry::getGbId, enterprise.getGbId())
                    .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                    .last("limit 1"));
            enterprise.setGbCode(gb.getGbCode());
        }

        // uscc 必填且全局唯一（uk_ent_uscc，BR-ENT-01）
        String uscc = StringUtils.trim(enterprise.getUscc());
        if (enterpriseMapper.countByUscc(uscc) > 0)
            return R.fail(StringUtils.format("新增失败，统一社会信用代码已存在：{}", uscc));
        enterprise.setUscc(uscc);

        // 编码留空则自动生成；填了则必须唯一
        String entCode = StringUtils.trim(enterprise.getEntCode());
        if (StringUtils.isEmpty(entCode)) {
            entCode = generateEntCode();
            if (entCode == null)return R.fail("新增失败，企业编码已用尽，请手工指定编码");
        }
        else if (enterpriseMapper.countByCode(entCode) > 0)
            return R.fail(StringUtils.format("新增失败，企业编码已存在：{}", entCode));
        enterprise.setEntCode(entCode);

        // alias_names 是 json 列：前端常把空别名数组 join 成 "" 传上来，直接入库会被 MySQL 判为非法 JSON
        enterprise.setAliasNames(normalizeAliasNames(enterprise.getAliasNames()));

        if (StringUtils.isEmpty(enterprise.getEntAttr()))enterprise.setEntAttr(ENT_ATTR_NORMAL);
        if (StringUtils.isEmpty(enterprise.getEntStatus()))enterprise.setEntStatus(ENT_STATUS_ACTIVE);
        if (StringUtils.isEmpty(enterprise.getSourceType()))enterprise.setSourceType(SOURCE_OFFICE);
        if (StringUtils.isEmpty(enterprise.getCheckFlag()))enterprise.setCheckFlag("0");

        boolean save = enterpriseMapper.insert(enterprise) > 0;
        if (!save)throw new ServiceException("新增企业失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENTERPRISE_ADD, BIZ_TYPE_ENT,
                enterprise.getEntId(), enterprise.getEntCode(), null, enterprise, false);
        log.info("企业已新增：entId={}, entCode={}", enterprise.getEntId(), enterprise.getEntCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateEnterprise(DimSampleEnterpriseUpdate update) {
        if (update == null || update.getEntId() == null)return R.fail("编辑失败，企业ID不能为空");
        DimSampleEnterprise existing = selectExisting(update.getEntId());
        if (existing == null)return R.fail("编辑失败，没有此企业");
        // 企业编码不可修改（uk_ent_code）
        if (StringUtils.isNotEmpty(update.getEntCode())
                && !update.getEntCode().equals(existing.getEntCode()))
            return R.fail("编辑失败，企业编码不允许修改，如需变更请新建企业");
        // 统一社会信用代码不可修改（COI 比对基准，BR-ENT-01）
        if (StringUtils.isNotEmpty(update.getUscc())
                && !update.getUscc().equals(existing.getUscc()))
            return R.fail("编辑失败，统一社会信用代码不允许修改（COI 比对基准），如需变更请新建企业");

        DimSampleEnterprise enterprise = DimSampleEnterpriseMapping.INSTANCE.to(update);
        // 部分更新：把校验必需字段按原值补齐后再校验
        enterprise.setEntCode(existing.getEntCode());
        enterprise.setUscc(existing.getUscc());
        if (StringUtils.isEmpty(enterprise.getEntName()))enterprise.setEntName(existing.getEntName());

        String invalid = validateEnterprise(enterprise);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // alias_names 是 json 列：空白串按「不变更」处理（updateById 跳过 null），要清空请传 "[]"
        enterprise.setAliasNames(normalizeAliasNames(enterprise.getAliasNames()));

        // gb_id 变更时同步行业代码（冗余列）
        if (enterprise.getGbId() != null && !enterprise.getGbId().equals(existing.getGbId())) {
            DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                    .eq(DimGbIndustry::getGbId, enterprise.getGbId())
                    .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                    .last("limit 1"));
            enterprise.setGbCode(gb.getGbCode());
        }

        boolean edit = enterpriseMapper.updateById(enterprise) > 0;
        if (!edit)throw new ServiceException("编辑企业失败");

        DimSampleEnterprise updated = selectExisting(update.getEntId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENTERPRISE_EDIT, BIZ_TYPE_ENT,
                enterprise.getEntId(), existing.getEntCode(), existing, updated, false);
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteEnterprise(Long entId) {
        DimSampleEnterprise existing = selectExisting(entId);
        if (existing == null)return R.fail("删除失败，没有此企业");

        // 防孤儿：四级引用守卫
        long entChainCount = enterpriseMapper.countEntChainRef(entId);
        if (entChainCount > 0)
            return R.fail(StringUtils.format("删除失败，该企业被 {} 条挂链关系引用，不允许删除", entChainCount));
        long relationCount = enterpriseMapper.countExpertRelationRef(entId);
        if (relationCount > 0)
            return R.fail(StringUtils.format(
                    "删除失败，该企业被 {} 条专家企业关系引用（COI 比对基准），不允许删除", relationCount));
        long postCount = enterpriseMapper.countPostEntRef(entId);
        if (postCount > 0)
            return R.fail(StringUtils.format("删除失败，该企业被 {} 条岗位样本记录引用，不允许删除", postCount));
        long evidenceCount = enterpriseMapper.countIndustryEvidenceRef(entId);
        if (evidenceCount > 0)
            return R.fail(StringUtils.format("删除失败，该企业被 {} 条产业证据记录引用，不允许删除", evidenceCount));

        // 本表无 del_flag 列：物理删除（删除动作写审计日志留痕）
        boolean remove = enterpriseMapper.deleteById(entId) > 0;
        if (!remove)throw new ServiceException("删除企业失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ENTERPRISE_DELETE, BIZ_TYPE_ENT,
                entId, existing.getEntCode(), existing, null, false);
        log.info("企业已物理删除：entId={}, entCode={}", entId, existing.getEntCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询企业
     *
     * 本表无 del_flag 列，物理行即有效行。
     *
     * @param entId 企业ID
     * @return 企业，不存在返回 null
     */
    private DimSampleEnterprise selectExisting(Long entId) {
        if (entId == null)return null;
        return enterpriseMapper.selectOne(new LambdaQueryWrapper<DimSampleEnterprise>()
                .eq(DimSampleEnterprise::getEntId, entId)
                .last("limit 1"));
    }

    /**
     * 企业字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、字典、格式）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     * 注意：uscc 的全局唯一性在 create 内单独判定（编辑路径 uscc 不可变更，无需查重）。
     *
     * @param enterprise 企业
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateEnterprise(DimSampleEnterprise enterprise) {
        if (enterprise == null)return "企业不能为空";
        if (StringUtils.isEmpty(enterprise.getEntName()))return "企业名称不能为空";
        if (enterprise.getEntName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("企业名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        if (StringUtils.isEmpty(enterprise.getUscc()))return "统一社会信用代码不能为空";
        if (!StringUtils.trim(enterprise.getUscc()).matches(USCC_PATTERN))
            return StringUtils.format("统一社会信用代码格式非法：{}（应为 18 位数字与大写字母）", enterprise.getUscc());
        // 逻辑外键：行业可选，填了必须存在（已逻辑删除的视为不存在）
        if (enterprise.getGbId() != null) {
            DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                    .eq(DimGbIndustry::getGbId, enterprise.getGbId())
                    .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                    .last("limit 1"));
            if (gb == null)return StringUtils.format("所属行业不存在：{}", enterprise.getGbId());
        }
        if (StringUtils.isNotEmpty(enterprise.getEntAttr())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_ATTR, enterprise.getEntAttr()) == null)
            return StringUtils.format("企业属性非法：{}", enterprise.getEntAttr());
        if (StringUtils.isNotEmpty(enterprise.getEntScale())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_SCALE, enterprise.getEntScale()) == null)
            return StringUtils.format("企业规模非法：{}", enterprise.getEntScale());
        if (StringUtils.isNotEmpty(enterprise.getEntStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_STATUS, enterprise.getEntStatus()) == null)
            return StringUtils.format("企业状态非法：{}", enterprise.getEntStatus());
        if (StringUtils.isNotEmpty(enterprise.getSourceType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_SOURCE, enterprise.getSourceType()) == null)
            return StringUtils.format("来源非法：{}", enterprise.getSourceType());
        return null;
    }

    /**
     * 规范化别名数组，保证写入 json 列的值合法
     *
     * alias_names 是 MySQL json 列，只接受合法 JSON。两个坑：
     * 1. 前端把空别名数组 join(',') 后传 ""，或文本框留空传 ""，非 null 的 "" 会被 MyBatis-Plus
     *    拼进 SQL，MySQL 直接报 Invalid JSON text（本次故障）；
     * 2. 纯文本（如「某某软件公司」）即便 MySQL 放行成 JSON 标量，COI 的 JSON_SEARCH 也只认数组，
     *    会静默失配（BR-REV-04），故要求必须是数组。
     *
     * 空白一律按未填处理返回 null，由调用方决定语义（新增走列默认 NULL，编辑走「不变更」）。
     *
     * @param aliasNames 前端传入的别名字符串
     * @return 规范化后的 JSON 数组文本；未填返回 null
     * @throws ServiceException 非空白但不是 JSON 数组时抛出
     */
    private String normalizeAliasNames(String aliasNames) {
        String trimmed = StringUtils.trim(aliasNames);
        if (StringUtils.isEmpty(trimmed))return null;
        boolean isArray;
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            isArray = node != null && node.isArray();
        }
        catch (Exception e) {
            isArray = false;
        }
        if (!isArray)throw new ServiceException(ALIAS_FORMAT_HINT);
        return trimmed;
    }

    /**
     * 生成下一个可用的企业编码（E-001 起，跳过已占用的）
     *
     * 注意：本表无 del_flag，编码按当前物理行判断占用，已删除的编码可复用。
     *
     * @return 可用编码，尝试次数用尽返回 null（由调用方转成业务失败）
     */
    private String generateEntCode() {
        for (int i = 1; i <= CODE_GENERATE_MAX_TRY; i++) {
            String candidate = CODE_PREFIX + String.format("%03d", i);
            if (enterpriseMapper.countByCode(candidate) == 0) {
                return candidate;
            }
        }
        return null;
    }
}
