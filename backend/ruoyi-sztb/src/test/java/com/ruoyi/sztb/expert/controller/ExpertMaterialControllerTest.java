package com.ruoyi.sztb.expert.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.common.core.domain.R;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 专家材料「整包读快照」单元测试（模块 05）
 *
 * <p>要守住的三件事：
 * <ol>
 *   <li>v3 快照：四图 + 能力表 + 佐证 <b>全部</b>来自 payload，一栏都不许回落实时；</li>
 *   <li>v2 快照：只有 chartSheets 封过，其余段落必须进 {@code missingSections}，
 *       不许静默降级冒充定格数据；</li>
 *   <li>v1 快照：整页回落实时并在 {@code notes} 里说明，历史册子仍能打开。</li>
 * </ol>
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class ExpertMaterialControllerTest
{
    private static final Long SUBMISSION_ID = 945L;

    private static final Long SNAPSHOT_ID = 50L;

    @Mock
    private IChartService chartService;

    @Mock
    private IAbilitySelfService abilitySelfService;

    @Mock
    private IBizFileService bizFileService;

    @Mock
    private BizFileConvert bizFileConvert;

    @Mock
    private IChartSheetReadService chartSheetReadService;

    @Mock
    private EvalSubmissionMapper submissionMapper;

    @Mock
    private EvalSnapshotMapper snapshotMapper;

    /** 载荷解析要真解析，不能用 mock */
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private ExpertMaterialController controller;

    @Test
    @DisplayName("v3 快照：四图与能力表、佐证全部取自 payload，不回落实时")
    void shouldReadWholeSnapshotForV3()
    {
        givenLiveRender();
        givenSubmissionWithSnapshot();
        when(snapshotMapper.selectById(SNAPSHOT_ID)).thenReturn(snapshotOf(v3Payload()));
        when(chartSheetReadService.loadFromSnapshotPayload(anyString())).thenReturn(chartSheets(true));
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());

        Map<String, Object> data = controller.material(SUBMISSION_ID).getData();

        assertThat(data.get("contentSource")).isEqualTo("snapshot");
        assertThat(data.get("payloadSchemaVersion")).isEqualTo("snapshot/v3");
        assertThat(asList(data.get("missingSections"))).isEmpty();

        // 招生/就业来自 payload（payload 里 enroll 是 96.5，实时是 1.1——用数字区分来源）
        ChartVo charts = (ChartVo) data.get("charts");
        assertThat(charts.getEnroll()).hasSize(1);
        assertThat(charts.getEnroll().get(0).getIndicatorCode()).isEqualTo("enroll.completeRate");
        assertThat(charts.getEmploy()).hasSize(1);
        assertThat(charts.getEmploy().get(0).getRefParamValue()).isEqualTo("60");

        // 能力表与佐证也来自 payload
        assertThat(asList(data.get("abilitySelf"))).hasSize(1);
        assertThat(((AbilitySelfVo) asList(data.get("abilitySelf")).get(0)).getDimLabel()).isEqualTo("师资");
        assertThat(asList(data.get("evidenceFiles"))).hasSize(1);

        Map<String, String> sections = asSectionMap(data.get("sections"));
        assertThat(sections.get("charts")).isEqualTo("snapshot");
        assertThat(sections.get("abilitySelf")).isEqualTo("snapshot");
        assertThat(sections.get("evidenceFiles")).isEqualTo("snapshot");
        assertThat(sections.get("chartSheets")).isEqualTo("snapshot");
    }

    @Test
    @DisplayName("v2 快照：只有表格原文封过，其余段落标 live 并进 missingSections")
    void shouldMarkMissingSectionsForV2()
    {
        givenLiveRender();
        givenSubmissionWithSnapshot();
        when(snapshotMapper.selectById(SNAPSHOT_ID)).thenReturn(snapshotOf(v2Payload()));
        when(chartSheetReadService.loadFromSnapshotPayload(anyString())).thenReturn(chartSheets(true));
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());
        when(abilitySelfService.listBySubmission(SUBMISSION_ID)).thenReturn(R.ok(new ArrayList<AbilitySelfVo>()));
        when(bizFileConvert.toVoList(any())).thenReturn(new ArrayList<>());
        when(bizFileService.selectEvidenceFilesBySubmission(anyLong())).thenReturn(new ArrayList<>());

        Map<String, Object> data = controller.material(SUBMISSION_ID).getData();

        assertThat(data.get("contentSource")).isEqualTo("mixed");
        assertThat(asList(data.get("missingSections"))).contains("charts", "abilitySelf", "evidenceFiles");

        // 招生/就业回落实时（实时 enroll = 1.1），但必须被标成 live，不能冒充定格
        ChartVo charts = (ChartVo) data.get("charts");
        assertThat(charts.getEnroll().get(0).getIndicatorCode()).isEqualTo("live.enroll");
        assertThat(asSectionMap(data.get("sections")).get("charts")).isEqualTo("live");
        assertThat(asSectionMap(data.get("sections")).get("chartSheets")).isEqualTo("snapshot");
    }

    @Test
    @DisplayName("v1 历史快照：整页回落实时并留下说明，不能因此打不开")
    void shouldFallbackToLiveForLegacyV1()
    {
        givenLiveRender();
        givenSubmissionWithSnapshot();
        when(snapshotMapper.selectById(SNAPSHOT_ID)).thenReturn(snapshotOf(v1Payload()));
        when(chartSheetReadService.load(SUBMISSION_ID)).thenReturn(chartSheets(false));
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());
        when(abilitySelfService.listBySubmission(SUBMISSION_ID)).thenReturn(R.ok(new ArrayList<AbilitySelfVo>()));
        when(bizFileConvert.toVoList(any())).thenReturn(new ArrayList<>());
        when(bizFileService.selectEvidenceFilesBySubmission(anyLong())).thenReturn(new ArrayList<>());

        Map<String, Object> data = controller.material(SUBMISSION_ID).getData();

        assertThat(data.get("contentSource")).isEqualTo("live");
        assertThat(asList(data.get("missingSections"))).contains("charts", "chartSheets", "abilitySelf",
                "evidenceFiles");
        assertThat(asList(data.get("notes")).toString()).contains("历史版本");
        // 老册子仍然能打开，四图用实时数据渲染
        assertThat(((ChartVo) data.get("charts")).getIndustry()).isNotNull();
    }

    // ==================== 造数 ====================

    private void givenLiveRender()
    {
        ChartVo live = new ChartVo();
        live.setSubmissionId(SUBMISSION_ID);
        live.setMajorId(4L);
        live.setMajorName("计算机科学与技术");
        live.setIndustry(new ArrayList<>());
        live.setPost(new ArrayList<>());
        live.setEnroll(liveSeries("live.enroll"));
        live.setEmploy(liveSeries("live.employ"));
        when(chartService.render(anyLong(), any())).thenReturn(R.ok(live));
    }

    private void givenSubmissionWithSnapshot()
    {
        EvalSubmission sub = new EvalSubmission();
        sub.setSubmissionId(SUBMISSION_ID);
        sub.setSnapshotId(SNAPSHOT_ID);
        when(submissionMapper.selectById(SUBMISSION_ID)).thenReturn(sub);
    }

    private List<ImpTrendVo> liveSeries(String code)
    {
        ImpTrendVo vo = new ImpTrendVo();
        vo.setIndicatorCode(code);
        List<ImpTrendVo> list = new ArrayList<>();
        list.add(vo);
        return list;
    }

    private EvalSnapshot snapshotOf(String payloadJson)
    {
        EvalSnapshot snapshot = new EvalSnapshot();
        snapshot.setSnapshotId(SNAPSHOT_ID);
        snapshot.setSubmissionId(SUBMISSION_ID);
        snapshot.setPayloadJson(payloadJson);
        return snapshot;
    }

    private Map<String, ChartSheetBlockVo> chartSheets(boolean present)
    {
        Map<String, ChartSheetBlockVo> blocks = new LinkedHashMap<>();
        ChartSheetBlockVo industry = new ChartSheetBlockVo();
        industry.setSubmissionId(SUBMISSION_ID);
        industry.setSheetType("industry");
        industry.setPresent(present);
        industry.setVersion(5);
        industry.setPayloadJson("{\"schema\":\"chart-sheet/v1\",\"rows\":[]}");
        blocks.put("industry", industry);

        ChartSheetBlockVo post = new ChartSheetBlockVo();
        post.setSubmissionId(SUBMISSION_ID);
        post.setSheetType("post");
        post.setPresent(false);
        post.setVersion(0);
        blocks.put("post", post);
        return blocks;
    }

    /** v3：四图 + 能力表 + 佐证齐全 */
    private String v3Payload()
    {
        return "{"
                + "\"submission\":{\"submissionId\":945},"
                + "\"schemaVersion\":\"snapshot/v3\","
                + "\"chartSheets\":{\"industry\":{\"present\":true,\"version\":5},"
                + "\"post\":{\"present\":false,\"version\":0}},"
                + "\"charts\":{\"enroll\":[{\"indicatorCode\":\"enroll.completeRate\","
                + "\"points\":[{\"dataYear\":2026,\"valueNum\":96.5}]}],"
                + "\"employ\":[{\"indicatorCode\":\"employ.employmentRate\","
                + "\"refParamKey\":\"redLine.employmentRate\",\"refParamValue\":\"60\"}]},"
                + "\"abilitySelf\":[{\"dimCode\":\"faculty\",\"dimLabel\":\"师资\",\"anchorLevel\":4}],"
                + "\"evidenceFiles\":[{\"fileId\":11,\"fileName\":\"师资佐证.pdf\"}],"
                + "\"selfAssessments\":[],\"params\":{}"
                + "}";
    }

    /** v2：只有 chartSheets，其余段落没有 */
    private String v2Payload()
    {
        return "{\"submission\":{\"submissionId\":945},\"schemaVersion\":\"snapshot/v2\","
                + "\"chartSheets\":{\"industry\":{\"present\":true,\"version\":5},"
                + "\"post\":{\"present\":false,\"version\":0}},"
                + "\"selfAssessments\":[],\"params\":{}}";
    }

    /** v1：连 schemaVersion 都没有 */
    private String v1Payload()
    {
        return "{\"submission\":{\"submissionId\":945},\"selfAssessments\":[],\"params\":{}}";
    }

    @SuppressWarnings("unchecked")
    private List<Object> asList(Object value)
    {
        return value == null ? new ArrayList<>() : (List<Object>) value;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> asSectionMap(Object value)
    {
        return value == null ? new LinkedHashMap<>() : (Map<String, String>) value;
    }
}
