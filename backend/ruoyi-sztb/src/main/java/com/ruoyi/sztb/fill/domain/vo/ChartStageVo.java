package com.ruoyi.sztb.fill.domain.vo;

import java.util.ArrayList;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 岗位图的一行 —— 一个**链段**（上游 / 中游 / 下游）
 *
 * <p>对应甲方样例「机器人技术 · 专业和产业映射图」的一行，6 列：
 * 产业链(上/中/下游) / 典型企业 / 岗位链 / 典型项目 / 技术能力链 / 课程链。
 *
 * <p>与产业图的差别只在**分组维度**：产业图一个环节一行，岗位图把同链段的环节
 * 合成一行。数据源完全相同（同一份 assemble 结果），所以两图的数字天然自洽。
 *
 * <p>样例里一个链段只有一个环节（上游=核心零部件、中游=整机制造、下游=集成服务），
 * 所以 {@code linkNames} 通常只有一项；集成电路那条链有 5 个环节，
 * 分段后中游会同时包含 EDA工具与IP / 晶圆制造 / 封装测试 三个。
 *
 * <p><b>列表都是该链段下所有环节的并集</b>，已去重且顺序稳定。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位图的一行（一个链段）")
public class ChartStageVo
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "6007")
    private Long chainId;

    /** 产业链名称 */
    @Schema(description = "产业链名称", example = "智能装备制造产业链")
    private String chainName;

    /** 链段层级 */
    @Schema(description = "链段层级 dict: eval_chain_stage（up上游 mid中游 down下游）；为空表示该链的环节尚未配置分段",
            example = "up")
    private String stageLevel;

    /** 链段显示名 */
    @Schema(description = "链段显示名（上游/中游/下游），直接可渲染到第一列；stageLevel 为空时为「未配置分段」", example = "上游")
    private String stageLabel;

    /** 该链段下的环节名 */
    @Schema(description = "该链段包含的环节名，按 link_order 升序。样例图第一列「上游：核心零部件」里的环节名就取这里")
    private List<String> linkNames = new ArrayList<>();

    /** 典型企业 */
    @Schema(description = "典型企业名称（该链段下所有环节的证据企业 ∪ 岗位样本企业，去重）")
    private List<String> enterprises = new ArrayList<>();

    /** 岗位链 */
    @Schema(description = "岗位链：该链段下所有环节的岗位名称，按环节顺序排列")
    private List<String> posts = new ArrayList<>();

    /** 典型项目 */
    @Schema(description = "典型工作任务 / 典型项目：取 post_task_desc 拆条去重")
    private List<String> tasks = new ArrayList<>();

    /** 技术能力链 */
    @Schema(description = "技术能力链 = 技能类能力点（cap_type = skill）名称，去重")
    private List<String> skillModules = new ArrayList<>();

    /** 知识模块 */
    @Schema(description = "知识模块 = 知识类能力点（cap_type = knowledge）名称；样例岗位图无此列，一并给出备用")
    private List<String> knowledgeModules = new ArrayList<>();

    /** 素养模块 */
    @Schema(description = "素养模块 = 素养类能力点（cap_type = literacy）名称，防止素养类被悄悄并进技能链")
    private List<String> literacyModules = new ArrayList<>();

    /** 课程链 */
    @Schema(description = "课程链：该链段下岗位的课程并集；前端可再按 dim_course.course_type 分「基础 / 核心 / 拓展」分段")
    private List<String> courses = new ArrayList<>();
}
