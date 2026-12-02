package com.ruoyi.sztb.fill.constant;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import com.ruoyi.common.utils.StringUtils;

/**
 * 册子状态与状态机判定（模块 04）
 *
 * <p>抽成<b>不依赖任何 Bean 的静态工具</b>有两个原因：
 * <ol>
 *   <li><b>打断循环依赖</b>：{@code SubmissionServiceImpl} 提交后要结算耗时（调
 *       {@code ITimeCostService}），而耗时服务又需要判断「这个册子还让不让写」。
 *       若两边都靠 {@code ISubmissionService} 互相注入就成环了，Spring Boot 2.6+
 *       默认禁止循环引用，启动会直接失败。</li>
 *   <li><b>单一事实源</b>：「哪些状态可编辑」这个规则原本散在提交、退回、解锁、
 *       耗时上报四处，改一次要翻四个文件。现在只此一份。</li>
 * </ol>
 *
 * <p>取值来自字典 {@code eval_submission_status}，与共享库一致。
 *
 * @author ocy
 */
public final class FillSubmissionStatus
{
    /** 草稿 */
    public static final String DRAFT = "draft";

    /**
     * 已提交
     *
     * <p><b>本模块永不写入这个值</b>：字典 {@code eval_submission_action} 的 7 个动作里
     * 没有「开始审核」，{@code submit} 只能直落 {@code college_audit}。
     * 保留它是因为读取白名单要认——briefing 遗留数据与 B 线 javadoc 都把它归入
     * 「尚未通过院审」，判锁定时必须一起拒掉。
     */
    public static final String SUBMITTED = "submitted";

    /** 学院审核中（提交后的落点，BR-FILL-05「提交后进入学院审核中」） */
    public static final String COLLEGE_AUDIT = "college_audit";

    /** 已驳回（学院退回，可改后重提） */
    public static final String REJECTED = "rejected";

    /** 已锁定（学院初审通过，是 B 线冻结快照的前置条件） */
    public static final String LOCKED = "locked";

    /** 已快照（由 B 线冻结时写入，A 线只读） */
    public static final String SNAPSHOT = "snapshot";

    /** 可编辑填报内容的状态：只有草稿与被驳回两种 */
    private static final Set<String> EDITABLE = new HashSet<>(Arrays.asList(DRAFT, REJECTED));

    /** 可提交的状态：与可编辑一致（提交后即锁） */
    private static final Set<String> SUBMITTABLE = new HashSet<>(Arrays.asList(DRAFT, REJECTED));

    private FillSubmissionStatus()
    {
    }

    /**
     * 该状态是否允许改动填报内容
     *
     * @param status 册子状态
     * @return 可编辑返回 true；状态为空按不可编辑处理（fail-closed）
     */
    public static boolean editable(String status)
    {
        return status != null && EDITABLE.contains(status);
    }

    /**
     * 该状态是否允许提交
     *
     * @param status 册子状态
     * @return 可提交返回 true
     */
    public static boolean submittable(String status)
    {
        return status != null && SUBMITTABLE.contains(status);
    }

    /**
     * 编辑守卫：不允许编辑时返回可直接展示的中文原因
     *
     * @param status 册子状态
     * @return 不允许时返回原因，允许返回 null
     */
    public static String editableError(String status)
    {
        if (editable(status))
        {
            return null;
        }
        return StringUtils.format("册子已提交（当前状态：{}），填报内容已锁定；如需修改请联系学院退回或教务处解锁",
                status);
    }
}
