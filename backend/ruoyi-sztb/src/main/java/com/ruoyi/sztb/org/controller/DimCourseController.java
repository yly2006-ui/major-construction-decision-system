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
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.org.domain.create.DimCourseCreate;
import com.ruoyi.sztb.org.domain.query.DimCourseQuery;
import com.ruoyi.sztb.org.domain.update.DimCourseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCourseVo;
import com.ruoyi.sztb.org.service.IDimCourseService;

/**
 * 课程主数据（模块 01，T01-1）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "课程主数据", description = "三维映射第三级：增删改查（专业+课程编码联合唯一；被映射引用时拒绝删除）")
@RestController
@RequestMapping("/sztb/org/course")
public class DimCourseController extends BaseController {

    @Autowired
    private IDimCourseService iDimCourseService;

    // 角色：教务处/学院管理员/校领导 —— sztb:course:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 课程主数据全校共享，list 只按传入的编码/名称/专业/类型/级别/来源/状态过滤（固定 del_flag=0）
    @Operation(summary = "查询课程列表", description = "按编码/名称模糊、专业/类型/级别/来源/状态精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:course:list')")
    @GetMapping("/list")
    public TableDataInfo<DimCourseVo> list(@Validated DimCourseQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimCourseService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:course:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按 courseId 直查未删除行（del_flag=0），已删除的一律视为不存在
    @Operation(summary = "查询课程详情", description = "按课程ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:course:query')")
    @GetMapping("/{courseId}")
    public R<DimCourseVo> detail(@Parameter(description = "课程ID") @PathVariable Long courseId){
        return iDimCourseService.detail(courseId);
    }

    // 角色：教务处/学院管理员 —— sztb:course:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作校验归属专业存在（majorId=0 为校级公共课）、学分区间与「专业+课程编码」唯一
    @Operation(summary = "新增课程", description = "majorId=0 表示校级公共课；专业+课程编码联合唯一；学分 0.5~20" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:course:add')")
    @Log(title = "课程主数据", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimCourseCreate create){
        return iDimCourseService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:course:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；按 courseId 取未删除行（del_flag=0），课程编码不可修改，专业变更时查重
    @Operation(summary = "修改课程", description = "课程编码不可修改（被三维映射引用）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:course:edit')")
    @Log(title = "课程主数据", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimCourseUpdate update){
        return iDimCourseService.updateCourse(update);
    }

    // 角色：教务处/学院管理员 —— sztb:course:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；逻辑删除（del_flag=2）前校验该课程未被三维映射引用（防孤儿）
    @Operation(summary = "删除课程", description = "逻辑删除（del_flag=2）；被三维映射引用时拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:course:remove')")
    @Log(title = "课程主数据", businessType = BusinessType.DELETE)
    @DeleteMapping("/{courseId}")
    public R<?> remove(@Parameter(description = "课程ID") @PathVariable Long courseId){
        return iDimCourseService.deleteCourse(courseId);
    }
}
