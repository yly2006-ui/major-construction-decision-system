package com.ruoyi.sztb.fill.domain.vo;

import java.util.Date;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报数据打包视图对象（模块 04 / T04-8）
 *
 * 一次把某份册子的四图一表明细打成包，供导出/归档/交接核查使用。
 * <p>
 * 两个「证据企业」列表是不同类型、刻意分开的：
 * {@code evidences} 是产业图链下的证据企业（fill_industry_evidence，按链隔离），
 * {@code postEnterprises} 是岗位下的样本企业（fill_post_enterprise，按岗位隔离）。
 * 两张表都没有 submission_id，所以这里给的是<b>拍平后的全量</b>，
 * 由服务层按父行归属 join 出来，不要指望它们自带上册子归属。
 * <p>
 * packagedAt 是打包时刻，由服务层赋值为当前时间——包一旦生成就是快照，
 * 需要有这个时间戳才能解释「为什么包里的数据与后来看到的册子不一致」。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报数据打包视图对象")
public class FillPackageVo
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 册子头 */
    @Schema(description = "册子头")
    private SubmissionVo submission;

    /** 产业图挂接行 */
    @Schema(description = "产业图挂接行")
    private List<IndustryMapVo> industryMaps;

    /** 链上证据企业（全量拍平） */
    @Schema(description = "产业图链上证据企业（全量拍平，归属看父行 mapId）")
    private List<IndustryEvidenceVo> evidences;

    /** 核心岗位行 */
    @Schema(description = "岗位图核心岗位行")
    private List<PostMapVo> posts;

    /** 岗位样本企业（全量拍平） */
    @Schema(description = "岗位样本企业（全量拍平，归属看父行 postId）")
    private List<PostEnterpriseVo> postEnterprises;

    /** 三级映射 */
    @Schema(description = "岗位→能力点→课程三级映射")
    private List<PostCourseMapVo> courseMaps;

    /** 能力表五维自评 */
    @Schema(description = "能力表五维自评")
    private List<AbilitySelfVo> abilities;

    /** 打包时刻 */
    @Schema(description = "打包时刻（由服务层赋值为当前时间）")
    private Date packagedAt;
}
