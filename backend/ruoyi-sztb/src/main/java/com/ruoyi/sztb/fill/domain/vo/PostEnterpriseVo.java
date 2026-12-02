package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位-样本企业视图对象（模块 04 / T04-3，展示用，不含审计字段）
 *
 * entName 是<b>派生字段，由服务层回填</b>：实体只存 entId，企业名要 join dim_sample_enterprise。
 * <p>
 * 主键字段名是 id（与实体一致），不是 postEnterpriseId——
 * 本表主键列就叫 id，沿用它是为了 MapStruct 直接同名映射，不额外造别名。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位-样本企业视图对象")
public class PostEnterpriseVo
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 岗位行ID */
    @Schema(description = "岗位行ID（fill_post_map.post_id，归属看它）", example = "1")
    private Long postId;

    /** 样本企业ID */
    @Schema(description = "样本企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 企业名称（由服务层回填） */
    @Schema(description = "企业名称（由服务层回填）", example = "某某科技有限公司")
    private String entName;

    /** 序号 */
    @Schema(description = "序号（同岗位下的展示顺序）", example = "1")
    private Integer seqNo;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long fileId;

    /** 佐证访问地址（冗余） */
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
