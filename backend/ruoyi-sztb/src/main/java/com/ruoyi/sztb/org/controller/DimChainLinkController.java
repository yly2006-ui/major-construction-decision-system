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
import com.ruoyi.sztb.org.domain.create.DimChainLinkCreate;
import com.ruoyi.sztb.org.domain.query.DimChainLinkQuery;
import com.ruoyi.sztb.org.domain.update.DimChainLinkUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainLinkVo;
import com.ruoyi.sztb.org.service.IDimChainLinkService;

/**
 * 产业链环节（模块 01，BR-CHAIN-02）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "产业链环节", description = "环节序列：增删改查（同链内环节名唯一；被企业挂链的环节拒绝删除）")
@RestController
@RequestMapping("/sztb/org/chainLink")
public class DimChainLinkController extends BaseController {

    @Autowired
    private IDimChainLinkService iDimChainLinkService;

    // 角色：教务处/学院管理员/校领导 —— sztb:chainLink:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 环节主数据全校共享，list 只按传入的产业链/环节名/状态过滤（固定 del_flag=0）
    @Operation(summary = "查询环节列表", description = "按产业链精确、环节名模糊查询，按 link_order 升序返回" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainLink:list')")
    @GetMapping("/list")
    public TableDataInfo<DimChainLinkVo> list(@Validated DimChainLinkQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimChainLinkService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:chainLink:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按 linkId 直查未删除行（del_flag=0），不存在的返回业务错误
    @Operation(summary = "查询环节详情", description = "按环节ID查询，不存在的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainLink:query')")
    @GetMapping("/{linkId}")
    public R<DimChainLinkVo> detail(@Parameter(description = "环节ID") @PathVariable Long linkId){
        return iDimChainLinkService.detail(linkId);
    }

    // 角色：教务处/学院管理员 —— sztb:chainLink:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作校验所属产业链存在（逻辑外键）与同链内环节名唯一，新增后同步链的环节数冗余计数
    @Operation(summary = "新增环节", description = "同链内环节名唯一；新增后同步产业链环节数冗余计数" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainLink:add')")
    @Log(title = "产业链环节", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimChainLinkCreate create){
        return iDimChainLinkService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:chainLink:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；按 linkId 取未删除行（del_flag=0），环节不允许变更所属链，改名时同链查重
    @Operation(summary = "修改环节", description = "环节不允许变更所属产业链；删除标志不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainLink:edit')")
    @Log(title = "产业链环节", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimChainLinkUpdate update){
        return iDimChainLinkService.updateChainLink(update);
    }

    // 角色：教务处/学院管理员 —— sztb:chainLink:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；逻辑删除（del_flag=2）前校验该环节未被企业挂链引用（防孤儿），删后同步链的环节数
    @Operation(summary = "删除环节", description = "逻辑删除（del_flag=2，审计留痕）；被企业挂接的环节拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chainLink:remove')")
    @Log(title = "产业链环节", businessType = BusinessType.DELETE)
    @DeleteMapping("/{linkId}")
    public R<?> remove(@Parameter(description = "环节ID") @PathVariable Long linkId){
        return iDimChainLinkService.deleteChainLink(linkId);
    }
}
