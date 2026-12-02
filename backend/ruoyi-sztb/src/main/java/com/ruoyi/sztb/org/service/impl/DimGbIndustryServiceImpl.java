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
import com.ruoyi.sztb.org.domain.create.DimGbIndustryCreate;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import com.ruoyi.sztb.org.domain.query.DimGbIndustryQuery;
import com.ruoyi.sztb.org.domain.update.DimGbIndustryUpdate;
import com.ruoyi.sztb.org.domain.vo.DimGbIndustryVo;
import com.ruoyi.sztb.org.mapper.DimGbIndustryMapper;
import com.ruoyi.sztb.org.mapping.DimGbIndustryMapping;
import com.ruoyi.sztb.org.service.IDimGbIndustryService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 国标行业分类服务实现
 *
 * GB/T 4754 门类/大类两级行业分类字典，产业链、样本企业均挂接本表（BR-DICT-04）。
 * 删除为逻辑删除（del_flag=2），删除前做三级引用守卫
 * （下级大类自引用 / 产业链 / 样本企业）；已逻辑删除的行不再参与列表与引用统计。
 *
 * @author ocy
 */
@Service
public class DimGbIndustryServiceImpl implements IDimGbIndustryService {

    private static final Logger log = LoggerFactory.getLogger(DimGbIndustryServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_GB = "dim_gb_industry";

    /** 名称列长度上限 */
    private static final int NAME_MAX_LENGTH = 100;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimGbIndustryMapper gbIndustryMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimGbIndustryVo> pageQuery(DimGbIndustryQuery query) {
        DimGbIndustryQuery condition = query == null ? new DimGbIndustryQuery() : query;
        LambdaQueryWrapper<DimGbIndustry> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(condition.getGbCode()), DimGbIndustry::getGbCode, condition.getGbCode());
        lqw.like(StringUtils.isNotEmpty(condition.getGbName()), DimGbIndustry::getGbName, condition.getGbName());
        lqw.eq(StringUtils.isNotEmpty(condition.getGbLevel()), DimGbIndustry::getGbLevel, condition.getGbLevel());
        lqw.eq(condition.getParentId() != null, DimGbIndustry::getParentId, condition.getParentId());
        lqw.eq(StringUtils.isNotEmpty(condition.getStatus()), DimGbIndustry::getStatus, condition.getStatus());
        lqw.orderByAsc(DimGbIndustry::getGbCode);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimGbIndustry> list = gbIndustryMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimGbIndustryVo> dimGbIndustryVos = DimGbIndustryMapping.INSTANCE.to(list);
        TableDataInfo<DimGbIndustryVo> table = new TableDataInfo<>(dimGbIndustryVos , total);
        return table;
    }

    @Override
    public R<DimGbIndustryVo> detail(Long gbId) {
        if (gbId == null)return R.fail("查询失败，行业分类ID不能为空");
        DimGbIndustry gbIndustry = selectExisting(gbId);
        if (gbIndustry == null)return R.fail("查询失败，没有此行业分类");
        return R.ok(DimGbIndustryMapping.INSTANCE.to(gbIndustry));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimGbIndustryCreate create) {
        DimGbIndustry gbIndustry = DimGbIndustryMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        gbIndustry.setGbId(null);
        gbIndustry.setGbCode(StringUtils.trim(gbIndustry.getGbCode()));
        if (StringUtils.isEmpty(gbIndustry.getStatus()))gbIndustry.setStatus(STATUS_NORMAL);
        gbIndustry.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateGbIndustry(gbIndustry);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 行业代码全局唯一（uk_gb_code）：查重不过滤 del_flag，已逻辑删除的编码同样不可复用
        if (gbIndustryMapper.countByCode(gbIndustry.getGbCode()) > 0)
            return R.fail(StringUtils.format("新增失败，行业代码已存在：{}", gbIndustry.getGbCode()));

        boolean save = gbIndustryMapper.insert(gbIndustry) > 0;
        if (!save)throw new ServiceException("新增行业分类失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.GB_INDUSTRY_ADD, BIZ_TYPE_GB,
                gbIndustry.getGbId(), gbIndustry.getGbCode(), null, gbIndustry, false);
        log.info("行业分类已新增：gbId={}, gbCode={}", gbIndustry.getGbId(), gbIndustry.getGbCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateGbIndustry(DimGbIndustryUpdate update) {
        DimGbIndustry existing = selectExisting(update.getGbId());
        if (existing == null)return R.fail("编辑失败，没有此行业分类");
        // 行业代码不可修改（对外标识）
        if (StringUtils.isNotEmpty(update.getGbCode())
                && !update.getGbCode().equals(existing.getGbCode()))
            return R.fail("编辑失败，行业代码不允许修改，如需变更请新建行业分类");

        DimGbIndustry gbIndustry = DimGbIndustryMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值；createTime 不在 Update 中，天然为 null，由 MP 忽略、不覆盖库中原值
        gbIndustry.setGbCode(existing.getGbCode());
        if (StringUtils.isEmpty(gbIndustry.getGbName()))gbIndustry.setGbName(existing.getGbName());
        if (StringUtils.isEmpty(gbIndustry.getGbLevel()))gbIndustry.setGbLevel(existing.getGbLevel());

        String invalid = validateGbIndustry(gbIndustry);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        boolean edit = gbIndustryMapper.updateById(gbIndustry) > 0;
        if (!edit)throw new ServiceException("编辑行业分类失败");

        DimGbIndustry updated = selectExisting(update.getGbId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.GB_INDUSTRY_EDIT, BIZ_TYPE_GB,
                gbIndustry.getGbId(), existing.getGbCode(), existing, updated, false);
        log.info("行业分类已编辑：gbId={}, gbCode={}", gbIndustry.getGbId(), gbIndustry.getGbCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteGbIndustry(Long gbId) {
        DimGbIndustry existing = selectExisting(gbId);
        if (existing == null)return R.fail("删除失败，没有此行业分类");

        // 防孤儿：三级引用守卫
        long childCount = gbIndustryMapper.countChild(gbId);
        if (childCount > 0)
            return R.fail(StringUtils.format("删除失败，该分类下有 {} 个下级分类，请先删除下级", childCount));
        long chainCount = gbIndustryMapper.countChainRef(gbId);
        if (chainCount > 0)
            return R.fail(StringUtils.format("删除失败，该分类被 {} 条产业链引用，不允许删除", chainCount));
        long entCount = gbIndustryMapper.countEntRef(gbId);
        if (entCount > 0)
            return R.fail(StringUtils.format("删除失败，该分类被 {} 家企业引用，不允许删除", entCount));

        DimGbIndustry gbIndustry = new DimGbIndustry();
        gbIndustry.setGbId(gbId);
        gbIndustry.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = gbIndustryMapper.updateById(gbIndustry) > 0;
        if (!remove)throw new ServiceException("删除行业分类失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.GB_INDUSTRY_DELETE, BIZ_TYPE_GB,
                gbId, existing.getGbCode(), existing, null, false);
        log.info("行业分类已逻辑删除：gbId={}, gbCode={}", gbId, existing.getGbCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的行业分类
     *
     * 本表删除为逻辑删除（del_flag=2），故附加删除标记判断，已删除的行等同于不存在。
     *
     * @param gbId 行业分类ID
     * @return 行业分类，不存在或已删除返回 null
     */
    private DimGbIndustry selectExisting(Long gbId) {
        if (gbId == null)return null;
        return gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                .eq(DimGbIndustry::getGbId, gbId)
                .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 行业分类字段校验
     *
     * 只做与库内数据相关的校验（字典、逻辑外键）；必填项与长度由 Create/Update 上的
     * jakarta 校验注解前置拦截。行业代码全局唯一由唯一索引 uk_gb_code 与 countByCode 保证，
     * 放在本方法之外单独判断。
     *
     * @param gbIndustry 行业分类
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateGbIndustry(DimGbIndustry gbIndustry) {
        if (gbIndustry == null)return "行业分类不能为空";
        if (StringUtils.isEmpty(gbIndustry.getGbCode()))return "行业代码不能为空";
        if (StringUtils.isEmpty(gbIndustry.getGbName()))return "行业名称不能为空";
        if (gbIndustry.getGbName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("行业名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        // 层级须命中字典 eval_gb_level（section门类 / division大类）
        if (StringUtils.isEmpty(gbIndustry.getGbLevel())
                || sztbDictMapper.existsDictValue(SztbDictTypes.GB_LEVEL, gbIndustry.getGbLevel()) == null)
            return StringUtils.format("层级非法：{}", gbIndustry.getGbLevel());
        // 逻辑外键：父级可选（门类无父级），填了必须存在（已逻辑删除的不能作为父级）
        if (gbIndustry.getParentId() != null) {
            Long parentExists = gbIndustryMapper.selectCount(new LambdaQueryWrapper<DimGbIndustry>()
                    .eq(DimGbIndustry::getGbId, gbIndustry.getParentId())
                    .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL));
            if (parentExists == null || parentExists == 0)
                return StringUtils.format("父级分类不存在：{}", gbIndustry.getParentId());
        }
        return null;
    }
}
