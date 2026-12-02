package com.ruoyi.sztb.snapshot.domain.entity;

import java.util.Date;
import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 年度数据快照 eval_snapshot（模块 06）
 *
 * 冻结时把册子当时的全部数据打包为 {@code payload_json}，
 * 对整包算 SHA-256 存 {@code payload_hash}（证据链防篡改）。
 *
 * <p><b>{@code payload_json} 必须是 longtext</b>：json 类型会在入库时重排键序、
 * 压缩空白，哈希对象与存储对象不再是同一串字节，任何事后重算都对不上。
 * 该列的写入因此是「字节透明」的，{@link com.ruoyi.sztb.snapshot.service.IEvalSnapshotService#verifyIntegrity}
 * 才能用「读回原文 → 重算 → 比对」证明存证未被改动。
 *
 * <b>两条铁律</b>：
 * <ol>
 *   <li>只 INSERT，永不 UPDATE（提供的服务也没有 update 方法）；</li>
 *   <li>后续规则分计算必须以快照为输入（eval_rule_score.snapshot_id 指向它）。</li>
 * </ol>
 *
 * @author yly
 */
@Schema(description = "年度数据快照（只读，冻结后不可改）")
@TableName("eval_snapshot")
@Getter
@Setter
@NoArgsConstructor
public class EvalSnapshot extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 快照ID */
    @Schema(description = "快照ID", example = "1")
    @TableId(value = "snapshot_id", type = IdType.AUTO)
    private Long snapshotId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 提报册ID */
    @Schema(description = "提报册ID", example = "1")
    private Long submissionId;

    /** 快照版本号 */
    @Schema(description = "快照版本号，如 v20261130（快照定格日）", example = "v20261130")
    private String snapshotVersion;

    /** 册子内容版本号 */
    @Schema(description = "定格时册子的内容版本号", example = "2")
    private Integer contentVersion;

    /** 定格时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "定格时间", example = "2026-11-30 02:00:00")
    private Date frozenAt;

    /** 规则分档位（表内恒为空，展示值由接口补） */
    @Schema(description = "规则分档位。⚠️ 本列在表内恒为空：定格（第 4 步）在计算规则分（第 5 步）之前，"
            + "加上「快照只 INSERT 不 UPDATE」，事后无从回填；规则分落在 eval_rule_score（snapshot_id 回指快照），"
            + "由列表/详情接口在展示层补值。种子数据有值系预置", example = "3.60")
    private BigDecimal ruleLevel;

    /** 载荷校验值 */
    @Schema(description = "对 payload_json 整包做的 SHA-256（证据链防篡改）")
    private String payloadHash;

    /** 定格载荷整包 */
    @Schema(description = "定格载荷整包 JSON（册子+评分摘要+佐证清单+参数版本）")
    private String payloadJson;
}
