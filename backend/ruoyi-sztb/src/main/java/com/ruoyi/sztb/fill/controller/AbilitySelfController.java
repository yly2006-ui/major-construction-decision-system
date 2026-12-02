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
import com.ruoyi.sztb.fill.domain.query.AbilitySelfQuery;
import com.ruoyi.sztb.fill.domain.update.AbilitySelfBatchUpdate;
import com.ruoyi.sztb.fill.domain.vo.AbilityDiagnosisVo;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.domain.vo.AnchorScaleOptionVo;
import com.ruoyi.sztb.fill.service.IAbilitySelfService;

/**
 * 能力表五维自评（模块 04 / T04-4）
 *
 * 「学校能力表」判断的是「能不能做成」，五维为师资 / 课程 / 实训 / 企业合作 / 成本，
 * 每维按锚点量表选 1-5 档并附说明与佐证。
 *
 * **五维一次保存，不做单维接口**：能力表是一个整体结论，用户在同一屏里对着五个维度
 * 互相比较着打分，单维保存会让「保存到一半」这种中间态暴露给后端。
 *
 * **量表版本必须落库**（BR-DICT-05）：自评与校评共用量表但版本可以不同，不存版本的话，
 * 事后换量表就无法复算当时的档位意味着什么。因此保存必须带 scale_version，查量表也带版本号。
 *
 * **写操作第一行都是编辑守卫**：册子提交后内容锁定（BR-FILL-05）。
 *
 * @author ocy
 */
@Tag(name = "能力表自评", description = "能力表五维自评（师资/课程/实训/企业合作/成本）：档位 + 量表版本 + 系统诊断初拟文本（BR-FILL-04、BR-DICT-05）")
@RestController
@RequestMapping("/sztb/fill/abilitySelf")
public class AbilitySelfController extends BaseController {

    @Autowired
    private IAbilitySelfService iAbilitySelfService;

    // 角色：专业负责人(major_leader) / 教务处(academic) / 学院管理员(college_admin) / 校领导(school_leader)，超管直通
    // 行级：专业负责人只看本专业、学院管理员只看本院，教务处/校领导不受限（走 visibleError，非 @DataScope）
    @Operation(summary = "查询五维自评列表", description = "按册子/维度查询，**至多五行**（同册子同维度唯一，uk_fas_sub_dim 兜底）。填报页渲染请优先用 /bySubmission/{submissionId}，本接口留给需要分页或按维度单独取数的场景" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:list')")
    @GetMapping("/list")
    public TableDataInfo<AbilitySelfVo> list(@Validated AbilitySelfQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iAbilitySelfService.pageQuery(query);
    }

    // 角色：同 /list，五个业务角色都能调（填报方渲染 + 审核方点开册子看明细），超管直通
    // 行级：按 ID 直取，换掉 URL 里的 submissionId 读不到别专业的自评——可见性由 visibleError 兜住
    @Operation(summary = "按册子查询五维自评（填报页渲染）", description = "**填报页一次渲染用**：不分页，按维度字典顺序返回该册子的五维自评。尚未自评的维度不会凭空造行，返回条数可能少于 5——前端按「未填」渲染而不是按 0 档渲染。已提交锁定的册子照常返回内容，编辑入口应置灰" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:list')")
    @GetMapping("/bySubmission/{submissionId}")
    public R<List<AbilitySelfVo>> bySubmission(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iAbilitySelfService.listBySubmission(submissionId);
    }

    // 角色：**仅专业负责人**(major_leader)。教务处/学院管理员/校领导都没有这个权限串——册子由专业提交，审核方只审不改
    // 行级：还得是自己的册子，且册子处于 draft / rejected；提交锁定后一律拒绝（BR-FILL-05）
    @Operation(summary = "批量保存五维自评", description = "**五维一次保存**（新增或覆盖）：同册子同维度已存在则更新、不存在则插入（uk_fas_sub_dim），不做单维接口。校验：维度须命中字典、档位 1-5、**量表版本非空**（BR-DICT-05，不存版本事后换量表就无法复算档位含义）、说明非空。保存后回填低星提醒与诊断文案。册子非 draft/rejected 状态时拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:edit')")
    @Log(title = "能力表自评", businessType = BusinessType.UPDATE)
    @PutMapping("/batch")
    public R<?> saveBatch(@RequestBody @Validated AbilitySelfBatchUpdate batch){
        return iAbilitySelfService.saveBatch(batch);
    }

    // 角色：**仅专业负责人**(major_leader)，与 /batch 同一授权面
    // 行级：同上，另需本人专业、册子未锁、且尚未确认过（重复确认返回失败而非幂等放过）
    @Operation(summary = "确认系统差距诊断", description = "**BR-FILL-04「系统初拟差距诊断，负责人确认」**：由专业负责人对系统按锚点量表初拟的差距文本确认，置 confirm_flag=1。确认只表示「负责人看过并认可这段表述」，不改任何档位；要改档位请重新走 /batch 保存。重复确认会被拒；册子提交锁定后不可再确认" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:confirm')")
    @Log(title = "能力表自评", businessType = BusinessType.UPDATE)
    @PostMapping("/confirm/{submissionId}")
    public R<?> confirm(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iAbilitySelfService.confirm(submissionId);
    }

    // 角色：填报方与审核方都要用（下拉对照表），五个业务角色都有 list 串，超管直通
    // 行级：**刻意不收窄**——锚点量表是全校公用基础数据，不调 visibleError（与上面三个读接口不同）
    @Operation(summary = "锚点量表下拉选项", description = "返回该维度的 5 个档位（档位值 + 档位说明），供自评打分的对照表。**dimCode 必填**；scaleVersion 可空，空则取当前最新版本——但保存时**必须把用过的版本号带上**（BR-DICT-05），否则事后换量表无法复算当时的档位含义" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:list')")
    @GetMapping("/options/anchorScale")
    public R<List<AnchorScaleOptionVo>> anchorScaleOptions(
            @Parameter(description = "维度编码（必填）") @RequestParam("dimCode") String dimCode,
            @Parameter(description = "量表版本号（可选，不传取最新）") @RequestParam(value = "scaleVersion", required = false) String scaleVersion){
        return iAbilitySelfService.anchorScaleOptions(dimCode, scaleVersion);
    }

    // 角色：同 /list，五个业务角色都能调（填报页预览 + 审核方查看），超管直通
    // 行级：诊断由该册子五维自评算出，与自评同属册子私有内容，走同一条 visibleError 守卫
    @Operation(summary = "差距诊断预览", description = "**不落库**：按锚点量表把该册子当前五维档位翻译成诊断文案，供填报页在保存前预览「按这个档位打下来系统会说什么」。返回条数与已自评维度数一致；尚未自评的维度不出诊断，前端不要用空文案兜底" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:abilitySelf:list')")
    @GetMapping("/diagnosis/{submissionId}")
    public R<List<AbilityDiagnosisVo>> diagnosis(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iAbilitySelfService.diagnosis(submissionId);
    }
}
