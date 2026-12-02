package com.ruoyi.sztb.org.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.update.OrgMajorUpdate;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IUserMajorBindService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 改专业 → 联动绑定账号学院 的接线测试（模块 01）
 *
 * <p>盯的是 {@link OrgMajorServiceImpl#updateMajor} 有没有把「换学院」这件事
 * 交给 {@link IUserMajorBindService#syncMajorCollege}。为什么单独盯接线：
 * 联动逻辑本身在 {@code UserMajorBindSyncCollegeTest} 里测，但若改专业这条路径
 * <b>忘了调用</b>，那份逻辑再对也不会跑 —— 现象与本次工单完全一样（负责人学院不变），
 * 而库上没有任何约束会报错，属于「静默错」，必须由测试兜住。
 *
 * <p>另一个易错点：换没换学院必须在写库<b>之前</b>判定（写完之后 existing 与 patch
 * 就分不出谁变了）；本测试用「同值重存不该触发联动」把这条钉住。
 *
 * <p>纯 Mock，不起 Spring 容器、不连数据库。
 *
 * @author ocy
 */
@ExtendWith(MockitoExtension.class)
class OrgMajorCollegeSyncTest
{
    private static final Long MAJOR_ID = 1L;

    /** 专业当前所在学院 */
    private static final Long OLD_COLLEGE = 1L;

    /** 目标学院 */
    private static final Long NEW_COLLEGE = 20L;

    @Mock
    private OrgMajorMapper majorMapper;

    @Mock
    private OrgCollegeMapper collegeMapper;

    @Mock
    private SztbDictMapper sztbDictMapper;

    @Mock
    private IBizAuditService bizAuditService;

    @Mock
    private IImpRowDataService impRowDataService;

    @Mock
    private OrgPermissionSupport orgPermissionSupport;

    @Mock
    private IUserMajorBindService userMajorBindService;

    @InjectMocks
    private OrgMajorServiceImpl service;

    /** Lambda 包装器解析列名要靠实体的 TableInfo，纯单测需手工注册（同 OrgMajorOptionsScopeTest） */
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, OrgMajor.class);
    }

    @Test
    @DisplayName("改专业所属学院：联动同步它名下绑定账号的学院（传原值 → 新值），且编辑本身仍返回成功")
    void shouldSyncBoundAccountsWhenCollegeChanged()
    {
        mockExistingMajor(OLD_COLLEGE);
        OrgMajorUpdate update = updateOf(NEW_COLLEGE);

        R<?> result = service.updateMajor(update);

        // R.to 按写库结果给码；顺带证明联动没有把编辑这条主路径搅黄
        assertThat(result.getCode()).isEqualTo(200);
        verify(userMajorBindService).syncMajorCollege(MAJOR_ID, OLD_COLLEGE, NEW_COLLEGE);
    }

    @Test
    @DisplayName("未传 collegeId（部分更新，沿用原值）：不触发联动")
    void shouldNotSyncWhenCollegeNotProvided()
    {
        mockExistingMajor(OLD_COLLEGE);
        OrgMajorUpdate update = updateOf(null);

        service.updateMajor(update);

        verify(userMajorBindService, never()).syncMajorCollege(anyLong(), any(), any());
    }

    @Test
    @DisplayName("同值重存（前端把没变的学院一起回传）：不触发联动，不白刷负责人数据")
    void shouldNotSyncWhenCollegeProvidedUnchanged()
    {
        mockExistingMajor(OLD_COLLEGE);
        OrgMajorUpdate update = updateOf(OLD_COLLEGE);

        service.updateMajor(update);

        verify(userMajorBindService, never()).syncMajorCollege(anyLong(), any(), any());
    }

    // ==================== 造数 ====================

    /** 现有专业：学院 OLD_COLLEGE；selectExisting 会被先/后各调一次，两次都回同一份快照 */
    private void mockExistingMajor(Long collegeId)
    {
        OrgMajor existing = new OrgMajor();
        existing.setMajorId(MAJOR_ID);
        existing.setMajorCode("080901");
        existing.setMajorName("软件工程");
        existing.setCollegeId(collegeId);
        when(majorMapper.selectOne(any())).thenReturn(existing);
        // 逻辑外键校验：所属学院必须存在（学院 ID 传什么都不影响本测试的关注点）
        when(collegeMapper.selectCount(any())).thenReturn(1L);
        // 必须显式给类型：MP 3.5.17 的 updateById 有 (T) 与 (Collection<T>) 两个重载，裸 any() 编译不过
        when(majorMapper.updateById(any(OrgMajor.class))).thenReturn(1);
    }

    private OrgMajorUpdate updateOf(Long collegeId)
    {
        OrgMajorUpdate update = new OrgMajorUpdate();
        update.setMajorId(MAJOR_ID);
        update.setCollegeId(collegeId);
        return update;
    }
}
