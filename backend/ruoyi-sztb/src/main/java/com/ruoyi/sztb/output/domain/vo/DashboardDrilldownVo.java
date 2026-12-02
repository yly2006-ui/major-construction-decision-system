package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AllArgsConstructor;

/**
 * 决策驾驶舱 · 下钻明细（模块 07 · T07-10 · 2026-10-25 新增）
 *
 * <p><b>为什么要有这个接口</b>：甲方反馈「驾驶舱各模块点击后无反应、无法进一步查看明细」。
 * 驾驶舱原有的 4 个接口全是聚合查询，一行明细都不返回；而现有各业务列表页是按
 * <b>批次（batchId）</b> 过滤的，驾驶舱却是按 <b>学年（yearId）</b> 聚合的 ——
 * 自 2026-10-25 放开「同学年多批次并行」后两者不再等价，前端拿 yearId 去查批次列表
 * 会出现「卡片写 11、点进去 8 行」的对不上账。故下钻明细必须由驾驶舱自己出，
 * 且与卡片统计<b>同源同口径</b>（同一张表、同一套 WHERE）。
 *
 * <p><b>列定义随数据一起下发</b>：{@link #columns} 给出本模块的列头（key / 中文名 / 是否数值），
 * 前端用同一套通用表格组件即可渲染任意 module，不必为 10 个下钻点各写一个页面。
 *
 * <p><b>total 恒等于 rows.size()</b>：本接口不分页（学年过滤后单模块最多数千行），
 * {@code total} 与卡片数字同源，可直接用于「卡片数字 = 明细行数」的自校验。
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·下钻明细")
@Getter
@Setter
@NoArgsConstructor
public class DashboardDrilldownVo
{
    @Schema(description = "下钻模块标识，见 DashboardDrilldownMetaVo 的 module")
    private String module;

    @Schema(description = "模块中文名（生成 Excel 文件名与页签标题用）")
    private String title;

    @Schema(description = "明细行数（= rows.size()，与驾驶舱卡片数字同源同口径）")
    private Integer total;

    @Schema(description = "列定义，前端据此渲染表头与单元格类型")
    private List<Column> columns = new ArrayList<Column>();

    @Schema(description = "明细行。key 为列定义里的 key，值为可空；日期为 ISO 字符串或 Date，由 Jackson 统一序列化")
    private List<java.util.Map<String, Object>> rows = new ArrayList<java.util.Map<String, Object>>();

    /**
     * 列定义
     *
     * <p>{@code numeric=true} 表示该列是数字/比率，前端右对齐；{@code width} 是建议列宽（字符数），
     * 导出 Excel 时直接按它设列宽。
     */
    @Schema(description = "下钻明细列定义")
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Column
    {
        @Schema(description = "列标识，与 rows 里 Map 的 key 一致")
        private String key;

        @Schema(description = "列中文名")
        private String label;

        @Schema(description = "是否数值列（前端右对齐、导出按数字格式）")
        private Boolean numeric;

        @Schema(description = "建议列宽（字符数）")
        private Integer width;

        @Schema(description = "字典类型（可空）。非空表示该列存的是字典编码，前端用 DictTag 翻译、"
                + "后端导出时用 DictUtils 翻成中文；空表示原样显示")
        private String dictType;

        /** 文本列 */
        public static Column text(String key, String label, int width)
        {
            return new Column(key, label, Boolean.FALSE, width, null);
        }

        /** 数值列 */
        public static Column number(String key, String label, int width)
        {
            return new Column(key, label, Boolean.TRUE, width, null);
        }

        /** 字典列：值是字典编码，展示时按 dictType 翻中文 */
        public static Column dict(String key, String label, int width, String dictType)
        {
            return new Column(key, label, Boolean.FALSE, width, dictType);
        }

        /** 布尔列（存 1/0，展示为是/否） */
        public static Column flag(String key, String label, int width)
        {
            return new Column(key, label, Boolean.FALSE, width, "__flag__");
        }
    }
}
