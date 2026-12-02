package com.ruoyi.sztb.snapshot.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegritySummaryVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegrityVo;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 快照完整性校验单元测试（模块 06）
 *
 * <p>覆盖五个判定分支与批量汇总。这里刻意用「字符串」而不是「解析后的对象」做入参，
 * 因为这套机制的全部争议点就在字节层面：换行、空格、键序，任何一处不同 hash 就该不同。
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class EvalSnapshotServiceVerifyTest
{
    @Mock
    private EvalSnapshotMapper snapshotMapper;

    @InjectMocks
    private EvalSnapshotServiceImpl service;

    @Test
    @DisplayName("原文未被改动：重算与登记一致 → MATCH")
    void shouldMatchWhenPayloadUntouched()
    {
        String json = payloadWithVersion();
        EvalSnapshot snapshot = snapshot(1L, json, sha256(json));
        when(snapshotMapper.selectById(1L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(1L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.MATCH);
        assertThat(result.getStoredHash()).isEqualTo(sha256(json));
        assertThat(result.getComputedHash()).isEqualTo(sha256(json));
        // 字节数按 UTF-8 计，中文占 3 字节，用于识别编码丢字/截断
        assertThat(result.getPayloadBytes()).isEqualTo(json.getBytes(StandardCharsets.UTF_8).length);
        assertThat(result.getSchemaVersion()).isEqualTo("snapshot/v3");
    }

    @Test
    @DisplayName("原文被改一个字符：hash 全变 → MISMATCH")
    void shouldMismatchWhenPayloadAltered()
    {
        String json = payloadWithVersion();
        EvalSnapshot snapshot = snapshot(1L, json.replace("0.2", "0.3"), sha256(json));
        when(snapshotMapper.selectById(1L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(1L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.MISMATCH);
        assertThat(result.getComputedHash()).isNotEqualTo(result.getStoredHash());
        assertThat(result.getMessage()).contains("可能已被改动");
    }

    @Test
    @DisplayName("仅空格不同也算不一致：机制认字节，不认“意思一样”")
    void shouldMismatchWhenOnlyWhitespaceDiffers()
    {
        String json = payloadWithVersion();
        EvalSnapshot snapshot = snapshot(1L, json + " ", sha256(json));
        when(snapshotMapper.selectById(1L)).thenReturn(snapshot);

        assertThat(service.verifyIntegrity(1L).getStatus()).isEqualTo(SnapshotIntegrityVo.MISMATCH);
    }

    @Test
    @DisplayName("早期格式（无 schemaVersion）且 hash 不符 → LEGACY，不判真伪也不回填")
    void shouldReportLegacyForOldPayload()
    {
        String json = "{\"submission\":{\"submissionId\":902},\"params\":{}}";
        EvalSnapshot snapshot = snapshot(19L, json, sha256("something-else"));
        when(snapshotMapper.selectById(19L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(19L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.LEGACY);
        assertThat(result.getSchemaVersion()).isNull();
        assertThat(result.getMessage()).contains("早期格式");
    }

    @Test
    @DisplayName("无 schemaVersion 且连 submission 段都没有：不是冻结流程产出，判 MISMATCH 而非 LEGACY")
    void shouldNotExemptHandmadePayload()
    {
        String handmade = "{\"batch\":\"B-2026-2027\",\"major\":\"软件工程\",\"postSamples\":12}";
        EvalSnapshot snapshot = snapshot(1L, handmade, sha256(""));
        when(snapshotMapper.selectById(1L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(1L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.MISMATCH);
        assertThat(result.getMessage()).contains("submission");
    }

    @Test
    @DisplayName("有载荷但没登记 hash → NO_HASH")
    void shouldReportNoHash()
    {
        EvalSnapshot snapshot = snapshot(2L, payloadWithVersion(), null);
        when(snapshotMapper.selectById(2L)).thenReturn(snapshot);

        assertThat(service.verifyIntegrity(2L).getStatus()).isEqualTo(SnapshotIntegrityVo.NO_HASH);
    }

    @Test
    @DisplayName("载荷为空 → NO_PAYLOAD（快照形同虚设）")
    void shouldReportNoPayload()
    {
        EvalSnapshot snapshot = snapshot(3L, null, sha256(""));
        when(snapshotMapper.selectById(3L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(3L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.NO_PAYLOAD);
        assertThat(result.getPayloadBytes()).isZero();
    }

    @Test
    @DisplayName("载荷不是合法 JSON → MISMATCH（存证已损坏）")
    void shouldReportMismatchWhenPayloadUnreadable()
    {
        EvalSnapshot snapshot = snapshot(4L, "{not-json", sha256("{not-json"));
        when(snapshotMapper.selectById(4L)).thenReturn(snapshot);

        SnapshotIntegrityVo result = service.verifyIntegrity(4L);

        assertThat(result.getStatus()).isEqualTo(SnapshotIntegrityVo.MISMATCH);
        assertThat(result.getMessage()).contains("合法 JSON");
    }

    @Test
    @DisplayName("批量校验：只回不一致明细，其余按状态计数")
    void shouldSummarizeBatch()
    {
        String json = payloadWithVersion();
        List<EvalSnapshot> rows = new ArrayList<>();
        rows.add(snapshot(1L, json, sha256(json)));
        rows.add(snapshot(2L, json.replace("0.2", "0.9"), sha256(json)));
        rows.add(snapshot(3L, "{\"submission\":{}}", sha256("x")));
        rows.add(snapshot(4L, null, sha256("")));
        when(snapshotMapper.selectList(any())).thenReturn(rows);

        SnapshotIntegritySummaryVo summary = service.verifyIntegrityBatch(7L);

        assertThat(summary.getScope()).isEqualTo("batch:7");
        assertThat(summary.getTotal()).isEqualTo(4);
        assertThat(summary.getMatch()).isEqualTo(1);
        assertThat(summary.getMismatch()).isEqualTo(1);
        assertThat(summary.getLegacy()).isEqualTo(1);
        assertThat(summary.getNoPayload()).isEqualTo(1);
        assertThat(summary.getMismatches()).hasSize(1);
        assertThat(summary.getMismatches().get(0).getSnapshotId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("快照不存在：明确报错，不返回空结果糊弄前端")
    void shouldRejectMissingSnapshot()
    {
        when(snapshotMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.verifyIntegrity(99L))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("快照不存在");
    }

    // ==================== 造数 ====================

    private EvalSnapshot snapshot(Long id, String json, String hash)
    {
        EvalSnapshot snapshot = new EvalSnapshot();
        snapshot.setSnapshotId(id);
        snapshot.setSnapshotVersion("v20261130");
        snapshot.setPayloadJson(json);
        snapshot.setPayloadHash(hash);
        return snapshot;
    }

    /** v3 最小载荷：含 schemaVersion，键序与冻结时一致 */
    private String payloadWithVersion()
    {
        return "{\"submission\":{\"submissionId\":902},\"schemaVersion\":\"snapshot/v3\","
                + "\"params\":{\"weights.costDim\":\"0.2\"}}";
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
