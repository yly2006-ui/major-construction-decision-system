package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.fill.domain.query.AbilitySelfQuery;
import com.ruoyi.sztb.fill.domain.update.AbilitySelfBatchUpdate;
import com.ruoyi.sztb.fill.domain.vo.AbilityDiagnosisVo;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.domain.vo.AnchorScaleOptionVo;

/**
 * 能力表五维自评服务（模块 04 / T04-4）
 *
 * <p>「学校能力表」判断的是「能不能做成」，五维为师资 / 课程 / 实训 / 企业合作 / 成本，
 * 每维按锚点量表选 1-5 档并附说明与佐证。
 *
 * <p><b>五维一次保存，不做单维接口</b>：能力表是一个整体结论，用户在同一屏里对着
 * 五个维度互相比较着打分，单维保存会让「保存到一半」这种中间态暴露给后端。
 *
 * <p><b>量表版本必须落库</b>（BR-DICT-05）：自评与校评共用量表但版本可以不同，
 * 不存版本的话，事后换量表就无法复算当时的档位意味着什么。
 * 因此保存时必须带 {@code scale_version}，查询量表也必须带版本号。
 *
 * @author ocy
 */
public interface IAbilitySelfService
{
    /**
     * 查询某册子的五维自评
     *
     * @param query 查询条件
     * @return 分页列表（五维至多五行）
     */
    TableDataInfo<AbilitySelfVo> pageQuery(AbilitySelfQuery query);

    /**
     * 查询某册子的五维自评（不分页，供填报页一次性渲染）
     *
     * @param submissionId 册子ID
     * @return 五维自评，按维度字典顺序
     */
    R<List<AbilitySelfVo>> listBySubmission(Long submissionId);

    /**
     * 批量保存五维自评（新增或覆盖）
     *
     * <p>校验：维度须命中字典、档位 1-5、量表版本非空、说明非空；
     * 同册子同维度已存在则更新、不存在则插入（uk_fas_sub_dim）。
     * 保存后回填低星提醒与诊断文案。
     *
     * @param batch 批量入参
     * @return 操作结果
     */
    R<?> saveBatch(AbilitySelfBatchUpdate batch);

    /**
     * 专业负责人确认系统差距诊断（BR-FILL-04「系统初拟差距诊断，负责人确认」）
     *
     * @param submissionId 册子ID
     * @return 操作结果
     */
    R<?> confirm(Long submissionId);

    /**
     * 锚点量表下拉选项
     *
     * <p><b>必须带版本号</b>（BR-DICT-05）：不带版本取到的档位含义可能是别的量表口径下的，
     * 拿它去填自评就会把两套标准混在一起。
     *
     * @param dimCode 维度
     * @param scaleVersion 量表版本号，可空（空则取当前最新版本）
     * @return 该维度的 5 个档位
     */
    R<List<AnchorScaleOptionVo>> anchorScaleOptions(String dimCode, String scaleVersion);

    /**
     * 差距诊断预览（不落库）
     *
     * <p>按锚点量表把五维档位翻译成诊断文案，供填报页在保存前预览。
     *
     * @param submissionId 册子ID
     * @return 五维诊断
     */
    R<List<AbilityDiagnosisVo>> diagnosis(Long submissionId);
}
