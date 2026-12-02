package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 异议指标下拉选项（模块 03 发起异议）
 *
 * 发起「口径异议」时「指标编码」字段的下拉数据源。与同页批次/专业/提报册一样
 * 读系统数据，替代原先手填编码（手填既易错、又会被后端「指标不存在」拦下，
 * 旧 placeholder 示例 ENROLL_SCORE 的格式本身也是错的）。
 *
 * 1.0 为全量分组：一次返回 dim_indicator 全部未删除指标，按归属图分组
 * （招生图 P07 / 就业图 P08 置顶，异议主要针对导入数据），前端用 el-option-group 渲染。
 * 不做「按批次+专业只列实际导入过的指标」联动 —— 那是第二步，接口签名不变，
 * 只在服务层按 batchId/majorId 收窄即可。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "异议指标下拉选项")
public class DqObjectionIndicatorOptionVo
{
    /** 指标编码（提交给 indicatorCode 的 value） */
    @Schema(description = "指标编码（提交给 indicatorCode 的 value）", example = "enroll.completeRate")
    private String indicatorCode;

    /** 指标名称（下拉展示的 label） */
    @Schema(description = "指标名称（下拉展示的 label）", example = "报到率")
    private String indicatorName;

    /** 分组名（el-option-group 的 label，中文） */
    @Schema(description = "分组名（el-option-group 的 label，中文）", example = "招生图")
    private String groupName;
}
