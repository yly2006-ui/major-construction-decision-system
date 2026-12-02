package com.ruoyi.sztb.expert.service.impl;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertRelationVo;
import com.ruoyi.sztb.expert.mapper.EvalExpertRelationMapper;
import com.ruoyi.sztb.expert.service.IEvalExpertRelationService;
import com.ruoyi.sztb.expert.service.IEvalExpertService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家企业关系服务实现
 *
 * <p><b>定位</b>：COI 判定只做<b>专家主动申报四项</b>
 * （本校任职 / 合作企业 / 横向课题 / 师生关系），系统不自动查库比对。
 * 因此本表的「专家-企业关系主数据」维护不属于判定链路：表与接口按库设计保留，
 * 作为 COI 自动比对（{@code IEvalCoiMatchService}）的数据基础，当前不参与自动判定。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalExpertRelationServiceImpl implements IEvalExpertRelationService
{

    /** 企业未入库时 ent_id 的取值 */
    private static final long ENT_NOT_IN_MASTER = 0L;

    /** 企业名称文本列长度上限 */
    private static final int ENT_NAME_MAX_LENGTH = 200;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_RELATION = "eval_expert_relation";

    @Autowired
    private EvalExpertRelationMapper relationMapper;

    @Autowired
    private IEvalExpertService evalExpertService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalExpertRelation> selectRelationList(EvalExpertRelation query)
    {
        EvalExpertRelation condition = query == null ? new EvalExpertRelation() : query;
        return relationMapper.selectList(Wrappers.<EvalExpertRelation>lambdaQuery()
                .eq(condition.getExpertId() != null, EvalExpertRelation::getExpertId, condition.getExpertId())
                .eq(condition.getEntId() != null, EvalExpertRelation::getEntId, condition.getEntId())
                .eq(StringUtils.isNotEmpty(condition.getRelationType()), EvalExpertRelation::getRelationType,
                        condition.getRelationType())
                .like(StringUtils.isNotEmpty(condition.getEntNameText()), EvalExpertRelation::getEntNameText,
                        condition.getEntNameText())
                .orderByAsc(EvalExpertRelation::getExpertId)
                .orderByDesc(EvalExpertRelation::getId));
    }

    @Override
    public EvalExpertRelation selectRelationById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return relationMapper.selectById(id);
    }

    @Override
    public void fillDisplayNames(List<EvalExpertRelationVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> entIds = new HashSet<>();
        for (EvalExpertRelationVo row : rows)
        {
            if (row.getExpertId() != null)
            {
                expertIds.add(row.getExpertId());
            }
            // entId=0 是「企业未入库」的哨兵值，企业库里没有这条，不参与查询
            if (!isUnregisteredEnt(row.getEntId()))
            {
                entIds.add(row.getEntId());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> expertCodes = orgNameService.expertCodes(expertIds);
        Map<Long, String> entNames = orgNameService.enterpriseNames(entIds);
        for (EvalExpertRelationVo row : rows)
        {
            row.setExpertCode(expertCodes.get(row.getExpertId()));
            row.setExpertName(expertNames.get(row.getExpertId()));
            // entId=0（企业未入库）没有企业库记录，展示名回落手填的 entNameText
            row.setEntName(isUnregisteredEnt(row.getEntId()) ? row.getEntNameText()
                    : entNames.get(row.getEntId()));
        }
    }

    /**
     * 企业是否未入库
     *
     * <p>表设计用 {@code ent_id=0} 作哨兵值表示「该企业尚未入共享企业库」，
     * 这种行没有企业库记录，名称只能用手填的 {@code ent_name_text}。
     *
     * @param entId 企业ID
     * @return 未入库返回 true
     */
    private boolean isUnregisteredEnt(Long entId)
    {
        return entId == null || entId == 0L;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertRelation(EvalExpertRelation relation)
    {
        normalizeAndValidate(relation);
        // 同一专家对同一企业的同一种关系类型只允许一条（与库唯一键 uk_eer_expert_ent_type 同口径）
        if (countSameRelation(relation.getExpertId(), relation.getEntId(), relation.getRelationType(), null) > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该专家与该企业的「{}」关系已登记过，请勿重复添加", relation.getRelationType()));
        }
        relation.setId(null);
        int rows = relationMapper.insert(relation);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_RELATION_ADD,
                BIZ_TYPE_RELATION, relation.getId(), buildBizCode(relation), null, relation, false);
        log.info("专家企业关系已新增：id={}, expertId={}, entId={}, type={}", relation.getId(),
                relation.getExpertId(), relation.getEntId(), relation.getRelationType());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateRelation(EvalExpertRelation relation)
    {
        if (relation == null || relation.getId() == null)
        {
            throw new ServiceException("关系ID不能为空");
        }
        EvalExpertRelation existing = selectRelationById(relation.getId());
        if (existing == null)
        {
            throw new ServiceException("专家企业关系不存在");
        }
        // 部分更新：把入参为空的字段按原值补齐后再校验。
        // 不补齐会导致「只改结束日期」这种请求被误判为「企业未入库却没填名称」。
        if (relation.getExpertId() == null)
        {
            relation.setExpertId(existing.getExpertId());
        }
        if (relation.getEntId() == null)
        {
            relation.setEntId(existing.getEntId());
        }
        if (StringUtils.isEmpty(relation.getEntNameText()))
        {
            relation.setEntNameText(existing.getEntNameText());
        }
        if (StringUtils.isEmpty(relation.getRelationType()))
        {
            relation.setRelationType(existing.getRelationType());
        }
        if (relation.getBeginDate() == null)
        {
            relation.setBeginDate(existing.getBeginDate());
        }
        if (relation.getEndDate() == null)
        {
            relation.setEndDate(existing.getEndDate());
        }
        normalizeAndValidate(relation);
        if (countSameRelation(relation.getExpertId(), relation.getEntId(), relation.getRelationType(),
                relation.getId()) > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该专家与该企业的「{}」关系已存在，不能改成重复的组合", relation.getRelationType()));
        }

        // ⚠️ 不能用 updateById：部分更新语义下清洗成 null 的 entNameText 会被 MP 忽略，
        // 旧文本残留库里。用 UpdateWrapper 显式 set，保证 entId≠0 时该列被真正清空。
        int rows = relationMapper.update(relation,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<EvalExpertRelation>()
                        .eq(EvalExpertRelation::getId, relation.getId())
                        .set(EvalExpertRelation::getEntNameText, relation.getEntNameText()));
        EvalExpertRelation updated = selectRelationById(relation.getId());
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_RELATION_EDIT,
                BIZ_TYPE_RELATION, relation.getId(), buildBizCode(updated), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteRelationById(Long id)
    {
        EvalExpertRelation existing = selectRelationById(id);
        if (existing == null)
        {
            throw new ServiceException("专家企业关系不存在");
        }
        int rows = relationMapper.deleteById(id);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_RELATION_DELETE,
                BIZ_TYPE_RELATION, id, buildBizCode(existing), existing, null, false);
        log.info("专家企业关系已删除：id={}, expertId={}, entId={}", id, existing.getExpertId(),
                existing.getEntId());
        return rows;
    }

    // ==================== 内部方法 ====================

    /**
     * 归一化并校验关系记录
     *
     * @param relation 关系记录
     */
    private void normalizeAndValidate(EvalExpertRelation relation)
    {
        if (relation == null)
        {
            throw new ServiceException("专家企业关系不能为空");
        }
        if (relation.getExpertId() == null)
        {
            throw new ServiceException("专家ID不能为空");
        }
        EvalExpert expert = evalExpertService.selectExpertById(relation.getExpertId());
        if (expert == null)
        {
            throw new ServiceException("专家不存在或已删除，无法登记企业关系");
        }
        if (StringUtils.isEmpty(relation.getRelationType())
                || sztbDictMapper.existsDictValue(SztbDictTypes.EXPERT_ENT_REL, relation.getRelationType()) == null)
        {
            throw new ServiceException(StringUtils.format("关系类型非法：{}", relation.getRelationType()));
        }

        // ent_id 为空按 0（企业未入库）处理
        if (relation.getEntId() == null)
        {
            relation.setEntId(ENT_NOT_IN_MASTER);
        }
        if (relation.getEntId() == ENT_NOT_IN_MASTER)
        {
            if (StringUtils.isEmpty(relation.getEntNameText()))
            {
                throw new ServiceException("企业未入库（entId=0）时必须填写企业名称文本 entNameText");
            }
        }
        else
        {
            if (relationMapper.countEnterprise(relation.getEntId()) == 0)
            {
                throw new ServiceException(StringUtils.format(
                        "企业不存在：entId={}；若该企业尚未入库，请把 entId 传 0 并填写 entNameText",
                        relation.getEntId()));
            }
            // 已入库企业的展示名一律以企业库为准，手填文本不参与展示与 COI 匹配，
            // 静默清洗防止「一家企业两个名字」的脏数据落库（前端误传/表单回显残留都会发生）
            relation.setEntNameText(null);
        }
        if (StringUtils.isNotEmpty(relation.getEntNameText())
                && relation.getEntNameText().length() > ENT_NAME_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("企业名称长度不能超过 {} 个字符", ENT_NAME_MAX_LENGTH));
        }
        if (relation.getBeginDate() != null && relation.getEndDate() != null
                && relation.getBeginDate().after(relation.getEndDate()))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
    }

    /**
     * 统计同专家 + 同企业 + 同关系类型的记录数。
     *
     * <p><b>为什么不比对 {@code ent_name_text}：</b>数据库唯一键是
     * {@code uk_eer_expert_ent_type (expert_id, ent_id, relation_type)}，不含该列。
     * 当 {@code ent_id=0}（企业未入库）时，「同一专家 + 同一关系类型」在库层面就只能存一条，
     * 无论手填企业名是否相同——服务层即便按名称放行，落库也会被唯一键挡回。
     *
     * <p>因此本方法维持与唯一键一致的口径：<b>{@code ent_id} 是唯一的企业标识，
     * {@code ent_name_text} 仅作未入库企业的展示与模糊匹配用</b>。
     * 若日后要支持「未入库企业按名称各存一条」，需先给唯一键加上该列。
     */
    private long countSameRelation(Long expertId, Long entId, String relationType, Long excludeId)
    {
        return relationMapper.selectCount(Wrappers.<EvalExpertRelation>lambdaQuery()
                .eq(EvalExpertRelation::getExpertId, expertId)
                .eq(EvalExpertRelation::getEntId, entId)
                .eq(EvalExpertRelation::getRelationType, relationType)
                .ne(excludeId != null, EvalExpertRelation::getId, excludeId));
    }

    /**
     * 拼接审计用的可读业务编码
     *
     * @param relation 关系记录
     * @return 形如 expertId=1/ent=某某科技有限公司/employment
     */
    private String buildBizCode(EvalExpertRelation relation)
    {
        if (relation == null)
        {
            return null;
        }
        String ent = relation.getEntId() != null && relation.getEntId() != ENT_NOT_IN_MASTER
                ? String.valueOf(relation.getEntId())
                : relation.getEntNameText();
        return StringUtils.format("expertId={}/ent={}/{}", relation.getExpertId(), ent,
                relation.getRelationType());
    }
}
