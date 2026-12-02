package com.ruoyi.sztb.snapshot.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.mapper.WfVerdictAuditMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审定模块行级数据范围单元测试（模块 06）
 *
 * <p>重点验证 2026-10-10 补齐的学院隔离：学院管理员（{@code sys_user_ext.college_id} 非空）
 * 只能看本院审定数据，教务处 / 校领导 / 超管（不绑学院）仍是全校视角。
 * 写路径（{@code submitGateAudit} 的学院初审限本院）此前已有守卫，本次补的是读路径，
 * 覆盖列表、规则分列表、审定记录下拉与「按 ID 直取」的详情可见性判定。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库。登录上下文用 {@code SecurityContextHolder}
 * 伪造（{@code SecurityUtils.getUserId()} 走的就是它），不用 mockStatic。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class EvalVerdictCollegeScopeTest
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

    /**
     * LambdaQueryWrapper 把 {@code EvalVerdict::getCollegeId} 解析成列名要靠实体的 TableInfo，
     * 纯单测没有 MyBatis 启动流程来注册它，不手工初始化的话取 SQL 片段会抛
     * 「can not find lambda cache for this entity」。这里给两个被测实体补上。
     */
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, EvalVerdict.class);
        TableInfoHelper.initTableInfo(assistant, EvalRuleScore.class);
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    // ==================== 审定列表 ====================

    @Test
    @DisplayName("学院管理员查审定列表：条件里收窄到本院")
    void listShouldScopeToOwnCollege()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);

        service.selectVerdictList(new EvalVerdict());

        Wrapper<EvalVerdict> wrapper = capturedVerdictWrapper();
        assertThat(wrapper.getSqlSegment()).contains("college_id");
        assertThat(paramsOf(wrapper)).contains(OWN_COLLEGE);
    }

    @Test
    @DisplayName("教务处/超管（不绑学院）查审定列表：不加学院条件，全校视角")
    void listShouldNotScopeWhenNoCollegeBinding()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(null);

        service.selectVerdictList(new EvalVerdict());

        assertThat(capturedVerdictWrapper().getSqlSegment()).doesNotContain("college_id");
    }

    // ==================== 规则分列表（无 college_id 冗余列） ====================

    @Test
    @DisplayName("学院管理员查规则分列表：按本院专业集合收窄")
    void ruleScoreListShouldScopeToCollegeMajors()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);
        when(orgNameService.majorIdsOfCollege(OWN_COLLEGE)).thenReturn(List.of(409L, 410L));

        service.selectRuleScoreList(new EvalRuleScore());

        Wrapper<EvalRuleScore> wrapper = capturedRuleScoreWrapper();
        assertThat(wrapper.getSqlSegment()).contains("major_id").containsIgnoringCase("in");
        assertThat(paramsOf(wrapper)).contains(409L, 410L);
    }

    @Test
    @DisplayName("学院管理员查规则分列表：本院无专业时查不出任何数据，不放开成全校")
    void ruleScoreListShouldReturnNothingWhenCollegeHasNoMajor()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);
        when(orgNameService.majorIdsOfCollege(OWN_COLLEGE)).thenReturn(new ArrayList<>());

        service.selectRuleScoreList(new EvalRuleScore());

        assertThat(capturedRuleScoreWrapper().getSqlSegment()).contains("1 = 0");
    }

    // ==================== 决策单下拉 ====================

    @Test
    @DisplayName("学院管理员查决策单下拉：忽略前端传的学院参数，强制本院")
    void orderCandidatesShouldIgnoreCallerCollege()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);

        service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        // includeGenerated=true → excludeGenerated=false
        verify(verdictMapper).selectOrderCandidates(eq(7L), isNull(), eq(OWN_COLLEGE), eq(false), anyInt());
    }

    @Test
    @DisplayName("教务处查决策单下拉：保留前端传的学院参数")
    void orderCandidatesShouldKeepCallerCollegeForOffice()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(null);

        service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        verify(verdictMapper).selectOrderCandidates(eq(7L), isNull(), eq(OTHER_COLLEGE), eq(false), anyInt());
    }

    // ==================== 详情 / 闸门留痕可见性 ====================

    @Test
    @DisplayName("详情可见性：本院可见、跨院报错、记录不存在报错")
    void visibleErrorShouldScopeToOwnCollege()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(OWN_COLLEGE);

        assertThat(service.verdictVisibleError(null)).isEqualTo("审定记录不存在");
        assertThat(service.verdictVisibleError(verdictOf(OWN_COLLEGE))).isNull();
        assertThat(service.verdictVisibleError(verdictOf(OTHER_COLLEGE))).contains("其他学院");
    }

    @Test
    @DisplayName("详情可见性：教务处/超管（不绑学院）可见任意学院")
    void visibleErrorShouldAllowAllWhenNoCollegeBinding()
    {
        loginAs(USER_ID);
        when(orgNameService.collegeIdOfUser(USER_ID)).thenReturn(null);

        assertThat(service.verdictVisibleError(verdictOf(OTHER_COLLEGE))).isNull();
        assertThat(service.verdictVisibleError(null)).isEqualTo("审定记录不存在");
    }

    @Test
    @DisplayName("无登录上下文（定时任务/系统调用）按全校视角处理，不抛异常")
    void visibleErrorShouldNotThrowWithoutAuthContext()
    {
        // 不调用 loginAs：SecurityUtils.getUserId() 会抛，须被兜住
        assertThat(service.verdictVisibleError(verdictOf(OTHER_COLLEGE))).isNull();
    }

    // ==================== 造数与工具 ====================

    private void loginAs(Long userId)
    {
        Authentication authentication = mock(Authentication.class);
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        when(authentication.getPrincipal()).thenReturn(loginUser);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private EvalVerdict verdictOf(Long collegeId)
    {
        EvalVerdict verdict = new EvalVerdict();
        verdict.setVerdictId(1L);
        verdict.setCollegeId(collegeId);
        return verdict;
    }

    /**
     * 取条件包装器里已绑定的参数值集合
     *
     * <p>取值前必须先触碰 {@code getSqlSegment()}：MP 的条件段与参数绑定都是惰性 lambda，
     * 不物化 SQL 片段的话参数表还是空的。断言顺序上先断言 SQL 片段、再断言参数值即天然满足。
     */
    @SuppressWarnings("rawtypes")
    private Collection<Object> paramsOf(Wrapper<?> wrapper)
    {
        return ((AbstractWrapper) wrapper).getParamNameValuePairs().values();
    }

    @SuppressWarnings("unchecked")
    private Wrapper<EvalVerdict> capturedVerdictWrapper()
    {
        ArgumentCaptor<Wrapper<EvalVerdict>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(verdictMapper).selectList(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private Wrapper<EvalRuleScore> capturedRuleScoreWrapper()
    {
        ArgumentCaptor<Wrapper<EvalRuleScore>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(ruleScoreMapper).selectList(captor.capture());
        return captor.getValue();
    }
}
