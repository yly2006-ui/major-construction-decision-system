package com.ruoyi.sztb.output.controller;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.output.service.IDecisionTaskService;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.entity.DecisionTaskLog;
import com.ruoyi.sztb.output.domain.dto.DecisionTaskQueryDto;
import com.ruoyi.sztb.output.domain.dto.DecisionTaskBo;
import com.ruoyi.sztb.output.domain.dto.DecisionTaskLogBo;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskOwnerOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskVo;
import com.ruoyi.sztb.output.convert.DecisionTaskConvert;
/**
 * 行动任务台账（模块 07 输出与决策执行）
 *
 * <p>任务进度由专业主任自填、自己勾完成：后端只校验进度取值范围与状态字典合法性，
 * 不校验「是否真完成」，也不按进度自动推导状态。每次新增 / 更新进度各留一条变更留痕，
 * 供院系与教务处事后追溯。
 *
 * @author yly
 */
@Tag(name = "行动任务台账", description = "决策单下的行动任务：责任主体、截止日、进度、佐证；1.0 只记录进度，不强制校验完成")
@RestController
@RequestMapping("/sztb/output/task")
public class DecisionTaskController extends BaseController
{
    @Autowired
    private DecisionTaskConvert decisionTaskConvert;

    @Autowired
    private IDecisionTaskService decisionTaskService;

    /**
     * 查询行动任务列表
     *
     * @return 结果
     */
    // 角色：教务处/学院管理员/专业负责人 —— sztb:task:list；超管直通
    // 行级：收窄 —— 学院管理员＝本院任务，专业负责人＝本专业或责任人是自己的任务，
    //       教务处/校领导/超管不受限（TaskPermissionSupport，2026-10-12 补）
    @Operation(summary = "查询任务列表", description = "按决策单 / 专业 / 学院 / 责任主体 / 任务状态筛选行动任务；"
            + "响应带 majorName / collegeName / ownerName 展示名。"
            + "**状态筛选取字典 eval_task_status**：`overdue` 逾期是**派生值**（库里没有这一列存它），"
            + "后端按「过截止日且未完成」现算，与驾驶舱逾期口径一致；其余值按列等值查。"
            + "**结果已按登录人身份收窄**：学院管理员只看本院、专业负责人只看本专业，"
            + "教务处 / 校领导 / 超管才看得到全校")
    @PreAuthorize("@ss.hasPermi('sztb:task:list')")
    @GetMapping("/list")
    public R<PageResult<DecisionTaskVo>> list(DecisionTaskQueryDto query)
    {
        DecisionTask condition = decisionTaskConvert.toQueryEntity(query);
        startPage();
        List<DecisionTask> list = decisionTaskService.selectList(condition);
        List<DecisionTaskVo> rows = decisionTaskConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        decisionTaskService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 按任务ID查询
     *
     * @return 结果
     */
    // 角色：教务处/学院管理员/专业负责人 —— sztb:task:query；超管直通
    // 行级：收窄 —— 按 ID 直取后复核归属，改 URL 里的 taskId 也看不到别学院/别专业的任务
    @Operation(summary = "查询任务详情", description = "按 taskId 查一条，含任务内容、责任主体与责任人、"
            + "截止日、进度百分比、佐证附件与逾期升级层级。"
            + "**按登录人身份复核归属**：不在自己可见范围内的任务返回业务错误，不是静默返回空")
    @PreAuthorize("@ss.hasPermi('sztb:task:query')")
    @GetMapping("/{taskId}")
    public R<DecisionTaskVo> getInfo(@Parameter(description = "taskId") @PathVariable Long taskId)
    {
        // 内含行级复核：查不到、或不在当前登录人可见范围内，都抛业务异常
        DecisionTask task = decisionTaskService.selectVisibleById(taskId);
        DecisionTaskVo vo = decisionTaskConvert.toVo(task);
        decisionTaskService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 责任人用户下拉选项
     *
     * @param ownerType 责任主体（major 专业 / college 学院）
     * @param majorId 专业ID（ownerType=major 时必传）
     * @param collegeId 学院ID（ownerType=college 时必传）
     * @return 结果
     */
    @Operation(summary = "责任人用户下拉选项", description = "给「新增行动任务」表单的责任人用户ID选择器用。"
            + "**候选按责任主体分层，不是全校账号平铺**：ownerType=major 出该专业绑定的专业负责人账号"
            + "（需传 majorId）；ownerType=college 出该学院的院长账号（需传 collegeId）。"
            + "实际用法是先选决策单、再选责任主体 —— 专业 / 学院从所选决策单带出，不必让用户另选。"
            + "**缺定位ID会直接报业务错**而不是下发全量账号名单；候选为空是正常结果"
            + "（该专业/学院还没绑账号），此时责任人留空即可，后端不校验该字段。"
            + "响应带 userName 登录名与 status：昵称会重名，登录名是唯一能区分的字段；"
            + "status=1 的停用账号仍会出现，前端按需置灰。"
            + "路径 /options/owner 段数为 2，与 /{taskId}/logs 的第二段（logs）不同字面量，不会互相抢匹配")
    @PreAuthorize("@ss.hasPermi('sztb:task:add')")
    @GetMapping("/options/owner")
    public R<List<DecisionTaskOwnerOptionVo>> ownerOptions(
            @Parameter(description = "责任主体，字典 eval_decision_owner_type 的 major / college；"
                    + "教务处是下发方，不作为责任人候选")
            @RequestParam("ownerType") String ownerType,
            @Parameter(description = "专业ID（ownerType=major 时必传）")
            @RequestParam(value = "majorId", required = false) Long majorId,
            @Parameter(description = "学院ID（ownerType=college 时必传）")
            @RequestParam(value = "collegeId", required = false) Long collegeId)
    {
        return R.ok(decisionTaskService.ownerOptions(ownerType, majorId, collegeId));
    }

    /**
     * 新增决策单行动任务
     *
     * <p>入参只需 {@code orderId} 与 {@code title}：任务编码留空自动生成，
     * 专业 / 学院 / 学年从决策单冗余带出。
     *
     * @param bo 新增入参
     * @return 结果
     */
    @Operation(summary = "新增行动任务", description = "入参只需 orderId（挂哪张决策单）与 title：任务编码留空自动生成，"
            + "专业 / 学院 / 学年从决策单冗余带出。进度由专业主任后续自填，后端不校验「是否真完成」")
    @PreAuthorize("@ss.hasPermi('sztb:task:add')")
    @Log(title = "行动任务台账", businessType = BusinessType.INSERT)
    @PostMapping("")
    public R<DecisionTaskVo> add(@RequestBody @Valid DecisionTaskBo bo)
    {
        DecisionTask e = decisionTaskConvert.toEntity(bo);
        decisionTaskService.insertTask(e);
        DecisionTaskVo vo = decisionTaskConvert.toVo(decisionTaskService.selectById(e.getTaskId()));
        decisionTaskService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 更新进度 / 佐证附件 / 完成状态 / 复盘正文
     *
     * <p>四个入参均可选，但至少要传一项；{@code taskStatus} 传 {@code done} 表示本人勾选完成。
     * {@code note} 是复盘正文（今天干了啥、签了几个企业），只写入留痕、不落任务主表。
     * 不做乐观锁版本号比对，改用「原进度 + 原状态」条件更新做并发幂等。
     *
     * @param taskId 任务ID
     * @param progress 进度百分比 0-100
     * @param evidenceFileId 佐证附件ID
     * @param taskStatus 任务状态，字典 eval_task_status
     * @param note 复盘正文（只追加到留痕）
     * @return 结果
     */
    // 行级：收窄 —— 责任人只能改自己可见范围内的任务（学院管理员＝本院、专业负责人＝本专业或本人名下）
    @Operation(summary = "更新任务进度", description = "progress / evidenceFileId / taskStatus / note 四个入参至少传一项；"
            + "taskStatus 传 done 表示责任人自己勾选完成（**状态跃迁到完成**时记完成时间，已完成后的重复提交不刷新）；"
            + "传 closed 归档 / cancelled 取消属**收尾**，完成时间**保留**；"
            + "只有回退到 pending / in_progress 等未完成态才清空完成时间。"
            + "note 是复盘正文（今天干了啥、签了几个企业），"
            + "只写留痕不改任务主表。并发用「原进度 + 原状态」条件更新保证幂等，"
            + "不做乐观锁版本号比对。1.0 只记录进度，不校验任务是否真的完成")
    @PreAuthorize("@ss.hasPermi('sztb:task:progress')")
    @Log(title = "行动任务台账", businessType = BusinessType.UPDATE)
    @PutMapping("/{taskId}/progress")
    public R<Void> progress(@Parameter(description = "taskId") @PathVariable Long taskId,
            @Parameter(description = "progress") @RequestParam(required = false) Integer progress,
            @Parameter(description = "evidenceFileId") @RequestParam(required = false) Long evidenceFileId,
            @Parameter(description = "taskStatus，传 done 表示本人勾选完成") @RequestParam(required = false) String taskStatus,
            @Parameter(description = "复盘正文：今天干了啥、签了几个企业，只写留痕") @RequestParam(required = false) String note)
    {
        decisionTaskService.updateProgress(taskId, progress, evidenceFileId, taskStatus, note);
        return R.ok(null, "更新成功");
    }

    /**
     * 新增一条进度/复盘留痕（只追加，不修改历史）
     *
     * <p>会议口径（2026-09-12）：复盘记录就是「他可以去新增，填报今天签了多少个企业、
     * 进度、佐证材料」。动作取字典 eval_task_action（progress / review / confirm / finish）。
     *
     * @param taskId 任务ID
     * @param bo 留痕入参
     * @return 结果
     */
    // 行级：收窄 —— 与进度更新同一口径，只能给可见范围内的任务补留痕
    @Operation(summary = "新增任务进度/复盘留痕", description = "只追加、不修改历史：每次「今天干了啥、签了几个企业、"
            + "进度到哪、佐证在哪」都写一条留痕，供复盘与追溯。动作取字典 eval_task_action"
            + "（progress 进度更新 / review 复盘 / confirm 专业确认 / finish 完成）。"
            + "会议口径：进度与佐证由专业主任自填，不做自动完成度计算")
    @PreAuthorize("@ss.hasPermi('sztb:task:progress')")
    @Log(title = "行动任务台账", businessType = BusinessType.INSERT)
    @PostMapping("/{taskId}/log")
    public R<Void> addLog(@Parameter(description = "taskId") @PathVariable Long taskId,
            @RequestBody @Valid DecisionTaskLogBo bo)
    {
        decisionTaskService.addTaskLog(taskId, bo.getAction(), bo.getContent(), bo.getEvidenceFileId());
        return R.ok(null, "留痕已记录");
    }

    /**
     * 查询任务的留痕列表
     *
     * @param taskId 任务ID
     * @return 结果
     */
    // 行级：收窄 —— 按 taskId 直取后先复核归属，读不到别学院 / 别专业任务的复盘留痕
    @Operation(summary = "查询任务留痕列表", description = "按操作时间倒序返回该任务的全部留痕"
            + "（新增 / 进度更新 / 复盘 / 佐证 / 完成），只追加不修改，供复盘与追溯。"
            + "**按登录人身份复核归属**，不在可见范围内的任务返回业务错误")
    @PreAuthorize("@ss.hasPermi('sztb:task:query')")
    @GetMapping("/{taskId}/logs")
    public R<List<DecisionTaskLog>> logs(@Parameter(description = "taskId") @PathVariable Long taskId)
    {
        return R.ok(decisionTaskService.selectLogs(taskId));
    }

    /**
     * 任务甘特图数据（轻量展示层）
     *
     * <p>会议口径（2026-09-12）：任务甘特就是「按截止日期排的时间条」——
     * 条起点 = 任务创建时间，条终点 = 截止时间，填充比例 = 进度。
     * 不做依赖编排 / 关键路径 / 资源平衡。
     *
     * @param orderId 决策单ID
     * @return 结果
     */
    // 行级：收窄 —— 与列表同一套口径；换个 orderId 也拉不到别学院决策单下的任务
    @Operation(summary = "任务甘特图数据", description = "按决策单返回时间条数据：title（条上的文案）、ownerType（责任主体）、"
            + "createTime（条起点 = 任务创建时间）、dueAt（条终点 = 截止时间）、progress（填充比例）、taskStatus。"
            + "已定截止日的排前、未定的沉底。只做展示层，不做依赖编排 / 关键路径 / 资源平衡")
    @PreAuthorize("@ss.hasPermi('sztb:task:list')")
    @GetMapping("/gantt")
    public R<List<DecisionTaskVo>> gantt(@Parameter(description = "决策单ID", required = true)
    @RequestParam Long orderId)
    {
        List<DecisionTask> list = decisionTaskService.ganttByOrder(orderId);
        List<DecisionTaskVo> rows = decisionTaskConvert.toVoList(list);
        decisionTaskService.fillDisplayNames(rows);
        return R.ok(rows);
    }
}