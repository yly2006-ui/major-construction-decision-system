package com.ruoyi.sztb.imp.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.imp.domain.entity.DqObjection;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionVo;

/**
 * 口径异议对象转换（模块 03 / T03-5）
 *
 * 四个字段有意不映射，由服务层回填（都是「ID → 展示名」与派生标记，实体上本来就没有）：
 * majorName / applyUserName / replyUserName 走 IOrgNameService 批量取名，
 * overdueFlag 按当前时刻与 slaDueAt 比对得出。
 * 这里显式 ignore，是为了让「谁负责填这几个字段」在编译期就写死，不靠约定。
 *
 * 审计字段（createBy / createTime / updateBy / updateTime / remark）不在 DqObjectionVo 中 ——
 * 按全项目查询 VO 的统一口径不下发，MapStruct 不会因此报错。
 *
 * @author ocy
 */
@Mapper
public interface DqObjectionMapping {

    DqObjectionMapping INSTANCE = Mappers.getMapper(DqObjectionMapping.class);

    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "applyUserName", ignore = true)
    @Mapping(target = "replyUserName", ignore = true)
    @Mapping(target = "overdueFlag", ignore = true)
    DqObjectionVo to(DqObjection dqObjection);

    List<DqObjectionVo> to(List<DqObjection> dqObjections);
}
