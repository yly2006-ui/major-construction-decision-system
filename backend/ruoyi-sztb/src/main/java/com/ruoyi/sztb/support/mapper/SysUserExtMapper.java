package com.ruoyi.sztb.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.support.domain.entity.SysUserExt;

/**
 * 用户业务扩展 Mapper（sys_user_ext）
 *
 * <p>本表此前全仓只有 SELECT（散在 {@code OrgNameMapper} 的四个 {@code @Select} 里），
 * 本 Mapper 是它的<b>首个写路径</b>入口。
 *
 * <p>写侧目前只有一处：{@code UserMajorBindServiceImpl} 的绑专业 upsert。
 * 读侧请继续用 {@code OrgNameMapper} 的具名查询（判权那几处刻意不建实体、
 * 不走本 Mapper，保持"判权只读、跨线只读"的边界）。
 *
 * @author ocy
 */
public interface SysUserExtMapper extends BaseMapper<SysUserExt>
{
}
