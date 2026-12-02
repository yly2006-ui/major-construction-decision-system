package com.ruoyi.sztb.snapshot.service.impl;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBatchBo;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditBatchResultVo;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.mapper.WfVerdictAuditMapper;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 批量提交闸门审核单元测试（模块 06）
 *
 * <p>验证批量入口的三件事：<b>逐单复用单条校验</b>（某单不过不影响其余单）、
 * <b>入参先去重保序</b>（多选带重复 ID 不该在结果里冒出假失败）、
 * <b>整批拒绝的两类</b>（超单批上限、教务处改判请求）。
 *
 * <p>刻意把 {@code self} 自代理指向被测对象本身（{@code ReflectionTestUtils.setField}），
 * 让批量循环走<b>真实</b>的 {@code submitGateAudit}：这样断言的才是「批量确实复用了单条那套校验」，
 * 而不是「批量调用了一个被 mock 掉的桩」。事务语义（每单独立回滚）由 Spring 代理在运行期提供，
 * 纯单测里没有代理，不在本测试的覆盖范围。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库。登录上下文用 {@code SecurityContextHolder} 伪造。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class EvalVerdictGateAuditBatchTest
{
    /** 当前登录用户 */
    private static final Long USER_ID = 200L;

    /** 该用户绑定的学院 */
    private static final Long OWN_COLLEGE = 100L;

    /** 别人家的学院 */
    private static final Long OTHER_COLLEGE = 999L;

    @Mock
    private EvalVerdictMapper verdictMapper;

    @Mock
    private EvalRuleScoreMapper ruleScoreMapper;

    @Mock
    private WfVerdictAuditMapper gateAuditMapper;

    @Mock
    private EvalSnapshotMapper snapshotMapper;

    @Mock
    private com.ruoyi.sztb.output.mapper.FillAbilitySelfMapper fillAbilitySelfMapper;

    @Mock
    private IEvalParamService evalParamService;

    @Mock
    private SztbDictMapper sztbDictMapper;

    @Mock
    private IBizAuditService bizAuditService;

    @Mock
    private IOrgNameService orgNameService;

    @InjectMocks
    private EvalVerdictServiceImpl service;

    @BeforeEach
    void wireSelfProxy()
    {
        // 自代理指向自身：批量的逐单调用落回真实的 submitGateAudit（见类注释）
        ReflectionTestUtils.setField(service, "self", service);
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    // ==================== 部分成功 ====================

    @Test
    @DisplayName("批量提交：本院两条通过、跨院一条失败，失败不影响其余单")
    void batchShouldAllowPartialSuccess()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);
        stubCollegePassDict();
        when(verdictMapper.selectById(1L)).thenReturn(draftVerdict(1L, OWN_COLLEGE));
        when(verdictMapper.selectById(2L)).thenReturn(draftVerdict(2L, OTHER_COLLEGE));
        when(verdictMapper.selectById(3L)).thenReturn(draftVerdict(3L, OWN_COLLEGE));
        when(verdictMapper.updateStatusIfMatch(anyLong(), eq("office_audit"), eq("draft"))).thenReturn(1);

        R<WfVerdictAuditBatchResultVo> rsp = service.submitGateAuditBatch(
                batchOf("college", "pass", 1L, 2L, 3L));

        assertThat(rsp.getCode()).isEqualTo(R.SUCCESS);
        WfVerdictAuditBatchResultVo data = rsp.getData();
        assertThat(data.getTotal()).isEqualTo(3);
        assertThat(data.getSuccessCount()).isEqualTo(2);
        assertThat(data.getFailCount()).isEqualTo(1);
        assertThat(data.getResults()).extracting(WfVerdictAuditBatchResultVo.Item::getVerdictId)
                .containsExactly(1L, 2L, 3L);
        assertThat(data.getResults().get(0).getSuccess()).isTrue();
        // 失败那单带出单条口径的原因，前端可直接展示
        assertThat(data.getResults().get(1).getSuccess()).isFalse();
        assertThat(data.getResults().get(1).getMessage()).contains("其他学院");
        assertThat(data.getResults().get(2).getSuccess()).isTrue();
        // 只有通过的两条落了留痕
        verify(gateAuditMapper, times(2)).insert(any(WfVerdictAudit.class));
    }

    // ==================== 入参归一 ====================

    @Test
    @DisplayName("批量提交：重复 ID 先去重，不产生「状态已被他人变更」的假失败")
    void batchShouldDedupIdsBeforeLoop()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);
        stubCollegePassDict();
        when(verdictMapper.selectById(1L)).thenReturn(draftVerdict(1L, OWN_COLLEGE));
        when(verdictMapper.updateStatusIfMatch(anyLong(), eq("office_audit"), eq("draft"))).thenReturn(1);

        R<WfVerdictAuditBatchResultVo> rsp = service.submitGateAuditBatch(
                batchOf("college", "pass", 1L, 1L, 1L));

        assertThat(rsp.getData().getTotal()).isEqualTo(1);
        assertThat(rsp.getData().getSuccessCount()).isEqualTo(1);
        assertThat(rsp.getData().getFailCount()).isZero();
        // 只落一条留痕即证明循环体只跑了一次（selectById 每单会调两次：读本体 + 审计后快照，不能拿它当计数）
        verify(gateAuditMapper, times(1)).insert(any(WfVerdictAudit.class));
    }

    @Test
    @DisplayName("批量提交：超过单批上限整批拒绝，一条都不处理")
    void batchShouldRejectOverLimit()
    {
        List<Long> ids = new ArrayList<>();
        for (long i = 1; i <= WfVerdictAuditBatchBo.MAX_BATCH_SIZE + 1; i++)
        {
            ids.add(i);
        }

        assertThatThrownBy(() -> service.submitGateAuditBatch(batchOf("college", "pass", ids)))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("单批最多");
        verify(verdictMapper, never()).selectById(anyLong());
    }

    // ==================== 整批拒绝：改判 ====================

    @Test
    @DisplayName("批量提交：带 finalCategory 的改判请求直接报错，不静默按系统建议通过")
    void batchShouldRejectCategoryAdjust()
    {
        WfVerdictAuditBatchBo bo = batchOf("office", "pass", 1L);
        bo.setFormalCheckJson("{\"finalCategory\":\"focus\",\"adjustReason\":\"学科布局调整\"}");

        assertThatThrownBy(() -> service.submitGateAuditBatch(bo))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("不支持调整最终类别");
        verify(verdictMapper, never()).selectById(anyLong());
    }

    @Test
    @DisplayName("批量提交：形式审查 JSON 非法时与单条同口径报错")
    void batchShouldRejectMalformedFormalCheckJson()
    {
        WfVerdictAuditBatchBo bo = batchOf("college", "pass", 1L);
        bo.setFormalCheckJson("[1,2,3]");

        assertThatThrownBy(() -> service.submitGateAuditBatch(bo))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("格式非法");
        verify(verdictMapper, never()).selectById(anyLong());
    }

    // ==================== 单条校验在批量里的表现 ====================

    @Test
    @DisplayName("批量提交：已审定的册子在该单上报「已通过」，其余单照常")
    void batchShouldReportAlreadyApproved()
    {
        // 不伪造登录：已审定的判断在 SecurityUtils.getUserId() 之前，这条路走不到取当前用户
        EvalVerdict approved = draftVerdict(1L, OWN_COLLEGE);
        approved.setVerdictStatus("approved");
        when(verdictMapper.selectById(1L)).thenReturn(approved);

        R<WfVerdictAuditBatchResultVo> rsp = service.submitGateAuditBatch(
                batchOf("college", "pass", 1L));

        assertThat(rsp.getData().getFailCount()).isEqualTo(1);
        assertThat(rsp.getData().getResults().get(0).getMessage()).contains("已通过");
    }

    @Test
    @DisplayName("批量提交：并发被抢占的单报「已被他人变更」，留痕不写")
    void batchShouldReportConcurrentConflict()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);
        stubCollegePassDict();
        when(verdictMapper.selectById(1L)).thenReturn(draftVerdict(1L, OWN_COLLEGE));
        when(verdictMapper.updateStatusIfMatch(anyLong(), eq("office_audit"), eq("draft"))).thenReturn(0);

        R<WfVerdictAuditBatchResultVo> rsp = service.submitGateAuditBatch(
                batchOf("college", "pass", 1L));

        assertThat(rsp.getData().getFailCount()).isEqualTo(1);
        assertThat(rsp.getData().getResults().get(0).getMessage()).contains("已被他人变更");
        verify(gateAuditMapper, never()).insert(any(WfVerdictAudit.class));
    }

    // ==================== 造数与工具 ====================

    /** 单条路径在「college 闸门 + pass」下要过的两次字典校验 */
    private void stubCollegePassDict()
    {
        when(sztbDictMapper.existsDictValue(eq(SztbDictTypes.GATE_TYPE), eq("college"))).thenReturn(1);
        when(sztbDictMapper.existsDictValue(eq(SztbDictTypes.AUDIT_RESULT), eq("pass"))).thenReturn(1);
    }

    private EvalVerdict draftVerdict(Long verdictId, Long collegeId)
    {
        EvalVerdict verdict = new EvalVerdict();
        verdict.setVerdictId(verdictId);
        verdict.setCollegeId(collegeId);
        verdict.setBatchId(7L);
        verdict.setMajorId(409L);
        verdict.setVerdictStatus("draft");
        return verdict;
    }

    private WfVerdictAuditBatchBo batchOf(String gateType, String auditResult, Long... verdictIds)
    {
        return batchOf(gateType, auditResult, new ArrayList<>(List.of(verdictIds)));
    }

    private WfVerdictAuditBatchBo batchOf(String gateType, String auditResult, List<Long> verdictIds)
    {
        WfVerdictAuditBatchBo bo = new WfVerdictAuditBatchBo();
        bo.setGateType(gateType);
        bo.setAuditResult(auditResult);
        bo.setVerdictIds(verdictIds);
        return bo;
    }

    private void loginAs(Long userId)
    {
        Authentication authentication = mock(Authentication.class);
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        when(authentication.getPrincipal()).thenReturn(loginUser);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
