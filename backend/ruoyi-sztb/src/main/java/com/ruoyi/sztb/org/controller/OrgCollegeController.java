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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.org.domain.create.OrgCollegeCreate;
import com.ruoyi.sztb.org.domain.query.OrgCollegeQuery;
import com.ruoyi.sztb.org.domain.update.OrgCollegeUpdate;
import com.ruoyi.sztb.org.domain.vo.CollegeDeanOptionVo;
import com.ruoyi.sztb.org.domain.vo.CollegeDeptOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgCollegeVo;
import com.ruoyi.sztb.org.service.IOrgCollegeService;

/**
 * 学院组织（模块 01，T01-1）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "学院组织", description = "学院主数据：增删改查（删除为逻辑删除，学院下有专业时拒绝）")
@RestController
@RequestMapping("/sztb/org/college")
public class OrgCollegeController extends BaseController {

    @Autowired
    private IOrgCollegeService iOrgCollegeService;

    // 角色：教务处/学院管理员 —— sztb:college:query；超管直通（校领导/专业负责人都没有）
    // 行级：**刻意不收窄** —— 部门是全校共用主数据，映射部门下拉必须给全量，不能让登录人的数据权限把候选切掉
    // 路径 /options/xxx 段数为 2，与下面的 /{collegeId}（1 段）不会互相抢匹配
    @Operation(summary = "部门下拉选项", description = "学院表单「部门ID」的候选：未删除的 sys_dept，排除树根（parent_id=0）与「专家库」。平铺列表、不带 parentId、不分页；下拉里只显示部门名，选中值写 org_college.dept_id。新增学院时若留空，后端会自己在树根下建同名部门，本列表只用于「改挂到已有部门」这条路径" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:query')")
    @GetMapping("/options/dept")
    public R<List<CollegeDeptOptionVo>> deptOptions(){
        return iOrgCollegeService.deptOptions();
    }

    // 角色：教务处 —— sztb:college:edit；超管直通（比 /options/dept 严一档：候选里带账号登录名，
    //       而 college_admin 角色里有一批彼此平行的学院管理员账号，不下发给学院管理员自己看）
    // 行级：★ 2026-10-10 起按学院收窄 —— 候选只含「本学院的（sys_user_ext.college_id 等于传参）
    //       与尚未绑定任何学院的」账号，别的学院的学院管理员不再出现；collegeId 必传（缺了无法判
    //       「本学院」，宁可 400 也不退回全量）。
    //       前端「修改学院」弹窗仍是从 /sztb/support/user-role/bindings 拿全量后在本地按
    //       roleKey='college_admin' 过滤（index.vue deanOptions），要吃到本接口的收窄需改调本接口；
    //       那条全量映射不能撤 —— 学院列表表格里别院的学院管理员姓名靠它把 user_id 翻成姓名，
    //       两条用途不同，不要互换（同 DqTicketController「筛选候选 vs 名称字典」的口径）
    // 措辞：库列名 dean_user_id / Java 字段 deanUserId 是建库时的历史命名，存的人是「学院管理员」
    //       （角色 college_admin）。108 dean「院长」角色已于 2026-09-27 废除，本项目没有独立院长角色，
    //       所以面向用户与 Swagger 的文案一律写「学院管理员」，只有路径与方法名沿用 dean（见上方口径）
    @Operation(summary = "学院管理员下拉选项（按学院收窄）", description = "学院表单「学院管理员用户ID（deanUserId）」的候选：已授 college_admin 角色、未删除、**且属于该学院**的账号（绑定该学院或尚未绑定任何学院），含显示名/登录名/账号状态，不分页。**collegeId 必传**：缺参报错，不会退回全校候选。该学院当前已填的 deanUserId 若不在候选里（已改绑到别院、停用或角色被改过）仍会补进列表末尾（这条不满足候选口径，前端按需置灰）。选中值写 org_college.dean_user_id" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:edit')")
    @GetMapping("/options/dean")
    public R<List<CollegeDeanOptionVo>> deanOptions(@Parameter(description = "学院ID（必传）：候选按该学院收窄，并据此把该学院当前已填的学院管理员兜底并进候选") @RequestParam("collegeId") Long collegeId){
        return iOrgCollegeService.deanOptions(collegeId);
    }

    // 角色：教务处/学院管理员/校领导 —— sztb:college:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无行级收窄 —— org_college.dept_id 只是若依 @DataScope 的预留挂接点，服务实现与 Mapper 均未挂 @DataScope、也未按 dept_id 拼条件，学院管理员实际能看到全部学院
    @Operation(summary = "查询学院列表", description = "按编码/名称模糊、状态精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:list')")
    @GetMapping("/list")
    public TableDataInfo<OrgCollegeVo> list(@Validated OrgCollegeQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iOrgCollegeService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:college:query；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄 —— 按 collegeId + del_flag=0 取单行，换 ID 仍能读到别的学院
    @Operation(summary = "查询学院详情", description = "按学院ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:query')")
    @GetMapping("/{collegeId}")
    public R<OrgCollegeVo> detail(@Parameter(description = "学院ID") @PathVariable Long collegeId){
        return iOrgCollegeService.detail(collegeId);
    }

    // 角色：教务处/学院管理员 —— sztb:college:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作做字段校验、学院编码全局唯一（uk_college_code，含已逻辑删除的行），
    //       并在同一事务内联动 sys_dept：deptId 留空则自动建同名部门，传了则校验后沿用
    @Operation(summary = "新增学院", description = "学院编码全局唯一；deptId 留空时自动在若依部门树根(100)下建同名部门并回填，传了则沿用指定部门" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:add')")
    @Log(title = "学院组织", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated OrgCollegeCreate create){
        return iOrgCollegeService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:college:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作做字段校验、强制学院编码不可改；
    //       改名时若映射部门当前名与学院改前名一致，同事务内同步改部门名（判据防误改人工部门）
    @Operation(summary = "修改学院", description = "学院编码不可修改；删除标志不可通过本接口改动；改名时同步更新同名映射部门名" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:edit')")
    @Log(title = "学院组织", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated OrgCollegeUpdate update){
        return iOrgCollegeService.updateCollege(update);
    }

    // 角色：教务处/学院管理员 —— sztb:college:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前做防孤儿守卫（学院下仍有专业时拒绝）
    @Operation(summary = "删除学院", description = "逻辑删除（del_flag=2）；学院下有专业时拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:college:remove')")
    @Log(title = "学院组织", businessType = BusinessType.DELETE)
    @DeleteMapping("/{collegeId}")
    public R<?> remove(@Parameter(description = "学院ID") @PathVariable Long collegeId){
        return iOrgCollegeService.deleteCollege(collegeId);
    }
}
