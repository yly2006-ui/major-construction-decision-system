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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.mapper.WfVerdictAuditMapper;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 审定模块行级可见范围单元测试（模块 06）
 *
 * <p>验证 {@link VerdictPermissionSupport} 的三级口径与四个读路径的接入：
 * <b>专业负责人只看本专业 → 学院管理员只看本院 → 教务处 / 校领导 / 超管不受限</b>，
 * 解析不出归属时 fail-closed。
 *
 * <p>驱动这两件事的背景（2026-10-10）：{@code sztb:verdict:list} 同时授给了
 * 103 专业负责人，只按学院收窄会把专业负责人放大成整院可见 —— 库内实测
 * major01（绑定 {@code major_id=1}）拿到本院 13 条审定，其中 3 条属于专业 2 / 专业 4，
 * 而他本该只看到本专业的 10 条。
 *
 * <p>刻意用<b>真实的</b> {@code VerdictPermissionSupport}（只 mock 它依赖的
 * {@code OrgNameMapper}）而不是把 support 整个 mock 掉：这样断言的才是收窄逻辑本身，
 * 若 support 没被接上（改了 Service 忘了注入），测试会真的变红。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库。登录上下文用 {@code SecurityContextHolder}
 * 伪造（{@code SecurityUtils.getUserId()} 走的就是它），不用 mockStatic。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class EvalVerdictScopeTest
{
    /** 当前登录用户 */
    private static final Long USER_ID = 200L;

    /** 该用户绑定的学院 */
    private static final Long OWN_COLLEGE = 100L;

    /** 该用户绑定的专业 */
    private static final Long OWN_MAJOR = 1L;

    /** 别人家的学院 */
    private static final Long OTHER_COLLEGE = 999L;

    /** 别人家的专业 */
    private static final Long OTHER_MAJOR = 4L;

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

    /** 行级范围的真实实现，只把它的 OrgNameMapper 换成 mock */
    private final VerdictPermissionSupport permissionSupport = new VerdictPermissionSupport();

    @Mock
    private OrgNameMapper orgNameMapper;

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

    @BeforeEach
    void wirePermissionSupport()
    {
        ReflectionTestUtils.setField(permissionSupport, "orgNameMapper", orgNameMapper);
        ReflectionTestUtils.setField(service, "verdictPermissionSupport", permissionSupport);
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    // ==================== 审定列表 ====================

    @Test
    @DisplayName("专业负责人查审定列表：只按本专业收窄，不放大成整院")
    void verdictListShouldScopeToOwnMajor()
    {
        loginAsMajorLeader();

        service.selectVerdictList(new EvalVerdict());

        Wrapper<EvalVerdict> wrapper = capturedVerdictWrapper();
        assertThat(wrapper.getSqlSegment()).contains("major_id");
        assertThat(wrapper.getSqlSegment()).doesNotContain("college_id");
        assertThat(paramsOf(wrapper)).contains(OWN_MAJOR);
    }

    @Test
    @DisplayName("学院管理员查审定列表：按本院收窄")
    void verdictListShouldScopeToOwnCollege()
    {
        loginAsCollegeAdmin();

        service.selectVerdictList(new EvalVerdict());

        Wrapper<EvalVerdict> wrapper = capturedVerdictWrapper();
        assertThat(wrapper.getSqlSegment()).contains("college_id");
        assertThat(paramsOf(wrapper)).contains(OWN_COLLEGE);
    }

    @Test
    @DisplayName("教务处（不绑专业也不绑学院）查审定列表：不加任何范围条件")
    void verdictListShouldNotScopeWhenUnrestricted()
    {
        loginUnrestricted();

        service.selectVerdictList(new EvalVerdict());

        Wrapper<EvalVerdict> wrapper = capturedVerdictWrapper();
        assertThat(wrapper.getSqlSegment()).doesNotContain("college_id").doesNotContain("major_id");
    }

    @Test
    @DisplayName("取不到登录上下文查审定列表：加恒假条件，查不出任何数据")
    void verdictListShouldDenyAllWithoutAuthContext()
    {
        // 不登录：SecurityUtils.getUserId() 会抛，须被兜住并判为受限
        service.selectVerdictList(new EvalVerdict());

        assertThat(capturedVerdictWrapper().getSqlSegment()).contains("1 = 0");
    }

    // ==================== 规则分列表（无 college_id 冗余列） ====================

    @Test
    @DisplayName("专业负责人查规则分列表：只按本专业收窄")
    void ruleScoreListShouldScopeToOwnMajor()
    {
        loginAsMajorLeader();

        service.selectRuleScoreList(new EvalRuleScore());

        Wrapper<EvalRuleScore> wrapper = capturedRuleScoreWrapper();
        assertThat(wrapper.getSqlSegment()).contains("major_id");
        assertThat(paramsOf(wrapper)).contains(OWN_MAJOR);
    }

    @Test
    @DisplayName("学院管理员查规则分列表：按本院专业集合收窄")
    void ruleScoreListShouldScopeToCollegeMajors()
    {
        loginAsCollegeAdmin();
        when(orgNameMapper.selectMajorIdsByCollegeId(OWN_COLLEGE)).thenReturn(List.of(409L, 410L));

        service.selectRuleScoreList(new EvalRuleScore());

        Wrapper<EvalRuleScore> wrapper = capturedRuleScoreWrapper();
        assertThat(wrapper.getSqlSegment()).contains("major_id").containsIgnoringCase("in");
        assertThat(paramsOf(wrapper)).contains(409L, 410L);
    }

    @Test
    @DisplayName("学院管理员查规则分列表：本院无专业时查不出任何数据，不放开成全校")
    void ruleScoreListShouldDenyAllWhenCollegeHasNoMajor()
    {
        loginAsCollegeAdmin();
        when(orgNameMapper.selectMajorIdsByCollegeId(OWN_COLLEGE)).thenReturn(new ArrayList<>());

        service.selectRuleScoreList(new EvalRuleScore());

        assertThat(capturedRuleScoreWrapper().getSqlSegment()).contains("1 = 0");
    }

    // ==================== 决策单记录下拉 ====================

    @Test
    @DisplayName("专业负责人查决策单下拉：忽略前端传的学院，强制本专业")
    void orderCandidatesShouldNarrowToOwnMajor()
    {
        loginAsMajorLeader();

        service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        // includeGenerated=true → excludeGenerated=false；专业分支把学院置空（专业是最紧的一层）
        verify(verdictMapper).selectOrderCandidates(eq(7L), eq(OWN_MAJOR), isNull(), eq(false), anyInt());
    }

    @Test
    @DisplayName("学院管理员查决策单下拉：忽略前端传的学院，强制本院")
    void orderCandidatesShouldNarrowToOwnCollege()
    {
        loginAsCollegeAdmin();

        service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        verify(verdictMapper).selectOrderCandidates(eq(7L), isNull(), eq(OWN_COLLEGE), eq(false), anyInt());
    }

    @Test
    @DisplayName("教务处查决策单下拉：保留前端传的学院参数")
    void orderCandidatesShouldKeepCallerCollegeWhenUnrestricted()
    {
        loginUnrestricted();

        service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        verify(verdictMapper).selectOrderCandidates(eq(7L), isNull(), eq(OTHER_COLLEGE), eq(false), anyInt());
    }

    @Test
    @DisplayName("可见范围解析不出来时查决策单下拉：直接空候选，不退回全校")
    void orderCandidatesShouldReturnEmptyWhenScopeUnresolvable()
    {
        // 不登录 → fail-closed
        List<?> rows = service.selectOrderCandidates(7L, null, OTHER_COLLEGE, true);

        assertThat(rows).isEmpty();
        verify(verdictMapper, never()).selectOrderCandidates(any(), any(), any(), anyBoolean(), anyInt());
    }

    // ==================== 详情 / 闸门留痕可见性 ====================

    @Test
    @DisplayName("详情可见性：专业负责人看本专业可见、别专业报错")
    void visibleErrorShouldScopeToOwnMajor()
    {
        loginAsMajorLeader();

        assertThat(service.verdictVisibleError(verdictOf(OWN_COLLEGE, OWN_MAJOR))).isNull();
        assertThat(service.verdictVisibleError(verdictOf(OWN_COLLEGE, OTHER_MAJOR))).contains("其他专业");
    }

    @Test
    @DisplayName("详情可见性：学院管理员看本院可见、别院报错")
    void visibleErrorShouldScopeToOwnCollege()
    {
        loginAsCollegeAdmin();

        assertThat(service.verdictVisibleError(verdictOf(OWN_COLLEGE, OTHER_MAJOR))).isNull();
        assertThat(service.verdictVisibleError(verdictOf(OTHER_COLLEGE, OTHER_MAJOR))).contains("其他学院");
    }

    @Test
    @DisplayName("详情可见性：教务处可见任意学院任意专业，记录不存在仍报错")
    void visibleErrorShouldAllowAllWhenUnrestricted()
    {
        loginUnrestricted();

        assertThat(service.verdictVisibleError(verdictOf(OTHER_COLLEGE, OTHER_MAJOR))).isNull();
        assertThat(service.verdictVisibleError(null)).isEqualTo("审定记录不存在");
    }

    @Test
    @DisplayName("详情可见性：无登录上下文时 fail-closed（不抛异常，也不放开）")
    void visibleErrorShouldDenyWithoutAuthContext()
    {
        // 不登录：判为受限而不是不受限 —— 与模块 03 / 04 同一方向
        assertThat(service.verdictVisibleError(verdictOf(OWN_COLLEGE, OWN_MAJOR)))
                .isEqualTo("无权查看该审定记录");
    }

    // ==================== 造数与工具 ====================

    /** 专业负责人：两条绑定都在，专业优先 */
    private void loginAsMajorLeader()
    {
        loginAs(USER_ID);
        when(orgNameMapper.selectMajorIdByUserId(USER_ID)).thenReturn(OWN_MAJOR);
        when(orgNameMapper.selectCollegeIdByUserId(USER_ID)).thenReturn(OWN_COLLEGE);
    }

    /** 学院管理员：只绑学院 */
    private void loginAsCollegeAdmin()
    {
        loginAs(USER_ID);
        when(orgNameMapper.selectMajorIdByUserId(USER_ID)).thenReturn(null);
        when(orgNameMapper.selectCollegeIdByUserId(USER_ID)).thenReturn(OWN_COLLEGE);
    }

    /** 教务处 / 校领导 / 超管：两条绑定都为空 */
    private void loginUnrestricted()
    {
        loginAs(USER_ID);
        when(orgNameMapper.selectMajorIdByUserId(USER_ID)).thenReturn(null);
        when(orgNameMapper.selectCollegeIdByUserId(USER_ID)).thenReturn(null);
    }

    private void loginAs(Long userId)
    {
        Authentication authentication = mock(Authentication.class);
        LoginUser loginUser = new LoginUser();
        loginUser.setUserId(userId);
        when(authentication.getPrincipal()).thenReturn(loginUser);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private EvalVerdict verdictOf(Long collegeId, Long majorId)
    {
        EvalVerdict verdict = new EvalVerdict();
        verdict.setVerdictId(1L);
        verdict.setCollegeId(collegeId);
        verdict.setMajorId(majorId);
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
