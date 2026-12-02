package com.ruoyi.sztb.imp.service.impl;

import java.io.FileInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.batch.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.imp.domain.create.ImpBatchCreate;
import com.ruoyi.sztb.imp.domain.entity.ImpBatch;
import com.ruoyi.sztb.imp.domain.entity.ImpErrorRow;
import com.ruoyi.sztb.imp.domain.entity.ImpRowData;
import com.ruoyi.sztb.imp.domain.query.ImpBatchQuery;
import com.ruoyi.sztb.imp.domain.update.ImpBatchReject;
import com.ruoyi.sztb.imp.domain.vo.ImpBatchVo;
import com.ruoyi.sztb.imp.domain.vo.ImpDiffReportVo;
import com.ruoyi.sztb.imp.domain.vo.ImpMutationWarnVo;
import com.ruoyi.sztb.imp.domain.vo.ImpRowKeyVo;
import com.ruoyi.sztb.imp.domain.vo.ImpRowValueVo;
import com.ruoyi.sztb.imp.mapper.ImpBatchMapper;
import com.ruoyi.sztb.imp.mapper.ImpErrorRowMapper;
import com.ruoyi.sztb.imp.mapper.ImpRowDataMapper;
import com.ruoyi.sztb.imp.mapping.ImpBatchMapping;
import com.ruoyi.sztb.imp.parse.ImpExcelParser;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.parse.NumberText;
import com.ruoyi.sztb.imp.service.IImpBatchService;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqMutationCheck;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.DqRuleEngine;
import com.ruoyi.sztb.imp.validate.RowRecord;
import com.ruoyi.sztb.imp.validate.RowVerdict;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.DimIndicatorMapper;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbBatchStages;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 导入批次服务实现（模块 03 / T03-1、T03-2、T03-3）
 *
 * 四步流程（BR-DQ-01/02）的编排者。三条贯穿本类的设计决定：
 *
 * <b>一、先整体校验、再统一落库。</b>
 * {@code @Transactional} 只对**异常**回滚，中途 {@code return R.fail(...)} 会把
 * 前面已经写入的行与审计一起提交掉 —— 调用方收到「失败」却发现库里已经改了。
 * 所以 upload 里所有会 return 的校验都排在第一次写库之前，落库阶段只可能
 * 成功（提交）或抛 ServiceException（整笔回滚）。
 * （同样的坑见 EvalBatchMajorServiceImpl#updatePrevCategory 的注释。）
 *
 * <b>二、解析+校验是同步的，所以 validating 状态不会落库。</b>
 * 字典 eval_imp_status 里有 validating，但本实现的解析与校验都在一次请求里同步跑完，
 * 客户端观察不到这个中间态，故 imp_batch 一次 INSERT 直接就是 diff_confirm。
 * 该字典值留给 2.0 的 API 直连通道（BR-DQ-06：定时抽取，天然是异步的）。
 *
 * <b>三、并发靠状态机复核，不引入锁。</b>
 * pageQuery 之类的读方法不加 @Transactional（无谓事务，且审计是 MANDATORY 传播）；
 * upload / confirm / reject 各自一个事务，进入后**重新读一次批次并复核状态**，
 * 重复点击的第二次会被拦下。这是刻意的取舍 —— 与 EvalSchoolYearServiceImpl
 * 的并发自检一致，1.0 不做乐观锁 / SELECT FOR UPDATE。
 *
 * @author ocy
 */
@Service
public class ImpBatchServiceImpl implements IImpBatchService
{
    private static final Logger log = LoggerFactory.getLogger(ImpBatchServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_IMP_BATCH = "imp_batch";

    /** 新增动作 */
    private static final String ACTION_UPLOAD = "上传解析";

    /** 批次状态：待差异确认 */
    private static final String STATUS_DIFF_CONFIRM = "diff_confirm";

    /** 批次状态：已入库 */
    private static final String STATUS_STORED = "stored";

    /** 批次状态：已驳回 */
    private static final String STATUS_REJECTED = "rejected";

    /** 四步流程进度：待差异确认（第 3 步） */
    private static final int STEP_DIFF_CONFIRM = 3;

    /** 四步流程进度：已入库（第 4 步） */
    private static final int STEP_STORED = 4;

    /** 行状态：通过（字典 eval_row_status） */
    private static final String ROW_STATUS_OK = "ok";

    /**
     * 数据质量标签：系统直取·已校验（字典 eval_quality_tag）
     *
     * 导入路径上只会出现这一个值：数据是教务处从招生/就业系统导出的客观数据，
     * 过了 E1 校验才入库，谈不上人工填报或存疑。另两个字典值（manual / suspect）
     * 留给模块 04 的人工填报与后续数据治理，不要在本类里用到。
     */
    private static final String QUALITY_TAG_AUTO_VERIFIED = "auto_verified";

    /** 跨表一致容差的兜底值（百分点），库中未配参数时使用 */
    private static final BigDecimal DEFAULT_CROSS_TABLE_TOLERANCE = new BigDecimal("1");

    /** 差异报告里保留的样例错误条数（全量明细在 imp_error_row） */
    private static final int SAMPLE_ERROR_LIMIT = 10;

    /**
     * 差异报告里保留的环比突变提醒条数（超过只留计数，看全量得重跑或按专业筛）
     *
     * 比 SAMPLE_ERROR_LIMIT 宽一些：错误行有 imp_error_row 兜底，
     * 突变提醒没有表可查，diff_json 是它唯一的落点。
     */
    private static final int MUTATION_WARN_LIMIT = 20;

    /** 整批拒绝时在提示里列出的冲突键条数 */
    private static final int CONFLICT_SAMPLE_LIMIT = 5;

    /** 差异报告里规则分布的输出顺序（与校验链一致，保证同输入同输出） */
    private static final String[] RULE_CODE_ORDER = {
            DqRuleCodes.FORMAT, DqRuleCodes.REQUIRED, DqRuleCodes.ENUM,
            DqRuleCodes.RANGE, DqRuleCodes.CROSS_TABLE, DqRuleCodes.TIMELINESS };

    @Autowired
    private ImpBatchMapper batchMapper;

    @Autowired
    private ImpRowDataMapper rowDataMapper;

    @Autowired
    private ImpErrorRowMapper errorRowMapper;

    @Autowired
    private EvalSchoolYearMapper schoolYearMapper;

    @Autowired
    private EvalBatchMapper evalBatchMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

    @Autowired
    private DimIndicatorMapper dimIndicatorMapper;

    @Autowired
    private OrgCollegeMapper orgCollegeMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizFileService bizFileService;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<ImpBatchVo> pageQuery(ImpBatchQuery query) {
        ImpBatchQuery condition = query == null ? new ImpBatchQuery() : query;
        LambdaQueryWrapper<ImpBatch> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getBatchId() != null, ImpBatch::getBatchId, condition.getBatchId());
        lqw.eq(condition.getYearId() != null, ImpBatch::getYearId, condition.getYearId());
        lqw.eq(StringUtils.isNotEmpty(condition.getDataType()), ImpBatch::getDataType,
                condition.getDataType());
        lqw.eq(StringUtils.isNotEmpty(condition.getStatus()), ImpBatch::getStatus, condition.getStatus());
        lqw.eq(condition.getStep() != null, ImpBatch::getStep, condition.getStep());
        lqw.eq(condition.getFileId() != null, ImpBatch::getFileId, condition.getFileId());
        lqw.like(StringUtils.isNotEmpty(condition.getFileName()), ImpBatch::getFileName,
                condition.getFileName());
        // 最近上传的排最前
        lqw.orderByDesc(ImpBatch::getImportId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<ImpBatch> list = batchMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<ImpBatchVo> impBatchVos = ImpBatchMapping.INSTANCE.to(list);
        TableDataInfo<ImpBatchVo> table = new TableDataInfo<>(impBatchVos, total);
        return table;
    }

    @Override
    public R<ImpBatchVo> detail(Long importId) {
        if (importId == null)return R.fail("查询失败，导入批次ID不能为空");
        ImpBatch batch = batchMapper.selectById(importId);
        if (batch == null)return R.fail("查询失败，没有此导入批次");
        return R.ok(ImpBatchMapping.INSTANCE.to(batch));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<ImpBatchVo> upload(ImpBatchCreate create) {
        // ---------- 第一阶段：全部是只读校验，任何一条不过都还没写库 ----------

        // 数据类型必须命中字典 eval_imp_data_type
        if (sztbDictMapper.existsDictValue(SztbDictTypes.IMP_DATA_TYPE, create.getDataType()) == null)
            return R.fail("上传失败，数据类型非法：" + create.getDataType());

        // 学年必须已存在
        EvalSchoolYear schoolYear = schoolYearMapper.selectById(create.getYearId());
        if (schoolYear == null)
            return R.fail(StringUtils.format("上传失败，学年不存在：{}", create.getYearId()));

        // 评审批次可选（imp_batch.batch_id 可空）；填了就必须存在、且在填报期
        if (create.getBatchId() != null)
        {
            EvalBatch batch = evalBatchMapper.selectById(create.getBatchId());
            if (batch == null)
                return R.fail(StringUtils.format("上传失败，评审批次不存在：{}", create.getBatchId()));
            // 需求 2.3：数据装载与填报同属 filling 阶段，导入应发生在填报期内
            if (!SztbBatchStages.FILLING.equals(batch.getStage()))
                return R.fail(StringUtils.format(
                        "上传失败，批次当前阶段是 {}，请在批次管理中推进到 filling 填报期后再导入",
                        batch.getStage()));
        }

        // 源文件必须存在，且拿得到磁盘路径
        BizFile bizFile = bizFileService.selectBizFileById(create.getFileId());
        if (bizFile == null)
            return R.fail(StringUtils.format("上传失败，源文件不存在：{}", create.getFileId()));

        // 数据库里可能已有非空行，拦截同一份文件重复上传（用户改过的文件是新的 fileId，不受影响）
        if (batchMapper.countByFileYearType(create.getFileId(), create.getYearId(),
                create.getDataType()) > 0)
            return R.fail(StringUtils.format("上传失败，该文件在本学年已导入过：{}（如需重传请换一份文件，或先驳回原批次）",
                    bizFile.getFileName()));

        // 同学年同数据类型只允许一个在途批次，避免两个人同时导入同一批数据
        if (batchMapper.countActiveByYearType(create.getYearId(), create.getDataType()) > 0)
            return R.fail(StringUtils.format(
                    "上传失败，本学年已有一个在途的{}导入批次（uploaded / validating / diff_confirm），请先确认或驳回它",
                    create.getDataType()));

        // ---------- 第二阶段：解析 + 校验，仍然没有写库 ----------

        List<RowRecord> rows = parseFile(bizFile);
        if (rows.isEmpty())
            return R.fail(StringUtils.format("上传失败，模板里没有数据行：{}", bizFile.getFileName()));

        DqContext ctx = buildContext(schoolYear);
        List<RowVerdict> verdicts = new DqRuleEngine().validate(rows, ctx);

        // 不覆盖既有数据（BR-DQ-02）：批内重复 + 跨批已入库，两条任一命中都整批拒绝
        String conflict = findKeyConflicts(verdicts, create.getYearId(), create.getDataType());
        if (conflict != null)
            return R.fail("上传失败，" + conflict);

        // ---------- 第三阶段：落库，从这里起只可能成功或整笔回滚 ----------

        int okRows = 0;
        List<RowVerdict> passed = new ArrayList<>();
        List<RowVerdict> failed = new ArrayList<>();
        for (RowVerdict verdict : verdicts)
        {
            if (verdict.isOk())
            {
                okRows++;
                passed.add(verdict);
            }
            else
            {
                failed.add(verdict);
            }
        }

        Date now = DateUtils.getNowDate();
        // 六类之六（环比突变）只提醒、不拦人，所以排在「整批拒绝」的冲突检查之后 ——
        // 都要被拒的批次没必要再算提醒。它要读库比上一期，但只读不写，仍在落库之前。
        List<ImpMutationWarnVo> mutationWarnings = checkMutation(passed);
        ImpDiffReportVo report = buildDiffReport(verdicts, passed, mutationWarnings);
        ImpBatch batch = assembleBatch(create, bizFile, schoolYear, rows.size(), okRows,
                failed.size(), report, now);

        boolean saved = batchMapper.insert(batch) > 0;
        if (!saved)throw new ServiceException("上传失败，写入导入批次异常");

        insertRowData(batch.getImportId(), passed);
        insertErrorRows(batch.getImportId(), failed, now);

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.IMP_UPLOAD, BIZ_TYPE_IMP_BATCH,
                batch.getImportId(), bizKey(batch), null, batch, false);
        log.info("导入批次已解析：importId={}, fileName={}, dataType={}, 总行数={}, 通过={}, 失败={}, 环比提醒={}, 批内冲突=无",
                batch.getImportId(), bizFile.getFileName(), create.getDataType(), rows.size(), okRows,
                failed.size(), mutationWarnings.size());
        return R.ok(ImpBatchMapping.INSTANCE.to(batch), uploadMessage(mutationWarnings));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> confirm(Long importId) {
        if (importId == null)return R.fail("确认失败，导入批次ID不能为空");
        ImpBatch existing = batchMapper.selectById(importId);
        if (existing == null)return R.fail("确认失败，没有此导入批次");

        // 进入事务后重新复核状态：重复点击的第二次会走到这里被拦下
        if (STATUS_STORED.equals(existing.getStatus()))
            return R.fail("确认失败，该批次已入库，请勿重复确认");
        if (STATUS_REJECTED.equals(existing.getStatus()))
            return R.fail("确认失败，该批次已驳回，不能入库");
        if (!STATUS_DIFF_CONFIRM.equals(existing.getStatus()))
            return R.fail(StringUtils.format("确认失败，批次当前状态是 {}，只有待差异确认（diff_confirm）的批次可以入库",
                    existing.getStatus()));

        Date now = DateUtils.getNowDate();
        ImpBatch batch = new ImpBatch();
        batch.setImportId(importId);
        batch.setStatus(STATUS_STORED);
        batch.setStep(STEP_STORED);
        batch.setConfirmUserId(SecurityUtils.getUserId());
        batch.setConfirmTime(now);
        batch.setStoreTime(now);

        boolean edit = batchMapper.updateById(batch) > 0;
        if (!edit)throw new ServiceException("确认入库失败");

        ImpBatch updated = batchMapper.selectById(importId);
        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.IMP_CONFIRM, BIZ_TYPE_IMP_BATCH,
                importId, bizKey(updated), existing, updated, false);
        log.info("导入批次已入库：importId={}, 通过行数={}, 失败行数={}", importId, existing.getOkRows(),
                existing.getFailRows());
        return R.to(edit, null, "确认入库");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> reject(Long importId, ImpBatchReject reject) {
        if (importId == null)return R.fail("驳回失败，导入批次ID不能为空");
        ImpBatch existing = batchMapper.selectById(importId);
        if (existing == null)return R.fail("驳回失败，没有此导入批次");

        // 已入库的批次是模块 04 招生图 / 就业图的数据来源，作废会让图缺数；
        // 要重导只能走 2.0 的数据重导二级审批（BR-SYS-04，本模块 1.0 留表不消费）
        if (STATUS_STORED.equals(existing.getStatus()))
            return R.fail("驳回失败，该批次已入库，不能驳回（作废已入库数据属数据重导，需二级审批）");
        if (STATUS_REJECTED.equals(existing.getStatus()))
            return R.fail("驳回失败，该批次已驳回，请勿重复驳回");

        ImpBatch batch = new ImpBatch();
        batch.setImportId(importId);
        batch.setStatus(STATUS_REJECTED);
        boolean edit = batchMapper.updateById(batch) > 0;
        if (!edit)throw new ServiceException("驳回导入批次失败");

        ImpBatch updated = batchMapper.selectById(importId);
        // imp_batch 没有驳回理由列，理由落在审计的 after_json 里；
        // 前端要回显驳回理由需 2.0 加列，见 sql/sztb-schema-m03-imp-ref.sql 收口说明
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("importId", importId);
        after.put("status", STATUS_REJECTED);
        after.put("rejectReason", reject.getReason());
        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.IMP_REJECT, BIZ_TYPE_IMP_BATCH,
                importId, bizKey(updated), existing, after, false);
        log.info("导入批次已驳回：importId={}, 理由={}", importId, reject.getReason());
        return R.to(edit, null, "驳回");
    }

    /**
     * 读源文件并解析成行记录
     *
     * @param bizFile 已上传的源文件
     * @return 数据行列表（不含表头、不含全空行）
     * @throws ServiceException 文件打不开或模板不合格
     */
    private List<RowRecord> parseFile(BizFile bizFile)
    {
        String absolutePath = bizFileService.resolveAbsolutePath(bizFile);
        if (StringUtils.isEmpty(absolutePath))
            throw new ServiceException(StringUtils.format("上传失败，源文件路径无法解析：{}", bizFile.getFileName()));

        try (InputStream in = new FileInputStream(absolutePath))
        {
            return new ImpExcelParser().parse(in, bizFile.getFileName());
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            log.error("读取导入源文件失败：fileId={}, path={}", bizFile.getFileId(), absolutePath, e);
            throw new ServiceException(StringUtils.format("上传失败，源文件无法读取：{}", bizFile.getFileName()));
        }
    }

    /**
     * 预取校验所需的参照数据（避免 5000 行导入时逐行查库）
     *
     * 2026-11-01 起改为把**实体清单**交给 {@link DqContext}，由它一次性建好
     * 「编码 → 记录」与「名称 → 记录」两套索引：模板里允许填中文名称，
     * 名称到编码的翻译必须也在内存里做，不能逐行查库。
     * 学院名录只服务于「同名专业用括号里的学院消歧」与报错候选展示，
     * 取不到不影响导入（此时同名专业只能填编码）。
     *
     * @return 校验上下文
     */
    private DqContext buildContext(EvalSchoolYear schoolYear)
    {
        // 一次取回全部未删除的专业编码与指标字典，之后在内存里比对
        LambdaQueryWrapper<OrgMajor> majorLqw = new LambdaQueryWrapper<>();
        majorLqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        List<OrgMajor> majors = orgMajorMapper.selectList(majorLqw);

        LambdaQueryWrapper<DimIndicator> indicatorLqw = new LambdaQueryWrapper<>();
        indicatorLqw.eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL);
        List<DimIndicator> indicators = dimIndicatorMapper.selectList(indicatorLqw);

        LambdaQueryWrapper<OrgCollege> collegeLqw = new LambdaQueryWrapper<>();
        collegeLqw.eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL);
        Map<Long, String> collegeNameById = new HashMap<>();
        for (OrgCollege college : orgCollegeMapper.selectList(collegeLqw))
            collegeNameById.put(college.getCollegeId(), college.getCollegeName());

        BigDecimal tolerance = evalParamService.getDecimal(SztbParamKeys.IMP_CROSS_TABLE_TOLERANCE,
                DEFAULT_CROSS_TABLE_TOLERANCE);

        return new DqContext(majors, indicators, collegeNameById, tolerance, yearStartYear(schoolYear));
    }

    /**
     * 取学年起始年（学年号形如 2026-2027 → 2026）
     *
     * 取不到时返回 null，时效性规则会跳过而不是误杀整批数据。
     *
     * @param schoolYear 学年
     * @return 起始年，无法解析返回 null
     */
    private Integer yearStartYear(EvalSchoolYear schoolYear)
    {
        String yearCode = schoolYear == null ? null : schoolYear.getYearCode();
        if (StringUtils.isEmpty(yearCode) || yearCode.length() < 4)return null;
        try
        {
            return Integer.valueOf(yearCode.substring(0, 4));
        }
        catch (NumberFormatException e)
        {
            log.warn("学年号无法解析出起始年，本次跳过时效性校验：yearCode={}", yearCode);
            return null;
        }
    }

    /**
     * 查重复键（BR-DQ-02「不覆盖既有数据」），命中返回可读的冲突说明
     *
     * 两层都查：
     * 1. **批内重复** —— 同一份 Excel 里两个行写了同一个 (专业, 指标, 年份, 维度)。
     *    不逐行生成失败行，而是整批拒绝：用户传了一份重复的文件却收到几千条工单，
     *    不如直接告诉他「这份文件自己就重了」。
     * 2. **跨批重复** —— 该键已被本学年同类型的**已入库**批次写过。库里的
     *    uk_imp_row 含 import_id，跨批次同键撞不上唯一键，只能服务层拦。
     *
     * @param verdicts 校验结论
     * @param yearId 学年ID
     * @param dataType 数据类型
     * @return 冲突说明；无冲突返回 null
     */
    private String findKeyConflicts(List<RowVerdict> verdicts, Long yearId, String dataType)
    {
        Set<String> existedKeys = new HashSet<>();
        for (ImpRowKeyVo key : rowDataMapper.selectStoredKeys(yearId, dataType))
        {
            existedKeys.add(keyOf(key.getMajorId(), key.getIndicatorId(), key.getDataYear(), key.getDimKey()));
        }

        Set<String> seenInFile = new HashSet<>();
        Set<String> duplicatedInFile = new LinkedHashSet<>();
        Set<String> conflicted = new LinkedHashSet<>();
        Map<String, String> keyLabel = new LinkedHashMap<>();

        for (RowVerdict verdict : verdicts)
        {
            if (!verdict.isOk())continue;
            RowRecord row = verdict.getRow();
            String dimKey = row.get(ImpTemplateColumns.DIM_KEY);
            String key = keyOf(row.getResolvedMajorId(), row.getResolvedIndicatorId(),
                    Integer.valueOf(row.get(ImpTemplateColumns.DATA_YEAR)), dimKey);
            keyLabel.putIfAbsent(key, StringUtils.format("专业 {}({}) / 指标 {} / 年份 {} / 维度「{}」",
                    row.get(ImpTemplateColumns.MAJOR_CODE), row.getResolvedMajorId(),
                    row.getResolvedIndicatorCode(), row.get(ImpTemplateColumns.DATA_YEAR),
                    StringUtils.isEmpty(dimKey) ? "无" : dimKey));

            if (!seenInFile.add(key))duplicatedInFile.add(key);
            if (existedKeys.contains(key))conflicted.add(key);
        }

        if (!duplicatedInFile.isEmpty())
            return StringUtils.format("模板内存在 {} 组重复数据（专业+指标+年份+维度 相同），请先去重再上传。例如：{}",
                    duplicatedInFile.size(), describe(duplicatedInFile, keyLabel));

        if (!conflicted.isEmpty())
            return StringUtils.format(
                    "本学年已入库 {} 组相同数据，不能重复导入。例如：{}",
                    conflicted.size(), describe(conflicted, keyLabel));

        return null;
    }

    /**
     * 把冲突键拼成可直接展示的示例串
     *
     * @param keys 冲突键
     * @param keyLabel 键 → 可读描述
     * @return 示例串（最多 CONFLICT_SAMPLE_LIMIT 条）
     */
    private String describe(Set<String> keys, Map<String, String> keyLabel)
    {
        StringBuilder builder = new StringBuilder();
        int count = 0;
        for (String key : keys)
        {
            if (count >= CONFLICT_SAMPLE_LIMIT)
            {
                builder.append(" 等 ").append(keys.size()).append(" 组");
                break;
            }
            if (count > 0)builder.append("；");
            builder.append(keyLabel.get(key));
            count++;
        }
        return builder.toString();
    }

    /**
     * 拼业务键（与 uk_imp_row 去掉 import_id 后的四元组一致）
     *
     * @param majorId 专业ID
     * @param indicatorId 指标ID
     * @param dataYear 数据年份
     * @param dimKey 维度键，可为 null
     * @return 比对用字符串键
     */
    private String keyOf(Long majorId, Long indicatorId, Integer dataYear, String dimKey)
    {
        return majorId + "|" + indicatorId + "|" + dataYear + "|" + (dimKey == null ? "" : dimKey);
    }

    /**
     * 跑六类之六「环比突变」（BR-DQ-02）：命中只记提醒，不改变任何行的通过与否
     *
     * 只比对本批**通过**的行 —— 没通过的行不进 imp_row_data，拿它当基准等于
     * 让后续批次跟一份根本没入库的数据比。基准只取**已入库**（status='stored'）的批次，
     * 理由同 {@link #findKeyConflicts}：在途批次与已驳回批次的行也都躺在 imp_row_data 里。
     *
     * 基准不按学年 / 数据类型过滤：data_year 是绝对年份，上一期挂在哪一学年导入的都仍是上一期。
     *
     * @param passed 本批通过的行
     * @return 提醒列表；没有可比基准或都没超阈值时返回空列表
     */
    private List<ImpMutationWarnVo> checkMutation(List<RowVerdict> passed)
    {
        if (passed.isEmpty())return Collections.emptyList();

        Set<Long> majorIds = new LinkedHashSet<>();
        Set<Long> indicatorIds = new LinkedHashSet<>();
        Set<Integer> baselineYears = new LinkedHashSet<>();
        for (RowVerdict verdict : passed)
        {
            RowRecord row = verdict.getRow();
            Long majorId = row.getResolvedMajorId();
            Long indicatorId = row.getResolvedIndicatorId();
            Integer dataYear = parseYear(row.get(ImpTemplateColumns.DATA_YEAR));
            if (majorId == null || indicatorId == null || dataYear == null)continue;
            majorIds.add(majorId);
            indicatorIds.add(indicatorId);
            baselineYears.add(dataYear - 1);
        }
        // 三个 in 集合任一为空都会拼出非法 SQL，这里先挡掉（真实模板上通过行不可能为空）
        if (majorIds.isEmpty() || indicatorIds.isEmpty() || baselineYears.isEmpty())
            return Collections.emptyList();

        Map<String, BigDecimal> storedBaseline = new LinkedHashMap<>();
        for (ImpRowValueVo baseline : rowDataMapper.selectStoredValues(majorIds, indicatorIds, baselineYears))
        {
            // 同一个键只可能有一行（uk_imp_row 去掉 import_id 后唯一），putIfAbsent 只是防御
            storedBaseline.putIfAbsent(DqMutationCheck.keyOf(baseline.getMajorId(),
                    baseline.getIndicatorId(), baseline.getDataYear(), baseline.getDimKey()),
                    baseline.getValueNum());
        }

        BigDecimal threshold = evalParamService.getDecimal(SztbParamKeys.IMP_MUTATION_THRESHOLD,
                DqMutationCheck.DEFAULT_THRESHOLD);
        return new DqMutationCheck().check(passed, storedBaseline, threshold);
    }

    /**
     * 上传成功的返回文案
     *
     * 突变提醒目前只有 diff_json 一个落点，而前端差异页认不认这个新字段无人保证，
     * 所以额外把它顶到返回文案里 —— 提醒的全部意义就在于被人看见。
     *
     * @param mutationWarnings 环比突变提醒
     * @return 返回文案
     */
    private String uploadMessage(List<ImpMutationWarnVo> mutationWarnings)
    {
        if (mutationWarnings == null || mutationWarnings.isEmpty())
            return ACTION_UPLOAD + "成功，请确认差异报告后入库";
        return StringUtils.format("{}成功，请确认差异报告后入库。其中 {} 组数据较上一期变动超过阈值，请人工复核",
                ACTION_UPLOAD, mutationWarnings.size());
    }

    /**
     * 组装待落库的导入批次
     *
     * 解析与校验都已完成，故直接就是 diff_confirm / step=3，
     * 不存在 validating 的中间落库（见类注释「二」）。
     *
     * @param create 上传参数
     * @param bizFile 源文件
     * @param schoolYear 学年
     * @param totalRows 总行数
     * @param okRows 通过行数
     * @param failRows 失败行数
     * @param report 差异报告
     * @param now 当前时刻
     * @return 待插入的批次
     */
    private ImpBatch assembleBatch(ImpBatchCreate create, BizFile bizFile, EvalSchoolYear schoolYear,
            int totalRows, int okRows, int failRows, ImpDiffReportVo report, Date now)
    {
        ImpBatch batch = ImpBatchMapping.INSTANCE.to(create);
        batch.setImportId(null);
        // file_name 取附件台账的值，不用前端传的（它是源文件名的冗余副本）
        batch.setFileName(bizFile.getFileName());
        batch.setTotalRows(totalRows);
        batch.setOkRows(okRows);
        batch.setFailRows(failRows);
        batch.setStatus(STATUS_DIFF_CONFIRM);
        batch.setStep(STEP_DIFF_CONFIRM);
        batch.setDiffJson(toJson(report));
        batch.setUploaderUserId(SecurityUtils.getUserId());
        batch.setUploadTime(now);
        return batch;
    }

    /**
     * 批量写入通过行（BR-DQ-02：校验失败行不出库，能走到这里的都是通过行）
     *
     * @param importId 导入批次ID
     * @param passed 通过的结论
     */
    private void insertRowData(Long importId, List<RowVerdict> passed)
    {
        for (RowVerdict verdict : passed)
        {
            RowRecord row = verdict.getRow();
            ImpRowData data = new ImpRowData();
            data.setImportId(importId);
            data.setMajorId(row.getResolvedMajorId());
            data.setIndicatorId(row.getResolvedIndicatorId());
            data.setIndicatorCode(row.getResolvedIndicatorCode());
            data.setDataYear(Integer.valueOf(row.get(ImpTemplateColumns.DATA_YEAR)));
            // dim_key 是 NOT NULL DEFAULT ''，空维度写空串而不是 null
            String dimKey = row.get(ImpTemplateColumns.DIM_KEY);
            data.setDimKey(StringUtils.isEmpty(dimKey) ? "" : dimKey);
            data.setValueNum(NumberText.parse(row.get(ImpTemplateColumns.VALUE_NUM)));
            data.setValueText(emptyToNull(row.get(ImpTemplateColumns.VALUE_TEXT)));
            data.setCompareValue(NumberText.parse(row.get(ImpTemplateColumns.COMPARE_VALUE)));
            data.setCompareYear(parseYear(row.get(ImpTemplateColumns.COMPARE_YEAR)));
            // 客观数据由教务处导入，标为「系统直取·已校验」（BR-GEN-04）
            data.setQualityTag(QUALITY_TAG_AUTO_VERIFIED);
            data.setRowStatus(ROW_STATUS_OK);
            data.setSourceRowNo(row.getRowNo());

            if (rowDataMapper.insert(data) <= 0)
                throw new ServiceException(StringUtils.format("写入导入行数据失败：源文件第 {} 行", row.getRowNo()));
        }
    }

    /**
     * 批量写入失败行（差异报告明细，raw_json 原样留存）
     *
     * @param importId 导入批次ID
     * @param failed 失败的结论
     * @param now 当前时刻
     */
    private void insertErrorRows(Long importId, List<RowVerdict> failed, Date now)
    {
        for (RowVerdict verdict : failed)
        {
            RowRecord row = verdict.getRow();
            ImpErrorRow error = new ImpErrorRow();
            error.setImportId(importId);
            error.setSourceRowNo(row.getRowNo());
            error.setRawJson(toJson(row.getCells()));
            error.setRuleCode(verdict.getRuleCode());
            error.setErrorMsg(verdict.getErrorMsg());
            // ticket_id 留空：由 DqTicketServiceImpl#dispatch 派单时回填（BR-DQ-03）
            error.setTicketId(null);
            error.setCreateTime(now);

            if (errorRowMapper.insert(error) <= 0)
                throw new ServiceException(StringUtils.format("写入导入失败行失败：源文件第 {} 行", row.getRowNo()));
        }
    }

    /**
     * 组装差异报告摘要（需求 3.10.3 要求「差异报告列明」）
     *
     * @param verdicts 全部结论
     * @param passed 通过的结论（用于统计涉及的专业数与指标数）
     * @param mutationWarnings 环比突变提醒（六类之六，软提醒）
     * @return 差异报告
     */
    private ImpDiffReportVo buildDiffReport(List<RowVerdict> verdicts, List<RowVerdict> passed,
            List<ImpMutationWarnVo> mutationWarnings)
    {
        ImpDiffReportVo report = new ImpDiffReportVo();
        report.setTotalRows(verdicts.size());
        report.setOkRows(passed.size());
        report.setFailRows(verdicts.size() - passed.size());

        // 命中分布按固定顺序输出，保证同一份文件每次生成的 diff_json 完全一致
        Map<String, Integer> hit = new LinkedHashMap<>();
        for (String ruleCode : RULE_CODE_ORDER)
        {
            hit.put(ruleCode, 0);
        }
        for (RowVerdict verdict : verdicts)
        {
            if (verdict.isOk())continue;
            hit.merge(verdict.getRuleCode(), 1, Integer::sum);
        }
        hit.values().removeIf(count -> count == 0);
        report.setRuleHitCount(hit);

        Set<Long> majorIds = new LinkedHashSet<>();
        Set<Long> indicatorIds = new LinkedHashSet<>();
        for (RowVerdict verdict : passed)
        {
            majorIds.add(verdict.getRow().getResolvedMajorId());
            indicatorIds.add(verdict.getRow().getResolvedIndicatorId());
        }
        report.setDistinctMajorCount(majorIds.size());
        report.setDistinctIndicatorCount(indicatorIds.size());

        List<String> samples = new ArrayList<>();
        for (RowVerdict verdict : verdicts)
        {
            if (verdict.isOk())continue;
            if (samples.size() >= SAMPLE_ERROR_LIMIT)break;
            samples.add(StringUtils.format("第 {} 行：{}", verdict.getRow().getRowNo(), verdict.getErrorMsg()));
        }
        report.setSampleErrors(samples);

        // 环比突变：计数记全量，明细截断。它不参与 failRows / ruleHitCount ——
        // 命中的行是**入库了的**，混进失败统计会让「差异报告列明」失真。
        List<ImpMutationWarnVo> warns = mutationWarnings == null
                ? Collections.emptyList() : mutationWarnings;
        report.setMutationWarnCount(warns.size());
        report.setMutationWarnings(warns.size() > MUTATION_WARN_LIMIT
                ? new ArrayList<>(warns.subList(0, MUTATION_WARN_LIMIT)) : warns);
        return report;
    }

    /**
     * 解析年份（选填列）
     *
     * @param text 单元格文本
     * @return 年份，空或非 4 位返回 null
     */
    private Integer parseYear(String text)
    {
        if (StringUtils.isEmpty(text))return null;
        try
        {
            return Integer.valueOf(text);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 空串转 null（库里文本列的惯例是「未赋值存 null」）
     *
     * @param text 文本
     * @return 空串返回 null，否则原样返回
     */
    private String emptyToNull(String text)
    {
        return StringUtils.isEmpty(text) ? null : text;
    }

    /**
     * 审计日志里的业务标识：源文件名 + 数据类型
     *
     * @param batch 导入批次
     * @return 业务标识
     */
    private String bizKey(ImpBatch batch)
    {
        return StringUtils.format("{}/{}", batch.getFileName(), batch.getDataType());
    }

    /**
     * 对象转 JSON（diff_json / raw_json / 审计快照共用）
     *
     * @param value 待序列化对象
     * @return JSON 字符串，序列化失败返回 null
     */
    private String toJson(Object value)
    {
        try
        {
            return new ObjectMapper().writeValueAsString(value);
        }
        catch (Exception e)
        {
            log.error("导入数据序列化为 JSON 失败", e);
            return null;
        }
    }
}
