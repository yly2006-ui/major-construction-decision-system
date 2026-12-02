package com.ruoyi.sztb.org.controller;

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
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.org.domain.create.OrgMajorCreate;
import com.ruoyi.sztb.org.domain.query.OrgMajorQuery;
import com.ruoyi.sztb.org.domain.update.OrgMajorUpdate;
import com.ruoyi.sztb.org.domain.vo.MajorOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgMajorVo;
import com.ruoyi.sztb.org.service.IOrgMajorService;

/**
 * 专业档案（模块 01，T01-2）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "专业档案", description = "专业主数据：增删改查（暂停招生 ≠ 不建档；已入批次参评范围的拒绝删除）")
@RestController
@RequestMapping("/sztb/org/major")
public class OrgMajorController extends BaseController {

    @Autowired
    private IOrgMajorService iOrgMajorService;

    // 角色：教务处/学院管理员/校领导/专业负责人 —— sztb:major:list；超管直通
    //       （专业负责人持有该串是 2026-10-07 权限基线补丁给的 (103,2204)，不是种子文件；
    //        他拿到的是「接口可调」——菜单是否显形见 OrgMajorController 的待核条目）
    // 行级：收窄 —— 专业负责人只有本专业、学院管理员只有本院、教务处/校领导/超管全量，
    //       归属解析不出来时返回空列表（OrgPermissionSupport）
    // 路径 /options/major 段数为 2，与下面的 /{majorId}（1 段）不会互相抢匹配
    @Operation(summary = "专业下拉选项（按当前用户可见范围收窄）",
            description = "筛选框 / 表单里「选一个专业」的候选源：只出**当前用户可见范围内**的专业"
                    + "（专业负责人＝本专业、学院管理员＝本院、教务处/校领导/超管＝全校），"
                    + "不分页，按 sortNo 升序。"
                    + "与 /sztb/org/major/list 的区别是那个给全量、用作「专业ID → 专业名」的映射字典"
                    + "（能力点页 / 课程页对学院管理员是全校共享口径，靠它映射别院专业的名称），"
                    + "拿它当筛选项的受限账号会选到查不出数据的专业。两个接口用途不同，不要互换；"
                    + "名称映射仍走 /list，筛选候选走本接口。"
                    + "本接口不按 status 过滤，与 /list 同一口径（/list 的查询参数里虽带 status 字段，服务层实际未使用）",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:list')")
    @GetMapping("/options/major")
    public R<List<MajorOptionVo>> majorOptions(){
        return iOrgMajorService.majorOptions();
    }

    // 角色：教务处/学院管理员/校领导 —— sztb:major:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无行级收窄 —— 查询里的 collegeId 只是前端可选过滤条件，不是权限收窄；表无 dept_id，服务层未挂 @DataScope
    //       （刻意保留全量：本接口同时是全仓约 16 处调用点的专业名称字典，收窄会砸掉别院专业的名称映射。
    //        要收窄的筛选下拉走上面的 /options/major）
    @Operation(summary = "查询专业列表", description = "按编码/名称模糊、学院/状态/参评标记精确查询，只返回未删除的。**全校口径，不做行级收窄**——本接口同时被前端当作「专业ID → 专业名」的映射字典使用，需要全量；受限账号要「选一个专业」请改用 /options/major" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:list')")
    @GetMapping("/list")
    public TableDataInfo<OrgMajorVo> list(@Validated OrgMajorQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iOrgMajorService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:major:query；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄 —— 按 majorId + del_flag=0 取单行，换 ID 仍能读到别学院的专业
    @Operation(summary = "查询专业详情", description = "按专业ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:query')")
    @GetMapping("/{majorId}")
    public R<OrgMajorVo> detail(@Parameter(description = "专业ID") @PathVariable Long majorId){
        return iOrgMajorService.detail(majorId);
    }

    // 角色：教务处/学院管理员 —— sztb:major:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做关联完整性校验（所属学院必须存在且未删除）、字典命中与专业编码全局唯一
    @Operation(summary = "新增专业", description = "专业编码全局唯一；默认在招/参评；暂停招生专业可建档不参评（T01-2）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:add')")
    @Log(title = "专业档案", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated OrgMajorCreate create){
        return iOrgMajorService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:major:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做关联/字典校验，并强制专业编码不可改、不允许把专业换到不存在的学院
    @Operation(summary = "修改专业", description = "国家专业目录编码不可修改；删除标志不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:edit')")
    @Log(title = "专业档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated OrgMajorUpdate update){
        return iOrgMajorService.updateMajor(update);
    }

    // 角色：教务处/学院管理员 —— sztb:major:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前做防孤儿守卫（已进入批次参评范围的专业拒绝删除）
    @Operation(summary = "删除专业", description = "逻辑删除（del_flag=2）；已进入批次参评范围的专业拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:major:remove')")
    @Log(title = "专业档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{majorId}")
    public R<?> remove(@Parameter(description = "专业ID") @PathVariable Long majorId){
        return iOrgMajorService.deleteMajor(majorId);
    }
}
