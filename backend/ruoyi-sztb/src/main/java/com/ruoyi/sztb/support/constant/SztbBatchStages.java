package com.ruoyi.sztb.support.constant;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 批次阶段常量与序位判定（模块 02）
 *
 * 七阶段只能顺推，不能跳级、不能回退；回退（逆向迁移）需教务处二级审批并留痕。
 * 阶段取值同时是字典 eval_batch_stage 的 dict_value，三处必须一致：
 * 数据库种子、本类常量、前端传参。
 *
 * 序位判定放在 support 层，是因为下游模块也要用：05 评审的「专家端入口总闸」
 * （仅 stage=reviewing 且在评审窗口内才开）需要判断阶段，
 * 07 输出需要在 list_lock 阶段生成清单。
 *
 * @author ocy
 */
public class SztbBatchStages
{
    /** 筹备（批次出生阶段，建学年、专业档案、产业链、企业库、量表、参数） */
    public static final String PREPARE = "prepare";

    /** 填报期（教务处导数据 ‖ 专业填四图一表） */
    public static final String FILLING = "filling";

    /** 快照定格（到日子把册子拍照存档，之后谁都不能改） */
    public static final String SNAPSHOT = "snapshot";

    /** 评审期（专家按五维打分） */
    public static final String REVIEWING = "reviewing";

    /** 审定（规则分 → 判定树 → 教务处审定） */
    public static final String VERDICT = "verdict";

    /** 清单锁定（出三张清单，锁定后不可改） */
    public static final String LIST_LOCK = "list_lock";

    /** 归档（决策单派发、任务跟踪、跨学年结转） */
    public static final String ARCHIVED = "archived";

    /**
     * 合法阶段序列，下标即序位。
     *
     * 用 List 而非数组，配合 {@link #ordinal(String)} 做序位判定；
     * 不可变，防止调用方误改。
     */
    public static final List<String> STAGE_ORDER = Collections.unmodifiableList(
            Arrays.asList(PREPARE, FILLING, SNAPSHOT, REVIEWING, VERDICT, LIST_LOCK, ARCHIVED));

    /**
     * 取阶段序位
     *
     * @param stage 阶段值
     * @return 序位（0 起）；阶段为空或不在 {@link #STAGE_ORDER} 中时返回 -1
     */
    public static int ordinal(String stage)
    {
        return stage == null ? -1 : STAGE_ORDER.indexOf(stage);
    }

    /**
     * 判断阶段值是否合法
     *
     * @param stage 阶段值
     * @return true 合法
     */
    public static boolean isValid(String stage)
    {
        return ordinal(stage) >= 0;
    }

    /**
     * 判断某阶段是否已到达或越过目标阶段（含相等）
     *
     * <p>与 {@link #isForward} 的区别：本方法是「区间判定」而非「迁移方向判定」，
     * 供下游做「批次是否已进评审期及以后」这类**单点比较**用，不涉及迁移合法性。
     * 典型用法：填报写路径的编辑守卫 —— {@code isAtOrAfter(stage, REVIEWING)}
     * 为真即一律拒写（见 {@code SubmissionServiceImpl#editableError}）。
     *
     * @param stage  被判定的阶段
     * @param target 目标阶段（比较下界）
     * @return 双方取值合法且 stage 序位 >= target 序位时 true；任一取值非法返回 false
     */
    public static boolean isAtOrAfter(String stage, String target)
    {
        int current = ordinal(stage);
        int bound = ordinal(target);
        return current >= 0 && bound >= 0 && current >= bound;
    }

    /**
     * 判断是否为顺向迁移（目标阶段序位大于原阶段）
     *
     * 注意：本方法只回答「方向」，不回答「跨度」是否合法。
     * 顺向迁移要求恰好前进一个阶段（不能跳级），调用方需自行比对序位差。
     *
     * @param fromStage 原阶段
     * @param toStage 目标阶段
     * @return true 顺向（含跨级），false 逆向或阶段非法
     */
    public static boolean isForward(String fromStage, String toStage)
    {
        int from = ordinal(fromStage);
        int to = ordinal(toStage);
        return from >= 0 && to >= 0 && to > from;
    }

    /**
     * 取下一阶段（用于顺向迁移的跨度校验）
     *
     * @param stage 当前阶段
     * @return 下一阶段；当前已是归档阶段或阶段非法时返回 null
     */
    public static String next(String stage)
    {
        int current = ordinal(stage);
        if (current < 0 || current >= STAGE_ORDER.size() - 1)
        {
            return null;
        }
        return STAGE_ORDER.get(current + 1);
    }

    private SztbBatchStages()
    {
    }
}
