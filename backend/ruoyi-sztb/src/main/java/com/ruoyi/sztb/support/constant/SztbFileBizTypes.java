package com.ruoyi.sztb.support.constant;

import java.util.Set;

/**
 * 附件业务类型常量（对应字典 {@code eval_file_biz_type} 的字典值）
 *
 * <p>附件表 {@code biz_file} 用 {@code biz_type + biz_id} 多态引用业务对象，
 * 9 类业务共用一张表。代码里不要直接写这些字符串，一律引用本类常量。
 *
 * <p><b>为什么要区分「册子类」</b>：{@code biz_id} 的含义随 {@code biz_type} 变化 ——
 * 只有 {@link #SUBMISSION_BOUND_TYPES} 里的类型，{@code biz_id} 才指向
 * A 线的提报册 {@code eval_submission.submission_id}；其余类型的 {@code biz_id}
 * 指向别的业务对象。附件禁删校验只对册子类生效。
 *
 * @author yly
 */
public class SztbFileBizTypes
{
    /** 产业证据 */
    public static final String INDUSTRY_EVIDENCE = "industry_evidence";

    /** 岗位佐证 */
    public static final String POST_EVIDENCE = "post_evidence";

    /** 能力表佐证 */
    public static final String ABILITY_EVIDENCE = "ability_evidence";

    /** 产业图佐证 */
    public static final String INDUSTRY_MAP_EVIDENCE = "industry_map_evidence";

    /** 异议附件（{@code biz_id} 指向异议单，非提报册） */
    public static final String OBJECTION = "objection";

    /** 导入源文件（{@code biz_id} 指向导入批次，非提报册） */
    public static final String IMPORT_SRC = "import_src";

    /** 任务佐证（{@code biz_id} 指向决策单行动任务，非提报册） */
    public static final String DECISION_EVIDENCE = "decision_evidence";

    /** 清单导出（{@code biz_id} 指向三清单，非提报册） */
    public static final String LIST_EXPORT = "list_export";

    /** 工单佐证（{@code biz_id} 指向脏数据工单，非提报册） */
    public static final String TICKET_EVIDENCE = "ticket_evidence";

    /**
     * 「biz_id 指向提报册」的业务类型集合
     *
     * <p>四图一表的佐证材料挂在提报册上（册子随学年快照定格）；
     * 其余类型挂在各自的业务对象上，不受快照约束。
     */
    public static final Set<String> SUBMISSION_BOUND_TYPES = Set.of(
            INDUSTRY_EVIDENCE, POST_EVIDENCE, ABILITY_EVIDENCE, INDUSTRY_MAP_EVIDENCE);

    private SztbFileBizTypes()
    {
    }
}
