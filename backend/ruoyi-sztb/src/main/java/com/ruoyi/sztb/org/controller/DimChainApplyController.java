package com.ruoyi.sztb.org.controller;

import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.org.domain.create.DimChainApplyCreate;
import com.ruoyi.sztb.org.domain.query.DimChainApplyQuery;
import com.ruoyi.sztb.org.domain.update.DimChainApplyUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainApplyVo;
import com.ruoyi.sztb.org.service.IDimChainApplyService;

/**
 * 产业链新增申请单（模块 01，T01-3、BR-CHAIN-03）
 *
 * 业务流程：专业负责人提报 → 教务处审批 → 通过后落地链与环节；驳回需填理由。
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 审批意见（reason）通过 query 参数传递：通过可选、驳回必填。
 *
 * <p><b>谁用哪个端点</b>（菜单 2208 一页 + 2235~2239 五个按钮；超管直通全部端点）：
 * <ul>
 *   <li>{@code GET /list} —— 页面 2208 {@code sztb:chainApply:list}：
 *       103 {@code major_leader} 专业负责人 / 107 {@code academic} 教务处 /
 *       102 {@code college_admin} 学院管理员 / 100 {@code school_leader} 校领导。
 *       校领导只有这一页、一个写按钮都没有，属决策层只读看单。</li>
 *   <li>{@code GET /{applyId}} —— 按钮 2235 {@code sztb:chainApply:query}：103 / 107 / 102。</li>
 *   <li>{@code POST}（新增）—— 按钮 2236 {@code sztb:chainApply:add}：103 <b>（提报方）</b>，
 *       107 / 102 可代提报。</li>
 *   <li>{@code PUT}（修改）—— 按钮 2237 {@code sztb:chainApply:edit}：103 / 107 / 102。</li>
 *   <li>{@code DELETE /{applyId}} —— 按钮 2238 {@code sztb:chainApply:remove}：107 / 102。
 *       <b>有意不给 103</b>：提报错了用 2237 改即可，撤单要走教务处。</li>
 *   <li>{@code POST /approve|/reject/{applyId}} —— 按钮 2239 {@code sztb:chainApply:audit}：
 *       107 / 102 <b>（审批方）</b>；103 拿不到 —— 提报与审批由此由权限串分开，
 *       前后端都不用再判角色。</li>
 * </ul>
 *
 * <p>权限落库处：{@code sql/sztb-seed-a-line-role-menu.sql}（103 段与口径 f）；
 * 把提报 5 行补授给 103 的增量补丁是
 * {@code sql/2026-09-29-chain-apply-major-leader.sql}。
 *
 * @author ocy
 */
@Tag(name = "产业链新增申请", description = "专业提报→教务处审批：通过后落地产业链与环节；驳回需填理由")
@RestController
@RequestMapping("/sztb/org/chainApply")
public class DimChainApplyController extends BaseController {

    @Autowired
    private IDimChainApplyService iDimChainApplyService;

    // 谁用：103 专业负责人 / 107 教务处 / 102 学院管理员 / 100 校领导 —— 页面 2208 sztb:chainApply:list；超管直通
    //       校领导只有这一页、五个写按钮一个都没有（决策层只读看单）——
    //       在本控制器里，本接口是校领导唯一能调通的端点
    // 行级：按归属收窄 —— 专业负责人只看本专业的、学院管理员只看本院专业的；教务处/校领导无绑定不收窄。
    //       前端传的 applyMajorId 与收窄条件是 AND，传别专业的ID只会查出空
    @Operation(summary = "查询申请单列表", description = "按审批状态/发起专业精确、链名模糊查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:list')")
    @GetMapping("/list")
    public TableDataInfo<DimChainApplyVo> list(@Validated DimChainApplyQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimChainApplyService.pageQuery(query);
    }

    // 谁用：103 专业负责人 / 107 教务处 / 102 学院管理员 —— 按钮 2235 sztb:chainApply:query；100 校领导没有本按钮；超管直通
    // 行级：归属复核 —— 按 applyId 直查未删除行（del_flag=0）后校验是否本专业/本院提报，越权返回「无权查看」
    @Operation(summary = "查询申请单详情", description = "按申请单ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:query')")
    @GetMapping("/{applyId}")
    public R<DimChainApplyVo> detail(@Parameter(description = "申请单ID") @PathVariable Long applyId){
        return iDimChainApplyService.detail(applyId);
    }

    // 谁用：103 专业负责人（提报方，本流程的发起人）/ 107 教务处 / 102 学院管理员（代提报）
    //       —— 按钮 2236 sztb:chainApply:add；100 校领导没有本按钮；超管直通
    // 行级：只能以自己的专业名义提报 —— 专业负责人传别专业的 applyMajorId 会被拒（不得代其他专业提报）；
    //       写操作另校验发起专业存在、拟挂行业存在与环节序列 JSON 格式，审批字段强制置空、状态置 pending
    @Operation(summary = "新增申请单", description = "专业在产业图挂接时发起（BR-CHAIN-03）；状态置 pending 待审" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:add')")
    @Log(title = "产业链新增申请", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimChainApplyCreate create){
        return iDimChainApplyService.create(create);
    }

    // 谁用：103 专业负责人（提报方改自己待审的单）/ 107 教务处 / 102 学院管理员
    //       —— 按钮 2237 sztb:chainApply:edit；100 校领导没有本按钮；超管直通
    // 行级：归属复核（先于状态校验，避免靠报错文案试探别人的单） + 状态收窄 —— 仅 pending 待审行可改；
    //       且不许把申请单转到别的专业名下；状态/审批人/审批意见/落地链ID 一律忽略，不可通过本接口改动
    @Operation(summary = "修改申请单", description = "仅 pending 待审状态可修改；审批相关字段不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:edit')")
    @Log(title = "产业链新增申请", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimChainApplyUpdate update){
        return iDimChainApplyService.updateChainApply(update);
    }

    // 谁用：107 教务处 / 102 学院管理员 —— 按钮 2238 sztb:chainApply:remove；超管直通
    //       103 专业负责人**有意不给**：提报错了用 2237 改即可，撤单要走教务处；100 校领导也没有
    // 行级：归属复核（先于状态校验） + 状态收窄 —— 仅 pending 待审行可逻辑删除（del_flag=2，审计留痕）
    @Operation(summary = "删除申请单", description = "逻辑删除（del_flag=2）；仅 pending 待审状态可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:remove')")
    @Log(title = "产业链新增申请", businessType = BusinessType.DELETE)
    @DeleteMapping("/{applyId}")
    public R<?> remove(@Parameter(description = "申请单ID") @PathVariable Long applyId){
        return iDimChainApplyService.deleteChainApply(applyId);
    }

    // 谁用：107 教务处（流程里的审批方）/ 102 学院管理员 —— 按钮 2239 sztb:chainApply:audit；超管直通
    //       103 专业负责人拿不到本权限（只有 2236 没有 2239），提报方与审批方由此天然分开；100 校领导也没有
    // 行级：归属复核（先于状态校验）+ 状态收窄 —— 仅 pending 行可审；另校验拟挂行业存在、环节序列非空、同行业链名不重复，通过后落地链+环节并回填 createdChainId
    @Operation(summary = "审批通过", description = "同事务落地产业链一行 + 环节序列，回填 createdChainId；拟挂行业与环节序列必填" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:audit')")
    @Log(title = "产业链新增申请", businessType = BusinessType.UPDATE)
    @PostMapping("/approve/{applyId}")
    public R<?> approve(@Parameter(description = "申请单ID") @PathVariable Long applyId,
            @Parameter(description = "审批意见（可选）") @RequestParam(value = "reason", required = false) String reason){
        return iDimChainApplyService.approveChainApply(applyId, SecurityUtils.getUserId(), reason);
    }

    // 谁用：107 教务处 / 102 学院管理员 —— 按钮 2239 sztb:chainApply:audit（与 approve 共用）；超管直通
    //       103 专业负责人没有审批权；被驳回的单子他仍能用 2235 详情读到 auditReason（留痕对提报方可见）
    // 行级：归属复核（先于状态校验）+ 状态收窄 —— 仅 pending 行可驳回；驳回理由必填，状态置 rejected 并留痕
    @Operation(summary = "审批驳回", description = "驳回理由必填，驳回后留痕" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainApply:audit')")
    @Log(title = "产业链新增申请", businessType = BusinessType.UPDATE)
    @PostMapping("/reject/{applyId}")
    public R<?> reject(@Parameter(description = "申请单ID") @PathVariable Long applyId,
            @Parameter(description = "驳回理由（必填）") @RequestParam("reason") String reason){
        return iDimChainApplyService.rejectChainApply(applyId, SecurityUtils.getUserId(), reason);
    }
}
