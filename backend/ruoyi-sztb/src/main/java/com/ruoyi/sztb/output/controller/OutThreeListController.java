package com.ruoyi.sztb.output.controller;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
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
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.sztb.output.service.IOutThreeListService;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.entity.OutThreeListItem;
import com.ruoyi.sztb.output.domain.dto.OutThreeListQueryDto;
import com.ruoyi.sztb.output.domain.dto.OutThreeListItemUpdate;
import com.ruoyi.sztb.output.domain.vo.OutThreeListItemVo;
import com.ruoyi.sztb.output.domain.vo.OutThreeListVo;
import com.ruoyi.sztb.output.convert.OutThreeListConvert;
import com.ruoyi.sztb.output.convert.OutThreeListItemConvert;
import lombok.extern.slf4j.Slf4j;
/**
 * 三张清单（模块 07 输出与决策执行）
 *
 * @author yly
 */
@Slf4j
@Tag(name = "三张清单", description = "审定结论按类别汇总的三份报送清单（清单头 + 专业条目）：生成、导出、锁定")
@RestController
@RequestMapping("/sztb/output/lists")
public class OutThreeListController extends BaseController
{
    /** 清单主体映射（out_three_list）：查询条件 → 实体、实体 → 响应 */
    @Autowired
    private OutThreeListConvert outThreeListConvert;

    /** 清单条目映射（out_three_list_item）：详情里的条目列表 → 响应 */
    @Autowired
    private OutThreeListItemConvert outThreeListItemConvert;

    @Autowired
    private IOutThreeListService outThreeListService;

    /**
     * 查询三张清单列表
     *
     * @return 结果
     */
    @Operation(summary = "查询清单列表", description = "返回三张清单的**清单头**（重点强化 / 升级培育 / 限制撤销各一行），"
            + "只有批次 / 学年 / 类型 / 状态 / 条目数 / 版本 / 水印等元信息，**不含专业条目**；"
            + "要看具体专业请调详情接口")
    @PreAuthorize("@ss.hasPermi('sztb:list:list')")
    @GetMapping("/list")
    public R<PageResult<OutThreeListVo>> list(OutThreeListQueryDto query)
    {
        OutThreeList condition = outThreeListConvert.toQueryEntity(query);
        startPage();
        List<OutThreeList> list = outThreeListService.selectList(condition);
        List<OutThreeListVo> rows = outThreeListConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        outThreeListService.fillListDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询清单详情（含条目列表）
     *
     * @return 结果
     */
    @Operation(summary = "查询清单详情", description = "返回 {list: 清单头, items: 条目列表}。"
            + "专业名、入清单理由、建设方向、支持措施、处置方式都在 items[] 里——**导出与打印请取这里的 items**")
    @PreAuthorize("@ss.hasPermi('sztb:list:query')")
    @GetMapping("/{listId}")
    @SuppressWarnings("unchecked")
    public R<Map<String, Object>> getInfo(@Parameter(description = "listId") @PathVariable Long listId)
    {
        if (listId == null)
        {
            return R.fail("清单ID不能为空");
        }
        Map<String, Object> detail = outThreeListService.selectDetail(listId);
        // 详情返回的是 Map，主体与条目分别走各自聚合的映射接口，再按 ID 批量补展示名称
        OutThreeListVo listVo = outThreeListConvert.toVo((OutThreeList) detail.get("list"));
        List<OutThreeListItemVo> itemVos =
                outThreeListItemConvert.toVoList((List<OutThreeListItem>) detail.get("items"));
        outThreeListService.fillListDisplayNames(List.of(listVo));
        outThreeListService.fillItemDisplayNames(itemVos);
        detail.put("list", listVo);
        detail.put("items", itemVos);
        return R.ok(detail);
    }

    /**
     * 按批次生成三张清单（取已审定结论）
     *
     * @return 结果
     */
    @Operation(summary = "生成三张清单", description = "按批次汇总**已审定**（final_category 非空）的结论，"
            + "按类别归入三张清单；某一类没有成员则不出该清单（可能只生成一两张）。"
            + "**培育观察（incubating）不进任何清单**；整批全是培育观察时直接报业务错（无清单可生成，属正常口径非故障）。"
            + "⚠️ 一个批次只能生成一次，重复调用会被拒（1.0 不支持解锁重做）")
    @PreAuthorize("@ss.hasPermi('sztb:list:generate')")
    @Log(title = "三张清单", businessType = BusinessType.INSERT)
    @PostMapping("/generate/{batchId}")
    public R<List<OutThreeListVo>> generate(@Parameter(description = "batchId") @PathVariable Long batchId)
    {
        List<OutThreeList> lists = outThreeListService.generate(batchId);
        List<OutThreeListVo> rows = outThreeListConvert.toVoList(lists);
        outThreeListService.fillListDisplayNames(rows);
        return R.ok(rows, "已生成 " + lists.size() + " 张清单");
    }

    /**
     * 补录/修改清单条目（锁定前）
     *
     * @return 结果
     */
    @Operation(summary = "修改清单条目", description = "生成清单时已按产业图带出建设/升级方向初稿、按结论类别带出拟支持措施；"
            + "**处置方式必须由教务处在这里选定**，选「暂停招生」且年份为空时自动按学年带出。"
            + "传 null 的字段不改，传空串清空。清单锁定后不可再改。")
    @PreAuthorize("@ss.hasPermi('sztb:list:generate')")
    @Log(title = "三张清单", businessType = BusinessType.UPDATE)
    @PutMapping("/{listId}/items/{itemId}")
    public R<Void> updateItem(@Parameter(description = "listId") @PathVariable Long listId,
            @Parameter(description = "itemId") @PathVariable Long itemId,
            @RequestBody OutThreeListItemUpdate update)
    {
        outThreeListService.updateItem(listId, itemId, update);
        return R.ok(null, "保存成功");
    }

    /**
     * 锁定清单，之后条目不可改
     *
     * @return 结果
     */
    @Operation(summary = "锁定清单", description = "锁定即定稿，此后清单条目不可再改；记录锁定人与锁定时间。"
            + "⚠️ 重复锁定会被拒，且 1.0 没有解锁入口（解锁二级审批已收口）——锁之前请确认内容无误")
    @PreAuthorize("@ss.hasPermi('sztb:list:lock')")
    @Log(title = "三张清单", businessType = BusinessType.UPDATE)
    @PutMapping("/{listId}/lock")
    public R<Void> lock(@Parameter(description = "listId") @PathVariable Long listId)
    {
        outThreeListService.lock(listId);
        return R.ok(null, "锁定成功");
    }

    /**
     * 登记报送导出文件（文件本体走附件接口）
     *
     * @return 结果
     */
    @Operation(summary = "登记报送导出件", description = "把已导出的报送文件登记到清单上（写 export_file_id + 审计留痕），"
            + "**本接口不生成文件**，fileId 可空（只标记导出过）。要文件请调 GET /{listId}/export 由后端直出")
    @PreAuthorize("@ss.hasPermi('sztb:list:export')")
    @Log(title = "三张清单", businessType = BusinessType.UPDATE)
    @PutMapping("/{listId}/export")
    public R<Void> export(@Parameter(description = "listId") @PathVariable Long listId, @Parameter(description = "fileId") @RequestParam(required = false) Long fileId)
    {
        outThreeListService.markExported(listId, fileId);
        return R.ok(null, "登记成功");
    }

    @Operation(summary = "导出清单 Excel（后端直出）",
            description = "返回带版本号与水印的 .xlsx：大标题 / 报送信息行（版本号·状态·生成时间·锁定时间·锁定人）"
                    + " / 水印行 / 条目明细。水印与版本号取自清单头（watermark_text / list_version），**不由前端拼**"
                    + "——报送件是给党委会看的，标识必须来自库。"
                    + "任何状态都可导出（草稿态导出即「待审议版」），每次导出写一条审计留痕。"
                    + "⚠️ 失败时返回的是 **JSON 不是文件**，前端请按 Content-Type 判断，别把错误 JSON 存成 .xlsx。")
    @PreAuthorize("@ss.hasPermi('sztb:list:export')")
    @GetMapping("/{listId}/export")
    public void exportExcel(@Parameter(description = "listId") @PathVariable Long listId, HttpServletResponse response)
    {
        try
        {
            OutThreeList list = outThreeListService.selectById(listId);
            if (list == null)
            {
                writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, "清单不存在");
                return;
            }
            byte[] content = outThreeListService.exportExcel(listId);
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("UTF-8");
            FileUtils.setAttachmentResponseHeader(response, exportFileName(list));
            response.setContentLength(content.length);
            response.getOutputStream().write(content);
            response.getOutputStream().flush();
        }
        catch (IOException e)
        {
            log.error("清单 Excel 导出失败：listId={}", listId, e);
            try
            {
                // 响应可能已被写入部分内容，再写状态会抛 IllegalStateException，尽力而为
                writeJsonError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "导出失败");
            }
            catch (Exception ignored)
            {
                log.warn("响应状态写入失败：listId={}", listId);
            }
        }
    }

    /**
     * 导出文件名：{清单类型中文}清单_{版本号}.xlsx
     *
     * @param list 清单
     * @return 文件名
     */
    private String exportFileName(OutThreeList list)
    {
        String type = list.getListType() == null ? "" : list.getListType();
        String typeName = switch (type)
        {
            case "key_build" -> "重点强化";
            case "upgrade" -> "升级培育";
            case "restrict" -> "限制撤销";
            default -> type;
        };
        String version = list.getListVersion() == null ? "未锁定" : list.getListVersion();
        return typeName + "清单_" + version + ".xlsx";
    }

    /**
     * 下载失败的 JSON 应答。**不用 sendError**：Spring Boot 会把它转发到 /error，
     * 若依安全链把 /error 当未认证请求处理，客户端实际收到 200 + code=401，
     * 真实的 404/500 被吞掉（前端会把空文件当下载成功）。与 {@code BizFileController} 同一姿势。
     *
     * @param response HTTP 响应
     * @param status   HTTP 状态码
     * @param msg      提示
     * @throws IOException 写响应异常
     */
    private void writeJsonError(HttpServletResponse response, int status, String msg) throws IOException
    {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + msg + "\"}");
    }
}
