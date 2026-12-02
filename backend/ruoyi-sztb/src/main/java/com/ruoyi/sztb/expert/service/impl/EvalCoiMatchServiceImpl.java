package com.ruoyi.sztb.expert.service.impl;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;
import com.ruoyi.sztb.expert.mapper.EvalExpertRelationMapper;
import com.ruoyi.sztb.expert.service.IEvalCoiMatchService;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import lombok.extern.slf4j.Slf4j;

/**
 * COI 冲突自动匹配实现
 *
 * 匹配是<b>纯只读计算：只查不改</b>——不写 {@code eval_conflict_log}、不改分配单。
 * 当前<b>仅用于分配前预检接口</b>（{@code GET /sztb/expert/coi/match}），不在任何写链路被调用。
 *
 * <p><b>1.0 不在分配时落锁</b>（收口提交 {@code a378eaf}，2026-09-17 决策）：
 * {@code insertAssign} <b>不接入</b>本匹配，新建分配单的 COI 状态是「未申报」。
 * 分配时自动落锁（接入本匹配并按命中置 coi_locked）属 <b>2.0 预留</b>，不在 1.0 范围。
 *
 * <p>匹配右缘由两套数据组成：老卡片模式的 {@code fill_industry_evidence}（SQL 直查），
 * 以及 2026-11-01 表格填报模式的 {@code fill_chart_sheet}（Java 兜底解析）。
 * 两套都为空或都没命中时才返回未命中。</p>
 *
 * <p>1.0 命中的生效依赖两条<b>人工链路</b>：
 * <ol>
 *   <li>专家自填 COI 问卷（declare_avoid=1）；</li>
 *   <li>教务处登记冲突处置日志（{@code /sztb/expert/coi/conflict}）确认。</li>
 * </ol>
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalCoiMatchServiceImpl implements IEvalCoiMatchService
{

    /**
     * 匹配方式：同一家企业（优先级最高）
     *
     * <p>判据是 {@code eval_expert_relation.ent_id = fill_industry_evidence.ent_id} 相等，
     * 即「专家关联的企业」与「链上证据企业」是同一行；<b>不是拿 uscc 字段做字符串比对</b>。
     * 业务语义上等价于统一社会信用代码精确匹配，故字典值沿用 {@code uscc}。
     */
    private static final String MATCH_TYPE_USCC = "uscc";

    /** 匹配方式：企业名称完全相同 */
    private static final String MATCH_TYPE_NAME = "name";

    /**
     * 匹配方式：曾用名完全相同
     *
     * <p>判据是 {@code json_search(en.alias_names, 'one', 文本)}，第三个参数不带通配符，
     * 属于<b>精确值查找</b>而非模糊匹配——传「新大陆」匹配不到「福建新大陆软件工程有限公司」。
     * 历史注释沿用了甲方 {@code schema-v1.2.sql} 里「曾用名/别名数组（COI 模糊匹配用）」的措辞。
     */
    private static final String MATCH_TYPE_ALIAS = "alias";

    @Autowired
    private EvalExpertRelationMapper relationMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    /** 表格填报只读读取（2026-11-01 新填报模式；新表企业不在 fill_industry_evidence） */
    @Autowired
    private IChartSheetReadService chartSheetReadService;

    /** 样本企业库（A 线主数据，只读；把表格里的企业名解析成 ent_id/uscc） */
    @Autowired
    private DimSampleEnterpriseMapper sampleEnterpriseMapper;

    @Override
    public CoiMatchVo match(Long expertId, Long submissionId)
    {
        CoiMatchVo result = new CoiMatchVo();
        result.setHit(false);
        if (expertId == null || submissionId == null)
        {
            return result;
        }

        List<CoiMatchVo> hits = relationMapper.matchCoiConflict(expertId, submissionId);
        if (hits == null || hits.isEmpty())
        {
            // 表格填报模式（2026-11-01）：新表把企业写在 payload 的 cells.enterprise 里，
            // 不再落 fill_industry_evidence，上面的 SQL 必然查不到。这里从新表补一遍。
            hits = matchFromChartSheet(expertId, submissionId);
        }
        if (hits == null || hits.isEmpty())
        {
            return result;
        }

        // 一条关系可能同时命中多家企业，按需求优先级取最高的一档作为命中依据
        CoiMatchVo best = hits.stream().min(Comparator.comparingInt(h -> priority(h.getMatchType())))
                .orElse(hits.get(0));
        best.setHit(true);
        best.setReason(buildReason(best));
        log.info("COI 自动匹配命中：expertId={}, submissionId={}, matchType={}, entId={}", expertId, submissionId,
                best.getMatchType(), best.getEntId());
        return best;
    }

    /**
     * 从表格填报的产业图里补做 COI 匹配
     *
     * <p>新表的典型企业只存在 payload 的 {@code cells.enterprise} 里，没有
     * {@code fill_industry_evidence} 行。匹配口径与 SQL 版保持一致：
     * 同一家企业（ent_id 相等）&gt; 企业名称完全相同 &gt; 曾用名完全相同。
     *
     * <p>企业名是专业手填的自由文本，可能不在共享企业库里。此时无法拿到 ent_id，
     * 只能按名称文本与专家关系的 {@code entNameText} 做精确比对；解析不到就跳过，
     * 不凭空造命中（宁可漏报，也不误报）。
     *
     * @param expertId     专家ID
     * @param submissionId 册子ID
     * @return 命中明细；没有表格数据或没有命中时返回空列表
     */
    private List<CoiMatchVo> matchFromChartSheet(Long expertId, Long submissionId)
    {
        List<CoiMatchVo> hits = new ArrayList<>();
        List<String> sheetNames = chartSheetReadService.industryEnterpriseNames(submissionId);
        if (sheetNames == null || sheetNames.isEmpty())
        {
            return hits;
        }
        Map<Long, DimSampleEnterprise> sheetEnterprises = new LinkedHashMap<>();
        for (String name : sheetNames)
        {
            DimSampleEnterprise enterprise = resolveEnterprise(name);
            if (enterprise != null)
            {
                sheetEnterprises.putIfAbsent(enterprise.getEntId(), enterprise);
            }
        }
        if (sheetEnterprises.isEmpty())
        {
            return hits;
        }

        List<EvalExpertRelation> relations = relationMapper.selectList(new LambdaQueryWrapper<EvalExpertRelation>()
                .eq(EvalExpertRelation::getExpertId, expertId));
        for (EvalExpertRelation relation : relations)
        {
            if (relation.getEntId() != null && relation.getEntId() > 0)
            {
                DimSampleEnterprise enterprise = sheetEnterprises.get(relation.getEntId());
                if (enterprise != null)
                {
                    hits.add(toHit(enterprise, relation, MATCH_TYPE_USCC));
                }
                continue;
            }
            String relationName = relation.getEntNameText() == null ? null : relation.getEntNameText().trim();
            if (StringUtils.isEmpty(relationName))
            {
                continue;
            }
            DimSampleEnterprise resolved = resolveEnterprise(relationName);
            if (resolved == null || !sheetEnterprises.containsKey(resolved.getEntId()))
            {
                continue;
            }
            DimSampleEnterprise enterprise = sheetEnterprises.get(resolved.getEntId());
            String matchType = relationName.equals(enterprise.getEntName()) ? MATCH_TYPE_NAME : MATCH_TYPE_ALIAS;
            hits.add(toHit(enterprise, relation, matchType));
        }
        return hits;
    }

    /**
     * 按名称或曾用名把企业文本解析成共享企业库记录
     *
     * @param name 企业名称（手填文本）
     * @return 企业记录；解析不到返回 null
     */
    private DimSampleEnterprise resolveEnterprise(String name)
    {
        if (StringUtils.isEmpty(name))
        {
            return null;
        }
        List<DimSampleEnterprise> list = sampleEnterpriseMapper.selectList(
                new LambdaQueryWrapper<DimSampleEnterprise>()
                        .and(wrapper -> wrapper.eq(DimSampleEnterprise::getEntName, name)
                                .or()
                                .apply("alias_names is not null and json_search(alias_names, 'one', {0}) is not null",
                                        name))
                        .last("limit 5"));
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    /**
     * 组装一条命中明细
     *
     * @param enterprise   命中企业
     * @param relation     专家企业关系
     * @param matchType    uscc / name / alias
     * @return 命中明细
     */
    private CoiMatchVo toHit(DimSampleEnterprise enterprise, EvalExpertRelation relation, String matchType)
    {
        CoiMatchVo hit = new CoiMatchVo();
        hit.setMatchType(matchType);
        hit.setEntId(enterprise.getEntId());
        hit.setEntName(enterprise.getEntName());
        hit.setUscc(enterprise.getUscc());
        hit.setRelationType(relation.getRelationType());
        hit.setRelationId(relation.getId());
        return hit;
    }

    /**
     * 匹配方式优先级：uscc(0) &gt; name(1) &gt; alias(2)
     *
     * @param matchType 匹配方式
     * @return 优先级序号，未知取值排最后
     */
    private int priority(String matchType)
    {
        if (MATCH_TYPE_USCC.equals(matchType))
        {
            return 0;
        }
        if (MATCH_TYPE_NAME.equals(matchType))
        {
            return 1;
        }
        if (MATCH_TYPE_ALIAS.equals(matchType))
        {
            return 2;
        }
        return 9;
    }

    /**
     * 组装可读的命中说明
     *
     * <p>当前<b>只用于接口返回</b>（预检结果展示）；「也写入 {@code eval_conflict_log}」
     * 要等 2.0 把本匹配接回写链路之后才成立，1.0 无此路径。
     *
     * 关系类型文案取字典 eval_expert_ent_rel 的标签，避免在代码里硬编码中文。
     *
     * @param hit 命中结果
     * @return 说明文本
     */
    private String buildReason(CoiMatchVo hit)
    {
        String relationLabel = sztbDictMapper.selectDictLabel(SztbDictTypes.EXPERT_ENT_REL, hit.getRelationType());
        if (StringUtils.isEmpty(relationLabel))
        {
            relationLabel = hit.getRelationType();
        }
        if (MATCH_TYPE_USCC.equals(hit.getMatchType()))
        {
            return StringUtils.format("专家与该企业的关系为「{}」，企业「{}」（统一社会信用代码 {}）同时是本专业产业图中的企业",
                    relationLabel, hit.getEntName(), hit.getUscc());
        }
        if (MATCH_TYPE_NAME.equals(hit.getMatchType()))
        {
            return StringUtils.format("专家登记的关联企业名称「{}」（关系：{}）与本专业产业图中的企业完全同名，需核实是否为同一家企业",
                    hit.getEntName(), relationLabel);
        }
        return StringUtils.format("专家登记的关联企业名称「{}」（关系：{}）命中本专业产业图企业的曾用名，需核实是否为同一家企业",
                hit.getEntName(), relationLabel);
    }
}
