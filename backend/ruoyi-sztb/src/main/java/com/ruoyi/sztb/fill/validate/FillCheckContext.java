package com.ruoyi.sztb.fill.validate;

import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;

/**
 * 填报校验的一次性装配上下文（模块 04）
 *
 * <p><b>为什么要装配而不是让每条规则自己查库</b>：一次提交要跑十几条规则，若每条规则各查一遍
 * 册子、产业图、岗位、能力表，同一份数据会被重复查十几遍（典型 N+1）。
 * 这里在引擎入口一次性把该册子的全部填报内容与判定所需的阈值、字典、链路关系取回来，
 * 之后所有规则都只在内存里判断，不碰数据库。
 *
 * <p>代价是一次全量装配（约 7 次查询）即使只跑一条规则也要付。因此<b>单条保存时不走本上下文</b>，
 * 而是由 {@code IFillDerivedColumnService} 按参数表阈值现算后回填派生列——两处判定同源，
 * 只是触发时机不同。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FillCheckContext
{
    /** 册子本体（判状态、取 submissionId） */
    private EvalSubmission submission;

    /** 产业图挂接链，按 seq_no 升序 */
    private List<FillIndustryMap> industryMaps;

    /** 证据企业，key = mapId */
    private Map<Long, List<FillIndustryEvidence>> evidencesByMap;

    /** 岗位清单 */
    private List<FillPostMap> posts;

    /** 岗位样本企业，key = postId */
    private Map<Long, List<FillPostEnterprise>> postEntsByPost;

    /** 三级映射，key = postId */
    private Map<Long, List<FillPostCourseMap>> courseMapsByPost;

    /** 能力表五维自评 */
    private List<FillAbilitySelf> abilitySelves;

    /** 链名，key = chainId（报错信息要用中文链名，不能甩 ID） */
    private Map<Long, String> chainNames;

    /** 生效中的链ID集合（chain_status='active' 且未删除） */
    private Set<Long> activeChainIds;

    /** 链下的环节ID，key = chainId */
    private Map<Long, Set<Long>> linkIdsByChain;

    // ---- 阈值（全部来自 eval_param_def，禁硬编码） ----

    /** 每条链证据企业数下限 evidenceFloor.chainEvidence */
    private int chainEvidenceMin;

    /** 每条链龙头/配套数下限 evidenceFloor.chainDragonMin */
    private int chainDragonMin;

    /** 每岗样本企业达标线 evidenceFloor.postSample */
    private int postSampleMin;

    /** 岗位来源类别数达标线 evidenceFloor.postSourceKinds */
    private int postSourceKinds;

    /** 能力表低星线 ability.tipBelowStar */
    private int tipBelowStar;

    /** 学校切入位置六分类字典值（校验 school_position 是否命中） */
    private Set<String> schoolPositions;

    /** 趋势来源字典值 */
    private Set<String> trendSources;

    /** 岗位学历字典值 */
    private Set<String> postEduReqs;

    /** 岗位来源字典值 */
    private Set<String> postSources;

    /** 能力表五维字典值 */
    private Set<String> abilityDims;

    /** 支撑程度字典值 */
    private Set<String> supportLevels;
}
