package com.ruoyi.sztb.org.service.impl;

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
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.vo.MajorOptionVo;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 专业候选下拉的行级可见范围单元测试（模块 01）
 *
 * <p>验证 {@link OrgPermissionSupport} 的三级口径与
 * {@code OrgMajorServiceImpl#majorOptions()} 的接入：
 * <b>专业负责人只有本专业 → 学院管理员只有本院 → 教务处 / 校领导 / 超管全量</b>，
 * 解析不出归属时 fail-closed。
 *
 * <p>驱动这件事的背景（2026-10-10）：工单页 / 异议页的「涉及专业」筛选框读的是
 * {@code /sztb/org/major/list}，那是一条**不收窄**的接口（它同时是全仓的专业名称字典，
 * 能力点页 / 课程页对学院管理员是全校共享口径，靠它映射别院专业的名称）。
 * 于是学院管理员 / 专业负责人的下拉里绝大多数专业一选就是空表。
 * 本测试盯的是新开的那条收窄接口没接错。
 *
 * <p><b>刻意用真实的 {@code OrgPermissionSupport}</b>（只 mock 它依赖的
 * {@code OrgNameMapper}）而不是把 support 整个 mock 掉：这样断言的才是收窄逻辑本身，
 * 若 support 没被接上（改了 Service 忘了注入），测试会真的变红。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库。登录上下文用 {@code SecurityContextHolder}
 * 伪造（{@code SecurityUtils.getUserId()} 走的就是它），不用 mockStatic。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class OrgMajorOptionsScopeTest
{
    /** 当前登录用户 */
    private static final Long USER_ID = 200L;

    /** 该用户绑定的学院 */
    private static final Long OWN_COLLEGE = 100L;

    /** 该用户绑定的专业 */
    private static final Long OWN_MAJOR = 1L;

    @Mock
    private OrgMajorMapper majorMapper;

    @Mock
    private OrgNameMapper orgNameMapper;

    /** 行级范围的真实实现，只把它的 OrgNameMapper 换成 mock */
    private final OrgPermissionSupport permissionSupport = new OrgPermissionSupport();

    @InjectMocks
    private OrgMajorServiceImpl service;

    /**
     * LambdaQueryWrapper 把 {@code OrgMajor::getCollegeId} 解析成列名要靠实体的 TableInfo，
     * 纯单测没有 MyBatis 启动流程来注册它，不手工初始化的话取 SQL 片段会抛
     * 「can not find lambda cache for this entity」。
     */
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, OrgMajor.class);
    }

    @BeforeEach
    void wirePermissionSupport()
    {
        ReflectionTestUtils.setField(permissionSupport, "orgNameMapper", orgNameMapper);
        ReflectionTestUtils.setField(service, "orgPermissionSupport", permissionSupport);
    }

    @AfterEach
    void clearSecurityContext()
    {
        SecurityContextHolder.clearContext();
    }

    // ==================== 候选收窄 ====================

    @Test
    @DisplayName("专业负责人取专业候选：只按本专业收窄，不放大成整院")
    void majorOptionsShouldScopeToOwnMajor()
    {
        loginAsMajorLeader();
        when(majorMapper.selectList(any())).thenReturn(List.of(majorOf(OWN_MAJOR, OWN_COLLEGE)));

        service.majorOptions();

        Wrapper<OrgMajor> wrapper = capturedWrapper();
        assertThat(whereOf(wrapper)).contains("major_id");
        assertThat(whereOf(wrapper)).doesNotContain("college_id");
        assertThat(paramsOf(wrapper)).contains(OWN_MAJOR);
    }

    @Test
    @DisplayName("学院管理员取专业候选：按本院收窄（org_major 有 college_id 直列，不必反查专业集合）")
    void majorOptionsShouldScopeToOwnCollege()
    {
        loginAsCollegeAdmin();
        when(majorMapper.selectList(any())).thenReturn(List.of(majorOf(OWN_MAJOR, OWN_COLLEGE)));

        service.majorOptions();

        Wrapper<OrgMajor> wrapper = capturedWrapper();
        assertThat(whereOf(wrapper)).contains("college_id");
        assertThat(paramsOf(wrapper)).contains(OWN_COLLEGE);
    }

    @Test
    @DisplayName("教务处/校领导/超管取专业候选：不加任何范围条件，全校候选")
    void majorOptionsShouldNotScopeWhenUnrestricted()
    {
        loginUnrestricted();
        when(majorMapper.selectList(any())).thenReturn(List.of(majorOf(OWN_MAJOR, OWN_COLLEGE)));

        service.majorOptions();

        Wrapper<OrgMajor> wrapper = capturedWrapper();
        assertThat(whereOf(wrapper)).doesNotContain("college_id").doesNotContain("major_id");
        // where 段里只剩 del_flag，即确实没加任何范围条件
        assertThat(paramsOf(wrapper)).containsExactly("0");
    }

    @Test
    @DisplayName("取不到登录上下文取专业候选：加恒假条件，下拉为空而不是退回全校")
    void majorOptionsShouldDenyAllWithoutAuthContext()
    {
        // 不登录：SecurityUtils.getUserId() 会抛，须被兜住并判为受限
        service.majorOptions();

        assertThat(capturedWrapper().getSqlSegment()).contains("1 = 0");
    }

    // ==================== 与台账列表共有的口径 ====================

    @Test
    @DisplayName("专业候选只出未删除的，且与台账列表同序（sortNo、majorId 升序）")
    void majorOptionsShouldExcludeDeletedAndKeepLedgerOrder()
    {
        loginUnrestricted();
        service.majorOptions();

        Wrapper<OrgMajor> wrapper = capturedWrapper();
        assertThat(whereOf(wrapper)).contains("del_flag");
        assertThat(paramsOf(wrapper)).contains("0");
        // 与台账列表同序：sort_no 在前、major_id 兜底
        assertThat(wrapper.getSqlSegment()).containsIgnoringCase("order by sort_no asc").containsIgnoringCase("major_id asc");
    }

    @Test
    @DisplayName("专业候选按可见范围查出来的行原样转成下拉选项（值为专业ID，带学院ID供级联）")
    void majorOptionsShouldMapRowsToOptions()
    {
        loginUnrestricted();
        when(majorMapper.selectList(any())).thenReturn(List.of(majorOf(OWN_MAJOR, OWN_COLLEGE)));

        R<List<MajorOptionVo>> result = service.majorOptions();

        assertThat(result.getData()).hasSize(1);
        MajorOptionVo option = result.getData().get(0);
        assertThat(option.getMajorId()).isEqualTo(OWN_MAJOR);
        assertThat(option.getCollegeId()).isEqualTo(OWN_COLLEGE);
        assertThat(option.getMajorName()).isEqualTo("计算机科学与技术");
        assertThat(option.getMajorCode()).isEqualTo("080901");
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

    private OrgMajor majorOf(Long majorId, Long collegeId)
    {
        OrgMajor major = new OrgMajor();
        major.setMajorId(majorId);
        major.setMajorCode("080901");
        major.setMajorName("计算机科学与技术");
        major.setCollegeId(collegeId);
        return major;
    }

    /**
     * 取条件包装器的 where 段（砍掉 ORDER BY）
     *
     * <p>不能直接拿 {@code getSqlSegment()} 断言「不含 major_id」：段尾的
     * {@code ORDER BY sort_no ASC, major_id ASC} 里也有 major_id，会把「没收窄」
     * 误判成「收窄了」。
     */
    private String whereOf(Wrapper<OrgMajor> wrapper)
    {
        String segment = wrapper.getSqlSegment();
        int orderBy = segment.toUpperCase().indexOf("ORDER BY");
        return orderBy < 0 ? segment : segment.substring(0, orderBy);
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
    private Wrapper<OrgMajor> capturedWrapper()
    {
        ArgumentCaptor<Wrapper<OrgMajor>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(majorMapper).selectList(captor.capture());
        return captor.getValue();
    }
}
