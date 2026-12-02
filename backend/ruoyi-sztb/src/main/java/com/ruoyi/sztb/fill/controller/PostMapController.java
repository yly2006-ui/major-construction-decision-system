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
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.fill.domain.create.PostEnterpriseBatchCreate;
import com.ruoyi.sztb.fill.domain.create.PostMapCreate;
import com.ruoyi.sztb.fill.domain.query.PostEnterpriseQuery;
import com.ruoyi.sztb.fill.domain.query.PostMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.PostEnterpriseVo;
import com.ruoyi.sztb.fill.domain.vo.PostMapVo;
import com.ruoyi.sztb.fill.service.IPostMapService;

/**
 * 岗位图（模块 04 / T04-3）
 *
 * 岗位图回答「对接的产业环节上有什么岗位、岗位要什么人」：核心岗位清单 + 每岗的样本企业
 * （≥3 家达标，不足只黄标不阻断，BR-FILL-03）。岗位→能力点→课程的三级映射在
 * {@link PostCourseMapController}，不在这里。
 *
 * **样本企业没有 edit 接口，这是刻意的**：一行只有「企业 + 佐证」两个可变内容，
 * 改就是删了重挂，多一个 edit 只会让调用方在「改 ent_id 还是改 file_id」上纠结。
 * 前端请用 PUT /sample 做整体替换。
 *
 * **写操作第一行都是编辑守卫**：册子提交后内容锁定（BR-FILL-05）。
 *
 * @author ocy
 */
@Tag(name = "岗位图", description = "岗位图：核心岗位清单 + 每岗样本企业 ≥3 家（BR-FILL-03），样本企业整体替换不提供单行编辑")
@RestController
@RequestMapping("/sztb/fill/postMap")
public class PostMapController extends BaseController {

    @Autowired
    private IPostMapService iPostMapService;

    // 角色：专业负责人/教务处/学院管理员/校领导 —— 四角色全有 sztb:postMap:list；超管直通
    // 行级：visibleError —— 专业负责人只看本专业、学院管理员只看本院，教务处/校领导不受限
    @Operation(summary = "查询岗位清单", description = "按册子/所属链/环节/岗位名查询，返回每岗的样本企业数、达标标记与数据来源标签列表。册子提交锁定后仍可查，此时只作只读展示" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postMap:list')")
    @GetMapping("/list")
    public TableDataInfo<PostMapVo> list(@Validated PostMapQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iPostMapService.pageQuery(query);
    }

    // 角色：四角色全有 sztb:postMap:query（校领导也有，属「查阅类」口径 b）
    // 行级：visibleError —— 按 postId 反查所属册子再复核可见性，换 ID 读不到别专业的岗位
    @Operation(summary = "查询岗位详情", description = "按岗位行ID查询，**含该岗位的样本企业清单**与样本达标状态（<3 家时 sampleOkFlag=false，属于软提醒）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postMap:query')")
    @GetMapping("/{postId}")
    public R<PostMapVo> detail(@Parameter(description = "岗位行ID") @PathVariable Long postId){
        return iPostMapService.detail(postId);
    }

    // 角色：**仅专业负责人**（sztb:postMap:add）；教务处/学院管理员/校领导都没有
    // 行级：editableError —— 须本专业册子且 draft / rejected（BR-FILL-05）；所属链须是本册子已挂接的链
    @Operation(summary = "新增岗位", description = "同一册子内岗位名不能重复（uk_fpm_sub_post 兜底），**所属链必须是本册子已挂接的链**、环节必须属于该链，学历需求与数据来源须命中字典。册子非 draft/rejected 状态时拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postMap:add')")
    @Log(title = "岗位图", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated PostMapCreate create){
        return iPostMapService.create(create);
    }

    // 角色：**仅专业负责人**（sztb:postMap:edit）
    // 行级：editableError —— 同上；学历需求偏离只置 edu_warn_flag 软提醒，不拦截
    @Operation(summary = "修改岗位", description = "改岗位描述/趋势/学历需求等。**学历需求偏离只置 edu_warn_flag 软提醒，不拦截**——这是提示教务处关注，不是阻止专业提交。册子提交锁定后不可改" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postMap:edit')")
    @Log(title = "岗位图", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated PostMapUpdate update){
        return iPostMapService.updatePost(update);
    }

    /**
     * 批量删除：路径变量逗号分隔（形如 {@code /1,2,3}）
     *
     * <p><b>刻意与全仓口径不一致，不是漏改</b>：管理端其余模块的删除接口都收单个 {@code Long}，
     * 本模块这 5 个删除接口收 {@code List<Long>}。原因是岗位/样本企业在页面上是多选表格，
     * 逐行删要发 N 次请求；更关键的是服务层要校验「一次删的多条必须同属一份册子」——
     * 单个 ID 的签名根本没地方表达这件事，那条防越权的校验会连同签名一起丢掉。
     */
    // 角色：**仅专业负责人**（sztb:postMap:remove）
    // 行级：editableError —— 另校验「一次删的多条同属一份册子」；删除是级联动作，连带样本企业与三级映射
    @Operation(summary = "删除岗位", description = "支持批量：路径变量传逗号分隔的岗位行ID。**连带删除该岗位的样本企业与三级映射**，删除是级联动作。册子提交锁定后不可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postMap:remove')")
    @Log(title = "岗位图", businessType = BusinessType.DELETE)
    @DeleteMapping("/{postIds}")
    public R<?> remove(@Parameter(description = "岗位行ID集合（逗号分隔）") @PathVariable List<Long> postIds){
        return iPostMapService.remove(postIds);
    }

    // 角色：四角色全有 sztb:postEnterprise:list
    // 行级：visibleError —— 样本企业表没有 submission_id，按 post_id 反查父岗位再复核可见性
    @Operation(summary = "查询岗位样本企业列表", description = "样本企业按 post_id 挂在岗位行下（该表没有 submission_id），按岗位或企业查询。**每岗 ≥3 家达标（BR-ENT-04）**，样本必须从企业库选择" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postEnterprise:list')")
    @GetMapping("/sample/list")
    public TableDataInfo<PostEnterpriseVo> sampleList(@Validated PostEnterpriseQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iPostMapService.pageSample(query);
    }

    // 角色：**仅专业负责人**（sztb:postEnterprise:add，增与改共用同一个串——本资源没有独立 edit 权限点）
    // 行级：editableError —— 须本专业册子且 draft / rejected；语义是「整体替换」，传空列表即清空
    @Operation(summary = "整体替换岗位样本企业", description = "**语义是「这就是该岗位当前的样本企业全集」**：先清空再按传入顺序重挂，比逐个增删更贴合前端「多选企业后一次保存」的交互，也天然处理了取消勾选。传空列表表示清空该岗全部样本。企业必须来自企业库，重复企业会被去重。册子提交锁定后拒绝写入" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postEnterprise:add')")
    @Log(title = "岗位图-样本企业", businessType = BusinessType.UPDATE)
    @PutMapping("/sample")
    public R<?> replaceSample(@RequestBody @Validated PostEnterpriseBatchCreate batch){
        return iPostMapService.replaceSamples(batch);
    }

    /**
     * 批量删除：路径变量逗号分隔（形如 {@code /1,2,3}）
     *
     * <p>与 {@link #remove(List)} 同一处刻意的例外，理由见那里的注释。
     */
    // 角色：**仅专业负责人**（sztb:postEnterprise:remove）
    // 行级：editableError —— 另校验「一次删的多条同属一份册子」；删完回填父岗位样本统计
    @Operation(summary = "删除样本企业", description = "支持批量：路径变量传逗号分隔的样本行ID。**删完要回写父岗位的 sample_count / sample_ok_flag**，把原本达标的岗位打回未达标——这是正常的联动。册子提交锁定后不可删" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:postEnterprise:remove')")
    @Log(title = "岗位图-样本企业", businessType = BusinessType.DELETE)
    @DeleteMapping("/sample/{ids}")
    public R<?> removeSample(@Parameter(description = "样本行ID集合（逗号分隔）") @PathVariable List<Long> ids){
        return iPostMapService.removeSample(ids);
    }
}
