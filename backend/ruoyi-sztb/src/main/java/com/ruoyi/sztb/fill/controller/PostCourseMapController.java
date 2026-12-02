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
import com.ruoyi.sztb.fill.domain.create.PostCourseMapCreate;
import com.ruoyi.sztb.fill.domain.query.PostCourseMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostCourseMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.CapabilityPointOptionVo;
import com.ruoyi.sztb.fill.domain.vo.CourseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.PostCourseMapVo;
import com.ruoyi.sztb.fill.service.IPostCourseMapService;

/**
 * 岗位→能力点→课程三级映射（模块 04 / T04-5）
 *
 * 这是「知识模块 / 技能模块 / 核心课程」三列的落点：能力点用
 * dim_capability_point.cap_type 区分知识/技能，课程是第三级。
 *
 * **course_id 用 0 表示「暂无对应课程」而不是 null**：库里该列是 NOT NULL DEFAULT 0，
 * 原设计允许可空会让唯一键 (post_id, cap_id, course_id) 对 NULL 行失效
 * （MySQL 唯一索引不约束 NULL，同一组合能插无限行）。因此写入与下拉选项都遵守 0 哨兵约定。
 *
 * **支撑程度为「缺」时缺口动作用必填**（BR-FILL-03），且 is_gap_flag 由服务层按支撑程度
 * 回填，不接受前端传入——这个标记会汇入能力表课程维度，让前端能改等于让填报结果可被伪造。
 *
 * **写操作第一行都是编辑守卫**：册子提交后内容锁定（BR-FILL-05）。
 *
 * @author ocy
 */
@Tag(name = "岗位课程映射", description = "岗位→能力点→课程三级映射：支撑程度为「缺」时缺口动作必填，course_id=0 表示暂无对应课程（BR-FILL-03）")
@RestController
@RequestMapping("/sztb/fill/postCourseMap")
public class PostCourseMapController extends BaseController {

    @Autowired
    private IPostCourseMapService iPostCourseMapService;

    // 角色：专业负责人/教务处/学院管理员/校领导 —— 四角色全有 sztb:postCourseMap:list；超管直通
    // 行级：visibleError —— 本表自带 submission_id，直接按册子收窄
    @Operation(summary = "查询三级映射列表", description = "按册子/岗位/能力点/课程/支撑程度查询，返回每行的 is_gap_flag 缺口标记。**is_gap_flag 由服务层按支撑程度回填**，不接受查询方指定；该标记会汇入能力表课程维度缺口汇总" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:list')")
    @GetMapping("/list")
    public TableDataInfo<PostCourseMapVo> list(@Validated PostCourseMapQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iPostCourseMapService.pageQuery(query);
    }

    // 角色：四角色全有 sztb:postCourseMap:query（校领导也有，属「查阅类」口径 b）
    // 行级：visibleError —— 按 mapId 反查所属册子再复核可见性
    @Operation(summary = "查询三级映射详情", description = "按映射行ID查询。返回的 courseId 可能为 0（哨兵值，含义是「暂无对应课程」），前端渲染时应显示文案而不是去课程表里找 0 号" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:query')")
    @GetMapping("/{mapId}")
    public R<PostCourseMapVo> detail(@Parameter(description = "映射行ID") @PathVariable Long mapId){
        return iPostCourseMapService.detail(mapId);
    }

    // 角色：**仅专业负责人**（sztb:postCourseMap:add）；教务处/学院管理员/校领导都没有
    // 行级：editableError —— 须本专业册子且 draft / rejected（BR-FILL-05）
    @Operation(summary = "新增三级映射", description = "岗位必须属于该册子、能力点必须存在、课程必须存在（**courseId=0 除外**，0 表示暂无对应课程）、支撑程度须命中字典、**支撑程度为 gap 时缺口动作必填**、同一岗位下 (cap_id, course_id) 组合不能重复。册子非 draft/rejected 状态时拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:add')")
    @Log(title = "岗位课程映射", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated PostCourseMapCreate create){
        return iPostCourseMapService.create(create);
    }

    // 角色：**仅专业负责人**（sztb:postCourseMap:edit）
    // 行级：editableError —— 同上；is_gap_flag 不可通过本接口改动，服务层按支撑程度重算
    @Operation(summary = "修改三级映射", description = "改支撑程度与缺口动作。支撑程度改成 gap 时缺口动作必填；**is_gap_flag 不可通过本接口改动**，服务层按支撑程度重算。册子提交锁定后不可改" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:edit')")
    @Log(title = "岗位课程映射", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated PostCourseMapUpdate update){
        return iPostCourseMapService.updateMap(update);
    }

    /**
     * 批量删除：路径变量逗号分隔（形如 {@code /1,2,3}）
     *
     * <p><b>刻意与全仓口径不一致，不是漏改</b>：管理端其余模块的删除接口都收单个 {@code Long}，
     * 本模块这 5 个删除接口收 {@code List<Long>}。原因是映射行在页面上是多选表格，
     * 逐行删要发 N 次请求；更关键的是服务层要校验「一次删的多条必须同属一份册子」——
     * 单个 ID 的签名根本没地方表达这件事，那条防越权的校验会连同签名一起丢掉。
     */
    // 角色：**仅专业负责人**（sztb:postCourseMap:remove）
    // 行级：editableError —— 另校验「一次删的多条同属一份册子」；删完刷新 is_gap_flag 与能力表缺口汇总
    @Operation(summary = "删除三级映射", description = "支持批量：路径变量传逗号分隔的映射行ID。**删完要刷新 is_gap_flag 与能力表课程维度缺口汇总**。册子提交锁定后不可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:remove')")
    @Log(title = "岗位课程映射", businessType = BusinessType.DELETE)
    @DeleteMapping("/{mapIds}")
    public R<?> remove(@Parameter(description = "映射行ID集合（逗号分隔）") @PathVariable List<Long> mapIds){
        return iPostCourseMapService.remove(mapIds);
    }

    // 角色：四角色全有 sztb:postCourseMap:list（注意本资源的下拉走 list 串，不是 query）
    // 行级：**刻意不收窄** —— 按 majorId 过滤的主数据，与册子可见性无关
    @Operation(summary = "能力点下拉选项", description = "按专业过滤，**含专业自填的能力点**（不只是通用能力库），供三级映射的「能力点」列选择。能力点的知识/技能分类由 cap_type 区分" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:list')")
    @GetMapping("/options/capabilityPoint")
    public R<List<CapabilityPointOptionVo>> capabilityPointOptions(@Parameter(description = "专业ID") @RequestParam("majorId") Long majorId){
        return iPostCourseMapService.capabilityPointOptions(majorId);
    }

    // 角色：同 /options/capabilityPoint —— 四角色全有 sztb:postCourseMap:list
    // 行级：**刻意不收窄**；返回值第一项固定是 courseId=0 的哨兵选项
    @Operation(summary = "课程下拉选项", description = "按专业过滤的课程清单。**返回值第一项固定是 courseId=0、「暂无对应课程」**——这不是脏数据，是让前端能表达「支撑程度为缺、暂时没有对应课程」这种真实情况（库里 course_id 是 NOT NULL DEFAULT 0，用 0 当哨兵而非 null，否则唯一键会对 NULL 行失效）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postCourseMap:list')")
    @GetMapping("/options/course")
    public R<List<CourseOptionVo>> courseOptions(@Parameter(description = "专业ID") @RequestParam("majorId") Long majorId){
        return iPostCourseMapService.courseOptions(majorId);
    }
}
