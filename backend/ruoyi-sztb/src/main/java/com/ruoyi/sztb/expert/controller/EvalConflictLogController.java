package com.ruoyi.sztb.expert.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.dto.EvalConflictLogQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalConflictLogBo;
import com.ruoyi.sztb.expert.domain.vo.EvalConflictLogVo;
import com.ruoyi.sztb.expert.convert.EvalConflictLogConvert;
import com.ruoyi.sztb.expert.service.IEvalConflictLogService;

/**
 * 冲突匹配与处置日志（模块 05，D3 ）
 *
 * 只提供查询与新增，不提供修改/删除；冲突证据一旦写入只能追加更正记录。
 *
 * @author yly
 */
@Tag(name = "COI 冲突处置", description = "利益冲突匹配与处置留痕：锁定、重派、人工豁免；日志只可追加")
@RestController
@RequestMapping("/sztb/expert/coi/conflict")
public class EvalConflictLogController extends BaseController
{
    @Autowired
    private EvalConflictLogConvert evalConflictLogConvert;

    @Autowired
    private IEvalConflictLogService evalConflictLogService;

    /**
     * 查询冲突处置日志列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    // 行级：收窄 —— 专家只看本人的冲突记录，教务处/超管不受限（2026-10-12 补，与分配单/评分同一口径）
    @Operation(summary = "查询冲突处置日志列表", description = "按批次/任务/专家/专业/命中来源/处置动作查询，按日志ID倒序；"
            + "响应同时带 expertName / batchName / majorName 展示名称，前端无需再自行映射外键。"
            + "**专家身份登录时只返回本人名下的冲突记录**，管理端（教务处/超管）不受限")
    @PreAuthorize("@ss.hasPermi('sztb:coi:list')")
    @GetMapping("/list")
    public R<PageResult<EvalConflictLogVo>> list(EvalConflictLogQueryDto query)
    {
        EvalConflictLog condition = evalConflictLogConvert.toQueryEntity(query);
        startPage();
        List<EvalConflictLog> list = evalConflictLogService.selectConflictLogList(condition);
        List<EvalConflictLogVo> rows = evalConflictLogConvert.toVoList(list);
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalConflictLogService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询冲突处置日志详情
     *
     * @param id 日志ID
     * @return 冲突日志
     */
    // 行级：收窄 —— 按 ID 直取后做归属校验，改 URL 里的日志ID 也读不到别人的冲突记录
    @Operation(summary = "查询冲突处置日志详情", description = "按日志ID查询只追加的冲突证据记录，"
            + "并带 expertName / batchName / majorName 展示名称。**专家身份下按归属复核**，"
            + "不在本人名下的记录返回业务错误")
    @PreAuthorize("@ss.hasPermi('sztb:coi:query')")
    @GetMapping("/{id}")
    public R<EvalConflictLogVo> getInfo(@Parameter(description = "日志ID") @PathVariable Long id)
    {
        EvalConflictLog conflictLog = evalConflictLogService.selectConflictLogById(id);
        if (conflictLog == null)
        {
            return R.fail("冲突处置日志不存在");
        }
        EvalConflictLogVo vo = evalConflictLogConvert.toVo(conflictLog);
        evalConflictLogService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 新增冲突处置记录
     *
     * @param bo 冲突处置记录
     * @return 操作结果
     */
    @Operation(summary = "新增冲突处置记录", description = "actionTaken=exempted 时必须填豁免理由；传 assignId 时自动联动分配单状态；日志只可追加")
    @PreAuthorize("@ss.hasPermi('sztb:coi:add')")
    @Log(title = "COI 冲突处置", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalConflictLogVo> add(@RequestBody @Valid EvalConflictLogBo bo)
    {
        EvalConflictLog e = evalConflictLogConvert.toEntity(bo);
        evalConflictLogService.insertConflictLog(e);
        EvalConflictLogVo vo = evalConflictLogConvert.toVo(evalConflictLogService.selectConflictLogById(e.getId()));
        evalConflictLogService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }
}