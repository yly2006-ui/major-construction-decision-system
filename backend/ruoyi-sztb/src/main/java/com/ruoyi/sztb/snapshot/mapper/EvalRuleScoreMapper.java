package com.ruoyi.sztb.snapshot.mapper;

import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;

/**
 * 规则分 Mapper（模块 06）
 *
 * 一册一条（uk_rs_sub）。
 *
 * @author yly
 */
public interface EvalRuleScoreMapper extends BaseMapper<EvalRuleScore>
{
    /**
     * 按快照批量取规则分档位（快照列表补值用）
     *
     * <p>快照表自己的 {@code rule_level} 在真实流程下恒为空——规则分是冻结之后
     * （第 5 步 calc）才算的，而快照只 INSERT 不 UPDATE，事后无从回填。
     * 展示时改为按 {@code snapshot_id} 从本表取，一次查询覆盖整页。
     *
     * @param snapshotIds 快照ID集合（调用方保证非空且已去重）
     * @return 只带 snapshotId / ruleLevel 的规则分记录
     */
    @Select({"<script>",
            "select snapshot_id, rule_level from eval_rule_score where snapshot_id in",
            "<foreach collection='snapshotIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "</script>"})
    List<EvalRuleScore> selectLevelsBySnapshotIds(@Param("snapshotIds") Collection<Long> snapshotIds);
}
