package com.ruoyi.sztb.batch.service.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.batch.domain.create.EvalBatchMajorCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchMajor;
import com.ruoyi.sztb.batch.domain.query.EvalBatchMajorQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchMajorUpdate;
import com.ruoyi.sztb.batch.domain.update.EvalBatchPrevCategoryUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchMajorVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchScopeGenerateVo;
import com.ruoyi.sztb.batch.mapper.EvalBatchMajorMapper;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.batch.mapping.EvalBatchMajorMapping;
import com.ruoyi.sztb.batch.service.IEvalBatchMajorService;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbBatchStages;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 批次参评专业范围服务实现（模块 02，T02-5）
 *
 * 范围只能在批次筹备期（prepare）确定：范围是填报期的进度分母、台账的过滤基数，
 * 中途改动会让「应填 N 个」对不上已生成的册子，所以一旦进入填报期就不再开放调整。
 *
 * @author ocy
 */
@Service
public class EvalBatchMajorServiceImpl implements IEvalBatchMajorService {

    private static final Logger log = LoggerFactory.getLogger(EvalBatchMajorServiceImpl.class);

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_BATCH_MAJOR = "eval_batch_major";

    /** 生成动作的审计对象类型（生成针对的是批次，不是单条范围行） */
    private static final String BIZ_TYPE_BATCH = "eval_batch";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 生成动作 */
    private static final String ACTION_GENERATE = "生成参评范围";

    /** 回填动作 */
    private static final String ACTION_PREV_CATEGORY = "回填上学年结论";

    @Autowired
    private EvalBatchMajorMapper batchMajorMapper;

    @Autowired
    private EvalBatchMapper batchMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<EvalBatchMajorVo> pageQuery(EvalBatchMajorQuery query) {
        EvalBatchMajorQuery condition = query == null ? new EvalBatchMajorQuery() : query;
        LambdaQueryWrapper<EvalBatchMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getBatchId() != null, EvalBatchMajor::getBatchId, condition.getBatchId());
        lqw.eq(condition.getYearId() != null, EvalBatchMajor::getYearId, condition.getYearId());
        lqw.eq(condition.getMajorId() != null, EvalBatchMajor::getMajorId, condition.getMajorId());
        lqw.eq(condition.getCollegeId() != null, EvalBatchMajor::getCollegeId, condition.getCollegeId());
        lqw.eq(StringUtils.isNotEmpty(condition.getInScopeFlag()), EvalBatchMajor::getInScopeFlag,
                condition.getInScopeFlag());
        lqw.eq(StringUtils.isNotEmpty(condition.getPrevCategory()), EvalBatchMajor::getPrevCategory,
                condition.getPrevCategory());
        lqw.orderByAsc(EvalBatchMajor::getCollegeId);
        lqw.orderByAsc(EvalBatchMajor::getMajorId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<EvalBatchMajor> list = batchMajorMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<EvalBatchMajorVo> evalBatchMajorVos = EvalBatchMajorMapping.INSTANCE.to(list);
        TableDataInfo<EvalBatchMajorVo> table = new TableDataInfo<>(evalBatchMajorVos, total);
        return table;
    }

    @Override
    public R<EvalBatchMajorVo> detail(Long id) {
        if (id == null)return R.fail("查询失败，范围行ID不能为空");
        EvalBatchMajor row = batchMajorMapper.selectById(id);
        if (row == null)return R.fail("查询失败，没有此参评专业范围行");
        return R.ok(EvalBatchMajorMapping.INSTANCE.to(row));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(EvalBatchMajorCreate create) {
        if (StringUtils.isNotEmpty(create.getPrevCategory())
                && sztbDictMapper.existsDictValue(SztbDictTypes.VERDICT_CATEGORY, create.getPrevCategory()) == null)
            return R.fail("新增失败，五类结论非法：" + create.getPrevCategory());

        EvalBatch batch = selectBatch(create.getBatchId());
        if (batch == null)
            return R.fail(StringUtils.format("新增失败，批次不存在：{}", create.getBatchId()));
        if (!SztbBatchStages.PREPARE.equals(batch.getStage()))
            return R.fail(StringUtils.format("新增失败，只有筹备期可以调整参评专业范围，当前阶段：{}", batch.getStage()));

        OrgMajor major = selectMajor(create.getMajorId());
        if (major == null)
            return R.fail(StringUtils.format("新增失败，专业不存在或已删除：{}", create.getMajorId()));

        // (batch_id, major_id) 联合唯一（uk_bm_batch_major）
        if (batchMajorMapper.countByBatchMajor(create.getBatchId(), create.getMajorId()) > 0)
            return R.fail(StringUtils.format("新增失败，该批次已包含此专业：批次{} / 专业{}",
                    create.getBatchId(), create.getMajorId()));

        EvalBatchMajor row = EvalBatchMajorMapping.INSTANCE.to(create);
        row.setId(null);
        // year_id / college_id 是冗余列，由服务层从批次与专业档案带出，保证与源表口径一致
        row.setYearId(batch.getYearId());
        row.setCollegeId(major.getCollegeId());
        if (StringUtils.isEmpty(row.getInScopeFlag()))row.setInScopeFlag(FLAG_YES);

        boolean save = batchMajorMapper.insert(row) > 0;
        if (!save)throw new ServiceException("新增批次参评专业范围失败");

        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_MAJOR_ADD, BIZ_TYPE_BATCH_MAJOR,
                row.getId(), bizKey(batch, major), null, row, false);
        log.info("批次参评专业范围已新增：id={}, batchId={}, majorId={}", row.getId(), row.getBatchId(),
                row.getMajorId());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateBatchMajor(EvalBatchMajorUpdate update) {
        EvalBatchMajor existing = batchMajorMapper.selectById(update.getId());
        if (existing == null)return R.fail("编辑失败，没有此参评专业范围行");

        EvalBatch batch = selectBatch(existing.getBatchId());
        if (batch == null)
            return R.fail(StringUtils.format("编辑失败，批次不存在：{}", existing.getBatchId()));
        if (!SztbBatchStages.PREPARE.equals(batch.getStage()))
            return R.fail(StringUtils.format("编辑失败，只有筹备期可以调整参评专业范围，当前阶段：{}", batch.getStage()));

        if (StringUtils.isNotEmpty(update.getPrevCategory())
                && sztbDictMapper.existsDictValue(SztbDictTypes.VERDICT_CATEGORY, update.getPrevCategory()) == null)
            return R.fail("编辑失败，五类结论非法：" + update.getPrevCategory());

        EvalBatchMajor row = new EvalBatchMajor();
        row.setId(update.getId());
        row.setInScopeFlag(update.getInScopeFlag());
        row.setPrevCategory(update.getPrevCategory());
        row.setRemark(update.getRemark());

        boolean edit = batchMajorMapper.updateById(row) > 0;
        if (!edit)throw new ServiceException("编辑批次参评专业范围失败");

        EvalBatchMajor updated = batchMajorMapper.selectById(update.getId());
        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_MAJOR_EDIT, BIZ_TYPE_BATCH_MAJOR,
                update.getId(), bizKey(batch, existing), existing, updated, false);
        log.info("批次参评专业范围已编辑：id={}, batchId={}, inScopeFlag={}", update.getId(), existing.getBatchId(),
                update.getInScopeFlag());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<EvalBatchScopeGenerateVo> generateScope(Long batchId) {
        EvalBatch batch = selectBatch(batchId);
        if (batch == null)
            return R.fail(StringUtils.format("生成失败，批次不存在：{}", batchId));
        if (!SztbBatchStages.PREPARE.equals(batch.getStage()))
            return R.fail(StringUtils.format("生成失败，只有筹备期可以确定参评专业范围，当前阶段：{}", batch.getStage()));

        // 取本学年参评专业：未删除且 eval_flag=1（暂停招生专业可建档但不参评，T01-2）
        LambdaQueryWrapper<OrgMajor> majorLqw = new LambdaQueryWrapper<>();
        majorLqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        majorLqw.eq(OrgMajor::getEvalFlag, FLAG_YES);
        majorLqw.orderByAsc(OrgMajor::getMajorId);
        List<OrgMajor> majors = orgMajorMapper.selectList(majorLqw);
        if (majors.isEmpty())
            return R.fail("生成失败，没有可参评的专业（org_major 中未删除且参评标记为 1 的记录为空）");

        // 已在本批次范围内的专业跳过，保证重复调用幂等（uk_bm_batch_major）
        Set<Long> existsMajorIds = new HashSet<>(batchMajorMapper.selectMajorIdsByBatch(batchId));

        int generated = 0;
        int skipped = 0;
        for (OrgMajor major : majors) {
            if (existsMajorIds.contains(major.getMajorId())) {
                skipped++;
                continue;
            }
            EvalBatchMajor row = new EvalBatchMajor();
            row.setBatchId(batchId);
            row.setYearId(batch.getYearId());       // 冗余自批次
            row.setMajorId(major.getMajorId());
            row.setCollegeId(major.getCollegeId()); // 冗余自专业档案
            row.setInScopeFlag(FLAG_YES);
            // prev_category 留空：1.0 滞回带已砍，历史结论由 updatePrevCategory 单独回填
            if (batchMajorMapper.insert(row) <= 0)
                throw new ServiceException(StringUtils.format("生成批次参评专业范围失败：majorId={}", major.getMajorId()));
            generated++;
        }

        long total = batchMajorMapper.countByBatch(batchId);
        EvalBatchScopeGenerateVo result = new EvalBatchScopeGenerateVo(batchId, generated, skipped, total);
        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_MAJOR_GENERATE, BIZ_TYPE_BATCH,
                batchId, batch.getBatchCode(), null, result, false);
        log.info("批次参评专业范围已生成：batchId={}, batchCode={}, 本次新增={}, 跳过={}, 现有总数={}",
                batchId, batch.getBatchCode(), generated, skipped, total);
        return R.ok(result, ACTION_GENERATE + "成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updatePrevCategory(EvalBatchPrevCategoryUpdate update) {
        EvalBatch batch = selectBatch(update.getBatchId());
        if (batch == null)
            return R.fail(StringUtils.format("回填失败，批次不存在：{}", update.getBatchId()));

        // 先整体校验、再统一落库。不能边校验边写：@Transactional 只对**异常**回滚，
        // 中途 return R.fail 会把前面几条已写入的行与审计一起提交掉，
        // 调用方收到「失败」却发现库里已经改了，且无从得知是哪几条。
        List<EvalBatchMajor> targets = new ArrayList<>(update.getItems().size());
        for (EvalBatchPrevCategoryUpdate.Item item : update.getItems()) {
            if (sztbDictMapper.existsDictValue(SztbDictTypes.VERDICT_CATEGORY, item.getPrevCategory()) == null)
                return R.fail(StringUtils.format("回填失败，五类结论非法：专业{} / {}", item.getMajorId(),
                        item.getPrevCategory()));

            EvalBatchMajor existing = selectByBatchMajor(update.getBatchId(), item.getMajorId());
            if (existing == null)
                return R.fail(StringUtils.format("回填失败，该专业不在本批次参评范围内：批次{} / 专业{}",
                        update.getBatchId(), item.getMajorId()));
            targets.add(existing);
        }

        int updated = 0;
        for (int i = 0; i < update.getItems().size(); i++) {
            EvalBatchPrevCategoryUpdate.Item item = update.getItems().get(i);
            EvalBatchMajor existing = targets.get(i);

            EvalBatchMajor row = new EvalBatchMajor();
            row.setId(existing.getId());
            row.setPrevCategory(item.getPrevCategory());
            if (batchMajorMapper.updateById(row) <= 0)
                throw new ServiceException(StringUtils.format("回填上学年五类结论失败：majorId={}", item.getMajorId()));

            // 审计的 after 取回读结果，不拿上面那个只填了两个字段的 row ——
            // 否则 after_json 会把 batch_id / major_id / in_scope_flag 都记成 null。
            EvalBatchMajor updatedRow = batchMajorMapper.selectById(existing.getId());
            bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_MAJOR_PREV_CATEGORY,
                    BIZ_TYPE_BATCH_MAJOR, existing.getId(), bizKey(batch, existing), existing, updatedRow, false);
            updated++;
        }

        log.info("上学年五类结论已回填：batchId={}, batchCode={}, 条数={}", update.getBatchId(),
                batch.getBatchCode(), updated);
        return R.to(updated > 0, null, ACTION_PREV_CATEGORY);
    }

    /**
     * 按ID取批次（本表无 del_flag，故无需过滤删除标志）
     *
     * @param batchId 批次ID
     * @return 批次，不存在返回 null
     */
    private EvalBatch selectBatch(Long batchId) {
        if (batchId == null)return null;
        LambdaQueryWrapper<EvalBatch> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalBatch::getBatchId, batchId);
        lqw.last("limit 1");
        return batchMapper.selectOne(lqw);
    }

    /**
     * 按ID取未删除的专业档案
     *
     * @param majorId 专业ID
     * @return 专业，不存在或已删除返回 null
     */
    private OrgMajor selectMajor(Long majorId) {
        if (majorId == null)return null;
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgMajor::getMajorId, majorId);
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        lqw.last("limit 1");
        return orgMajorMapper.selectOne(lqw);
    }

    /**
     * 按「批次+专业」取范围行
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 范围行，不存在返回 null
     */
    private EvalBatchMajor selectByBatchMajor(Long batchId, Long majorId) {
        LambdaQueryWrapper<EvalBatchMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalBatchMajor::getBatchId, batchId);
        lqw.eq(EvalBatchMajor::getMajorId, majorId);
        lqw.last("limit 1");
        return batchMajorMapper.selectOne(lqw);
    }

    /**
     * 审计日志里的业务标识：批次号/专业ID
     *
     * @param batch 批次
     * @param major 专业
     * @return 业务标识
     */
    private String bizKey(EvalBatch batch, OrgMajor major) {
        return StringUtils.format("{}/{}", batch.getBatchCode(), major.getMajorId());
    }

    /**
     * 审计日志里的业务标识：批次号/专业ID（已有范围行的场合）
     *
     * @param batch 批次
     * @param row 参评专业范围行
     * @return 业务标识
     */
    private String bizKey(EvalBatch batch, EvalBatchMajor row) {
        return StringUtils.format("{}/{}", batch.getBatchCode(), row.getMajorId());
    }
}
