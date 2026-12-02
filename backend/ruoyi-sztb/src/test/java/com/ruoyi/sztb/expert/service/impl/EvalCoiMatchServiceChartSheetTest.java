package com.ruoyi.sztb.expert.service.impl;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;
import com.ruoyi.sztb.expert.mapper.EvalExpertRelationMapper;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IChartSheetReadService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * COI 表格填报兜底匹配单测（模块 05）
 *
 * <p>验证老证据表没有数据时，能从新表产业图的企业名里匹配专家关系，
 * 避免新填报模式下 COI 预检永远不命中。
 *
 * @author yly
 */
@ExtendWith(MockitoExtension.class)
class EvalCoiMatchServiceChartSheetTest
{
    @Mock
    private EvalExpertRelationMapper relationMapper;

    @Mock
    private SztbDictMapper sztbDictMapper;

    @Mock
    private IChartSheetReadService chartSheetReadService;

    @Mock
    private DimSampleEnterpriseMapper sampleEnterpriseMapper;

    @InjectMocks
    private EvalCoiMatchServiceImpl service;

    @Test
    @DisplayName("老证据表为空时，按新表企业名命中同一家企业")
    void shouldMatchFromChartSheetWhenLegacyEvidenceIsEmpty()
    {
        when(relationMapper.matchCoiConflict(anyLong(), anyLong())).thenReturn(new ArrayList<>());
        when(chartSheetReadService.industryEnterpriseNames(945L))
                .thenReturn(List.of("福建新大陆软件工程有限公司"));
        when(sampleEnterpriseMapper.selectList(any())).thenReturn(List.of(enterprise()));
        when(relationMapper.selectList(any())).thenReturn(List.of(relation()));
        when(sztbDictMapper.selectDictLabel(anyString(), anyString())).thenReturn("任职");

        CoiMatchVo result = service.match(1L, 945L);

        assertThat(result.isHit()).isTrue();
        assertThat(result.getMatchType()).isEqualTo("uscc");
        assertThat(result.getEntId()).isEqualTo(1L);
        assertThat(result.getEntName()).isEqualTo("福建新大陆软件工程有限公司");
        assertThat(result.getRelationId()).isEqualTo(10L);
        assertThat(result.getReason()).contains("产业图");
    }

    private DimSampleEnterprise enterprise()
    {
        DimSampleEnterprise enterprise = new DimSampleEnterprise();
        enterprise.setEntId(1L);
        enterprise.setEntName("福建新大陆软件工程有限公司");
        enterprise.setUscc("91350100705315371T");
        return enterprise;
    }

    private EvalExpertRelation relation()
    {
        EvalExpertRelation relation = new EvalExpertRelation();
        relation.setId(10L);
        relation.setExpertId(1L);
        relation.setEntId(1L);
        relation.setRelationType("employment");
        return relation;
    }
}
