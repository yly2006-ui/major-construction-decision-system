package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.Mapper;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.entity.EvalScoreDim;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreDimVo;

/**
 * 评分维度明细（表 {@code eval_score_dim}）的实体 / 响应映射
 *
 * <p>无独立端点、也不单独收增改入参：维度明细随评分主体一起提交（{@code EvalScoreBo.dims}），
 * 由 {@code EvalScoreServiceImpl} 先删后插落库，因此本接口只有输出方向的方法。
 *
 * <p>本接口<b>不是死代码</b>：
 * {@link EvalScoreConvert} 通过 {@code uses = EvalScoreDimConvert.class} 引用本接口，
 * 把 {@code EvalScoreVo.dims}（{@code List<EvalScoreDim>} → {@code List<EvalScoreDimVo>}）
 * 这一段跨聚合映射接过来，保证五维明细的字段映射在本项目里只有一份——以后要加维度字段，
 * 只改本接口即可，评分详情会跟着生效。
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalScoreDimConvert
{
    /**
     * 输出路径：实体 → 响应
     *
     * @param entity 评分维度明细实体
     * @return 评分维度明细响应
     */
    EvalScoreDimVo toVo(EvalScoreDim entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 评分维度明细实体列表
     * @return 评分维度明细响应列表
     */
    List<EvalScoreDimVo> toVoList(List<EvalScoreDim> list);
}
