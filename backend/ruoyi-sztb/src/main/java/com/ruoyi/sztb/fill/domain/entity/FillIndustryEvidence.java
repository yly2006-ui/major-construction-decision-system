package com.ruoyi.sztb.fill.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图链上证据企业对象 fill_industry_evidence（模块 04 / T04-2）
 *
 * 挂在某条挂接链下的证据企业，BR-FILL-02 要求每条链 ≥3 家、其中龙头或其配套 ≥1 家。
 *
 * <b>本表没有 submission_id</b>（与 fill_post_enterprise 一样）——统计某份册子的证据
 * 必须 join 父表 fill_industry_map，不能假设直取，否则会跨册子串数据。
 *
 * 约束：
 * 1. (map_id, ent_id) 唯一（uk_fie_map_ent）——同一家企业不能在同一链下重复挂；
 * 2. ent_role 字典 eval_ent_attr，是 BR-FILL-02「含龙头/配套 ≥1」的判定依据；
 * 3. file_id 指向共享附件表 biz_file，file_url 是冗余只读预览地址；
 * 4. 本表无 del_flag。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图链上证据企业")
@TableName("fill_industry_evidence")
public class FillIndustryEvidence extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "evidence_id", type = IdType.AUTO)
    private Long evidenceId;

    /** 产业图挂接行ID */
    @Schema(description = "产业图挂接行ID（fill_industry_map.map_id）", example = "1")
    private Long mapId;

    /** 证据企业ID */
    @Schema(description = "证据企业ID（dim_sample_enterprise.ent_id，须从企业库选）", example = "1")
    private Long entId;

    /** 企业在本链中的角色 dict: eval_ent_attr */
    @Schema(description = "企业在本链中的角色，字典 eval_ent_attr：dragon链上龙头 / "
            + "dragon_support龙头配套 / normal一般", example = "dragon")
    private String entRole;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long fileId;

    /** 佐证访问地址（冗余，便于只读预览） */
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
