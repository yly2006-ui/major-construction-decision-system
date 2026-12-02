package com.ruoyi.sztb.expert.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.domain.vo.ChartVo;
import com.ruoyi.sztb.fill.service.IAbilitySelfService;
import com.ruoyi.sztb.fill.service.IChartService;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.support.convert.BizFileConvert;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家评审材料聚合（模块 05 专家与评审）
 *
 * <p>会议口径（2026-09-12）：「四图一表就是给评审专家去看的」——专家评分前先看材料。
 * 本接口按册子聚合：四张图（产业图 / 岗位图 / 招生图 / 就业图）+ 能力表五维自评（一表）
 * + 册子佐证附件，一次返回，省得前端拼三次请求。
 *
 * <p>行级权限复用四图渲染同一套校验（{@code FillPermissionSupport.visibleError}）：
 * 专家只看分派给自己的册子，换个 submissionId 读别专业的材料会被拦下。
 *
 * <p><b>2026-11-02 起改为「整包读快照」</b>：此前只有 {@code chartSheets} 一段优先读快照，
 * 招生图/就业图、能力表、佐证仍走实时——同一个页面上两段冻住、三段还在动，
 * 「评审看定格」只兑现了五分之一。现在按 {@code schemaVersion} 分流：
 * <ul>
 *   <li>v3（本次起）：四图 + 能力表 + 佐证 <b>全部</b>取自 payload，不碰实时表；</li>
 *   <li>v2：只有 chartSheets 封过，其余段落标 {@code live} 并进 {@code missingSections}；</li>
 *   <li>v1（历史快照）：整页回落实时，明确告知「该快照未封存内容，仅供查阅」。</li>
 * </ul>
 * <b>不许静默降级</b>：缺哪段就写进 {@code missingSections} 与 {@code notes}，
 * 让前端能标出来。悄悄读实时数据，等于用今天的数字冒充定格时刻的证据。
 *
 * <p><b>佐证附件不能只按册子ID查</b>：产业图佐证挂在<b>证据行</b>上
 * （{@code biz_type='industry_evidence'} 时 {@code biz_id} 是证据行ID），
 * 能力表佐证的 {@code biz_id} 才是册子ID —— 两者口径不同，按册子ID单查会让
 * 产业图佐证一条都查不到。聚合口径与理由见
 * {@code BizFileMapper#selectEvidenceFilesBySubmission}。
 *
 * @author yly
 */
@Tag(name = "专家评审材料", description = "专家评分前查看的专业四图一表材料聚合：四张图 + 能力表 + 佐证附件；定格后整包读快照")
@Slf4j
@RestController
@RequestMapping("/sztb/expert/material")
public class ExpertMaterialController
{
    /** 载荷版本：v2（只有 chartSheets） */
    private static final String PAYLOAD_V2 = "snapshot/v2";

    /** 载荷版本：v3（四图 + 能力表 + 佐证齐全） */
    private static final String PAYLOAD_V3 = "snapshot/v3";

    /** 段来源：取自快照 */
    private static final String SOURCE_SNAPSHOT = "snapshot";

    /** 段来源：取自实时表 */
    private static final String SOURCE_LIVE = "live";

    @Autowired
    private IChartService chartService;

    @Autowired
    private IAbilitySelfService abilitySelfService;

    @Autowired
    private IBizFileService bizFileService;

    @Autowired
    private BizFileConvert bizFileConvert;

    @Autowired
    private IChartSheetReadService chartSheetReadService;

    @Autowired
    private ObjectMapper objectMapper;

    /** 册子快照指针（判断是否已定格；只读） */
    @Autowired
    private EvalSubmissionMapper submissionMapper;

    /** 快照载荷（定格后评审整包读快照，保证「评审看定格」） */
    @Autowired
    private EvalSnapshotMapper snapshotMapper;

    /**
     * 查看专业的四图一表评审材料
     *
     * @param submissionId 册子ID
     * @return 结果：charts 四张图 + chartSheets 表格填报原文 + abilitySelf 能力表 + evidenceFiles 佐证，
     *         并附 contentSource / sections / missingSections 标明每一段的时点
     */
    @Operation(summary = "查看专业的四图一表评审材料",
            description = "按册子聚合评审材料：四张图（产业图 / 岗位图 / 招生图 / 就业图）+ 表格填报原文 + 能力表 + 佐证附件。"
                    + "册子已冻结且载荷为 snapshot/v3 时整包读快照；v2/v1 老快照缺哪段就在 missingSections 里列出来，"
                    + "不静默降级。行级权限复用四图渲染同一套校验，专家只能看分派给自己的册子")
    @PreAuthorize("@ss.hasPermi('sztb:expert:query')")
    @GetMapping("/{submissionId}")
    public R<Map<String, Object>> material(
            @Parameter(description = "册子ID", required = true) @PathVariable Long submissionId)
    {
        // 行级守卫不能省：整包读快照不经过四图渲染，若不先调一次 render，
        // 换个 submissionId 就能把别专业的定格材料读走。
        // 顺带取 majorName / tips / hasUnstagedLinks 这些展示信息。
        R<ChartVo> liveResult = chartService.render(submissionId, null);
        ChartVo live = liveResult.getData();
        if (live == null)
        {
            return R.fail(StringUtils.isNotEmpty(liveResult.getMsg()) ? liveResult.getMsg() : "评审材料不可见");
        }

        EvalSubmission submission = submissionMapper.selectById(submissionId);
        EvalSnapshot snapshot = null;
        if (submission != null && submission.getSnapshotId() != null)
        {
            snapshot = snapshotMapper.selectById(submission.getSnapshotId());
        }
        JsonNode payload = readPayload(snapshot);
        String schemaVersion = payload == null ? "" : payload.path("schemaVersion").asText("");
        boolean frozenV3 = payload != null && PAYLOAD_V3.equals(schemaVersion);
        boolean frozenV2 = frozenV3 || (payload != null && PAYLOAD_V2.equals(schemaVersion));
        boolean hasSnapshot = snapshot != null;

        Map<String, String> sections = new LinkedHashMap<>();
        List<String> missingSections = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        // ---- 四张图 ----
        ChartVo charts = copyOf(live);
        if (frozenV3)
        {
            JsonNode chartNode = payload.get("charts");
            charts.setEnroll(trendList(chartNode == null ? null : chartNode.get("enroll")));
            charts.setEmploy(trendList(chartNode == null ? null : chartNode.get("employ")));
            sections.put("charts", SOURCE_SNAPSHOT);
        }
        else
        {
            sections.put("charts", SOURCE_LIVE);
            if (hasSnapshot)
            {
                missingSections.add("charts");
                notes.add("该快照未封存招生图/就业图（载荷 " + schemaLabel(schemaVersion)
                        + "），两张图展示的是当前实时数据，不能作为定格时刻的依据");
            }
        }

        // ---- 产业图 / 岗位图表格原文 ----
        Map<String, ChartSheetBlockVo> chartSheets;
        if (frozenV2)
        {
            chartSheets = chartSheetReadService.loadFromSnapshotPayload(snapshot.getPayloadJson());
            if (chartSheets == null)
            {
                chartSheets = chartSheetReadService.load(submissionId);
                sections.put("chartSheets", SOURCE_LIVE);
                notes.add("快照载荷里的表格原文无法解析，已回落实时表");
            }
            else
            {
                sections.put("chartSheets", SOURCE_SNAPSHOT);
                if (!chartSheetReadService.anyPresent(chartSheets))
                {
                    notes.add("本册子用旧版卡片填报，快照里没有表格内容；产业图/岗位图由 charts.industry/post 渲染");
                }
            }
        }
        else
        {
            chartSheets = chartSheetReadService.load(submissionId);
            sections.put("chartSheets", SOURCE_LIVE);
            if (hasSnapshot)
            {
                missingSections.add("chartSheets");
            }
        }

        // ---- 能力表 ----
        List<AbilitySelfVo> abilitySelf;
        if (frozenV3 && payload.has("abilitySelf"))
        {
            abilitySelf = convertList(payload.get("abilitySelf"), new TypeReference<List<AbilitySelfVo>>()
            {
            });
            sections.put("abilitySelf", SOURCE_SNAPSHOT);
        }
        else
        {
            abilitySelf = liveAbilitySelf(submissionId);
            sections.put("abilitySelf", SOURCE_LIVE);
            if (hasSnapshot)
            {
                missingSections.add("abilitySelf");
            }
        }

        // ---- 佐证附件 ----
        List<BizFileVo> evidenceFiles;
        if (frozenV3 && payload.has("evidenceFiles"))
        {
            evidenceFiles = convertList(payload.get("evidenceFiles"), new TypeReference<List<BizFileVo>>()
            {
            });
            sections.put("evidenceFiles", SOURCE_SNAPSHOT);
        }
        else
        {
            evidenceFiles = bizFileConvert.toVoList(bizFileService.selectEvidenceFilesBySubmission(submissionId));
            sections.put("evidenceFiles", SOURCE_LIVE);
            if (hasSnapshot)
            {
                missingSections.add("evidenceFiles");
            }
        }

        String contentSource;
        if (!hasSnapshot)
        {
            contentSource = SOURCE_LIVE;
        }
        else if (frozenV3)
        {
            contentSource = SOURCE_SNAPSHOT;
        }
        else if (frozenV2)
        {
            contentSource = "mixed";
        }
        else
        {
            contentSource = SOURCE_LIVE;
            notes.add("该册子的快照是历史版本（未记录 schemaVersion），四图与能力表均未封存，"
                    + "本页展示为实时数据，仅供查阅；需要定格口径请重新冻结");
        }
        if (!hasSnapshot)
        {
            notes.add("该册子尚未冻结，本页展示全部为实时数据");
        }

        Map<String, Object> material = new HashMap<>();
        material.put("submissionId", submissionId);
        material.put("charts", charts);
        material.put("chartSheets", chartSheets);
        // 保留旧字段：前端 score.vue 已按它判断是否打「定格」标
        material.put("chartSheetsSource", SOURCE_SNAPSHOT.equals(sections.get("chartSheets"))
                ? SOURCE_SNAPSHOT : SOURCE_LIVE);
        material.put("chartSheetFiles", chartSheetReadService.collectFileRefs(chartSheets));
        material.put("abilitySelf", abilitySelf);
        material.put("evidenceFiles", evidenceFiles);
        // 新增：段级时点与缺段清单（前端据此打标，缺段时不要假装是定格数据）
        material.put("contentSource", contentSource);
        material.put("sections", sections);
        material.put("missingSections", missingSections);
        material.put("payloadSchemaVersion", schemaVersion);
        material.put("notes", notes);
        return R.ok(material);
    }

    /**
     * 读快照载荷为 JSON 树
     *
     * @param snapshot 快照（可为 null）
     * @return JSON 树；无快照或解析失败时为 null
     */
    private JsonNode readPayload(EvalSnapshot snapshot)
    {
        if (snapshot == null || StringUtils.isEmpty(snapshot.getPayloadJson()))
        {
            return null;
        }
        try
        {
            return objectMapper.readTree(snapshot.getPayloadJson());
        }
        catch (Exception e)
        {
            log.warn("快照载荷解析失败，按未封存处理：snapshotId={}, error={}", snapshot.getSnapshotId(), e.getMessage());
            return null;
        }
    }

    /**
     * 复制实时渲染结果的展示字段（majorName / tips / 链段提示 / 老图行）
     *
     * <p>只复制"身份与提示"，四图内容随后按快照覆盖——这样即使走快照，
     * 前端仍能拿到专业名和「链段未配置」这类展示性提示。
     *
     * @param live 实时渲染结果
     * @return 新的 ChartVo
     */
    private ChartVo copyOf(ChartVo live)
    {
        ChartVo vo = new ChartVo();
        vo.setSubmissionId(live.getSubmissionId());
        vo.setMajorId(live.getMajorId());
        vo.setMajorName(live.getMajorName());
        vo.setHasUnstagedLinks(live.isHasUnstagedLinks());
        vo.setTips(live.getTips() == null ? new ArrayList<>() : new ArrayList<>(live.getTips()));
        vo.setIndustry(live.getIndustry());
        vo.setPost(live.getPost());
        vo.setEnroll(live.getEnroll());
        vo.setEmploy(live.getEmploy());
        return vo;
    }

    /**
     * JSON 数组 → ImpTrendVo 列表
     *
     * @param node 数组节点（可为 null）
     * @return 列表；节点为空或转换失败时返回空列表
     */
    private List<ImpTrendVo> trendList(JsonNode node)
    {
        return convertList(node, new TypeReference<List<ImpTrendVo>>()
        {
        });
    }

    /**
     * JSON 数组 → 指定类型列表，转换失败不抛
     *
     * @param node JSON 数组节点
     * @param type 目标类型
     * @param <T>  元素类型
     * @return 列表；节点为空或转换失败时返回空列表
     */
    private <T> List<T> convertList(JsonNode node, TypeReference<List<T>> type)
    {
        if (node == null || !node.isArray())
        {
            return new ArrayList<>();
        }
        try
        {
            List<T> list = objectMapper.convertValue(node, type);
            return list == null ? new ArrayList<>() : list;
        }
        catch (Exception e)
        {
            log.warn("快照段落反序列化失败，按空列表处理：{}", e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 实时读能力表自评（未封存时的兜底）
     *
     * @param submissionId 册子ID
     * @return 自评行；读不到时返回空列表
     */
    private List<AbilitySelfVo> liveAbilitySelf(Long submissionId)
    {
        R<List<AbilitySelfVo>> result = abilitySelfService.listBySubmission(submissionId);
        if (result == null || result.getData() == null)
        {
            return new ArrayList<>();
        }
        return result.getData();
    }

    /**
     * 版本号的中文标签，用于提示文案
     *
     * @param schemaVersion payload.schemaVersion
     * @return 中文标签
     */
    private String schemaLabel(String schemaVersion)
    {
        if (StringUtils.isEmpty(schemaVersion))
        {
            return "v1 历史版本";
        }
        return schemaVersion;
    }
}
