package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入差异报告摘要（模块 03 / T03-1、BR-DQ-02）
 *
 * 四步流程第 3 步「差异确认」给教务处看的东西：这一批到底进了多少、拦了多少、
 * 分别踩了哪条规则。服务端序列化成 JSON 字符串落 imp_batch.diff_json，
 * 明细行在 imp_error_row。需求 3.10.3 的验收标准要求「差异报告列明」，就是它。
 *
 * 计数与 imp_batch 的 total_rows / ok_rows / fail_rows 三列保持一致 ——
 * 三列是给列表页和 SQL 统计用的（能走索引、能聚合），本对象是给人看的，
 * 两者刻意冗余，不要为了「不重复」把三列去掉。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入差异报告摘要")
public class ImpDiffReportVo {

    /** 总行数（不含表头） */
    @Schema(description = "总行数（不含表头）", example = "120")
    private Integer totalRows;

    /** 通过行数 */
    @Schema(description = "通过行数", example = "115")
    private Integer okRows;

    /** 失败行数 */
    @Schema(description = "失败行数", example = "5")
    private Integer failRows;

    /** 命中规则分布：rule_code → 命中行数 */
    @Schema(description = "命中规则分布：rule_code（eval_dq_rule 取值）→ 命中行数；无失败行时为空 Map")
    private Map<String, Integer> ruleHitCount = new LinkedHashMap<>();

    /** 涉及专业数 */
    @Schema(description = "本批通过行涉及的参评专业数", example = "8")
    private Integer distinctMajorCount;

    /** 涉及指标数 */
    @Schema(description = "本批通过行涉及的指标数", example = "8")
    private Integer distinctIndicatorCount;

    /**
     * 样例错误（前若干条错误说明）
     *
     * 列表页不点进明细就能看到「大致错在哪」。条数由服务端截断，
     * 全量明细一律去 imp_error_row 查。
     */
    @Schema(description = "样例错误（服务端截断的前若干条错误说明，全量明细见 imp_error_row）")
    private List<String> sampleErrors;

    /**
     * 环比突变提醒条数（BR-DQ-02 六类之六）
     *
     * **与 failRows 无关**：命中的行照常入库，不算失败。它只回答
     * 「这批数据里有几处比上一期变动超过阈值，请人工复核」。
     */
    @Schema(description = "环比突变提醒条数（超阈值的总条数，可能大于 mutationWarnings 的长度——明细按 LIMIT 截断）；无提醒为 0", example = "2")
    private Integer mutationWarnCount = 0;

    /**
     * 环比突变提醒明细（服务端截断，上限见服务层 MUTATION_WARN_LIMIT）
     *
     * 初始化成空列表而不是留 null：老批次（本轮之前入库的）diff_json 里没有这个字段，
     * 反序列化回来就是 null，前端不必为此判空。
     */
    @Schema(description = "环比突变提醒明细（软提醒，不影响入库；服务端截断）")
    private List<ImpMutationWarnVo> mutationWarnings = new ArrayList<>();
}
