package com.ruoyi.sztb.support.controller;

import java.io.IOException;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.dto.BizFileQueryDto;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;
import com.ruoyi.sztb.support.convert.BizFileConvert;
import com.ruoyi.sztb.support.service.IBizFileService;
import lombok.extern.slf4j.Slf4j;

/**
 * 附件管理
 *
 * 统一附件接口：上传落 biz_file 台账、受控下载、列表查询、逻辑删除。
 * 9 类业务（产业证据/岗位佐证/能力表佐证/产业图佐证/异议附件/导入源文件/决策任务佐证/清单导出/工单佐证）
 * 共用本接口，通过 bizType + bizId 关联业务对象。
 *
 * @author yly
 */
@Tag(name = "附件管理", description = "统一附件台账：上传、受控下载、列表、详情、逻辑删除")
@RestController
@RequestMapping("/sztb/file")
@Slf4j
public class BizFileController extends BaseController
{

    @Autowired
    private BizFileConvert bizFileConvert;

    @Autowired
    private IBizFileService bizFileService;

    /**
     * 上传附件
     *
     * @param file 文件
     * @param bizPrefix 业务前缀（字典 eval_file_prefix，可空）
     * @param bizType 业务类型（字典 eval_file_biz_type，必填）
     * @param bizId 业务对象ID（可空；为空时该附件不做幂等复用，当前版本无回填机制，为空即保持为空）
     * @return 附件台账记录（含 fileId 与受控下载地址 fileUrl）
     */
    @Operation(summary = "上传附件", description = "校验大小/扩展名/字典后落盘并写台账；"
            + "已绑定业务对象（bizId 非空）时同内容（SHA-256）幂等复用，bizId 为空时每次独立成行不复用")
    @PreAuthorize("@ss.hasPermi('sztb:file:upload')")
    @Log(title = "附件管理", businessType = BusinessType.INSERT)
    // ⚠️ consumes 必须显式声明：springdoc 开启 default-flat-param-object 后会把未声明 consumes 的
    //    MultipartFile 参数从文档中整个吞掉（Knife4j 上看不到文件选择框），显式 multipart 才能生成正确的 requestBody
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<BizFileVo> upload(
            @Parameter(description = "文件本体") @RequestPart("file") MultipartFile file,
            @Parameter(description = "业务前缀，字典 eval_file_prefix，可空") @RequestParam(value = "bizPrefix", required = false) String bizPrefix,
            @Parameter(description = "业务类型，字典 eval_file_biz_type，必填") @RequestParam("bizType") String bizType,
            @Parameter(description = "业务对象ID，可空；为空时该附件不做幂等复用")
            @RequestParam(value = "bizId", required = false) Long bizId)
    {
        BizFile bizFile = bizFileService.uploadFile(file, bizPrefix, bizType, bizId);
        BizFileVo vo = bizFileConvert.toVo(bizFile);
        bizFileService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 查询附件列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询附件列表", description = "按业务类型/业务对象ID/业务前缀/文件名查询，只返回未删除的附件")
    @PreAuthorize("@ss.hasPermi('sztb:file:list')")
    @GetMapping("/list")
    public R<PageResult<BizFileVo>> list(BizFileQueryDto query)
    {
        BizFile condition = bizFileConvert.toQueryEntity(query);
        startPage();
        List<BizFile> list = bizFileService.selectBizFileList(condition);
        List<BizFileVo> rows = bizFileConvert.toVoList(list);
        // 批量补展示名称：上传人姓名
        bizFileService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询附件详情
     *
     * @param fileId 附件ID
     * @return 附件台账记录
     */
    @Operation(summary = "查询附件详情", description = "按附件ID查询台账记录，不含已删除的附件")
    @PreAuthorize("@ss.hasPermi('sztb:file:query')")
    @GetMapping("/{fileId}")
    public R<BizFileVo> getInfo(@Parameter(description = "附件ID") @PathVariable Long fileId)
    {
        BizFile bizFile = bizFileService.selectBizFileById(fileId);
        if (bizFile == null)
        {
            return R.fail("附件不存在或已删除");
        }
        BizFileVo vo = bizFileConvert.toVo(bizFile);
        bizFileService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 受控下载附件（需登录，路径不对外匿名开放）
     *
     * @param fileId 附件ID
     * @param response 响应
     * @param request 请求
     */
    @Operation(summary = "受控下载附件", description = "需登录后携带令牌访问，返回二进制流；前端不要用 /profile/** 直链")
    @PreAuthorize("@ss.hasPermi('sztb:file:download')")
    @GetMapping("/download/{fileId}")
    public void download(@Parameter(description = "附件ID") @PathVariable Long fileId, HttpServletResponse response,
            HttpServletRequest request)
    {
        try
        {
            BizFile bizFile = bizFileService.selectBizFileById(fileId);
            if (bizFile == null)
            {
                writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, "附件不存在或已删除");
                return;
            }
            String absolutePath = bizFileService.resolveAbsolutePath(bizFile);
            if (StringUtils.isEmpty(absolutePath))
            {
                writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, "附件文件不存在");
                return;
            }
            response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
            FileUtils.setAttachmentResponseHeader(response, bizFile.getFileName());
            FileUtils.writeBytes(absolutePath, response.getOutputStream());
        }
        catch (IOException e)
        {
            log.error("附件下载失败：fileId={}", fileId, e);
            try
            {
                // 响应可能已被 writeBytes 提交（流写到一半失败），再写状态会抛 IllegalStateException，尽力而为
                writeJsonError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "附件下载失败");
            }
            catch (Exception ignored)
            {
                log.warn("响应状态写入失败：fileId={}", fileId);
            }
        }
    }

    /**
     * 下载失败的 JSON 应答。不用 sendError：Spring Boot 会把它转发到 /error，
     * 若依安全链把 /error 当未认证请求处理，客户端实际收到 200 + code=401，
     * 真实的 404/500 被吞掉（前端会把空文件当下载成功）。
     */
    private void writeJsonError(HttpServletResponse response, int status, String msg) throws IOException
    {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + msg + "\"}");
    }

    /**
     * 删除附件（逻辑删除；已进入快照的附件拒绝删除）
     *
     * @param fileId 附件ID
     * @return 操作结果
     */
    @Operation(summary = "删除附件", description = "逻辑删除（del_flag=2）；已进入快照的附件拒绝删除，只改台账不删物理文件")
    @PreAuthorize("@ss.hasPermi('sztb:file:remove')")
    @Log(title = "附件管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{fileId}")
    public R<Void> remove(@Parameter(description = "附件ID") @PathVariable Long fileId)
    {
        bizFileService.deleteBizFileById(fileId);
        return R.ok(null, "删除成功");
    }
}