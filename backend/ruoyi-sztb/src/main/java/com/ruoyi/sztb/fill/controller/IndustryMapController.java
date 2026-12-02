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
import com.ruoyi.sztb.fill.domain.create.IndustryEvidenceCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryMapCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryMapSyncSave;
import com.ruoyi.sztb.fill.domain.query.IndustryEvidenceQuery;
import com.ruoyi.sztb.fill.domain.query.IndustryMapQuery;
import com.ruoyi.sztb.fill.domain.update.IndustryEvidenceUpdate;
import com.ruoyi.sztb.fill.domain.update.IndustryMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.ChainLinkOptionVo;
import com.ruoyi.sztb.fill.domain.vo.ChainOptionVo;
import com.ruoyi.sztb.fill.domain.vo.EnterpriseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryEvidenceVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryMapVo;
import com.ruoyi.sztb.fill.service.IIndustryMapService;

/**
 * 产业图（模块 04 / T04-2）
 *
 * 产业图回答「这个专业对接什么产业、切在哪一环」：册子下至少挂 2 条产业链、不设上限
 * （2026-10-12 起，原为最多 2 条），
 * 每条链要有 ≥3 家证据企业且其中含龙头或配套 ≥1 家才算达标（BR-FILL-02）。
 *
 * **证据企业不单独建一套 Controller**：证据行的增删必然要回填父链的
 * evidence_count / evidence_ok_flag，拆成两个事务反而制造不一致窗口。
 * 所以证据企业作为本资源的子路径（/evidence/*），与主资源同处一个服务、共用一个事务边界。
 *
 * **写操作第一行都是编辑守卫**：册子提交后内容锁定，改必须先走退回或解锁（BR-FILL-05）。
 *
 * @author ocy
 */
@Tag(name = "产业图", description = "产业图挂接：≥2 条链（不设上限）+ 切入环节 + 学校切入位置 + 三年趋势研判；链上证据企业 ≥3 家（BR-FILL-01/02）")
@RestController
@RequestMapping("/sztb/fill/industryMap")
public class IndustryMapController extends BaseController {

    @Autowired
    private IIndustryMapService iIndustryMapService;

    // 角色：专业负责人/教务处/学院管理员/校领导 —— 四角色全有 sztb:industryMap:list；超管直通
    // 行级：visibleError —— 专业负责人只看本专业、学院管理员只看本院，教务处/校领导不受限
    @Operation(summary = "查询产业图挂接列表", description = "按册子/链/环节/学校切入位置查询挂接行，返回每条链的证据企业数与达标标记。册子提交锁定后内容仍在，但此时只应作为只读展示" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:list')")
    @GetMapping("/list")
    public TableDataInfo<IndustryMapVo> list(@Validated IndustryMapQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iIndustryMapService.pageQuery(query);
    }

    // 角色：四角色全有 sztb:industryMap:query（校领导也有，属「查阅类」口径 b：只读角色要能点开册子看明细）
    // 行级：visibleError —— 按 mapId 反查所属册子再复核可见性，换 ID 读不到别专业的挂接明细
    @Operation(summary = "查询产业图挂接明细", description = "按挂接行ID查询，**同时返回该链下的证据企业清单**。挂接行已随册子删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:query')")
    @GetMapping("/{mapId}")
    public R<IndustryMapVo> detail(@Parameter(description = "挂接行ID") @PathVariable Long mapId){
        return iIndustryMapService.detail(mapId);
    }

    // 角色：**仅专业负责人**（sztb:industryMap:add 只授给了 major_leader）；教务处/学院管理员/校领导都没有
    // 行级：editableError —— 须本专业册子且状态为 draft / rejected（BR-FILL-05）
    @Operation(summary = "新增产业图挂接", description = "链必须来自产业库且生效，切入环节必须属于所选链（BR-FILL-01），六分类与信息来源须命中字典，趋势研判 ≤500 字。**条数不设上限**（2026-10-12 起），同一条链不能重复挂。册子非 draft/rejected 状态时拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:add')")
    @Log(title = "产业图", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated IndustryMapCreate create){
        return iIndustryMapService.create(create);
    }

    // 角色：**仅专业负责人**（sztb:industryMap:edit）
    // 行级：editableError —— 同上；另不允许换链（换链等于删了重建）
    @Operation(summary = "修改产业图挂接", description = "改学校切入位置/技术场景/趋势研判等。**不允许换链**——换链等于删一条再建一条，会连带使已挂的证据企业与岗位失效，要换请删掉重建。册子提交锁定后不可改" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:edit')")
    @Log(title = "产业图", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated IndustryMapUpdate update){
        return iIndustryMapService.updateMap(update);
    }

    /**
     * 同步保存：挂接行 + 链上证据企业一次落库
     *
     * <p><b>为什么新增与修改共用一个 POST</b>：一个页面动作就是一次「保存」，
     * 前端不该为了「这条链有没有 mapId」去挑两个 URL；是否修改由 {@code mapId} 是否为空决定。
     * 这也让「先保存挂接再回来选证据企业」的两步流程成为历史（甲方 2026-10-29 反馈）。
     *
     * <p>权限取 add / edit 的<b>并集</b>：专业负责人两个都有（新增与修改都是他），
     * 其它角色一个都没有。具体是新增还是修改由服务层按 {@code mapId} 判定，
     * 不存在「只有 add 权限的人改到别人的行」——行级可见性由服务层的编辑守卫兜住。
     *
     * <p>返回保存后的整行（含证据明细与达标标记），前端据此原地更新，不必整表重拉——
     * 重拉会丢掉页面滚动位置与未保存的其它行。
     */
    // 角色：**仅专业负责人**（sztb:industryMap:add 或 sztb:industryMap:edit）
    // 行级：editableError —— 新增查入参册子、修改按 mapId 反查册子，册子非 draft/rejected 一律拒绝
    @Operation(summary = "产业图挂接同步保存（挂接行 + 证据企业一次落库）",
            description = "一次请求同时保存挂接行与链上证据企业：服务端在同一事务里先落挂接行拿 mapId，再按差集同步证据企业（交集保留、新增插入、缺失删除），失败整笔回滚。"
                    + "mapId 为空=新增，有值=修改且不允许换链。evidences 为整体声明：不传=不动证据、传空数组=清空。"
                    + "BR-FILL-02 的达标口径不变（≥3 家且含龙头/配套 ≥1），只是不再要求用户「先保存再选企业」。"
                    + "返回保存后的整行与证据明细（含 evidenceId），佐证材料此时即可按 evidenceId 上传",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasAnyPermi('sztb:industryMap:add,sztb:industryMap:edit')")
    @Log(title = "产业图", businessType = BusinessType.UPDATE)
    @PostMapping("/save")
    public R<IndustryMapVo> syncSave(@RequestBody @Validated IndustryMapSyncSave save){
        return iIndustryMapService.syncSave(save);
    }

    /**
     * 批量删除：路径变量逗号分隔（形如 {@code /1,2,3}）
     *
     * <p><b>刻意与全仓口径不一致，不是漏改</b>：管理端其余模块的删除接口都收单个 {@code Long}，
     * 本模块这 5 个删除接口收 {@code List<Long>}。原因是挂接行/证据企业在页面上是多选表格，
     * 逐行删要发 N 次请求；更关键的是服务层要校验「一次删的多条必须同属一份册子」——
     * 单个 ID 的签名根本没地方表达这件事，那条防越权的校验会连同签名一起丢掉。
     */
    // 角色：**仅专业负责人**（sztb:industryMap:remove）
    // 行级：editableError —— 另校验「一次删的多条必须同属一份册子」，这是删除接口收 List 而非单个 ID 的原因
    @Operation(summary = "删除产业图挂接", description = "支持批量：路径变量传逗号分隔的挂接行ID。**连带删除链上证据企业**（该表没有 submission_id，父行一删就找不回）。但**链下若已挂岗位则拒绝删除**，回显「已挂 N 个岗位，请先移除岗位」——岗位上还挂着样本企业与三级映射，静默级联删的代价远大于多点一次。册子提交锁定后不可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:remove')")
    @Log(title = "产业图", businessType = BusinessType.DELETE)
    @DeleteMapping("/{mapIds}")
    public R<?> remove(@Parameter(description = "挂接行ID集合（逗号分隔）") @PathVariable List<Long> mapIds){
        return iIndustryMapService.remove(mapIds);
    }

    // 角色：四角色全有 sztb:industryEvidence:list
    // 行级：visibleError —— 证据表没有 submission_id，按 map_id 反查父链再复核可见性
    @Operation(summary = "查询链上证据企业列表", description = "证据企业按 map_id 挂在挂接行下（该表没有 submission_id），按挂接行或企业/企业角色查询。列表会带出企业库里的一般信息，便于核对是否重复挂" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryEvidence:list')")
    @GetMapping("/evidence/list")
    public TableDataInfo<IndustryEvidenceVo> evidenceList(@Validated IndustryEvidenceQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iIndustryMapService.pageEvidence(query);
    }

    // 角色：**仅专业负责人**（sztb:industryEvidence:add）
    // 行级：editableError —— 须本专业册子且 draft / rejected；落库后回填父链证据统计（BR-FILL-02 软提醒不阻断）
    @Operation(summary = "新增链上证据企业", description = "企业必须来自企业库、**必须已挂在本链上**（dim_enterprise_chain）、同一链下不能重复挂同一家、企业角色须命中字典。落库后回填父链的 evidence_count / evidence_ok_flag——**证据企业 ≥3 家且含龙头或配套 ≥1 家才算达标（BR-FILL-02，软提醒不阻断提交）**。册子提交锁定后拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryEvidence:add')")
    @Log(title = "产业图-链上证据企业", businessType = BusinessType.INSERT)
    @PostMapping("/evidence")
    public R<?> createEvidence(@RequestBody @Validated IndustryEvidenceCreate create){
        return iIndustryMapService.createEvidence(create);
    }

    // 角色：**仅专业负责人**（与单条新增共用 sztb:industryEvidence:add）
    // 行级：editableError —— 同上；整批语义，任一条不合法整批拒绝
    @Operation(summary = "批量新增链上证据企业", description = "一次挂多家，用于前端「多选企业后一次保存」。**整体语义**：校验规则与单条新增一致，任一条不合法（企业不存在 / 不属于本链 / 同链重复挂）整批拒绝，不做部分成功。落库后统一回填父链证据统计" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryEvidence:add')")
    @Log(title = "产业图-链上证据企业", businessType = BusinessType.INSERT)
    @PostMapping("/evidence/batch")
    public R<?> createEvidenceBatch(@RequestBody @Validated List<IndustryEvidenceCreate> creates){
        return iIndustryMapService.createEvidenceBatch(creates);
    }

    // 角色：**仅专业负责人**（sztb:industryEvidence:edit）
    // 行级：editableError —— 同上；只改企业角色与佐证附件，企业与所属链不可换
    @Operation(summary = "修改链上证据企业", description = "**只改企业角色与佐证附件**，企业与所属链不可换——换企业等于删了重挂，才能保证父子统计回填不被绕过。册子提交锁定后不可改" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryEvidence:edit')")
    @Log(title = "产业图-链上证据企业", businessType = BusinessType.UPDATE)
    @PutMapping("/evidence")
    public R<?> updateEvidence(@RequestBody @Validated IndustryEvidenceUpdate update){
        return iIndustryMapService.updateEvidence(update);
    }

    /**
     * 批量删除：路径变量逗号分隔（形如 {@code /1,2,3}）
     *
     * <p>与 {@link #remove(List)} 同一处刻意的例外，理由见那里的注释：多选表格 + 同属一份册子的校验。
     */
    // 角色：**仅专业负责人**（sztb:industryEvidence:remove）
    // 行级：editableError —— 另校验「一次删的多条同属一份册子」；删完回填父链证据统计
    @Operation(summary = "删除链上证据企业", description = "支持批量：路径变量传逗号分隔的证据行ID。**删完要回写父链的 evidence_count / evidence_ok_flag**，把原本达标的链打回未达标——这是正常的联动，不是数据被改坏了。册子提交锁定后不可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryEvidence:remove')")
    @Log(title = "产业图-链上证据企业", businessType = BusinessType.DELETE)
    @DeleteMapping("/evidence/{evidenceIds}")
    public R<?> removeEvidence(@Parameter(description = "证据行ID集合（逗号分隔）") @PathVariable List<Long> evidenceIds){
        return iIndustryMapService.removeEvidence(evidenceIds);
    }

    // 角色：四角色全有 sztb:industryMap:query（填报方选链 + 审核方对照都要用）
    // 行级：**刻意不收窄** —— 产业链是全校公用主数据，不按册子过滤
    @Operation(summary = "产业链下拉选项", description = "返回生效中的产业链，供产业图与岗位图的「所属链」共用。停用链不出现在下拉里，但已挂接的历史行仍能查到" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:query')")
    @GetMapping("/options/chain")
    public R<List<ChainOptionVo>> chainOptions(){
        return iIndustryMapService.chainOptions();
    }

    // 角色：同 /options/chain —— 四角色全有 sztb:industryMap:query
    // 行级：**刻意不收窄** —— 环节是产业链的从属主数据
    @Operation(summary = "产业链环节下拉选项", description = "按链过滤出该链下的受控环节，按 link_order 升序。**chainId 必填**：环节脱离链没有意义，切入环节与岗位的所属环节都必须在这份清单里选" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:query')")
    @GetMapping("/options/link")
    public R<List<ChainLinkOptionVo>> linkOptions(@Parameter(description = "产业链ID") @RequestParam("chainId") Long chainId){
        return iIndustryMapService.linkOptions(chainId);
    }

    // 角色：同 /options/chain —— 四角色全有 sztb:industryMap:query
    // 行级：**刻意不收窄** —— 样本企业库是全校公用一份（甲方口径：企业库全局共享填写）
    @Operation(summary = "企业下拉选项", description = "证据企业的候选清单。**chainId 可空**：传了只出挂在该链上的企业，不传返回全部可挂企业——先选链再选企业的路径下传 chainId，链上还没挂够企业时用不传的兜底口径" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:industryMap:query')")
    @GetMapping("/options/enterprise")
    public R<List<EnterpriseOptionVo>> enterpriseOptions(@Parameter(description = "产业链ID（可选，不传返回全部）") @RequestParam(value = "chainId", required = false) Long chainId){
        return iIndustryMapService.enterpriseOptions(chainId);
    }
}
