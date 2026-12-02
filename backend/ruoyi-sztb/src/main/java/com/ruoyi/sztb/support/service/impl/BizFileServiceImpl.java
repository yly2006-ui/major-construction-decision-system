package com.ruoyi.sztb.support.service.impl;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.io.FilenameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.config.RuoYiConfig;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.file.FileUploadUtils;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbFileBizTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.snapshot.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.mapper.BizFileMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 附件服务实现
 *
 * <p><b>一致性设计</b>：上传与删除都在单个数据库事务内完成，
 * 磁盘与台账不会各写一半：
 * <ol>
 *   <li>落盘成功但台账写入失败时，补偿删除已落盘的物理文件，避免「有文件无台账」的孤儿文件；</li>
 *   <li>insert 台账后再回填 file_url 属同一事务，外部读不到 file_url 为空的中间态；</li>
 *   <li>审计日志以 MANDATORY 传播加入本事务，业务回滚时审计一并回滚。</li>
 * </ol>
 *
 * <p><b>已知边界</b>：落盘与写库之间若进程被强杀，磁盘上仍可能残留无台账的文件。
 * 该窗口无法在单机事务内消除，需靠运维侧定期比对 profile 目录与 biz_file 表来兜底。
 *
 * @author yly
 */
@Service
@Slf4j
public class BizFileServiceImpl implements IBizFileService
{

    /** 受控下载地址前缀 */
    private static final String DOWNLOAD_URL_PREFIX = "/sztb/file/download/";

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 未进入快照 */
    private static final String SNAP_FLAG_NO = "0";

    /** 已进入快照 */
    private static final String SNAP_FLAG_YES = "1";

    /**
     * 病毒扫描结果：未扫描
     *
     * biz_file.virus_scan_flag 取值域为 1 通过 / 0 未扫描 / 2 异常。
     * 需求文档《非功能性需求 · 安全》明确要求「附件防病毒扫描」，
     * 但本系统当前没有扫描行为，该字段恒写 0（未扫描）——
     * 这是如实的记录，**"未扫描"不等于"安全"**，前端不要把它当安全凭证展示。
     *
     * <p>为什么没有扫描行为：<b>RuoYi 3.9.2 自带能力里不存在任何查杀/扫描组件</b>，
     * 已逐一核对：
     * <ul>
     *   <li>{@code FileUploadUtils} 只有三项校验——文件名长度 ≤100、大小 ≤50MB（硬编码
     *       {@code DEFAULT_MAX_SIZE}）、扩展名白名单；</li>
     *   <li>{@code FileTypeUtils.getFileExtendName(byte[])} 的文件头识别只覆盖
     *       GIF/JPG/BMP/PNG 四种图片，且识别不出来时兜底返回 "JPG"，对 pdf/xlsx 无效；</li>
     *   <li>整个 ruoyi-common / ruoyi-framework / ruoyi-admin 下无任何 virus/scan 相关类。</li>
     * </ul>
     * 要真正落地该需求，必须引入外部引擎（如 ClamAV），属新增中间件，暂未决策。
     * 若后续接入，改动点集中在本类上传流程调用扫描器的那一处赋值。
     */
    private static final String VIRUS_SCAN_FLAG_UNSCANNED = "0";

    /** 大小上限兜底值（MB），实际以参数 file.maxSizeMb 为准 */
    private static final BigDecimal DEFAULT_MAX_SIZE_MB = new BigDecimal("20");

    @Autowired
    private BizFileMapper bizFileMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private EvalSubmissionMapper evalSubmissionMapper;

    /** 快照表只读（新表格附件 biz_id 为空时，按 chartSheetFiles 反查是否已定格） */
    @Autowired
    private EvalSnapshotMapper evalSnapshotMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    /**
     * 上传附件
     *
     * 步骤：校验大小/扩展名/字典 → 计算 SHA-256 → 幂等检查 →
     * 落盘 → 落台账 → 写审计。任一步失败则整体回滚，并清理已落盘的物理文件。
     *
     * @param file 文件
     * @param bizPrefix 业务前缀（字典 eval_file_prefix，可空）
     * @param bizType 业务类型（字典 eval_file_biz_type，必填）
     * @param bizId 业务对象ID（可空；为空时不做幂等复用，当前版本无回填机制，为空即保持为空）
     * @return 附件台账记录（含 fileId 与受控下载地址 fileUrl）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizFile uploadFile(MultipartFile file, String bizPrefix, String bizType, Long bizId)
    {
        if (file == null || file.isEmpty())
        {
            throw new ServiceException("上传文件不能为空");
        }

        String originalFilename = FilenameUtils.getName(file.getOriginalFilename());

        // 1. 大小校验（参数：file.maxSizeMb）
        BigDecimal maxSizeMb = evalParamService.getDecimal(SztbParamKeys.FILE_MAX_SIZE_MB, DEFAULT_MAX_SIZE_MB);
        long maxSizeBytes = maxSizeMb.multiply(new BigDecimal(1024 * 1024)).longValue();
        if (file.getSize() > maxSizeBytes)
        {
            throw new ServiceException(StringUtils.format("附件大小超出上限：{}MB", maxSizeMb.toPlainString()));
        }

        // 2. 扩展名白名单校验（参数：file.allowExt）
        List<String> allowExtList = evalParamService.getList(SztbParamKeys.FILE_ALLOW_EXT);
        if (allowExtList.isEmpty())
        {
            throw new ServiceException("附件扩展名白名单参数未配置：file.allowExt");
        }
        String extension = StringUtils.lowerCase(FileUploadUtils.getExtension(file));
        if (!FileUploadUtils.isAllowedExtension(extension, allowExtList.toArray(new String[0])))
        {
            throw new ServiceException(StringUtils.format("不允许的附件格式：{}，仅支持 {}", extension,
                    StringUtils.join(allowExtList, "、")));
        }

        // 3. 业务类型必填且必须在字典内（eval_file_biz_type）
        if (StringUtils.isEmpty(bizType) || sztbDictMapper.existsDictValue(SztbParamKeys.DICT_FILE_BIZ_TYPE, bizType) == null)
        {
            throw new ServiceException(StringUtils.format("附件业务类型非法：{}", bizType));
        }

        // 4. 业务前缀可选，但一旦传入必须在字典内（eval_file_prefix）
        if (StringUtils.isNotEmpty(bizPrefix)
                && sztbDictMapper.existsDictValue(SztbParamKeys.DICT_FILE_PREFIX, bizPrefix) == null)
        {
            throw new ServiceException(StringUtils.format("附件业务前缀非法：{}", bizPrefix));
        }

        String sha256;
        try
        {
            sha256 = sha256Hex(file);
        }
        catch (IOException e)
        {
            throw new ServiceException("附件内容读取失败：" + e.getMessage());
        }

        // 5. 幂等：同一业务对象（bizId 非空）下内容完全相同（SHA-256 一致）的附件直接复用，
        //    避免重复占用磁盘；bizId 为空时不复用（每次独立成行，取舍见 findDuplicated 注释）
        BizFile duplicated = findDuplicated(sha256, bizType, bizId);
        if (duplicated != null)
        {
            log.info("附件内容重复，复用已有记录：fileId={}, hash={}", duplicated.getFileId(), sha256);
            return duplicated;
        }

        // 6. 落盘 + 落台账 + 审计（同一事务；任何一步失败都补偿删除已落盘文件）
        String storedPath = null;
        try
        {
            // 6.1 落盘（若依标准目录：profile/upload/yyyy/MM/dd/）
            String uploadPath = FileUploadUtils.upload(RuoYiConfig.getUploadPath(), file,
                    allowExtList.toArray(new String[0]));
            storedPath = StringUtils.removeStart(uploadPath, Constants.RESOURCE_PREFIX + "/");

            // 6.2 落台账（先插入取得 fileId，再回填受控下载地址）
            BizFile bizFile = new BizFile();
            bizFile.setFileName(buildLogicalFileName(bizPrefix, bizType, originalFilename));
            bizFile.setFilePath(storedPath);
            bizFile.setFileExt(extension);
            bizFile.setFileSize(file.getSize());
            bizFile.setMimeType(file.getContentType());
            bizFile.setFileHash(sha256);
            bizFile.setBizPrefix(bizPrefix);
            bizFile.setBizType(bizType);
            bizFile.setBizId(bizId);
            bizFile.setSnapFlag(SNAP_FLAG_NO);
            bizFile.setVirusScanFlag(VIRUS_SCAN_FLAG_UNSCANNED);
            bizFile.setUploaderUserId(SecurityUtils.getUserId());
            bizFile.setUploadTime(DateUtils.getNowDate());
            bizFile.setDelFlag(DEL_FLAG_NORMAL);
            bizFileMapper.insert(bizFile);

            bizFile.setFileUrl(DOWNLOAD_URL_PREFIX + bizFile.getFileId());
            bizFileMapper.updateById(bizFile);

            // 6.3 审计（与本事务同生共死）
            bizAuditService.recordChange(SztbAuditModule.FILE, SztbAuditAction.FILE_UPLOAD, bizType,
                    bizFile.getFileId(), bizFile.getFileName(), null, bizFile, false);

            log.info("附件上传成功：fileId={}, bizType={}, bizId={}, hash={}", bizFile.getFileId(), bizType,
                    bizId, sha256);
            return bizFile;
        }
        catch (DuplicateKeyException e)
        {
            // 并发上传同一文件：两个请求可能同时通过上面的幂等检查，
            // 由唯一键 uk_bf_hash_biz(file_hash, biz_type, biz_id) 兜底拦住后落库的那一个。
            // 处理：补偿删除本次已落盘的文件，复用先落库的记录，对调用方表现为幂等成功。
            deleteQuietly(storedPath);
            BizFile reused = findDuplicated(sha256, bizType, bizId);
            if (reused != null)
            {
                log.info("并发上传冲突，已复用先落库的附件：fileId={}, hash={}", reused.getFileId(), sha256);
                return reused;
            }
            log.error("并发上传冲突，且未查到已有记录：hash={}, bizType={}, bizId={}", sha256, bizType, bizId, e);
            throw new ServiceException("附件上传冲突，请重试");
        }
        catch (Exception e)
        {
            deleteQuietly(storedPath);
            if (e instanceof ServiceException)
            {
                throw (ServiceException) e;
            }
            log.error("附件上传失败，已回滚并清理落盘文件：fileName={}", originalFilename, e);
            throw new ServiceException("附件上传失败：" + e.getMessage());
        }
    }

    @Override
    public BizFile selectBizFileById(Long fileId)
    {
        if (fileId == null)
        {
            return null;
        }
        return bizFileMapper.selectOne(Wrappers.<BizFile>lambdaQuery()
                .eq(BizFile::getFileId, fileId)
                .eq(BizFile::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    @Override
    public List<BizFile> selectBizFileList(BizFile query)
    {
        BizFile condition = query == null ? new BizFile() : query;
        return bizFileMapper.selectList(Wrappers.<BizFile>lambdaQuery()
                .eq(BizFile::getDelFlag, DEL_FLAG_NORMAL)
                .eq(StringUtils.isNotEmpty(condition.getBizType()), BizFile::getBizType, condition.getBizType())
                .eq(condition.getBizId() != null, BizFile::getBizId, condition.getBizId())
                .eq(StringUtils.isNotEmpty(condition.getBizPrefix()), BizFile::getBizPrefix, condition.getBizPrefix())
                .like(StringUtils.isNotEmpty(condition.getFileName()), BizFile::getFileName, condition.getFileName())
                .orderByDesc(BizFile::getFileId));
    }

    @Override
    public List<BizFile> selectEvidenceFilesBySubmission(Long submissionId)
    {
        if (submissionId == null)
        {
            return List.of();
        }
        List<BizFile> files = bizFileMapper.selectEvidenceFilesBySubmission(submissionId);
        // 空集与 null 对调用方同义（前端都是空态），这里统一成空列表，省得每处判空
        return files == null ? List.of() : files;
    }

    /**
     * 删除附件（逻辑删除；已进入快照的附件拒绝删除）
     *
     * 只改台账状态，不删物理文件——物理文件在快照中可能仍被引用，
     * 由运维侧按 del_flag 定期清理。
     *
     * @param fileId 附件ID
     * @return 影响行数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBizFileById(Long fileId)
    {
        BizFile bizFile = selectBizFileById(fileId);
        if (bizFile == null)
        {
            throw new ServiceException("附件不存在或已删除");
        }
        // 禁删判定：先看冗余标记，再按册子真实状态兜底反查。
        // snap_flag 只有「上传置 0 / 删除读判」两处，没有任何业务路径会把它置 1，
        // 单靠它判等于没判；真正的依据是「附件所属提报册是否已定格」。
        if (isSnapshotLocked(bizFile) || isChartFileInFrozenSnapshot(bizFile))
        {
            throw new ServiceException("附件已进入快照，禁止删除，只能标记失效");
        }
        // 逻辑删除，并把 file_hash 一并置空。
        // 原因：唯一键 uk_bf_hash_biz(file_hash, biz_type, biz_id) 会把「已删除但 hash 仍在」的行
        // 也算作占位，导致同一文件删除后无法重新上传。置空后该行即退出唯一约束
        // （MySQL 唯一索引允许多个 NULL），删后可正常重传。
        // 注意：updateById 忽略 null 字段，故这里必须用 LambdaUpdateWrapper 显式 set null。
        int rows = bizFileMapper.update(null, Wrappers.<BizFile>lambdaUpdate()
                .set(BizFile::getDelFlag, DEL_FLAG_DELETED)
                .set(BizFile::getFileHash, null)
                .eq(BizFile::getFileId, fileId));

        bizAuditService.recordChange(SztbAuditModule.FILE, SztbAuditAction.FILE_DELETE, bizFile.getBizType(),
                fileId, bizFile.getFileName(), bizFile, null, false);
        return rows;
    }

    /**
     * 判定附件是否已定格（禁删）
     *
     * <p><b>为什么不能只看 {@code snap_flag}</b>：该字段全项目只有「上传置 '0'」
     * 与「删除读判」两处，没有任何业务路径会把它写成 '1'。若只判它，
     * 「已进入快照的附件禁止删除」这条规则永远不会触发（种子数据里的 '1' 是
     * 演示 SQL 手工写死的，不能作为应用行为依据）。
     *
     * <p><b>真实依据</b>：附件挂在提报册上（{@code biz_id = eval_submission.submission_id}），
     * 册子是否定格才决定佐证能不能删——快照定格后本年度数据不可改。
     * 故按 {@code biz_type} 判断是否册子类附件，
     * 再反查册子的 {@code status='snapshot'} 或 {@code snapshot_id} 是否非空。
     *
     * <p>冗余标记为正时直接短路，省掉一次查询；为负时不采信、以反查结果为准。
     *
     * @param bizFile 附件记录
     * @return 已定格返回 true
     */
    private boolean isSnapshotLocked(BizFile bizFile)
    {
        if (bizFile == null)
        {
            return false;
        }
        // 冗余标记已置位：直接采信，省一次查询
        if (SNAP_FLAG_YES.equals(bizFile.getSnapFlag()))
        {
            return true;
        }
        // 只对「biz_id 指向提报册」的类型反查；其余类型挂在别的业务对象上，不受快照约束
        if (bizFile.getBizId() == null
                || !SztbFileBizTypes.SUBMISSION_BOUND_TYPES.contains(bizFile.getBizType()))
        {
            return false;
        }
        List<Long> frozen = evalSubmissionMapper.selectFrozenSubmissionIds(List.of(bizFile.getBizId()));
        return frozen != null && !frozen.isEmpty();
    }

    /**
     * 新表格附件是否已被冻结快照引用
     *
     * <p>2026-11-01 起典型企业附件直接挂在 payload 的 files 数组上，上传时 biz_id 为空，
     * 无法用 {@code eval_submission.snapshot_id} 反查归属。若不做这一步，
     * 快照生成后附件仍可删除，证据链会断。
     *
     * @param bizFile 附件记录
     * @return 已被任一快照引用返回 true
     */
    private boolean isChartFileInFrozenSnapshot(BizFile bizFile)
    {
        if (bizFile == null || bizFile.getBizId() != null || bizFile.getFileId() == null)
        {
            return false;
        }
        boolean chartType = SztbFileBizTypes.INDUSTRY_MAP_EVIDENCE.equals(bizFile.getBizType())
                || SztbFileBizTypes.POST_EVIDENCE.equals(bizFile.getBizType());
        if (!chartType)
        {
            return false;
        }
        return evalSnapshotMapper.countChartFileRef(bizFile.getFileId()) > 0;
    }

    @Override
    public void fillDisplayNames(List<BizFileVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        // 一次性取回整页涉及的所有册子ID的定格状态，避免逐行反查（N+1）
        Set<Long> submissionIds = new HashSet<>();
        for (BizFileVo row : rows)
        {
            if (row.getBizId() != null
                    && SztbFileBizTypes.SUBMISSION_BOUND_TYPES.contains(row.getBizType()))
            {
                submissionIds.add(row.getBizId());
            }
        }
        Set<Long> frozenIds = new HashSet<>();
        if (!submissionIds.isEmpty())
        {
            List<Long> frozen = evalSubmissionMapper.selectFrozenSubmissionIds(submissionIds);
            if (frozen != null)
            {
                frozenIds.addAll(frozen);
            }
        }

        Set<Long> userIds = new HashSet<>();
        for (BizFileVo row : rows)
        {
            if (row.getUploaderUserId() != null)
            {
                userIds.add(row.getUploaderUserId());
            }
        }
        // 一次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (BizFileVo row : rows)
        {
            row.setUploaderName(userNames.get(row.getUploaderUserId()));
            // 回填「是否已定格」：库里的 snap_flag 无写入点，直接下发给前端会造成
            // 「删除按钮永远可点」。这里以册子真实状态为准重算，前端据此禁用按钮；
            // 后端 isSnapshotLocked 同步拦截，前端绕过也删不掉。
            boolean locked = SNAP_FLAG_YES.equals(row.getSnapFlag())
                    || (row.getBizId() != null && frozenIds.contains(row.getBizId()));
            row.setSnapFlag(locked ? SNAP_FLAG_YES : SNAP_FLAG_NO);
        }
    }

    @Override
    public String resolveAbsolutePath(BizFile bizFile)
    {
        if (bizFile == null || StringUtils.isEmpty(bizFile.getFilePath()))
        {
            return null;
        }
        String profile = RuoYiConfig.getProfile();
        String relative = StringUtils.replace(bizFile.getFilePath(), "\\", "/");
        // 防目录穿越：解析后必须仍在 profile 目录内
        File target = new File(profile + "/" + relative);
        String canonical;
        try
        {
            canonical = target.getCanonicalPath();
        }
        catch (IOException e)
        {
            log.error("附件路径解析失败：fileId={}", bizFile.getFileId(), e);
            return null;
        }
        String rootCanonical;
        try
        {
            rootCanonical = new File(profile).getCanonicalPath();
        }
        catch (IOException e)
        {
            log.error("附件根目录解析失败", e);
            return null;
        }
        if (!canonical.startsWith(rootCanonical + File.separator))
        {
            log.error("附件路径越界，已拒绝：fileId={}, path={}", bizFile.getFileId(), bizFile.getFilePath());
            return null;
        }
        // 物理文件缺失也要按「附件文件不存在」处理：否则 writeBytes 抛异常时
        // RuoYi FileUtils 已在 finally 关闭输出流，sendError(500) 会因响应已提交而失效，
        // 客户端收到 200+空体（静默吞错），前端会把空文件当成下载成功
        if (!target.isFile())
        {
            log.error("附件物理文件不存在：fileId={}, path={}", bizFile.getFileId(), canonical);
            return null;
        }
        return canonical;
    }

    /**
     * 静默删除已落盘的物理文件（失败补偿）
     *
     * 用于「落盘成功但后续步骤失败」的场景：删掉磁盘文件，避免出现
     * 有文件却无台账的孤儿文件。本方法自身不抛异常，避免掩盖原始故障。
     *
     * @param storedPath profile 根目录下的相对路径，为空时直接返回
     */
    private void deleteQuietly(String storedPath)
    {
        if (StringUtils.isEmpty(storedPath))
        {
            return;
        }
        String absolutePath = RuoYiConfig.getProfile() + "/" + StringUtils.replace(storedPath, "\\", "/");
        try
        {
            File target = new File(absolutePath);
            if (!target.exists())
            {
                return;
            }
            if (target.delete())
            {
                log.info("已补偿删除落盘文件：path={}", absolutePath);
            }
            else
            {
                log.error("补偿删除失败，磁盘可能残留孤儿文件，请人工清理：path={}", absolutePath);
            }
        }
        catch (Exception e)
        {
            log.error("补偿删除异常，磁盘可能残留孤儿文件，请人工清理：path={}", absolutePath, e);
        }
    }

    /**
     * 拼逻辑文件名：业务前缀_原文件名（前缀强制开关由参数 file.namePrefixRequired 控制）
     *
     * @param bizPrefix 业务前缀字典值
     * @param bizType 业务类型字典值
     * @param originalFilename 原始文件名
     * @return 逻辑文件名
     */
    private String buildLogicalFileName(String bizPrefix, String bizType, String originalFilename)
    {
        boolean prefixRequired = evalParamService.getBool(SztbParamKeys.FILE_NAME_PREFIX_REQUIRED, true);
        if (!prefixRequired)
        {
            return originalFilename;
        }
        String prefixLabel = null;
        if (StringUtils.isNotEmpty(bizPrefix))
        {
            prefixLabel = sztbDictMapper.selectDictLabel(SztbParamKeys.DICT_FILE_PREFIX, bizPrefix);
        }
        if (StringUtils.isEmpty(prefixLabel) && StringUtils.isNotEmpty(bizType))
        {
            prefixLabel = sztbDictMapper.selectDictLabel(SztbParamKeys.DICT_FILE_BIZ_TYPE, bizType);
        }
        if (StringUtils.isEmpty(prefixLabel))
        {
            prefixLabel = StringUtils.isNotEmpty(bizPrefix) ? bizPrefix : bizType;
        }
        return StringUtils.isEmpty(prefixLabel) ? originalFilename : prefixLabel + "_" + originalFilename;
    }

    /**
     * 查找同一业务对象下内容相同的有效附件（幂等复用）
     *
     * <p><b>仅对已绑定业务对象（bizId 非空）生效</b>：bizId 为空时直接返回 null，
     * 每次上传独立成行。这是刻意取舍——当前版本没有「业务保存后回填 biz_id」的实现点，
     * 若未绑定时就复用，后续两个业务对象将共享同一条附件记录，回填时互相覆盖。
     * 代价是未绑定附件重复上传会占多份磁盘，量级可接受。
     *
     * <p>biz_file 上有 uk_bf_hash_biz (file_hash, biz_type, biz_id) 唯一索引兜底，
     * 并发上传同一文件时若同时通过本检查，由数据库唯一键拦下，
     * 调用方捕获 DuplicateKeyException 后补偿删除本次落盘文件、复用先落库记录
     * （该兜底同样只对 biz_id 非空生效：MySQL 唯一索引对 NULL 不去重）。
     *
     * @param fileHash SHA-256 值
     * @param bizType 业务类型
     * @param bizId 业务对象ID
     * @return 已有附件，未命中返回 null
     */
    private BizFile findDuplicated(String fileHash, String bizType, Long bizId)
    {
        if (StringUtils.isEmpty(fileHash) || bizId == null)
        {
            // bizId 为空：跳过幂等（取舍理由见方法注释），独立成行
            return null;
        }
        return bizFileMapper.selectOne(Wrappers.<BizFile>lambdaQuery()
                .eq(BizFile::getFileHash, fileHash)
                .eq(BizFile::getBizType, bizType)
                .eq(BizFile::getBizId, bizId)
                .eq(BizFile::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 计算文件内容的 SHA-256 值
     *
     * @param file 上传文件
     * @return 十六进制小写哈希
     * @throws IOException 读取失败
     */
    private String sha256Hex(MultipartFile file) throws IOException
    {
        MessageDigest digest;
        try
        {
            digest = MessageDigest.getInstance("SHA-256");
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IOException("当前JDK不支持SHA-256算法", e);
        }
        try (InputStream in = file.getInputStream())
        {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1)
            {
                digest.update(buffer, 0, read);
            }
        }
        byte[] bytes = digest.digest();
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes)
        {
            String item = Integer.toHexString(b & 0xFF);
            if (item.length() == 1)
            {
                hex.append('0');
            }
            hex.append(item);
        }
        return hex.toString();
    }
}
