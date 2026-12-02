package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.query.SubmissionQuery;
import com.ruoyi.sztb.fill.domain.update.SubmissionCollegeReject;
import com.ruoyi.sztb.fill.domain.update.SubmissionUnlock;
import com.ruoyi.sztb.fill.domain.vo.FillCheckReportVo;
import com.ruoyi.sztb.fill.domain.vo.FillPackageVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionBatchVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionDetailVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionGenerateVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionLogVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionStatsVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionVo;

/**
 * 专业年度提报册子服务（模块 04）
 *
 * <p>册子是四图一表的容器与隔离单位，也是 A 线交给 B 线的唯一点。
 * 本服务管册子的生成、台账、详情、提交与三级流转（提交 / 学院初审 / 解锁）。
 *
 * <p><b>状态机</b>：
 * <pre>
 * draft ──submit──> college_audit ──collegePass──> locked ──(B线冻结)──> snapshot
 *   ↑                     │
 *   └──── unlock ──── rejected ──(编辑后) submit ──> college_audit
 * </pre>
 * submit 直落 college_audit 而非 submitted，理由见 {@code readWhitelist} 与 package-info。
 *
 * <p><b>本服务还是其他四个可编辑聚合的编辑守卫来源</b>：产业图/岗位图/三级映射/能力表
 * 的每个写方法都要先问一句 {@link #editableError(Long)}，非 null 就不许写。
 * 把守卫放这里而不是各服务各判一次，是为了让「什么状态可编辑」只有一处定义。
 *
 * @author ocy
 */
public interface ISubmissionService
{
    /**
     * 册子台账（含行级过滤）
     *
     * <p>专业负责人只看自己专业那一份、学院用户只看本院、教务处与校领导看全部。
     * 收窄规则见 {@code FillPermissionSupport}。
     *
     * @param query 查询条件
     * @return 分页册子列表
     */
    TableDataInfo<SubmissionVo> pageQuery(SubmissionQuery query);

    /**
     * 填报进度统计（驾驶舱 / 批次进度条）
     *
     * @param query 查询条件（批次、学院）
     * @return 总数 + 六状态分项 + 完成率
     */
    R<SubmissionStatsVo> stats(SubmissionQuery query);

    /**
     * 册子详情
     *
     * @param submissionId 册子ID
     * @return 册子基础信息
     */
    R<SubmissionVo> detail(Long submissionId);

    /**
     * 打开填报：一次返回册子 + 四图一表全部内容 + 进度 + 预检报告 + 运行时阈值
     *
     * <p>前端打开填报页只调这一个接口。顺便懒认领负责人（owner_user_id 为空且当前用户
     * 正是该专业的负责人时置为当前用户）。
     *
     * @param submissionId 册子ID
     * @return 填报详情
     */
    R<SubmissionDetailVo> openDetail(Long submissionId);

    /**
     * 取「我在指定批次的册子」，没有则按需生成一条草稿
     *
     * <p>这是专业负责人工作台的入口。设计成懒生成是为了不依赖教务处记得点批量生成——
     * 否则专业负责人打开页面只会看到空白。
     *
     * @param batchId 批次ID
     * @return 册子；当前用户既非该专业负责人、该专业也不在其学院范围内时返回失败
     */
    R<SubmissionVo> mySubmission(Long batchId);

    /**
     * 取「我能填的批次」列表 —— 专业负责人工作台的入口
     *
     * <p><b>为什么必须有这个接口</b>：{@link #mySubmission(Long)} 必须要 batchId，
     * 而专业负责人既没有批次列表权限（{@code sztb:batch:list}）、也没有驾驶舱权限
     * （{@code sztb:dashboard:query}），菜单里更没有批次页；册子台账 {@link #pageQuery} 虽有权限，
     * 但它返回的是册子而册子要打开工作台才懒生成，形成循环。缺这个接口，
     * 专业负责人就拿不到 batchId，填报链路整条走不通。
     *
     * <p>按当前登录账号绑定的专业（{@code sys_user_ext.major_id}）收窄，账号未绑定专业时返回失败。
     * 列出的是<b>进行中批次</b>（stage &lt;&gt; archived）；册子未生成的批次照常列出，
     * 只是 submissionId / submissionStatus 为空——前端据此引导用户进入填报。
     *
     * <p><b>参评范围（eval_batch_major.in_scope_flag）暂未参与过滤</b>：该项存量数据为空，
     * 现在加上会把所有批次滤光、本接口返回空列表。等参评范围的口径定下来后，
     * 在此处补 in_scope_flag='1' 的存在性判断即可，位置见实现里的标记。
     *
     * @return 可填报批次列表（按批次ID倒序）；账号未绑定专业时返回失败
     */
    R<List<SubmissionBatchVo>> myBatches();

    /**
     * 全量预检（不落库）
     *
     * @param submissionId 册子ID
     * @return 校验报告（硬校验 + 软提醒）
     */
    R<FillCheckReportVo> check(Long submissionId);

    /**
     * 按批次参评范围批量生成册子（T04-1）
     *
     * <p><b>幂等</b>：已存在 (batch_id, major_id) 的跳过，重复调用不产生重复册子。
     * 输入是 {@code eval_batch_major} 中在本批次范围内（in_scope_flag='1'）的专业。
     *
     * @param batchId 批次ID
     * @return 本次新增数、跳过数、当前总数
     */
    R<SubmissionGenerateVo> generate(Long batchId);

    /**
     * 提交册子（T04-6，提交即锁）
     *
     * <p>先跑全量硬校验，不过即拒（且拒在写库之前）；过了才落
     * {@code college_audit} 并写流转留痕。
     *
     * @param submissionId 册子ID
     * @return 软提醒列表（硬校验失败时返回失败响应）
     */
    R<FillCheckReportVo> submit(Long submissionId);

    /**
     * 学院初审通过：college_audit → locked
     *
     * <p>locked 是 B 线冻结快照的前置条件，不通过学院初审就没人能动快照。
     *
     * @param submissionId 册子ID
     * @return 操作结果
     */
    R<?> collegePass(Long submissionId);

    /**
     * 学院初审驳回：college_audit → rejected（理由必填，BR-FILL-05）
     *
     * @param reject 驳回入参
     * @return 操作结果
     */
    R<?> collegeReject(SubmissionCollegeReject reject);

    /**
     * 解锁册子：locked / rejected → draft（教务处动作，敏感，理由必填）
     *
     * @param unlock 解锁入参
     * @return 操作结果
     */
    R<?> unlock(SubmissionUnlock unlock);

    /**
     * 流转留痕
     *
     * @param submissionId 册子ID
     * @return 按操作时间升序的日志
     */
    R<List<SubmissionLogVo>> logs(Long submissionId);

    /**
     * 打包四图一表（供 B 线冻结快照取用）
     *
     * <p>A 线不去改 B 线的 {@code freeze}——快照 payload 参与 SHA-256 存证，
     * 改动后旧快照 hash 不可比，必须两边一起决定是否重算。这里只提供数据出口。
     *
     * @param submissionId 册子ID
     * @return 6 张 fill_* 表的整包内容
     */
    R<FillPackageVo> pack(Long submissionId);

    /**
     * 可见性守卫：当前用户能不能看这份册子
     *
     * <p>行级权限（专业负责人只看自己专业、学院用户只看本院、教务处与校领导看全部）
     * 只加在册子台账上是不够的——各子资源接口都是按 ID 直取，改一下 URL 里的 ID
     * 就能读到别的专业的册子。凡是按 ID 取册子数据的接口都要先过这里。
     *
     * @param submissionId 册子ID
     * @return 不可见时返回中文原因，可见返回 null
     */
    String visibleError(Long submissionId);

    /**
     * 编辑守卫：册子当前是否允许改动填报内容
     *
     * <p>三道判断合一，顺序即优先级：
     * <ol>
     *   <li><b>有没有权限碰它</b>（见 {@link #visibleError}）——必须最先，否则会把
     *       「这不是你的册子」泄露成「你的册子已锁定」；</li>
     *   <li><b>批次阶段过没过评审期</b>——阶段序位 >= reviewing 一律拒写。
     *       边界画在评审期而非快照定格，理由见
     *       {@code SubmissionServiceImpl#stageEditableError}；</li>
     *   <li><b>状态允不允许改</b>——只有 draft 与 rejected 可编辑，其余
     *       （college_audit 审核中、locked 已锁定、snapshot 已快照）一律只读，
     *       要改必须先走退回或解锁。</li>
     * </ol>
     *
     * <p>三道判断合成一个入口，是因为各子资源（产业图/岗位图/三级映射/能力表）
     * 的写方法开头都要问同一句话，而 {@code openDetail} 的可编辑标记也要用它。
     * 若让调用方各自组合调用，迟早有人只写其中一半——那正是本方法存在的意义：
     * <b>它是「能不能写」的唯一事实源，读写两侧共用</b>。
     *
     * @param submissionId 册子ID
     * @return 不允许时的中文原因，允许返回 null
     */
    String editableError(Long submissionId);

    /**
     * 取册子并要求其存在（各子聚合服务共用）
     *
     * @param submissionId 册子ID
     * @return 册子，不存在返回 null
     */
    EvalSubmission selectExisting(Long submissionId);
}
