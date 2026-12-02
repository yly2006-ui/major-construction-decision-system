package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertAccountBo;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertAccountQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertAccountVo;

/**
 * 专家账号（表 {@code eval_expert_account}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_expert_account 一个聚合的字段搬运；登录名批次内唯一性、
 * 建号幂等、若依用户创建与绑定（{@code createAndBindSysUser}）等规则留在 Service。
 *
 * <p>关键说明：{@code userId}（若依用户ID）不在入参中，建号成功后由服务端回填；
 * {@code enableAt/expireAt/disabledAt} 由状态流转写入。因此 Bo → 实体后这些字段为空属预期，
 * MapStruct 编译期如给出未映射告警可忽略。
 *
 * <p>批量方法 {@code toEntityList} 仅批量建号场景使用。
 *
 * <p>使用方：{@code EvalExpertAccountController}（单条新增/修改 + 批量建号）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalExpertAccountConvert
{
    /**
     * 写入路径：单条新增/修改入参 → 实体
     *
     * @param bo 专家账号新增/修改入参
     * @return 待落库的账号实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpertAccount toEntity(EvalExpertAccountBo bo);

    /**
     * 写入路径：批量新增入参列表 → 实体列表
     *
     * <p>批量建号专用：只做列表级字段搬运，批内重复、唯一性比对与事务回滚由 Service 负责。
     *
     * @param list 账号入参列表
     * @return 待落库的账号实体列表
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    List<EvalExpertAccount> toEntityList(List<EvalExpertAccountBo> list);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 账号列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpertAccount toQueryEntity(EvalExpertAccountQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p>注意：响应不含初始密码，密码仅在服务端生成并写入若依用户表，不随 Vo 返回。
     *
     * <p><b>两个展示名称有意不映射</b>：{@code expertName} / {@code batchName} 来自
     * B 线 {@code eval_expert} 与 A 线 {@code eval_batch}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalExpertAccountService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 账号实体
     * @return 账号响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    EvalExpertAccountVo toVo(EvalExpertAccount entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 账号实体列表
     * @return 账号响应列表
     */
    List<EvalExpertAccountVo> toVoList(List<EvalExpertAccount> list);
}
