package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.mapper.FillAbilitySelfMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryEvidenceMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostEnterpriseMapper;
import com.ruoyi.sztb.fill.mapper.FillPostMapMapper;
import com.ruoyi.sztb.fill.service.IFillDerivedColumnService;
import com.ruoyi.sztb.org.domain.entity.DimAnchorScale;
import com.ruoyi.sztb.org.mapper.DimAnchorScaleMapper;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 填报派生列回填服务实现（模块 04）
 *
 * <p>全部判定在内存里做、再用 {@code updateById} 落库，而不是把阈值写进 SQL。
 * 慢一点（每条要查一次子表），但换来的是：<b>阈值只有一个来源</b>（参数表），
 * 且 SQL 里不会出现「3」这种要跟着参数一起改的魔法数字。
 * 填报是低频人工操作（一个专业一年一次），这点开销无所谓。
 *
 * @author ocy
 */
@Service
public class FillDerivedColumnServiceImpl implements IFillDerivedColumnService
{
    private static final Logger log = LoggerFactory.getLogger(FillDerivedColumnServiceImpl.class);

    /** 兜底阈值，与 eval_param_def 中各参数的默认值一致 */
    private static final int DEFAULT_CHAIN_EVIDENCE_MIN = 3;
    private static final int DEFAULT_CHAIN_DRAGON_MIN = 1;
    private static final int DEFAULT_POST_SAMPLE_MIN = 3;
    private static final int DEFAULT_TIP_BELOW_STAR = 3;

    /** 标志位 */
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";

    /** 龙头/龙头配套的企业角色（BR-FILL-02「含龙头或配套 ≥1」） */
    private static final Set<String> DRAGON_ROLES = new HashSet<>(Arrays.asList("dragon", "dragon_support"));

    /** 低学历档位：高中及以下 / 专科——全落在这两档才算「本科定位偏差」 */
    private static final Set<String> LOW_EDU = new HashSet<>(Arrays.asList("high_school", "college"));

    /** 量表启用状态 */
    private static final String SCALE_STATUS_NORMAL = "0";

    @Autowired
    private FillIndustryMapMapper industryMapMapper;

    @Autowired
    private FillIndustryEvidenceMapper industryEvidenceMapper;

    @Autowired
    private FillPostMapMapper postMapMapper;

    @Autowired
    private FillPostEnterpriseMapper postEnterpriseMapper;

    @Autowired
    private FillAbilitySelfMapper abilitySelfMapper;

    @Autowired
    private DimAnchorScaleMapper anchorScaleMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Override
    public void refreshIndustryMap(Long mapId)
    {
        if (mapId == null)
        {
            return;
        }
        FillIndustryMap map = industryMapMapper.selectById(mapId);
        if (map == null)
        {
            return;
        }
        int evidenceMin = intParam(SztbParamKeys.FILL_CHAIN_EVIDENCE_MIN, DEFAULT_CHAIN_EVIDENCE_MIN);
        int dragonMin = intParam(SztbParamKeys.FILL_CHAIN_DRAGON_MIN, DEFAULT_CHAIN_DRAGON_MIN);

        List<FillIndustryEvidence> evidences = industryEvidenceMapper.selectList(
                new LambdaQueryWrapper<FillIndustryEvidence>().eq(FillIndustryEvidence::getMapId, mapId));
        long dragonCount = evidences.stream()
                .filter(e -> e.getEntRole() != null && DRAGON_ROLES.contains(e.getEntRole()))
                .count();
        boolean ok = evidences.size() >= evidenceMin && dragonCount >= dragonMin;

        FillIndustryMap update = new FillIndustryMap();
        update.setMapId(mapId);
        update.setEvidenceCount(evidences.size());
        update.setEvidenceOkFlag(ok ? FLAG_YES : FLAG_NO);
        industryMapMapper.updateById(update);
    }

    @Override
    public void refreshIndustryMaps(Long submissionId)
    {
        if (submissionId == null)
        {
            return;
        }
        List<FillIndustryMap> maps = industryMapMapper.selectList(
                new LambdaQueryWrapper<FillIndustryMap>().eq(FillIndustryMap::getSubmissionId, submissionId));
        for (FillIndustryMap map : maps)
        {
            refreshIndustryMap(map.getMapId());
        }
    }

    @Override
    public void refreshPost(Long postId)
    {
        if (postId == null)
        {
            return;
        }
        FillPostMap post = postMapMapper.selectById(postId);
        if (post == null)
        {
            return;
        }
        // 学历偏差要看全册子，故整份册子的岗位一起刷
        refreshPosts(post.getSubmissionId());
    }

    @Override
    public void refreshPosts(Long submissionId)
    {
        if (submissionId == null)
        {
            return;
        }
        List<FillPostMap> posts = postMapMapper.selectList(
                new LambdaQueryWrapper<FillPostMap>().eq(FillPostMap::getSubmissionId, submissionId));
        if (posts.isEmpty())
        {
            return;
        }

        int sampleMin = intParam(SztbParamKeys.FILL_POST_SAMPLE_MIN, DEFAULT_POST_SAMPLE_MIN);

        // 「本科定位偏差」是整份册子的结论：全部岗位学历都落在低档才算，只要有一个本科及以上就不算。
        // 因此不能在单个岗位保存时只看它自己，必须整册重算，否则用户先填一个专科岗
        // 再填一个本科岗时，前一个的黄标会一直挂着不掉。
        boolean allLowEdu = posts.stream()
                .allMatch(p -> p.getEduReq() != null && LOW_EDU.contains(p.getEduReq()));

        // 岗位环节的比对基准：本册子各挂接链的切入环节与增长环节
        Set<Long> anchorLinks = collectAnchorLinks(submissionId);

        for (FillPostMap post : posts)
        {
            long sampleCount = postEnterpriseMapper.selectCount(new LambdaQueryWrapper<FillPostEnterprise>()
                    .eq(FillPostEnterprise::getPostId, post.getPostId()));
            boolean bias = post.getLinkId() != null && !anchorLinks.isEmpty()
                    && !anchorLinks.contains(post.getLinkId());

            FillPostMap update = new FillPostMap();
            update.setPostId(post.getPostId());
            update.setSampleCount((int) sampleCount);
            update.setSampleOkFlag(sampleCount >= sampleMin ? FLAG_YES : FLAG_NO);
            update.setEduWarnFlag(allLowEdu ? FLAG_YES : FLAG_NO);
            update.setBiasWarnFlag(bias ? FLAG_YES : FLAG_NO);
            postMapMapper.updateById(update);
        }
    }

    @Override
    public void refreshAbility(Long abilityId)
    {
        if (abilityId == null)
        {
            return;
        }
        FillAbilitySelf ability = abilitySelfMapper.selectById(abilityId);
        if (ability == null)
        {
            return;
        }
        int tipBelowStar = intParam(SztbParamKeys.FILL_TIP_BELOW_STAR, DEFAULT_TIP_BELOW_STAR);
        boolean low = ability.getAnchorLevel() != null && ability.getAnchorLevel() < tipBelowStar;

        if (low)
        {
            FillAbilitySelf update = new FillAbilitySelf();
            update.setId(abilityId);
            update.setSysTipFlag(FLAG_YES);
            update.setSysTipText(buildTipText(ability));
            abilitySelfMapper.updateById(update);
        }
        else
        {
            // 不低星时要清空文案与标记，updateById 忽略 null，故走 UpdateWrapper
            abilitySelfMapper.update(null, new LambdaUpdateWrapper<FillAbilitySelf>()
                    .eq(FillAbilitySelf::getId, abilityId)
                    .set(FillAbilitySelf::getSysTipFlag, FLAG_NO)
                    .set(FillAbilitySelf::getSysTipText, null));
        }
    }

    @Override
    public void refreshAll(Long submissionId)
    {
        if (submissionId == null)
        {
            return;
        }
        refreshIndustryMaps(submissionId);
        refreshPosts(submissionId);

        List<FillAbilitySelf> abilities = abilitySelfMapper.selectList(
                new LambdaQueryWrapper<FillAbilitySelf>().eq(FillAbilitySelf::getSubmissionId, submissionId));
        for (FillAbilitySelf ability : abilities)
        {
            refreshAbility(ability.getId());
        }
    }

    /**
     * 收集本册子各挂接链的「锚点环节」：切入环节 + 增长环节
     *
     * <p>{@code growth_link_id = 0} 是「未选」的哨兵值，不能当成一个真实环节纳入比对，
     * 否则所有环节为 0 的岗位都会被误判成「不偏离」。
     */
    private Set<Long> collectAnchorLinks(Long submissionId)
    {
        Set<Long> anchors = new HashSet<>();
        List<FillIndustryMap> maps = industryMapMapper.selectList(
                new LambdaQueryWrapper<FillIndustryMap>().eq(FillIndustryMap::getSubmissionId, submissionId));
        for (FillIndustryMap map : maps)
        {
            if (map.getLinkId() != null)
            {
                anchors.add(map.getLinkId());
            }
            if (map.getGrowthLinkId() != null && map.getGrowthLinkId() != 0L)
            {
                anchors.add(map.getGrowthLinkId());
            }
        }
        return anchors;
    }

    /**
     * 组能力表低星提醒文案
     *
     * <p>优先按 {@code (scale_version, dim_code, anchor_level)} 从锚点量表取档位标签与行为化描述；
     * 取不到量表行时降级为固定模板并告警——量表缺档属基础数据问题，不该让填报流程失败。
     */
    private String buildTipText(FillAbilitySelf ability)
    {
        String dimLabel = dimLabel(ability.getDimCode());
        String level = String.valueOf(ability.getAnchorLevel());
        DimAnchorScale scale = anchorScaleMapper.selectOne(new LambdaQueryWrapper<DimAnchorScale>()
                .eq(DimAnchorScale::getScaleVersion, ability.getScaleVersion())
                .eq(DimAnchorScale::getDimCode, ability.getDimCode())
                .eq(DimAnchorScale::getAnchorLevel, ability.getAnchorLevel())
                .eq(DimAnchorScale::getStatus, SCALE_STATUS_NORMAL)
                .last("limit 1"));
        if (scale == null)
        {
            log.warn("锚点量表缺档，能力表提醒降级为固定模板：scaleVersion={}, dimCode={}, level={}",
                    ability.getScaleVersion(), ability.getDimCode(), ability.getAnchorLevel());
            return StringUtils.format("{}自评 {} 档，低于提醒线，请补充说明或佐证材料", dimLabel, level);
        }
        String descriptor = StringUtils.isEmpty(scale.getDescriptor()) ? "" : "：" + scale.getDescriptor();
        return StringUtils.format("{}当前 {} 档（{}）{}", dimLabel, level, scale.getLevelLabel(), descriptor);
    }

    private String dimLabel(String dimCode)
    {
        if (StringUtils.isEmpty(dimCode))
        {
            return "";
        }
        String label = sztbDictMapper.selectDictLabel(SztbDictTypes.ABILITY_DIM, dimCode);
        return StringUtils.isEmpty(label) ? dimCode : label;
    }

    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }
}
