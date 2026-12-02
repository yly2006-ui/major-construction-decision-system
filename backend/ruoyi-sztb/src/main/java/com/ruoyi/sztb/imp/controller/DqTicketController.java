package com.ruoyi.sztb.imp.controller;

import java.util.List;
import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.imp.domain.create.DqTicketDispatch;
import com.ruoyi.sztb.imp.domain.query.DqTicketQuery;
import com.ruoyi.sztb.imp.domain.update.DqTicketClose;
import com.ruoyi.sztb.imp.domain.vo.DqTicketImportBatchVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketStatsVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketVo;
import com.ruoyi.sztb.imp.service.IDqTicketService;

/**
 * 脏数据工单（模块 03，T03-4、BR-DQ-03）
 *
 * 导入失败行的流转载体：派单（定责任人 + 时限）→ 开始处理 → 闭环；
 * 超时未闭环的可以升级提醒上级。**工单只登记流程，不改任何导入行** ——
 * 数据要补进来仍走「驳回原批次 + 重传」那条路（imp_batch 侧的口径）。
 *
 * 不提供新增/修改/删除接口：
 * 工单由派单动作产生（不手工建单），内容与责任人在派单时定死，
 * 且 dq_ticket 没有 del_flag 列 —— 工单是留痕，不软删。
 *
 * 使用顺序（前端）：
 * 1. GET /sztb/imp/errorRow/list?importId=N&ticketPendingFlag=1 看还没派单的失败行；
 * 2. POST /sztb/imp/ticket 派单，拿到本批生成的工单；
 * 3. GET /sztb/imp/errorRow/list?ticketId=X 看某张工单挂了哪些失败行；
 * 4. POST /sztb/imp/ticket/start/{ticketId} → POST /sztb/imp/ticket/close/{ticketId} 办理并闭环。
 *
 * 另：工单列表页的「导入批次」筛选下拉走 GET /sztb/imp/ticket/options/importBatch
 * （只出本人可见范围内**已有工单**的批次）；派单弹窗的批次下拉仍走 /sztb/imp/import/list，
 * 那个要能选到「还没派过单」的批次。两个下拉用途不同，不要互换。
 *
 * @author ocy
 */
@Tag(name = "脏数据工单", description = "导入失败行的整改闭环：派单定责任人与时限 → 处理 → 闭环，超时可升级；闭环率供驾驶舱取数（BR-DQ-03）")
@RestController
@RequestMapping("/sztb/imp/ticket")
public class DqTicketController extends BaseController {

    @Autowired
    private IDqTicketService iDqTicketService;

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqTicket:list；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 专业负责人＝本专业或 owner_user_id 是自己，学院管理员＝本院，教务处/校领导/超管不受限（ImpPermissionSupport）
    @Operation(summary = "查询脏数据工单列表", description = " 工单编号/责任部门模糊，批次/专业/命中规则/责任人/状态/优先级精确；overdueFlag=1 只看已超时未闭环的。按工单ID倒序（最近派的排最前）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:list')")
    @GetMapping("/list")
    public TableDataInfo<DqTicketVo> list(@Validated DqTicketQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDqTicketService.pageQuery(query);
    }

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqTicket:list；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 口径同列表；受限账号改走逐状态 count，闭环率不再泄漏全校口径
    @Operation(summary = "查询脏数据工单统计", description = "总数 + 四个状态分项 + 已超时未闭环数 + 闭环率（BR-DQ-03「闭环率进驾驶舱」）。可按导入批次、责任人过滤；工单总数为 0 时闭环率返回 null，不返回 0" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:list')")
    @GetMapping("/stats")
    public R<DqTicketStatsVo> stats(
            @Parameter(description = "来源导入批次ID（可选）") @RequestParam(value = "importId", required = false) Long importId,
            @Parameter(description = "责任人用户ID（可选）") @RequestParam(value = "ownerUserId", required = false) Long ownerUserId){
        return iDqTicketService.stats(importId, ownerUserId);
    }

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqTicket:query；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 按 ID 直取后复核归属，改 URL 里的 ID 也看不到别专业的工单
    @Operation(summary = "查询脏数据工单详情", description = "按工单ID查询，含涉及专业名称、责任人姓名与挂住的失败行数" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:query')")
    @GetMapping("/{ticketId}")
    public R<DqTicketVo> detail(@Parameter(description = "工单ID") @PathVariable Long ticketId){
        return iDqTicketService.detail(ticketId);
    }

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqTicket:list；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 与列表/统计同一套口径（学院管理员＝本院专业或责任人是自己的工单所属批次，
    //       专业负责人＝本专业或自己名下）；教务处/校领导/超管不受限，出全部「有工单」的批次
    // 路径 /options/importBatch 段数为 2，与上面的 /{ticketId}（1 段）不会互相抢匹配
    @Operation(summary = "工单页导入批次下拉选项",
            description = "工单列表「导入批次」筛选框的数据源：只出**当前用户可见范围内确实有工单**的导入批次，按导入批次倒序。"
                    + "与 /sztb/imp/import/list 的区别是那个出全部批次（含一条失败行都没有的），"
                    + "受限账号拿它当筛选项会选到查不出数据的批次。只读，与工单状态无关（已闭环的批次照常出现）。"
                    + "派单弹窗的批次下拉仍走 /sztb/imp/import/list，那个要能选到「还没派过单」的批次",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:list')")
    @GetMapping("/options/importBatch")
    public R<List<DqTicketImportBatchVo>> importBatchOptions(){
        return R.ok(iDqTicketService.importBatchOptions());
    }

    // 角色：仅教务处 —— sztb:dqTicket:dispatch；超管直通（学院管理员/专业负责人都没有）
    // 行级：有意不收窄 —— 只授给教务处，且按 importId 整批派单，批次本身是全局对象；仍校验失败行是否已被别的工单占用
    @Operation(summary = "派发脏数据工单", description = "把一批未生成工单的失败行按「专业 + 命中规则」自动分组，每组生成一张工单并回填 imp_error_row.ticket_id。责任人与时限在派单时定死：时限按 slaHours.dqTicketWorkdays 个工作日推算（跳过周六周日），责任部门不传则按数据类型推导。未超时的工单不能升级；一行最多挂一张工单，重复派单会被拦下" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:dispatch')")
    @Log(title = "脏数据工单", businessType = BusinessType.INSERT)
    @PostMapping
    public R<List<DqTicketVo>> dispatch(@RequestBody @Validated DqTicketDispatch create){
        return iDqTicketService.dispatch(create);
    }

    // 角色：教务处/专业负责人 —— sztb:dqTicket:handle；超管直通（学院管理员只有 list/query，不能办理）
    // 行级：收窄 —— 归属复核排在状态校验之前：否则报错文案会随状态变化，等于让人靠试探摸出别人这张单的状态
    @Operation(summary = "工单开始处理", description = "待处理（open）→ 处理中（processing）。已升级的工单不再回到处理中，办完直接闭环即可" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:handle')")
    @Log(title = "脏数据工单", businessType = BusinessType.UPDATE)
    @PostMapping("/start/{ticketId}")
    public R<?> start(@Parameter(description = "工单ID") @PathVariable Long ticketId){
        return iDqTicketService.start(ticketId);
    }

    // 角色：教务处/专业负责人 —— sztb:dqTicket:close；超管直通（学院管理员只有 list/query，不能闭环）
    // 行级：收窄 —— 同为归属复核先于状态校验
    @Operation(summary = "工单闭环", description = "open / processing / escalated → 已闭环（closed），写闭环时间与佐证附件。闭环只登记「办完了」，**不校验数据是否真的补进来了** —— 数据修正走驳回批次后重传" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:close')")
    @Log(title = "脏数据工单", businessType = BusinessType.UPDATE)
    @PostMapping("/close/{ticketId}")
    public R<?> close(@Parameter(description = "工单ID") @PathVariable Long ticketId,
            @RequestBody @Validated DqTicketClose close){
        return iDqTicketService.close(ticketId, close);
    }

    // 角色：仅教务处 —— sztb:dqTicket:escalate；超管直通（学院管理员/专业负责人都没有）
    // 行级：收窄 —— 同为归属复核先于状态校验（升级本就只受理超时未闭环的单）
    @Operation(summary = "工单升级", description = "超时未闭环的工单提醒上级（escalate_level 置 1，状态置已升级）。1.0 没有定时任务，升级是人工动作：先在列表里 overdueFlag=1 筛出超时工单再点升级；未超时的工单不允许升级" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqTicket:escalate')")
    @Log(title = "脏数据工单", businessType = BusinessType.UPDATE)
    @PostMapping("/escalate/{ticketId}")
    public R<?> escalate(@Parameter(description = "工单ID") @PathVariable Long ticketId){
        return iDqTicketService.escalate(ticketId);
    }
}
