package com.ruoyi.sztb.fill.domain.vo;

import java.util.ArrayList;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 产业图的一行 —— 一个**环节**（dim_chain_link 的一行）
 *
 * <p>对应甲方样例「集成电路工程技术 · 专业和产业映射图」的一行，7 列：
 * 产业链 / 典型企业 / 核心岗位 / 典型工作任务 / 知识模块 / 技能模块 / 核心课程。
 * 样例图上第一列表头写的是「产业链」，但每格的取值其实是**环节名**
 * （晶圆制造 / 封装测试 / 应用方案集成…），所以这一行以环节为主键。
 *
 * <p><b>所有列表都是"该环节下的并集"</b>，不是逐条对应关系：
 * 图上「核心课程」是按环节给的，而库里课程挂在 岗位 → 能力点 上，
 * 所以环节级课程 = 该环节下所有岗位的课程并集。岗位与企业的关系同理 ——
 * 「典型企业」格里的多家企业与「核心岗位」格里的多个岗位之间**没有点对点对应**，
 * 因此也不需要「企业 × 岗位」关联表。
 *
 * <p>列表均已去重且保持稳定顺序（按来源行的 seq_no / 主键），同一份册子重复请求结果一致。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图的一行（一个环节）")
public class ChartRowVo
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "6001")
    private Long chainId;

    /** 产业链名称 */
    @Schema(description = "产业链名称", example = "集成电路设计产业链")
    private String chainName;

    /** 环节ID */
    @Schema(description = "环节ID", example = "6103")
    private Long linkId;

    /** 环节名称 */
    @Schema(description = "环节名称（由链自定义，非受控节点）", example = "晶圆制造")
    private String linkName;

    /** 环节序号 */
    @Schema(description = "环节序号（链路条展示顺序）", example = "3")
    private Integer linkOrder;

    /** 链段层级 */
    @Schema(description = "链段层级 dict: eval_chain_stage（up上游 mid中游 down下游）；为空表示尚未配置", example = "mid")
    private String stageLevel;

    /** 典型企业 */
    @Schema(description = "典型企业名称 = 产业证据企业 ∪ 该环节下岗位的样本企业，按企业名去重")
    private List<String> enterprises = new ArrayList<>();

    /** 核心岗位 */
    @Schema(description = "核心岗位名称（该环节下的岗位）")
    private List<String> posts = new ArrayList<>();

    /** 典型工作任务 */
    @Schema(description = "典型工作任务 / 典型项目：取 fill_post_map.post_task_desc，按「；」「;」与换行拆条去重，保持录入顺序")
    private List<String> tasks = new ArrayList<>();

    /** 知识模块 */
    @Schema(description = "知识模块 = cap_type 为 knowledge(知识) 的能力点名称（取自 fill_post_course_map.cap_name_snap）")
    private List<String> knowledgeModules = new ArrayList<>();

    /** 技能模块 */
    @Schema(description = "技能模块 = cap_type 为 skill(技能) 的能力点名称")
    private List<String> skillModules = new ArrayList<>();

    /** 素养模块 */
    @Schema(description = "素养模块 = cap_type 为 literacy(素养) 的能力点名称。样例图没有这一列，"
            + "单独给出是为了不把素养类能力点悄悄并进知识或技能里")
    private List<String> literacyModules = new ArrayList<>();

    /** 核心课程 */
    @Schema(description = "核心课程名称（该环节下岗位的课程并集；course_id 为 0「暂无课程」的不计入）")
    private List<String> courses = new ArrayList<>();
}
