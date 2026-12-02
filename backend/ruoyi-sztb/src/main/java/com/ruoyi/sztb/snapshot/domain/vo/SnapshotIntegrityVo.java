package com.ruoyi.sztb.snapshot.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 快照完整性校验结果（单条）
 *
 * <p>校验逻辑：把库里 {@code payload_json} 的原文取出来，按冻结时同一算法重算 SHA-256，
 * 与库里登记的 {@code payload_hash} 逐位比对。这是整套防篡改机制唯一的「对账」动作。
 *
 * <p><b>状态语义</b>：
 * <ul>
 *   <li>{@link #MATCH}：重算值与登记值一致，存证未被改动；</li>
 *   <li>{@link #MISMATCH}：不一致。可能是内容被改，也可能是存证侧写法有缺陷
 *       （2026-11-02 之前 {@code payload_json} 为 json 类型，入库即被重排字节，历史数据多半落在这里）；</li>
 *   <li>{@link #LEGACY}：载荷没有 {@code schemaVersion}，属 v1/v2 早期格式，
 *       当年未按现行口径封存，不做真伪判定，也不回填 hash（回填等于把已改写的字节认证为原件）；</li>
 *   <li>{@link #NO_HASH}：有载荷但没有登记 hash，无法比对；</li>
 *   <li>{@link #NO_PAYLOAD}：载荷为空，快照形同虚设。</li>
 * </ul>
 *
 * @author yly
 */
@Schema(description = "快照完整性校验结果")
@Getter
@Setter
@NoArgsConstructor
public class SnapshotIntegrityVo
{
    /** 重算值与登记值一致 */
    public static final String MATCH = "MATCH";

    /** 重算值与登记值不一致 */
    public static final String MISMATCH = "MISMATCH";

    /** 早期格式（无 schemaVersion），不做真伪判定 */
    public static final String LEGACY = "LEGACY";

    /** 有载荷但无登记 hash */
    public static final String NO_HASH = "NO_HASH";

    /** 载荷为空 */
    public static final String NO_PAYLOAD = "NO_PAYLOAD";

    @Schema(description = "快照ID")
    private Long snapshotId;

    @Schema(description = "快照版本号", example = "v20261130")
    private String snapshotVersion;

    @Schema(description = "载荷结构版本，早期快照为空", example = "snapshot/v3")
    private String schemaVersion;

    @Schema(description = "库内登记的 SHA-256")
    private String storedHash;

    @Schema(description = "对库内原文重算得到的 SHA-256")
    private String computedHash;

    @Schema(description = "载荷字节数（UTF-8），用于判断存证是否被截断", example = "8642")
    private Integer payloadBytes;

    @Schema(description = "校验状态：MATCH / MISMATCH / LEGACY / NO_HASH / NO_PAYLOAD", example = "MATCH")
    private String status;

    @Schema(description = "结论说明（可直接展示给教务）")
    private String message;
}
