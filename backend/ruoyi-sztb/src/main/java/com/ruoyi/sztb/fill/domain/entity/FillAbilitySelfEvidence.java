package com.ruoyi.sztb.fill.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 能力表五维自评佐证附件对象 fill_ability_self_evidence（模块 04 / T04-4）
 *
 * <p>能力表一维原只有单列 {@code fill_ability_self.evidence_file_id}，甲方反馈
 * 「佐证材料仅支撑上传一份、后续再上传只能替换」，故新增本子表支持一维多份：
 * <b>一行一文件</b>，同一自评行（{@code self_id}）可挂多条，按 {@code sort_no} 排序。
 *
 * <p>约束：
 * 1. (self_id, file_id) 唯一（uk_fase_self_file）——同一附件不重复挂同一维；
 * 2. 本表无 submission_id / dim_code，一律经父表 fill_ability_self 回查，
 *    不能直取，否则跨册子/跨维度串数据（与 fill_industry_evidence 同一口径）；
 * 3. 本表无 del_flag。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力表五维自评佐证附件（一维多份）")
@TableName("fill_ability_self_evidence")
public class FillAbilitySelfEvidence extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 能力表自评行ID */
    @Schema(description = "能力表自评行ID（fill_ability_self.id）", example = "1")
    private Long selfId;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）", example = "1")
    private Long fileId;

    /** 同维内展示顺序 */
    @Schema(description = "同维内展示顺序（从 0 起）", example = "0")
    private Integer sortNo;
}
