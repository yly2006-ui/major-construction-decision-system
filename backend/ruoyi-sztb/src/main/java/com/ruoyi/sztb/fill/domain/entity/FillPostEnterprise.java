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
 * 岗位-样本企业对象 fill_post_enterprise（模块 04 / T04-3）
 *
 * 某岗位的样本企业，BR-FILL-03 要求每岗 ≥3 家达标（不足只黄标、不阻断提交）。
 *
 * <b>本表没有 submission_id</b>（与 fill_industry_evidence 一样）——按册子统计必须
 * join 父表 fill_post_map，不能假设直取。
 *
 * 约束：
 * 1. (post_id, ent_id) 唯一（uk_fpe_post_ent）——同一企业不能在同一岗位下重复挂；
 * 2. 样本企业必须从共享企业库选取（BR-ENT-04）；
 * 3. 行内只有「企业 + 佐证」两个可变内容，没有独立编辑语义，
 *    <b>修改即删旧增新</b>，故本聚合不提供 edit 接口（只 add / remove / list）；
 * 4. 本表无 del_flag。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位-样本企业")
@TableName("fill_post_enterprise")
public class FillPostEnterprise extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 岗位行ID */
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 样本企业ID */
    @Schema(description = "样本企业ID（dim_sample_enterprise.ent_id，必须从企业库选择，BR-ENT-04）", example = "1")
    private Long entId;

    /** 序号 */
    @Schema(description = "序号", example = "1")
    private Integer seqNo;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long fileId;

    /** 佐证访问地址 */
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
