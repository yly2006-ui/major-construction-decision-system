package com.ruoyi.sztb.snapshot.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.dto.EvalSnapshotQueryDto;
import com.ruoyi.sztb.snapshot.domain.vo.EvalSnapshotVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegritySummaryVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegrityVo;
import com.ruoyi.sztb.snapshot.convert.EvalSnapshotConvert;
import com.ruoyi.sztb.snapshot.service.IEvalSnapshotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 快照管理（模块 06）
 *
 * 快照只 INSERT、永不 UPDATE——因此本控制器没有修改接口，删除也一概不提供。
 *
 * @author yly
 */
@Tag(name = "快照管理", description = "年度数据快照：冻结、列表、详情；只读不可改")
@RestController
@RequestMapping("/sztb/snapshot")
public class EvalSnapshotController extends BaseController
{
    @Autowired
    private EvalSnapshotConvert evalSnapshotConvert;

    @Autowired
    private IEvalSnapshotService evalSnapshotService;

    /**
     * 冻结快照
     *
     * @param submissionId 提报册ID
     * @return 新建的快照
     */
    @Operation(summary = "冻结快照", description = "把册子当时的评分摘要与参数值打包为 payload_json 并算 SHA-256；"
            + "版本号取参数 snapshot.date（同日同册只能冻结一次）；冻结后回填册子的 snapshot_id；"
            + "需册子已通过学院初审（状态 locked）")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:freeze')")
    @Log(title = "快照管理", businessType = BusinessType.INSERT)
    @PostMapping("/freeze/{submissionId}")
    public R<EvalSnapshotVo> freeze(@Parameter(description = "提报册ID") @PathVariable Long submissionId)
    {
        EvalSnapshotVo vo = evalSnapshotConvert.toVo(evalSnapshotService.freeze(submissionId));
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalSnapshotService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 解除冻结（教务可回退）
     *
     * @param submissionId 提报册ID
     * @return 被删除的快照
     */
    @Operation(summary = "解除冻结（回退）", description = "删除最新快照并清空册子 snapshot_id，恢复册子可修改状态；"
            + "高危回退操作，审计记敏感；回退后可重新冻结。仅教务处可操作")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:unfreeze')")
    @Log(title = "快照管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/freeze/{submissionId}")
    public R<EvalSnapshotVo> unfreeze(@Parameter(description = "提报册ID") @PathVariable Long submissionId)
    {
        EvalSnapshotVo vo = evalSnapshotConvert.toVo(evalSnapshotService.unfreeze(submissionId));
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalSnapshotService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 校验单条快照的完整性
     *
     * <p>只读操作，不落审计：它不改变任何数据，只是把「库里原文」重新算一次 hash 与登记值比对。
     * 权限复用 {@code sztb:snapshot:list}——能看快照的人就该能验证自己看到的东西是不是原件。
     *
     * @param snapshotId 快照ID
     * @return 校验结果
     */
    @Operation(summary = "校验单条快照完整性", description = "读回 payload_json 原文重算 SHA-256，与 payload_hash 比对；"
            + "返回 MATCH / MISMATCH / LEGACY / NO_HASH / NO_PAYLOAD。LEGACY 指 2026-11-02 之前的早期格式，不做真伪判定")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:list')")
    @GetMapping("/verify/{snapshotId}")
    public R<SnapshotIntegrityVo> verify(@Parameter(description = "快照ID") @PathVariable Long snapshotId)
    {
        return R.ok(evalSnapshotService.verifyIntegrity(snapshotId));
    }

    /**
     * 批量校验快照完整性
     *
     * <p>只回不一致的明细：一致的只计数，避免几十条正常记录把响应撑满，
     * 也避免看的人把「列表很长」误读成「问题很多」。
     *
     * @param batchId 批次ID，为空表示全量校验
     * @return 汇总结果
     */
    @Operation(summary = "批量校验快照完整性", description = "按批次或全量校验，只返回不一致明细；"
            + "全量超过 2000 条时要求按批次校验，不做静默截断")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:list')")
    @GetMapping("/verify")
    public R<SnapshotIntegritySummaryVo> verifyBatch(
            @Parameter(description = "批次ID，为空表示全量") @RequestParam(required = false) Long batchId)
    {
        return R.ok(evalSnapshotService.verifyIntegrityBatch(batchId));
    }

    /**
     * 查询快照列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询快照列表", description = "按批次/专业/册子/版本号查询，最新在前")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:list')")
    @GetMapping("/list")
    public R<PageResult<EvalSnapshotVo>> list(EvalSnapshotQueryDto query)
    {
        EvalSnapshot condition = evalSnapshotConvert.toQueryEntity(query);
        startPage();
        List<EvalSnapshot> list = evalSnapshotService.selectSnapshotList(condition);
        List<EvalSnapshotVo> rows = evalSnapshotConvert.toVoList(list);
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalSnapshotService.fillDisplayNames(rows);
        // 规则分档位在快照表里恒为空（算分在定格之后），按 snapshot_id 从规则分表补值
        evalSnapshotService.fillRuleLevels(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询快照详情（含载荷）
     *
     * @param snapshotId 快照ID
     * @return 快照记录
     */
    @Operation(summary = "查询快照详情", description = "含 payload_json 整包与 SHA-256 校验值，冻结后不可改")
    @PreAuthorize("@ss.hasPermi('sztb:snapshot:list')")
    @GetMapping("/{snapshotId}")
    public R<EvalSnapshotVo> getInfo(@Parameter(description = "快照ID") @PathVariable Long snapshotId)
    {
        EvalSnapshot snapshot = evalSnapshotService.selectSnapshotById(snapshotId);
        if (snapshot == null)
        {
            return R.fail("快照不存在");
        }
        EvalSnapshotVo vo = evalSnapshotConvert.toVo(snapshot);
        evalSnapshotService.fillDisplayNames(List.of(vo));
        // 规则分档位在快照表里恒为空（算分在定格之后），按 snapshot_id 从规则分表补值
        evalSnapshotService.fillRuleLevels(List.of(vo));
        return R.ok(vo);
    }
}