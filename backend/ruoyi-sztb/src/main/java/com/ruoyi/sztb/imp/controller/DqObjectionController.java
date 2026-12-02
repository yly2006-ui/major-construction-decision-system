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
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.imp.domain.create.DqObjectionCreate;
import com.ruoyi.sztb.imp.domain.query.DqObjectionQuery;
import com.ruoyi.sztb.imp.domain.update.DqObjectionReply;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionIndicatorOptionVo;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionVo;
import com.ruoyi.sztb.imp.service.IDqObjectionService;

/**
 * 口径异议（模块 03，T03-5、BR-DQ-05）
 *
 * 专业发起 → 教务处 5 个工作日核复 → 留痕。
 * **异议不改动已定格快照**：核复只登记结论，采纳之后的重算由教务处按流程人工推进
 * （数据侧修正走 imp_batch 的「驳回 + 重传」）。
 *
 * 不提供修改与删除接口：dq_objection 没有 del_flag 列，异议是留痕，
 * 只能追加与核复；已核复的不可再核复。
 *
 * 使用顺序（前端）：
 * 1. 专业：POST /sztb/imp/objection 发起；
 * 2. 教务处：GET /sztb/imp/objection/list?replyStatus=pending&overdueFlag=1 看待办；
 * 3. 教务处：POST /sztb/imp/objection/reply/{objectionId} 出核复结论。
 *
 * @author ocy
 */
@Tag(name = "口径异议", description = "专业发起 → 教务处 5 个工作日核复（采纳/不采纳）→ 留痕；异议不改动已定格快照（BR-DQ-05）")
@RestController
@RequestMapping("/sztb/imp/objection")
public class DqObjectionController extends BaseController {

    @Autowired
    private IDqObjectionService iDqObjectionService;

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqObjection:list；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 专业负责人＝本专业，学院管理员＝本院，教务处/校领导/超管不受限（ImpPermissionSupport）
    @Operation(summary = "查询口径异议列表", description = "批次/专业/册子/指标/发起人/状态精确；overdueFlag=1 只看已超时未核复的（教务处逾期清单）。按异议ID升序（最早提的排最前，逾期待办先看到最老的）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqObjection:list')")
    @GetMapping("/list")
    public TableDataInfo<DqObjectionVo> list(@Validated DqObjectionQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDqObjectionService.pageQuery(query);
    }

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqObjection:query；超管直通（校领导无 dq 权限）
    // 行级：收窄 —— 按 ID 直取后复核归属，改 URL 里的 ID 也看不到别专业的异议
    @Operation(summary = "查询口径异议详情", description = "按异议ID查询，含专业名称、发起人/核复人姓名与是否超时未核复" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqObjection:query')")
    @GetMapping("/{objectionId}")
    public R<DqObjectionVo> detail(@Parameter(description = "异议ID") @PathVariable Long objectionId){
        return iDqObjectionService.detail(objectionId);
    }

    // 角色：教务处/学院管理员/专业负责人 —— sztb:dqObjection:list；超管直通（发起异议的专业负责人本就持有 list）
    // 行级：无收窄 —— 指标口径全校唯一登记处，下拉只是平铺 dim_indicator 的编码/名称/归属图
    // 路径 /options/indicator 段数为 2，与上面的 /{objectionId}（1 段）不会互相抢匹配
    @Operation(summary = "异议指标下拉选项", description = "发起异议时「指标编码」字段的下拉数据源：label=指标名、value=indicator_code、groupName=归属图中文名（招生图/就业图置顶）。与发起校验口径一致：只取未删除指标，不过滤停用" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqObjection:list')")
    @GetMapping("/options/indicator")
    public R<List<DqObjectionIndicatorOptionVo>> indicatorOptions(){
        return R.ok(iDqObjectionService.indicatorOptions());
    }

    // 角色：教务处/专业负责人 —— sztb:dqObjection:add；超管直通（学院管理员只有 list/query，不能发起）
    // 行级：收窄 —— 入参 majorId 必须是本人范围内的专业，代别专业发起会在写库之前被拒
    @Operation(summary = "发起口径异议", description = "专业提报，无需审核即生效。核复时限 = 发起时刻 + slaHours.objectionReplyWorkdays 个工作日（跳过周六周日，库中默认 5）。同一批次同一专业同一指标只能有一条待核复的异议，重复发起会被拦下" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqObjection:add')")
    @Log(title = "口径异议", businessType = BusinessType.INSERT)
    @PostMapping
    public R<DqObjectionVo> create(@RequestBody @Validated DqObjectionCreate create){
        return iDqObjectionService.create(create);
    }

    // 角色：仅教务处 —— sztb:dqObjection:reply；超管直通（学院管理员/专业负责人都没有）
    // 行级：收窄 —— 归属复核排在状态校验之前；核复本只授教务处，这道关是为将来把权限下放给学院管理员预留的
    @Operation(summary = "核复口径异议", description = "教务处出结论：accepted采纳 / rejected不采纳，核复说明必填。仅待核复（pending）可核复，不接受改回 pending。**核复只登记结论，不修改任何已定格数据**（BR-DQ-05）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:dqObjection:reply')")
    @Log(title = "口径异议", businessType = BusinessType.UPDATE)
    @PostMapping("/reply/{objectionId}")
    public R<?> reply(@Parameter(description = "异议ID") @PathVariable Long objectionId,
            @RequestBody @Validated DqObjectionReply reply){
        return iDqObjectionService.reply(objectionId, reply);
    }
}
