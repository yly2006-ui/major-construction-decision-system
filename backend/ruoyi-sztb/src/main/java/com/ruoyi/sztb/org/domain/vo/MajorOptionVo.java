package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业下拉选项（模块 01）
 *
 * <p><b>为什么单独出一个下拉接口。</b>{@code /sztb/org/major/list} 同时干两件事：
 * 模块 01 的专业台账列表，和全仓约 16 处前端调用点的**专业名称字典**。其中
 * 能力点页、课程页对学院管理员是**全校共享**口径（两个 Controller 都写着
 * 「主数据全校共享」），那些页面的「专业」列名就靠 {@code /list} 映射 —— 所以
 * {@code /list} 收不得（一收，别院专业的名称就退化成裸数字）。
 *
 * <p>但工单页、异议页拿 {@code /list} 当**筛选下拉**用，而这两页的列表已按本院 /
 * 本专业收窄（{@code ImpPermissionSupport}）—— 受限账号的下拉里绝大多数专业
 * 一选就是空表。本 VO 就是那份下拉的专用数据源：**只出当前用户可见范围内的专业**。
 *
 * <p><b>它不是 {@code /list} 的替代品。</b>两个接口用途不同，不要互换：
 * 名称映射（"这个 ID 叫什么"）仍走 {@code /list}，要给全量；筛选与表单候选
 * （"我应该选哪个"）走本接口，要收窄。与 {@code DqTicketImportBatchVo} 是同一层意思。
 *
 * <p>字段刻意只留下拉要用的四项（值 / 编码 / 名称 / 所属学院），不带招生完成率那类
 * 需要额外跨模块取数的展示字段 —— 下拉要回答的是「哪个专业」，不是「这个专业怎么样」。
 *
 * <p>审计字段（createBy / createTime / updateBy / updateTime）按全项目查询 VO 的
 * 统一口径不下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业下拉选项（按当前用户可见范围收窄）")
public class MajorOptionVo
{
    /** 专业ID（下拉提交给 majorId 的 value） */
    @Schema(description = "专业ID（提交给 majorId）", example = "1")
    private Long majorId;

    /** 国家专业目录编码（下拉的第二展示字段） */
    @Schema(description = "国家专业目录编码", example = "080901")
    private String majorCode;

    /** 专业名称（下拉展示的 label） */
    @Schema(description = "专业名称（下拉展示用）", example = "计算机科学与技术")
    private String majorName;

    /** 所属学院 org_college.college_id（供「学院 → 专业」级联在前端内存里二次过滤） */
    @Schema(description = "所属学院ID（org_college.college_id），供学院→专业级联过滤", example = "1")
    private Long collegeId;
}
