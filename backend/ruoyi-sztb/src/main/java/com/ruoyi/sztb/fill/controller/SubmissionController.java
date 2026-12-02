package com.ruoyi.sztb.fill.controller;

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
import com.ruoyi.sztb.fill.service.ISubmissionService;

/**
 * 专业年度提报册子（模块 04，T04-1 / T04-6）
 *
 * 册子是四图一表的容器，也是 A 线交给 B 线的唯一点。本 Controller 是模块 04 的总入口：
 * 台账、工作台、打开填报、预检、提交与三级流转（提交 / 学院初审 / 解锁）都在这里。
 *
 * 状态机（与 {@link ISubmissionService} 一致）：
 * <pre>
 * draft ──submit──> college_audit ──collegePass──> locked ──(B线冻结)──> snapshot
 *   ↑                     │
 *   └──── unlock ──── rejected ──(编辑后) submit ──> college_audit
 * </pre>
 * 只有 draft 与 rejected 可编辑，其余状态只读；改内容必须先走退回或解锁。
 *
 * 使用顺序（前端）：
 * 1. GET /sztb/fill/submission/my/{batchId} 工作台进来先拿自己那份册子（没有会按需生成草稿）；
 * 2. GET /sztb/fill/submission/detail/{submissionId} 打开填报，一次拿到四图一表全部内容；
 * 3. 各子资源接口（产业图 / 岗位图 / 三级映射 / 能力表）分别保存；
 * 4. GET /sztb/fill/submission/check/{submissionId} 提交前预检；
 * 5. POST /sztb/fill/submission/submit/{submissionId} 提交即锁。
 *
 * @author ocy
 */
@Tag(name = "填报册子", description = "专业年度提报册子：台账 / 工作台 / 打开填报 / 预检 / 提交即锁（BR-FILL-05）与学院初审、解锁")
@RestController
@RequestMapping("/sztb/fill/submission")
public class SubmissionController extends BaseController {

    @Autowired
    private ISubmissionService iSubmissionService;

    // 角色：专业负责人/教务处/学院管理员/校领导 —— 四角色全有 sztb:submission:list；超管直通
    // 行级：applyScope —— 专业负责人只看本专业、学院管理员只看本院，教务处/校领导不受限
    // 注：专业负责人有 list 串但菜单树里不发「册子台账」(2297)，只给「填报工作台」(2296)，两者共用同一个串
    // 注：**评审专家没有 list 串**（2026-09-29 只补了 :query，见 GET /{submissionId} 上方），
    //     所以专家走不到本端点。applyScope 里的专家分支是防御性的：万一日后把 :list 也授给专家，
    //     台账会同样收窄到「分给本人的册子」，不会因为漏改这里而放开全校。
    @Operation(summary = "查询册子台账", description = "按批次/学院/专业/状态查询。**收窄规则**：专业负责人只看自己专业那一份、学院用户只看本院、教务处与校领导看全部——不是靠前端过滤，行级过滤在服务层完成。已删除的册子不出现在列表里。**每行带 batchStage（批次阶段）与 current（是否该专业当前在办的那一份）**：一个专业可能同时挂着跨批次、跨学年的十几份册子，`current` 由服务端判定、同专业内唯一，前端「进入填报」应当认这个字段，不要再按批次号大小自己猜——猜出来的可能是被驳回的往届批次" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:list')")
    @GetMapping("/list")
    public TableDataInfo<SubmissionVo> list(@Validated SubmissionQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iSubmissionService.pageQuery(query);
    }

    // 角色：同上，四角色全有；超管直通
    // 行级：与 /list 共用 applyScope —— 统计口径随可见范围变，专业负责人看到的是「本专业」完成率，教务处看全校
    @Operation(summary = "查询填报进度统计", description = "总数 + 六状态分项 + 完成率，供驾驶舱与批次进度条取数（BR-FILL-06）。统计口径与本接口 list 共用同一套行级收窄规则，因此专业负责人看到的完成率是「本专业」的、教务处看到的是全校的；册子总数为 0 时完成率返回 null，不返回 0" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:list')")
    @GetMapping("/stats")
    public R<SubmissionStatsVo> stats(@Validated SubmissionQuery query){
        return iSubmissionService.stats(query);
    }

    // 角色：四角色都有 list 串，但**实际只对绑定了专业的账号可用**——教务处/学院管理员/校领导没有 major 绑定，会直接失败并提示走册子台账
    // 行级：按 (batchId, 当前用户 major_id) 定位，天然只能取到自己那一份；不存在时按需懒生成 draft
    @Operation(summary = "取我在指定批次的册子", description = "**专业负责人工作台入口**。(batch_id, major_id) 上已有册子则直接返回；没有则按需生成一条 draft 草稿落库——设计成懒生成是为了不依赖教务处记得点批量生成，否则专业负责人打开页面只会看到空白。当前用户既不是该专业负责人、该专业也不在其学院范围内时返回失败。幂等：重复调用不会产生第二份册子（uk_sub_batch_major 兜底）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:list')")
    @GetMapping("/my/{batchId}")
    public R<SubmissionVo> my(@Parameter(description = "批次ID") @PathVariable Long batchId){
        return iSubmissionService.mySubmission(batchId);
    }

    // 角色：与 /my/{batchId} 同一条约束 —— 四角色都有 list 串，但只对绑定了专业的账号可用
    // 行级：按当前用户 major_id 收窄，只列进行中批次；未绑定专业的账号直接失败
    @Operation(summary = "取我能填的批次", description = "**专业负责人工作台的批次入口** —— /my/{batchId} 的配套前置：那个接口必须要 batchId，而专业负责人没有批次列表权限（sztb:batch:list）、没有驾驶舱权限（sztb:dashboard:query）、菜单里也没有批次页，缺本接口就拿不到 batchId、整条填报链路走不通。按当前账号绑定的专业收窄，返回**进行中批次**（stage <> archived，含批次名/阶段/填报截止日）以及**我在该批次的册子**（ID 与状态）。册子字段为空是正常态：册子由 /my 懒生成，没打开过就没有，前端应据此引导进入填报而非报错。**参评范围（eval_batch_major.in_scope_flag）暂未参与过滤**——存量范围数据为空，现在加上会把批次全部滤光；口径确定后在服务层补上即可，落点已在实现里标出" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:list')")
    @GetMapping("/myBatches")
    public R<List<SubmissionBatchVo>> myBatches(){
        return iSubmissionService.myBatches();
    }

    // 角色：专业负责人/教务处/学院管理员/**评审专家** —— **校领导没有 sztb:submission:query**（他们有册子台账页，但打不开详情）
    // 行级：visibleError —— 按 ID 直取，换掉 ID 读不到别专业/别学院的册子
    // 评审专家（2026-09-29 补）：专家账号在 sys_user_ext 两条绑定都为空，原判定会判成
    //     unrestricted（那是给教务处/院领导的语义）→ 不额外收窄就等于对专家开放全校册子。
    //     FillPermissionSupport 已加专家分支：按 eval_review_assign 收窄到「分给本人的册子」，
    //     且 assign_status 为 coi_locked/re_assigned 的不可读（回避要回避读）。
    //     2026-11-18 起不再按 coi_status='hit' 封材料：命中不一定触发回避（如「本校任职」），
    //     封材料会让人卡在「看不到材料又没被换人」的半路，详见 FillExpertScopeMapper。
    //     同理受影响的还有同串的 /check/{id} 与 /package/{id}，一并被这条守卫覆盖。
    @Operation(summary = "查询册子详情", description = "只返回册子基础信息（状态、负责人、各图完成标记、驳回原因等），不含四图一表内容；要拿填报内容请用 /detail/{submissionId}。已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/{submissionId}")
    public R<SubmissionVo> detail(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.detail(submissionId);
    }

    // 角色：同 /{submissionId} —— 专业负责人/教务处/学院管理员，校领导无此串
    // 行级：visibleError —— 同上；填报方拿到的 editableFlag 由册子状态决定，与角色无关
    @Operation(summary = "打开填报（主接口）", description = "**前端打开填报页只调这一个接口**：一次返回册子 + 四图一表全部内容 + 进度 + 预检报告 + 运行时阈值（挂起阈值 ability.idleMinutes、耗时基准线 ability.elapsedBaseline 等，前端不得硬编码）。副作用：owner_user_id 为空且当前用户正是该专业负责人时懒认领为当前用户。已提交锁定的册子照常返回内容，但 editableFlag=false，前端应转为只读渲染" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/detail/{submissionId}")
    public R<SubmissionDetailVo> openDetail(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.openDetail(submissionId);
    }

    // 角色：同 :query —— 专业负责人/教务处/学院管理员，校领导无此串
    // 行级：visibleError —— 预检内容会暴露册子正文的缺口，按 ID 直取必须复核可见性
    @Operation(summary = "提交前预检", description = "全量跑硬校验 + 软提醒，**不落库、不改状态**，供前端在点提交前提示待补项。硬校验（如产业图挂链数、证据企业数、岗位样本企业数、五维自评完整性）不过时整体不通过；软提醒（如学历需求偏离、岗位来源存疑）只黄标不阻断。可对任意状态的册子调用——已锁定的册子也能回看「当时是否达标」" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/check/{submissionId}")
    public R<FillCheckReportVo> check(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.check(submissionId);
    }

    // 角色：同 :query —— 专业负责人/教务处/学院管理员，校领导无此串
    // 行级：visibleError —— 留痕含驳回理由与字段路径，属册子私有内容
    @Operation(summary = "查询册子流转留痕", description = "按操作时间升序返回该册子的全部流转记录：生成、提交、学院通过/驳回、解锁。驳回与解锁会带上理由与定位字段路径（eval_submission_log.field_path），前端据此把用户跳到具体待补项。**只读留痕，不提供增删改接口**" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/log/{submissionId}")
    public R<List<SubmissionLogVo>> logs(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.logs(submissionId);
    }

    // 角色：同 :query —— 专业负责人/教务处/学院管理员，校领导无此串
    // 行级：visibleError —— 整包含 6 张表正文，按 ID 直取必须复核归属，否则拿到任意 submissionId 就能拉走整包
    // 订正（2026-09-28）：原注释称「不调 visibleError 是为给 B 线冻结快照内部取数，无用户上下文会误伤」——
    //    经核不成立：全仓 fill 包外无一处注入 ISubmissionService，B 线 EvalSnapshotServiceImpl 用自己的
    //    EvalSubmissionMapper 直接查库，冻结从不经过本接口。故补上收窄不会误伤任何调用方
    @Operation(summary = "打包四图一表", description = "返回 6 张 fill_* 表的整包内容，**供 B 线冻结快照取数**。A 线不改 B 线的 freeze——快照 payload 参与 SHA-256 存证，改动后旧快照 hash 不可比；这里只提供数据出口，不做冻结动作。建议只用 locked 及之后状态的册子去冻结，草稿快照没有评审意义" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/package/{submissionId}")
    public R<FillPackageVo> pack(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.pack(submissionId);
    }

    // 角色：**仅专业负责人**（sztb:submission:add 只授给了 major_leader）；教务处/学院管理员/校领导都没有
    // ⚠️ 存疑：这是批次级动作（按 eval_batch_major 给全批次参评专业建册），当初口径是「册子由专业提交，教务处只审不改」，
    //    但 T04-1 读起来像教务处/定时任务发起。若甲方要求教务处也能发起，需把菜单 2303 补授权给 107
    // 行级：批次级动作，没有册子可见性可收窄
    @Operation(summary = "按批次批量生成册子（T04-1）", description = "取 eval_batch_major 中本批次参评范围内（in_scope_flag='1'）的专业，逐条建 draft 册子。**幂等**：已存在 (batch_id, major_id) 的直接跳过，重复调用不产生重复册子，返回本次新增数 / 跳过数 / 当前总数。批次不存在或没有参评专业时返回失败而不是造空册子" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:add')")
    @Log(title = "填报册子", businessType = BusinessType.INSERT)
    @PostMapping("/generate/{batchId}")
    public R<SubmissionGenerateVo> generate(@Parameter(description = "批次ID") @PathVariable Long batchId){
        return iSubmissionService.generate(batchId);
    }

    // 角色：**仅专业负责人**（sztb:submission:submit 只授给了 major_leader）
    // 行级：visibleError —— 先复核归属，再校验状态。两处顺序不能反：反了就能靠报错文案的差异
    //    摸出别人册子处于 draft 还是 locked；换个 ID 更可以直接替别人提交并锁死内容
    // 状态：过了进入 college_audit 并锁定（BR-FILL-05）；学院初审通过才到 locked
    @Operation(summary = "提交册子（提交即锁）", description = "**BR-FILL-05 提交即锁**。先跑全量硬校验，不过即拒（且拒在写库之前，不会留下半提交状态）；过了才落 college_audit 并写流转留痕，内容随即变为只读。**提交不等于学校审核通过**：college_audit 是学院初审待办，要等 /collegePass 才进入 locked。驳回后重新提交会刷新 last_submit_time 并把 content_version +1。返回值是软提醒清单，硬校验失败时返回失败响应" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:submit')")
    @Log(title = "填报册子", businessType = BusinessType.UPDATE)
    @PostMapping("/submit/{submissionId}")
    public R<FillCheckReportVo> submit(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.submit(submissionId);
    }

    // 角色：教务处/学院管理员 —— 学院初审的双方；专业负责人/校领导无 sztb:submission:audit
    // 行级：visibleError —— 学院管理员只能过本院册子，教务处不受限；只接受 college_audit 状态
    @Operation(summary = "学院初审通过", description = "college_audit → locked。**locked 是 B 线冻结快照的前置条件**，不通过学院初审就没人能动快照。只接受 college_audit 状态的册子，草稿直接通过、已锁定的重复通过都会被拒" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:audit')")
    @Log(title = "填报册子", businessType = BusinessType.UPDATE)
    @PostMapping("/collegePass/{submissionId}")
    public R<?> collegePass(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iSubmissionService.collegePass(submissionId);
    }

    // 角色：同 /collegePass —— 教务处/学院管理员
    // 行级：visibleError —— 同一条可见性守卫；驳回理由必填（BR-FILL-05）
    @Operation(summary = "学院初审驳回", description = "college_audit → rejected。**驳回理由必填**（BR-FILL-05），并允许定位到具体字段（写入 eval_submission_log.field_path），前端据此把专业负责人跳到待补项。驳回后册子回到可编辑，专业负责人改完再提交即可；已锁定或草稿状态的册子不能驳回" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:audit')")
    @Log(title = "填报册子", businessType = BusinessType.UPDATE)
    @PostMapping("/collegeReject")
    public R<?> collegeReject(@RequestBody @Validated SubmissionCollegeReject reject){
        return iSubmissionService.collegeReject(reject);
    }

    // 角色：**仅教务处**（sztb:submission:unlock 只授给了 academic）——敏感动作，理由必填并落留痕
    // 行级：无收窄（只校验状态 locked/rejected + 理由）；因教务处本身就不受限，当前没有实际越权面
    @Operation(summary = "解锁册子", description = "locked / rejected → draft，**教务处动作，敏感**，因此理由必填并落 eval_submission_log 留痕。解锁后册子重新变为可编辑，已生成的 B 线快照不会随之失效（那要 B 线自己重算）——所以解锁属于需要慎用的动作，前端应二次确认。草稿状态无需解锁，重复解锁会被拒绝" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:unlock')")
    @Log(title = "填报册子", businessType = BusinessType.UPDATE)
    @PostMapping("/unlock")
    public R<?> unlock(@RequestBody @Validated SubmissionUnlock unlock){
        return iSubmissionService.unlock(unlock);
    }
}
