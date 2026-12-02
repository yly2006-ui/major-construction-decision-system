package com.ruoyi.sztb.fill.domain.entity;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报耗时埋点对象 eval_time_cost（模块 04 / T04-7）
 *
 * 按「册子 × 模块」记净编辑时长，用于模板优化与帮扶派单。
 * <b>BR-FILL-07 明写「不入个人考核」</b>，故汇总接口只出分位数与均值，不出个人排行。
 *
 * <b>本表不继承 BaseEntity</b>：只有 create_time / update_time 两列，既无 create_by / update_by，
 * 也无 remark，且两列在库中无默认值、无自动填充，<b>必须由服务端显式赋值</b>。
 * 继承会让 MyBatis-Plus 生成不存在的列而报错。
 *
 * 本表也没有 del_flag（埋点是留痕）。
 *
 * <b>净编辑时长口径（BR-FILL-07 未定义公式，本实现的设计决定）</b>：
 * 表里没有 last_heartbeat 之类的时间戳列，服务端无状态可存，因此采用
 * 「前端累加、随暂存上报增量」的做法——编辑器内判定活跃秒数（页面可见 + 有焦点 +
 * 距上次输入小于阈值）与挂起秒数，暂存请求体带上两个增量，服务端按
 * (submission_id, module_code) upsert 累加。阈值走参数 ability.idleMinutes（默认 10），
 * 由服务端下发，前端不得硬编码。
 *
 * 约束：
 * 1. (submission_id, module_code) 唯一（uk_tc_sub_module）；
 * 2. module_code 只记 P05产业图 / P06岗位图 / P09能力表 —— P07招生图与 P08就业图的数据
 *    来自模块 03 导入，不由专业填报，不产生本表行；
 * 3. 防刷：本表无 create_by 无法追责，靠服务端对单次增量与总量做 clamp。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报耗时埋点")
@TableName("eval_time_cost")
public class EvalTimeCost
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 模块 dict: eval_comp_code（P05产业图 P06岗位图 P09能力表） */
    @Schema(description = "模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表", example = "P05")
    private String moduleCode;

    /** 首次打开时间 */
    @Schema(description = "首次打开时间")
    private Date openAt;

    /** 首次暂存时间 */
    @Schema(description = "首次暂存时间")
    private Date firstSaveAt;

    /** 提交时间 */
    @Schema(description = "提交时间")
    private Date submitAt;

    /** 暂存次数（疑难度代理指标） */
    @Schema(description = "暂存次数（疑难度代理指标）", example = "0")
    private Integer saveCount;

    /** 净编辑时长（剔除挂起，BR-FILL-07） */
    @Schema(description = "净编辑时长（分钟，已剔除无操作挂起，BR-FILL-07）", example = "0")
    private Integer netMinutes;

    /** 挂起剔除时长 */
    @Schema(description = "被剔除的挂起时长（分钟）", example = "0")
    private Integer idleMinutes;

    /** 创建时间（库中无默认值，需显式赋值） */
    @Schema(description = "创建时间")
    private Date createTime;

    /** 更新时间（库中无默认值，需显式赋值） */
    @Schema(description = "更新时间")
    private Date updateTime;
}
