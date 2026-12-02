package com.ruoyi.sztb.support.service.impl;

import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.sztb.fill.mapper.FillChartSheetMapper;
import com.ruoyi.sztb.support.domain.vo.ChartFileRefVo;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 表格只读读取层单测（B 线 support）
 *
 * <p>重点验证「评审读定格」依赖的快照载荷解析：v2 快照能把 chartSheets 还原成块，
 * 并从中收集单元格附件；v1 老快照返回 null，由调用方回落实时数据。
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class ChartSheetReadServiceTest
{
    @Mock
    private FillChartSheetMapper chartSheetMapper;

    @InjectMocks
    private ChartSheetReadServiceImpl service;

    @BeforeEach
    void wireObjectMapper()
    {
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper());
    }

    @Test
    @DisplayName("v2 快照 payload 能还原 chartSheets 并收集附件引用")
    void shouldRestoreChartSheetsFromSnapshotPayload()
    {
        String payloadJson = "{\"schemaVersion\":\"snapshot/v2\",\"chartSheets\":{"
                + "\"industry\":{\"submissionId\":945,\"sheetType\":\"industry\",\"present\":true,"
                + "\"version\":5,\"payloadJson\":\"{\\\"schema\\\":\\\"chart-sheet/v1\\\",\\\"rows\\\":["
                + "{\\\"rowId\\\":\\\"r1\\\",\\\"cells\\\":{\\\"enterprise\\\":[{\\\"name\\\":\\\"甲企业\\\","
                + "\\\"files\\\":[{\\\"fileId\\\":11,\\\"fileName\\\":\\\"a.pdf\\\",\\\"fileSize\\\":100}]}]}}]}\"},"
                + "\"post\":{\"submissionId\":945,\"sheetType\":\"post\",\"present\":false}}}";

        Map<String, ChartSheetBlockVo> blocks = service.loadFromSnapshotPayload(payloadJson);

        assertThat(blocks).isNotNull();
        assertThat(service.anyPresent(blocks)).isTrue();
        assertThat(blocks.get("industry").isPresent()).isTrue();
        assertThat(blocks.get("industry").getVersion()).isEqualTo(5);
        assertThat(blocks.get("post").isPresent()).isFalse();

        List<ChartFileRefVo> files = service.collectFileRefs(blocks);
        assertThat(files).hasSize(1);
        assertThat(files.get(0).getFileId()).isEqualTo(11L);
        assertThat(files.get(0).getSheetType()).isEqualTo("industry");
        assertThat(files.get(0).getRowId()).isEqualTo("r1");
        assertThat(files.get(0).getCellKey()).isEqualTo("enterprise");
        assertThat(files.get(0).getItemName()).isEqualTo("甲企业");
    }

    @Test
    @DisplayName("v1 老快照没有 chartSheets，返回 null 让调用方回落实时")
    void shouldReturnNullForLegacySnapshot()
    {
        String legacyPayload = "{\"submission\":{\"submissionId\":945},\"selfAssessments\":[],\"params\":{}}";
        assertThat(service.loadFromSnapshotPayload(legacyPayload)).isNull();
    }
}
