package com.ruoyi.sztb.support.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;
import com.ruoyi.sztb.support.domain.dto.BizAuditLogQueryDto;
import com.ruoyi.sztb.support.domain.vo.BizAuditLogVo;
import com.ruoyi.sztb.support.convert.BizAuditLogConvert;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 审计日志
 *
 * 只提供查询：本表只可追加，应用层不开放修改与删除入口。
 *
 * @author yly
 */
@Tag(name = "审计日志", description = "统一审计日志查询（只读，不可改删）")
@RestController
@RequestMapping("/sztb/audit")
public class BizAuditLogController extends BaseController
{
    @Autowired
    private BizAuditLogConvert bizAuditLogConvert;

    @Autowired
    private IBizAuditService bizAuditService;

    /**
     * 查询审计日志列表
     *
     * @param query 查询条件（bizModule / action / bizType / bizId / operatorUserId / sensitiveFlag）
     * @return 分页列表
     */
    @Operation(summary = "查询审计日志列表", description = "按模块/动作/业务对象/操作人/是否敏感查询，按操作时间倒序")
    @PreAuthorize("@ss.hasPermi('sztb:audit:list')")
    @GetMapping("/list")
    public R<PageResult<BizAuditLogVo>> list(BizAuditLogQueryDto query)
    {
        BizAuditLog condition = bizAuditLogConvert.toQueryEntity(query);
        startPage();
        List<BizAuditLog> list = bizAuditService.selectAuditLogList(condition);
        List<BizAuditLogVo> rows = bizAuditLogConvert.toVoList(list);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询审计日志详情
     *
     * @param id 日志ID
     * @return 审计日志
     */
    @Operation(summary = "查询审计日志详情", description = "按日志ID查询，含变更前/后 JSON 快照")
    @PreAuthorize("@ss.hasPermi('sztb:audit:query')")
    @GetMapping("/{id}")
    public R<BizAuditLogVo> getInfo(@Parameter(description = "日志ID") @PathVariable Long id)
    {
        BizAuditLog auditLog = bizAuditService.selectAuditLogById(id);
        if (auditLog == null)
        {
            return R.fail("审计日志不存在");
        }
        return R.ok(bizAuditLogConvert.toVo(auditLog));
    }
}