package com.ruoyi.sztb.support.service.impl;

import java.util.Collection;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.support.domain.entity.SysUserExt;
import com.ruoyi.sztb.support.mapper.SysUserDeptMapper;
import com.ruoyi.sztb.support.mapper.SysUserExtMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 专业换学院的绑定联动单元测试（模块 01 改专业的派生动作）
 *
 * <p>盯的是 {@link UserMajorBindServiceImpl#syncMajorCollege} 的两处联动与三道护栏：
 * <b>副本整批改（含副本为空的脏行）→ 部门只在「当前部门 = 原学院映射部门」时才搬 →
 * 学院没映射部门 / 两侧映射同一部门时不搬</b>。
 *
 * <p>为什么值得单测：「{@code college_id} 必须等于该专业在 {@code org_major.college_id}」
 * 这条一致性规则库上无外键、无 CHECK、无触发器，写错了不报错、只在用户与角色总览页
 * 显示成另一个学院，属于「静默错」。其中最容易写错的一处是三值逻辑 ——
 * 判「副本需要改」用 {@code college_id <> ?} 时，副本为 NULL 的行<b>匹配不到</b>，
 * 漏了 {@code IS NULL} 分支就永远补不上（本仓真实数据里就有这样的行）。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库；SQL 的命中行数另由只读干跑对着真实库核过。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class UserMajorBindSyncCollegeTest
{
    private static final Long MAJOR_ID = 1L;

    /** 原学院（计算机与信息工程学院） */
    private static final Long OLD_COLLEGE = 1L;

    /** 新学院（大数据与人工智能学院） */
    private static final Long NEW_COLLEGE = 20L;

    /** 原学院映射的部门 */
    private static final Long OLD_DEPT = 200L;

    /** 新学院映射的部门 */
    private static final Long NEW_DEPT = 216L;

    @Mock
    private SysUserExtMapper sysUserExtMapper;

    @Mock
    private SysUserDeptMapper sysUserDeptMapper;

    @Mock
    private OrgCollegeMapper orgCollegeMapper;

    @InjectMocks
    private UserMajorBindServiceImpl service;

    /**
     * Lambda 包装器把方法引用解析成列名要靠实体的 TableInfo，纯单测没有 MyBatis
     * 启动流程来注册它，不手工初始化的话取 SQL 片段会抛「can not find lambda cache」。
     */
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, SysUserExt.class);
        TableInfoHelper.initTableInfo(assistant, OrgCollege.class);
    }

    // ==================== 幂等护栏 ====================

    @Test
    @DisplayName("新旧学院相同：一行不碰（幂等重放，连查学院都不该查）")
    void shouldTouchNothingWhenCollegeUnchanged()
    {
        assertThat(service.syncMajorCollege(MAJOR_ID, NEW_COLLEGE, NEW_COLLEGE)).isZero();

        verifyNoInteractions(sysUserExtMapper, sysUserDeptMapper, orgCollegeMapper);
    }

    @Test
    @DisplayName("专业ID为空：一行不碰")
    void shouldTouchNothingWhenMajorIdMissing()
    {
        assertThat(service.syncMajorCollege(null, OLD_COLLEGE, NEW_COLLEGE)).isZero();

        verifyNoInteractions(sysUserExtMapper, sysUserDeptMapper, orgCollegeMapper);
    }

    // ==================== ① 业务绑定副本 ====================

    @Test
    @DisplayName("换学院：副本整批改成新学院，判据里必须带 IS NULL（否则副本为空的脏行永远补不上）")
    void shouldRewriteCollegeCopyIncludingNullRows()
    {
        stubColleges(OLD_DEPT, NEW_DEPT);
        when(sysUserExtMapper.update(nullable(SysUserExt.class), any())).thenReturn(4);
        when(sysUserDeptMapper.updateDeptByMajor(MAJOR_ID, OLD_DEPT, NEW_DEPT)).thenReturn(1);

        int changed = service.syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);

        assertThat(changed).isEqualTo(4);
        Wrapper<SysUserExt> wrapper = capturedExtWrapper();
        // 先物化 SQL 片段，再取参数表（MP 的条件段与参数绑定都是惰性 lambda）
        String where = whereOf(wrapper);
        assertThat(where).contains("major_id").contains("college_id <>").contains("college_id IS NULL");
        assertThat(paramsOf(wrapper)).contains(MAJOR_ID, NEW_COLLEGE);
    }

    // ==================== ② 若依部门 ====================

    @Test
    @DisplayName("换学院：部门按「原学院映射部门 → 新学院映射部门」批量搬，判据只收原映射部门")
    void shouldMoveDeptFromOldCollegeMappingToNew()
    {
        stubColleges(OLD_DEPT, NEW_DEPT);
        when(sysUserExtMapper.update(nullable(SysUserExt.class), any())).thenReturn(0);
        when(sysUserDeptMapper.updateDeptByMajor(MAJOR_ID, OLD_DEPT, NEW_DEPT)).thenReturn(2);

        service.syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);

        // 传的是「原学院的部门」而不是新部门：账号的部门若已被改成别处（换岗、人工调整），
        // 那是别处的信息，不该被一次专业改学院冲掉（同 UserCollegeBindServiceImpl#restoreDeptToRoot）
        verify(sysUserDeptMapper).updateDeptByMajor(MAJOR_ID, OLD_DEPT, NEW_DEPT);
    }

    @Test
    @DisplayName("原学院没映射部门：只改副本，不搬部门（没有可搬的来源，硬搬会波及无关账号）")
    void shouldNotMoveDeptWhenOldCollegeHasNoMappedDept()
    {
        stubColleges(null, NEW_DEPT);
        when(sysUserExtMapper.update(nullable(SysUserExt.class), any())).thenReturn(1);

        service.syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);

        verify(sysUserDeptMapper, never()).updateDeptByMajor(any(), any(), any());
    }

    @Test
    @DisplayName("新学院没映射部门：只改副本，不搬部门（没有目标部门，硬搬只能写成 null）")
    void shouldNotMoveDeptWhenNewCollegeHasNoMappedDept()
    {
        stubColleges(OLD_DEPT, null);
        when(sysUserExtMapper.update(nullable(SysUserExt.class), any())).thenReturn(1);

        service.syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);

        verify(sysUserDeptMapper, never()).updateDeptByMajor(any(), any(), any());
    }

    @Test
    @DisplayName("两侧学院映射同一部门（库里真有：住着的与已删的撞车）：跳过，不白刷一批 update_time")
    void shouldNotMoveDeptWhenBothCollegesMapToSameDept()
    {
        stubColleges(OLD_DEPT, OLD_DEPT);
        when(sysUserExtMapper.update(nullable(SysUserExt.class), any())).thenReturn(1);

        service.syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);

        verify(sysUserDeptMapper, never()).updateDeptByMajor(any(), any(), any());
    }

    // ==================== 造数与工具 ====================

    /** 两次 selectOne 依次是「原学院」「新学院」（调用顺序：先取原学院部门，再取新学院部门） */
    private void stubColleges(Long oldDeptId, Long newDeptId)
    {
        when(orgCollegeMapper.selectOne(any()))
                .thenReturn(collegeOf(OLD_COLLEGE, oldDeptId), collegeOf(NEW_COLLEGE, newDeptId));
    }

    private OrgCollege collegeOf(Long collegeId, Long deptId)
    {
        OrgCollege college = new OrgCollege();
        college.setCollegeId(collegeId);
        college.setDeptId(deptId);
        return college;
    }

    @SuppressWarnings("unchecked")
    private Wrapper<SysUserExt> capturedExtWrapper()
    {
        ArgumentCaptor<Wrapper<SysUserExt>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(sysUserExtMapper).update(nullable(SysUserExt.class), captor.capture());
        return captor.getValue();
    }

    /** 物化 SQL 片段（MP 的条件段是惰性 lambda，不取一次断言不到内容） */
    private String whereOf(Wrapper<SysUserExt> wrapper)
    {
        return wrapper.getSqlSegment();
    }

    /** 包装器里已绑定的参数值集合（set 的新学院、where 的专业ID 都在这） */
    @SuppressWarnings("rawtypes")
    private Collection<Object> paramsOf(Wrapper<?> wrapper)
    {
        return ((AbstractWrapper) wrapper).getParamNameValuePairs().values();
    }
}
