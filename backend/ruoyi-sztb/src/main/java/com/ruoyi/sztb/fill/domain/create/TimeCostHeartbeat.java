package com.ruoyi.sztb.fill.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 填报耗时心跳参数（模块 04 / T04-7）
 *
 * 随暂存请求上报的两个<b>增量</b>（不是累计值）。eval_time_cost 表里没有 last_heartbeat
 * 之类的时间戳列，服务端无状态可存，所以口径是「前端累加、增量上报、服务端 upsert 累加」：
 * 编辑器内判定活跃秒数与挂起秒数，按 (submissionId, moduleCode) 累加到 eval_time_cost。
 * <p>
 * 阈值走参数 ability.idleMinutes（默认 10），由服务端下发，前端不得硬编码；
 * 本表无 create_by 无法追责，防刷靠服务层对单次增量与总量做 clamp。
 * <p>
 * 本表 moduleCode 只记 P05产业图 / P06岗位图 / P09能力表 ——
 * P07招生图与 P08就业图的数据来自模块 03 导入，不由专业填报，不产生本表行。
 *
 * @author ocy
 */
@Data
@Schema(description = "填报耗时心跳参数")
public class TimeCostHeartbeat
{
    /** 册子ID */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 模块 dict: eval_comp_code */
    @NotBlank(message = "模块编码不能为空")
    @Size(max = 24, message = "模块编码长度不能超过 24 个字符")
    @Schema(description = "模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表", example = "P05")
    private String moduleCode;

    /** 本次上报的净编辑增量（秒） */
    @Schema(description = "本次上报的净编辑增量（秒，非累计值；服务端按模块累加）", example = "120")
    private Integer elapsedSeconds;

    /** 本次上报的挂起增量（秒） */
    @Schema(description = "本次上报的挂起增量（秒，非累计值；服务端按模块累加后剔除）", example = "15")
    private Integer idleSeconds;
}
