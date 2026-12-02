package com.ruoyi.sztb.snapshot.service.impl;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.service.IAbilitySelfService;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendPointVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.output.mapper.FillAbilitySelfMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 快照冻结 payload 封存单元测试（模块 06）
 *
 * <p>重点验证 2026-10-01 补齐的证据链缺口：五维自评（fill_ability_self）必须随冻结
 * 进 payload（selfAssessments），且 payload_hash 与 payload_json 严格对应（SHA-256 可复算）。
 * 纯 Mock，不起 Spring 容器、不连数据库。
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class EvalSnapshotServiceFreezeTest
{
    private static final Long SUBMISSION_ID = 902L;

    @Mock
    private EvalSnapshotMapper snapshotMapper;

    @Mock
    private EvalSubmissionMapper submissionMapper;

    @Mock
    private EvalRuleScoreMapper ruleScoreMapper;

    @Mock
    private EvalVerdictMapper verdictMapper;

    /** 冻结时读批次 snapshotDate 推导版本号（批次未填定格日时回落全局参数） */
    @Mock
    private EvalBatchMapper batchMapper;

    @Mock
    private FillAbilitySelfMapper fillAbilitySelfMapper;

    @Mock
    private IChartSheetReadService chartSheetReadService;

    @Mock
    private IBizFileService bizFileService;

    /** 招生/就业趋势（P07 / P08），冻结时按同一口径封存 */
    @Mock
    private IImpRowDataService impRowDataService;

    /** 能力表整行，冻结时整段封存供评审端渲染 */
    @Mock
    private IAbilitySelfService abilitySelfService;

    @Mock
    private IEvalParamService evalParamService;

    /** insert 之后「库里那一行」，用于模拟写后读回自检 */
    private final AtomicReference<EvalSnapshot> persistedSnapshot = new AtomicReference<>();

    @Mock
    private IBizAuditService bizAuditService;

    /** 本类只测 freeze，而 freeze 路径不碰名称回填；占位仅为对齐 Impl 的依赖字段 */
    @Mock
    private IOrgNameService orgNameService;

    @InjectMocks
    private EvalSnapshotServiceImpl service;

    // ==================== 正常路径 ====================

    @Test
    @DisplayName("冻结时四图一表必须全部封存进 payload（含招生/就业趋势与能力表整行），且 hash 可复算")
    void freezeShouldSealFourChartsAndAbilityIntoPayload()
    {
        givenLockedSubmission();
        givenSnapshotStoredVerbatim();
        when(evalParamService.getValue(anyString())).thenReturn(null);
        when(snapshotMapper.countByVersion(anyLong(), anyLong(), anyString())).thenReturn(0L);
        when(fillAbilitySelfMapper.selectSelfLevels(SUBMISSION_ID)).thenReturn(selfLevels());
        when(chartSheetReadService.load(SUBMISSION_ID)).thenReturn(chartSheets());
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());
        when(bizFileService.selectEvidenceFilesBySubmission(SUBMISSION_ID)).thenReturn(new ArrayList<BizFile>());
        when(impRowDataService.trendSeries(409L, "P07", null)).thenReturn(enrollSeries());
        when(impRowDataService.trendSeries(409L, "P08", null)).thenReturn(employSeries());
        when(abilitySelfService.listBySubmission(SUBMISSION_ID)).thenReturn(R.ok(abilityRows()));

        service.freeze(SUBMISSION_ID);

        ArgumentCaptor<EvalSnapshot> captor = ArgumentCaptor.forClass(EvalSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        EvalSnapshot saved = captor.getValue();

        // payload_hash 必须等于 payload_json 的 SHA-256（同数据同序列化，hash 才可比）
        assertThat(saved.getPayloadHash()).isEqualTo(sha256(saved.getPayloadJson()));

        JsonNode payload = readPayload(saved);

        // 段落齐全：四图 + 能力表 + 佐证 + 自评 + 参数，缺一段就不该定格
        for (String section : Arrays.asList("submission", "schemaVersion", "chartSheets", "charts", "abilitySelf",
                "evidenceFiles", "selfAssessments", "params"))
        {
            assertThat(payload.has(section)).as("payload 缺少段落 %s", section).isTrue();
        }

        // 五维自评封存：五维齐全、档位与量表版本逐项对应
        JsonNode self = payload.path("selfAssessments");
        assertThat(self.isArray()).isTrue();
        assertThat(self.size()).isEqualTo(5);
        JsonNode first = self.get(0);
        assertThat(first.path("dimCode").asText()).isEqualTo("faculty");
        assertThat(first.path("anchorLevel").asInt()).isEqualTo(4);
        assertThat(first.path("scaleVersion").asText()).isEqualTo("AS-1.0");
        assertThat(self.get(4).path("dimCode").asText()).isEqualTo("cost");

        // 新填报模式：快照版本与表格原文必须一起封存
        assertThat(payload.path("schemaVersion").asText()).isEqualTo("snapshot/v3");
        JsonNode sheets = payload.path("chartSheets");
        assertThat(sheets.path("industry").path("present").asBoolean()).isTrue();
        assertThat(sheets.path("industry").path("version").asInt()).isEqualTo(5);
        assertThat(sheets.path("industry").path("payloadJson").asText()).contains("集成电路设计");
        assertThat(sheets.path("post").path("present").asBoolean()).isFalse();
        assertThat(payload.path("chartSheetFiles").isArray()).isTrue();
        assertThat(payload.path("evidenceFiles").isArray()).isTrue();

        // 招生图 / 就业图：v3 起必须封存，留住当时的数字与口径（红线阈值也一并留痕）
        JsonNode charts = payload.path("charts");
        JsonNode enroll = charts.path("enroll");
        assertThat(enroll.isArray()).isTrue();
        assertThat(enroll.size()).isEqualTo(1);
        assertThat(enroll.get(0).path("indicatorCode").asText()).isEqualTo("enroll.completeRate");
        assertThat(enroll.get(0).path("trendYears").asInt()).isEqualTo(5);
        assertThat(enroll.get(0).path("points").get(0).path("dataYear").asInt()).isEqualTo(2026);
        assertThat(enroll.get(0).path("points").get(0).path("valueNum").decimalValue())
                .isEqualByComparingTo(new BigDecimal("96.5"));

        JsonNode employ = charts.path("employ");
        assertThat(employ.size()).isEqualTo(1);
        assertThat(employ.get(0).path("indicatorCode").asText()).isEqualTo("employ.employmentRate");
        assertThat(employ.get(0).path("refParamKey").asText()).isEqualTo("redLine.employmentRate");
        assertThat(employ.get(0).path("refParamValue").asText()).isEqualTo("60");

        // 能力表整行（评审端整包读要渲染 dimLabel / 档位，只有 dimCode 不够）
        JsonNode ability = payload.path("abilitySelf");
        assertThat(ability.isArray()).isTrue();
        assertThat(ability.size()).isEqualTo(1);
        assertThat(ability.get(0).path("dimLabel").asText()).isEqualTo("师资");
        assertThat(ability.get(0).path("anchorLevel").asInt()).isEqualTo(4);

        // 定格语义：冻结成功后回填册子快照指向
        verify(submissionMapper).updateSnapshotId(SUBMISSION_ID, saved.getSnapshotId());
    }

    @Test
    @DisplayName("自评为空不阻断冻结：selfAssessments 记为空数组（缺自评本身也是证据）")
    void freezeShouldAllowEmptySelfAssessment()
    {
        givenLockedSubmission();
        givenSnapshotStoredVerbatim();
        when(evalParamService.getValue(anyString())).thenReturn(null);
        when(snapshotMapper.countByVersion(anyLong(), anyLong(), anyString())).thenReturn(0L);
        when(fillAbilitySelfMapper.selectSelfLevels(SUBMISSION_ID)).thenReturn(new ArrayList<>());
        when(chartSheetReadService.load(SUBMISSION_ID)).thenReturn(chartSheets());
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());
        when(bizFileService.selectEvidenceFilesBySubmission(SUBMISSION_ID)).thenReturn(new ArrayList<BizFile>());

        service.freeze(SUBMISSION_ID);

        ArgumentCaptor<EvalSnapshot> captor = ArgumentCaptor.forClass(EvalSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        JsonNode payload = readPayload(captor.getValue());
        assertThat(payload.path("selfAssessments").isArray()).isTrue();
        assertThat(payload.path("selfAssessments").size()).isZero();
    }

    // ==================== 写后自检 ====================

    @Test
    @DisplayName("写后读回原文被数据库改写时必须拒绝冻结（不产出从落地起就验不过的存证）")
    void freezeShouldRejectWhenDatabaseRewritesPayload()
    {
        givenLockedSubmission();
        when(evalParamService.getValue(anyString())).thenReturn(null);
        when(snapshotMapper.countByVersion(anyLong(), anyLong(), anyString())).thenReturn(0L);
        when(fillAbilitySelfMapper.selectSelfLevels(SUBMISSION_ID)).thenReturn(new ArrayList<>());
        when(chartSheetReadService.load(SUBMISSION_ID)).thenReturn(new LinkedHashMap<>());
        when(chartSheetReadService.collectFileRefs(any())).thenReturn(new ArrayList<>());
        when(bizFileService.selectEvidenceFilesBySubmission(SUBMISSION_ID)).thenReturn(new ArrayList<BizFile>());

        when(snapshotMapper.insert(any(EvalSnapshot.class))).thenAnswer(invocation -> {
            EvalSnapshot saved = invocation.getArgument(0);
            saved.setSnapshotId(9001L);
            // 模拟 MySQL json 类型的行为：入库时把键重排（这里把 params 提到最前）
            EvalSnapshot rewritten = new EvalSnapshot();
            rewritten.setSnapshotId(9001L);
            rewritten.setPayloadJson(saved.getPayloadJson().replaceFirst("\\{", "{\"params\": {}, "));
            persistedSnapshot.set(rewritten);
            return 1;
        });
        when(snapshotMapper.selectById(any())).thenAnswer(invocation -> persistedSnapshot.get());

        assertThatThrownBy(() -> service.freeze(SUBMISSION_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("payload_json");
    }

    // ==================== 准入与幂等 ====================

    @Test
    @DisplayName("草稿册子不能冻结")
    void freezeShouldRejectDraft()
    {
        EvalSubmission sub = submissionOf("draft");
        when(submissionMapper.selectById(SUBMISSION_ID)).thenReturn(sub);

        assertThatThrownBy(() -> service.freeze(SUBMISSION_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("册子尚未提交");
    }

    @Test
    @DisplayName("未过学院初审（submitted）的册子不能冻结")
    void freezeShouldRejectNonLocked()
    {
        EvalSubmission sub = submissionOf("submitted");
        when(submissionMapper.selectById(SUBMISSION_ID)).thenReturn(sub);

        assertThatThrownBy(() -> service.freeze(SUBMISSION_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("locked");
    }

    @Test
    @DisplayName("同一版本不可重复冻结")
    void freezeShouldRejectDuplicateVersion()
    {
        givenLockedSubmission();
        when(evalParamService.getValue(anyString())).thenReturn(null);
        when(snapshotMapper.countByVersion(anyLong(), anyLong(), anyString())).thenReturn(1L);

        assertThatThrownBy(() -> service.freeze(SUBMISSION_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("已冻结");
    }

    // ==================== 造数与工具 ====================

    private void givenLockedSubmission()
    {
        when(submissionMapper.selectById(SUBMISSION_ID)).thenReturn(submissionOf("locked"));
    }

    /**
     * 模拟「longtext 原样存回」：insert 回填主键，selectById 读回同一份文本
     *
     * <p>写后自检是 freeze 的必经环节，凡是要跑到「插入成功」的用例都必须提供这份stub，
     * 否则 selectById 返回 null，自检会把正常流程判成「原文被改写」。
     */
    private void givenSnapshotStoredVerbatim()
    {
        when(snapshotMapper.insert(any(EvalSnapshot.class))).thenAnswer(invocation -> {
            EvalSnapshot saved = invocation.getArgument(0);
            saved.setSnapshotId(9001L);
            persistedSnapshot.set(saved);
            return 1;
        });
        when(snapshotMapper.selectById(any())).thenAnswer(invocation -> persistedSnapshot.get());
    }

    private EvalSubmission submissionOf(String status)
    {
        EvalSubmission sub = new EvalSubmission();
        sub.setSubmissionId(SUBMISSION_ID);
        sub.setSubmissionCode("册-2026-902");
        sub.setBatchId(1L);
        sub.setYearId(1L);
        sub.setMajorId(409L);
        sub.setContentVersion(3);
        sub.setStatus(status);
        return sub;
    }

    /** 表格填报块：产业图有数据、岗位图未填 */
    private Map<String, ChartSheetBlockVo> chartSheets()
    {
        Map<String, ChartSheetBlockVo> blocks = new LinkedHashMap<>();
        ChartSheetBlockVo industry = new ChartSheetBlockVo();
        industry.setSubmissionId(SUBMISSION_ID);
        industry.setSheetType("industry");
        industry.setPresent(true);
        industry.setSheetId(3L);
        industry.setVersion(5);
        industry.setPayloadHash(null);
        industry.setRowCount(2);
        industry.setSchema("chart-sheet/v1");
        industry.setPayloadJson("{\"schema\":\"chart-sheet/v1\",\"rows\":[{\"rowId\":\"r1\",\"name\":\"集成电路设计\"}]}");
        blocks.put("industry", industry);

        ChartSheetBlockVo post = new ChartSheetBlockVo();
        post.setSubmissionId(SUBMISSION_ID);
        post.setSheetType("post");
        post.setPresent(false);
        post.setVersion(0);
        blocks.put("post", post);
        return blocks;
    }

    /** 五维自评档位（fill_ability_self.selectSelfLevels 的返回形态） */
    private List<Map<String, Object>> selfLevels()
    {
        String[] dims = { "faculty", "course", "training", "enterprise", "cost" };
        int[] levels = { 4, 5, 4, 4, 4 };
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < dims.length; i++)
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("dimCode", dims[i]);
            row.put("anchorLevel", levels[i]);
            row.put("scaleVersion", "AS-1.0");
            rows.add(row);
        }
        return rows;
    }

    /** 招生图：计划完成率一条，2026 年 96.5% */
    private List<ImpTrendVo> enrollSeries()
    {
        ImpTrendVo vo = new ImpTrendVo();
        vo.setIndicatorCode("enroll.completeRate");
        vo.setIndicatorName("计划完成率");
        vo.setUnit("%");
        vo.setDirection("up");
        vo.setTrendYears(5);
        vo.setCaliber("实际录取数 / 招生计划数");
        vo.getPoints().add(point(2026, "96.5"));
        List<ImpTrendVo> list = new ArrayList<>();
        list.add(vo);
        return list;
    }

    /** 就业图：毕业去向落实率一条，2026 年 62%（低于红线 60 时应可判红牌） */
    private List<ImpTrendVo> employSeries()
    {
        ImpTrendVo vo = new ImpTrendVo();
        vo.setIndicatorCode("employ.employmentRate");
        vo.setIndicatorName("毕业去向落实率");
        vo.setUnit("%");
        vo.setDirection("up");
        vo.setTrendYears(3);
        vo.setCaliber("已落实去向人数 / 毕业生数");
        vo.setRefParamKey("redLine.employmentRate");
        vo.setRefParamValue("60");
        vo.getPoints().add(point(2026, "62"));
        List<ImpTrendVo> list = new ArrayList<>();
        list.add(vo);
        return list;
    }

    private ImpTrendPointVo point(int year, String value)
    {
        ImpTrendPointVo p = new ImpTrendPointVo();
        p.setDataYear(year);
        p.setValueNum(new BigDecimal(value));
        p.setQualityTag("auto_verified");
        return p;
    }

    /** 能力表整行：评审端要渲染维度名与档位，只有 dimCode 不够 */
    private List<AbilitySelfVo> abilityRows()
    {
        AbilitySelfVo vo = new AbilitySelfVo();
        vo.setSubmissionId(SUBMISSION_ID);
        vo.setDimCode("faculty");
        vo.setDimLabel("师资");
        vo.setAnchorLevel(4);
        vo.setScaleVersion("AS-1.0");
        vo.setDescText("专业带头人 1 人、双师比例 60%");
        List<AbilitySelfVo> list = new ArrayList<>();
        list.add(vo);
        return list;
    }

    private JsonNode readPayload(EvalSnapshot snapshot)
    {
        try
        {
            return new ObjectMapper().readTree(snapshot.getPayloadJson());
        }
        catch (Exception e)
        {
            throw new IllegalStateException("payload_json 解析失败", e);
        }
    }

    private String sha256(String text)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes)
            {
                String item = Integer.toHexString(b & 0xFF);
                if (item.length() == 1)
                {
                    hex.append('0');
                }
                hex.append(item);
            }
            return hex.toString();
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }
}
