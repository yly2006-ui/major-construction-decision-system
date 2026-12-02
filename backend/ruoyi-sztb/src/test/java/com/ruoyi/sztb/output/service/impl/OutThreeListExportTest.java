package com.ruoyi.sztb.output.service.impl;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.output.convert.OutThreeListItemConvert;
import com.ruoyi.sztb.output.domain.dto.OutThreeListItemUpdate;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.entity.OutThreeListItem;
import com.ruoyi.sztb.output.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.output.mapper.OutThreeListItemMapper;
import com.ruoyi.sztb.output.mapper.OutThreeListMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import com.ruoyi.sztb.support.service.IOrgNameService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 三张清单 Excel 导出与条目补录单元测试（模块 07）
 *
 * <p>覆盖测试反馈的两个点：① 导出的「入清单理由」不能再出现 focus / transform 这类英文编码；
 * ② 方向 / 支持措施 / 处置方式 / 暂停招生年份必须能补录并进入导出。纯 Mock，不连数据库。
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class OutThreeListExportTest
{
    private static final Long LIST_ID = 10L;

    private static final Long ITEM_ID = 100L;

    @Mock
    private OutThreeListMapper listMapper;

    @Mock
    private OutThreeListItemMapper itemMapper;

    @Mock
    private EvalSchoolYearMapper schoolYearMapper;

    @Mock
    private EvalVerdictMapper evalVerdictMapper;

    @Mock
    private EvalSubmissionMapper submissionMapper;

    @Mock
    private FillIndustryMapMapper industryMapMapper;

    @Mock
    private DimIndustryChainMapper industryChainMapper;

    @Mock
    private IBizAuditService bizAuditService;

    @Mock
    private IOrgNameService orgNameService;

    /**
     * 表格填报只读（2026-11-02 起方向初稿会从产业表补链名）
     *
     * <p>缺这个 mock 会在 buildDirectionDrafts 里直接 NPE —— 加了新依赖却忘了同步测试，
     * 属于"主线能跑、回归红的"的典型，这里补上并让缺省返回空列表。
     */
    @Mock
    private IChartSheetReadService chartSheetReadService;

    @InjectMocks
    private OutThreeListServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // 用真实的 MapStruct 映射，顺便验证实体 → VO 的字段没有漏
        ReflectionTestUtils.setField(service, "outThreeListItemConvert",
                Mappers.getMapper(OutThreeListItemConvert.class));
    }

    @Test
    @DisplayName("导出 Excel：类别理由中文、补录字段齐全、版本与水印在位")
    void exportExcel_writesChineseCategoryAndManualFields() throws Exception
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(lockedList());
        when(itemMapper.selectList(any())).thenReturn(List.of(item()));
        when(orgNameService.majorNames(any())).thenReturn(Map.of(1L, "计算机科学与技术"));
        when(orgNameService.collegeNames(any())).thenReturn(Map.of(1L, "计算机与信息工程学院"));
        when(orgNameService.batchNames(any())).thenReturn(Map.of(1L, "2026-2027学年第三批专业评审"));
        when(orgNameService.userNames(any())).thenReturn(Map.of(201L, "教务处-王老师"));

        byte[] bytes = service.exportExcel(LIST_ID);

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes)))
        {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("重点强化");

            assertThat(cell(sheet, 0, 0)).isEqualTo("重点强化清单（2026-2027学年第三批专业评审）");
            assertThat(cell(sheet, 1, 0)).contains("版本号：v20261220", "状态：已锁定", "锁定人：教务处-王老师");
            assertThat(cell(sheet, 2, 0)).contains("水印：2026-2027 学年专业建设评审·报送版·内部");

            Row head = sheet.getRow(3);
            assertThat((int) head.getLastCellNum()).isEqualTo(10);
            assertThat(cell(sheet, 3, 5)).isEqualTo("入清单理由");
            assertThat(cell(sheet, 3, 6)).isEqualTo("建设/升级方向");
            assertThat(cell(sheet, 3, 7)).isEqualTo("拟支持措施");
            assertThat(cell(sheet, 3, 8)).isEqualTo("处置方式与依据");
            assertThat(cell(sheet, 3, 9)).isEqualTo("暂停招生年份");

            assertThat(cell(sheet, 4, 0)).isEqualTo("1");
            assertThat(cell(sheet, 4, 1)).isEqualTo("计算机科学与技术");
            assertThat(cell(sheet, 4, 2)).isEqualTo("计算机与信息工程学院");
            assertThat(cell(sheet, 4, 3)).isEqualTo("转型升级");
            assertThat(cell(sheet, 4, 4)).isEqualTo("3.25");
            // 旧数据的英文编码必须在导出时换成中文
            assertThat(cell(sheet, 4, 5))
                    .isEqualTo("L3 加权分 3.25 对照分界线划为「转型升级」")
                    .doesNotContain("transform");
            assertThat(cell(sheet, 4, 6)).isEqualTo("面向集成电路封装测试方向升级");
            assertThat(cell(sheet, 4, 7)).isEqualTo("生均资源系数 1.2，新增 2 个产业教授岗位");
            assertThat(cell(sheet, 4, 8)).isEqualTo("暂停招生（2027）：红线触发 + 两轮整改未达效");
            assertThat(cell(sheet, 4, 9)).isEqualTo("2027");
        }

        verify(bizAuditService).recordChange(anyString(), eq(SztbAuditAction.LIST_EXPORT),
                eq("out_three_list"), eq(LIST_ID), anyString(), any(), any(), eq(false));
    }

    @Test
    @DisplayName("补录条目：锁定前可写入四个字段并留审计")
    void updateItem_updatesManualFieldsBeforeLock()
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(draftList());
        when(itemMapper.selectById(ITEM_ID)).thenReturn(item());
        when(itemMapper.updateById(any(OutThreeListItem.class))).thenReturn(1);

        OutThreeListItemUpdate update = new OutThreeListItemUpdate();
        update.setDirection("面向集成电路封装测试方向升级");
        update.setSupportMeasure("生均资源系数 1.2");
        update.setDisposalType("暂停招生（2027）");
        update.setPauseEnrollYear("2027");

        int rows = service.updateItem(LIST_ID, ITEM_ID, update);

        assertThat(rows).isEqualTo(1);
        verify(itemMapper).updateById(any(OutThreeListItem.class));
        verify(bizAuditService).recordChange(anyString(), eq(SztbAuditAction.LIST_ITEM_UPDATE),
                eq("out_three_list"), eq(LIST_ID), anyString(), any(), any(), eq(false));
    }

    @Test
    @DisplayName("补录条目：清单已锁定必须拒绝")
    void updateItem_rejectsLockedList()
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(lockedList());

        OutThreeListItemUpdate update = new OutThreeListItemUpdate();
        update.setDirection("任何修改");

        assertThatThrownBy(() -> service.updateItem(LIST_ID, ITEM_ID, update))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("清单已锁定");
        verify(itemMapper, never()).updateById(any(OutThreeListItem.class));
    }

    @Test
    @DisplayName("补录条目：条目不属于该清单必须拒绝")
    void updateItem_rejectsForeignItem()
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(draftList());
        OutThreeListItem other = item();
        other.setListId(999L);
        when(itemMapper.selectById(ITEM_ID)).thenReturn(other);

        OutThreeListItemUpdate update = new OutThreeListItemUpdate();
        update.setDirection("任何修改");

        assertThatThrownBy(() -> service.updateItem(LIST_ID, ITEM_ID, update))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("不属于该清单");
        verify(itemMapper, never()).updateById(any(OutThreeListItem.class));
    }

    @Test
    @DisplayName("生成清单：方向按产业链带出、支持措施按类别带出、处置方式留空")
    void generate_fillsDirectionAndSupportLeavesDisposalManual()
    {
        when(evalVerdictMapper.selectList(any())).thenReturn(List.of(
                verdict(1L, "focus", "4.20"),
                verdict(2L, "transform", "3.50"),
                verdict(3L, "restructure", "2.80")));
        when(submissionMapper.selectList(any())).thenReturn(List.of(
                submission(11L, 1L), submission(12L, 2L), submission(13L, 3L)));
        when(industryMapMapper.selectList(any())).thenReturn(List.of(
                industryMap(11L, 100L, 1), industryMap(11L, 101L, 2),
                industryMap(12L, 100L, 1), industryMap(13L, 100L, 1)));
        when(industryChainMapper.selectList(any())).thenReturn(List.of(
                chain(100L, "集成电路设计产业链"), chain(101L, "智慧物流产业链")));
        when(schoolYearMapper.selectYearCode(1L)).thenReturn("2026-2027");
        when(listMapper.insert(any(OutThreeList.class))).thenAnswer(invocation -> {
            OutThreeList list = invocation.getArgument(0);
            list.setListId(1L);
            return 1;
        });

        service.generate(1L);

        ArgumentCaptor<OutThreeListItem> captor = ArgumentCaptor.forClass(OutThreeListItem.class);
        verify(itemMapper, times(3)).insert(captor.capture());
        java.util.Map<Long, OutThreeListItem> byMajor = new java.util.HashMap<Long, OutThreeListItem>();
        for (OutThreeListItem item : captor.getAllValues())
        {
            byMajor.put(item.getMajorId(), item);
        }

        OutThreeListItem focus = byMajor.get(1L);
        assertThat(focus.getDirection())
                .isEqualTo("面向集成电路设计产业链、智慧物流产业链，重点强化建设");
        assertThat(focus.getSupportMeasure()).isEqualTo("重点强化型：生均资源系数上浮，优先支持");
        assertThat(focus.getDisposalType()).isNull();
        assertThat(focus.getPauseEnrollYear()).isNull();

        OutThreeListItem upgrade = byMajor.get(2L);
        assertThat(upgrade.getDirection()).isEqualTo("面向集成电路设计产业链，转型升级");
        assertThat(upgrade.getSupportMeasure()).isEqualTo("常规支持");

        OutThreeListItem restrict = byMajor.get(3L);
        assertThat(restrict.getDirection()).isNull();
        assertThat(restrict.getSupportMeasure()).isEqualTo("结构调整型：控制招生规模，资源随规模同步调整");
        // 处置方式必须人工选，生成时不能替教务处猜
        assertThat(restrict.getDisposalType()).isNull();
        assertThat(restrict.getPauseEnrollYear()).isNull();
    }

    @Test
    @DisplayName("详情：重点强化清单缺方向和措施时返回缺项，且不可锁定")
    void selectDetail_reportsMissingFields()
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(draftList());
        OutThreeListItem incomplete = new OutThreeListItem();
        incomplete.setItemId(ITEM_ID);
        incomplete.setListId(LIST_ID);
        incomplete.setMajorId(1L);
        when(itemMapper.selectList(any())).thenReturn(List.of(incomplete));

        Map<String, Object> detail = service.selectDetail(LIST_ID);

        assertThat(detail.get("canLock")).isEqualTo(false);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> missing = (List<Map<String, Object>>) detail.get("missingFields");
        assertThat(missing).hasSize(2);
        assertThat(missing).extracting(entry -> entry.get("field"))
                .containsExactlyInAnyOrder("direction", "supportMeasure");
    }

    @Test
    @DisplayName("锁定校验：重点强化清单缺建设方向必须拒绝锁定")
    void lock_rejectsMissingRequiredField()
    {
        when(listMapper.selectById(LIST_ID)).thenReturn(draftList());
        OutThreeListItem incomplete = new OutThreeListItem();
        incomplete.setItemId(ITEM_ID);
        incomplete.setListId(LIST_ID);
        incomplete.setMajorId(1L);
        incomplete.setSupportMeasure("常规支持");
        when(itemMapper.selectList(any())).thenReturn(List.of(incomplete));

        assertThatThrownBy(() -> service.lock(LIST_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("建设/升级方向 1 项");
        verify(listMapper, never()).lockIfUnlocked(any(), any(), any());
    }

    @Test
    @DisplayName("锁定校验：限制撤销清单未选处置方式必须拒绝")
    void lock_rejectsMissingDisposalType()
    {
        OutThreeList restrict = draftList();
        restrict.setListType("restrict");
        when(listMapper.selectById(LIST_ID)).thenReturn(restrict);
        OutThreeListItem incomplete = new OutThreeListItem();
        incomplete.setItemId(ITEM_ID);
        incomplete.setListId(LIST_ID);
        incomplete.setMajorId(1L);
        when(itemMapper.selectList(any())).thenReturn(List.of(incomplete));

        assertThatThrownBy(() -> service.lock(LIST_ID))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("处置方式与依据 1 项");
        verify(listMapper, never()).lockIfUnlocked(any(), any(), any());
    }

    @Test
    @DisplayName("处置方式选暂停招生：暂停年份按学年自动带出")
    void updateItem_autoFillsPauseYear()
    {
        OutThreeList restrict = draftList();
        restrict.setListType("restrict");
        when(listMapper.selectById(LIST_ID)).thenReturn(restrict);
        OutThreeListItem before = new OutThreeListItem();
        before.setItemId(ITEM_ID);
        before.setListId(LIST_ID);
        before.setMajorId(1L);
        when(itemMapper.selectById(ITEM_ID)).thenReturn(before);
        when(itemMapper.updateById(any(OutThreeListItem.class))).thenReturn(1);
        when(schoolYearMapper.selectYearCode(1L)).thenReturn("2026-2027");

        OutThreeListItemUpdate update = new OutThreeListItemUpdate();
        update.setDisposalType("暂停招生");

        service.updateItem(LIST_ID, ITEM_ID, update);

        ArgumentCaptor<OutThreeListItem> captor = ArgumentCaptor.forClass(OutThreeListItem.class);
        verify(itemMapper).updateById(captor.capture());
        assertThat(captor.getValue().getPauseEnrollYear()).isEqualTo("2027");
    }

    @Test
    @DisplayName("处置方式改为撤销：旧暂停年份必须清空")
    void updateItem_clearsPauseYearWhenDisposalChanged()
    {
        OutThreeList restrict = draftList();
        restrict.setListType("restrict");
        when(listMapper.selectById(LIST_ID)).thenReturn(restrict);
        OutThreeListItem before = new OutThreeListItem();
        before.setItemId(ITEM_ID);
        before.setListId(LIST_ID);
        before.setMajorId(1L);
        before.setPauseEnrollYear("2027");
        when(itemMapper.selectById(ITEM_ID)).thenReturn(before);
        when(itemMapper.updateById(any(OutThreeListItem.class))).thenReturn(1);

        OutThreeListItemUpdate update = new OutThreeListItemUpdate();
        update.setDisposalType("撤销");

        service.updateItem(LIST_ID, ITEM_ID, update);

        ArgumentCaptor<OutThreeListItem> captor = ArgumentCaptor.forClass(OutThreeListItem.class);
        verify(itemMapper).updateById(captor.capture());
        assertThat(captor.getValue().getPauseEnrollYear()).isEmpty();
    }

    private EvalVerdict verdict(Long majorId, String category, String score)
    {
        EvalVerdict verdict = new EvalVerdict();
        verdict.setBatchId(1L);
        verdict.setYearId(1L);
        verdict.setMajorId(majorId);
        verdict.setCollegeId(1L);
        verdict.setFinalCategory(category);
        verdict.setWeightedScore(new BigDecimal(score));
        verdict.setSysSuggestReason("L3 加权分 " + score + " 对照分界线划为「" + category + "」");
        return verdict;
    }

    private EvalSubmission submission(Long submissionId, Long majorId)
    {
        EvalSubmission submission = new EvalSubmission();
        submission.setSubmissionId(submissionId);
        submission.setBatchId(1L);
        submission.setMajorId(majorId);
        return submission;
    }

    private FillIndustryMap industryMap(Long submissionId, Long chainId, int seqNo)
    {
        FillIndustryMap map = new FillIndustryMap();
        map.setSubmissionId(submissionId);
        map.setChainId(chainId);
        map.setSeqNo(seqNo);
        return map;
    }

    private DimIndustryChain chain(Long chainId, String chainName)
    {
        DimIndustryChain chain = new DimIndustryChain();
        chain.setChainId(chainId);
        chain.setChainName(chainName);
        return chain;
    }

    private OutThreeList lockedList()
    {
        OutThreeList list = draftList();
        list.setListStatus("locked");
        list.setLockedAt(new Date());
        list.setLockedBy(201L);
        return list;
    }

    private OutThreeList draftList()
    {
        OutThreeList list = new OutThreeList();
        list.setListId(LIST_ID);
        list.setBatchId(1L);
        list.setYearId(1L);
        list.setListType("key_build");
        list.setListVersion("v20261220");
        list.setListStatus("draft");
        list.setWatermarkText("2026-2027 学年专业建设评审·报送版·内部");
        list.setGeneratedAt(new Date());
        return list;
    }

    private OutThreeListItem item()
    {
        OutThreeListItem item = new OutThreeListItem();
        item.setItemId(ITEM_ID);
        item.setListId(LIST_ID);
        item.setMajorId(1L);
        item.setCollegeId(1L);
        item.setCategory("transform");
        item.setScore(new BigDecimal("3.25"));
        item.setRankNo(1);
        item.setReason("L3 加权分 3.25 对照分界线划为「transform」");
        item.setDirection("面向集成电路封装测试方向升级");
        item.setSupportMeasure("生均资源系数 1.2，新增 2 个产业教授岗位");
        item.setDisposalType("暂停招生（2027）：红线触发 + 两轮整改未达效");
        item.setPauseEnrollYear("2027");
        return item;
    }

    private String cell(Sheet sheet, int rowIndex, int colIndex)
    {
        Row row = sheet.getRow(rowIndex);
        Cell cell = row == null ? null : row.getCell(colIndex);
        return cell == null ? null : new DataFormatter().formatCellValue(cell);
    }
}
