package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmissionLog;
import com.ruoyi.sztb.fill.domain.vo.SubmissionLogVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionVo;

/**
 * 提报册子对象转换（模块 04 / T04-1、T04-6）
 *
 * <p><b>只做 entity → vo</b>，且<b>只做册子与流转日志两个实体</b>：
 * 册子没有对外的新增/修改入参（它由生成器按批次范围批量建出来），
 * 驳回、解锁这类动作型入参（SubmissionCollegeReject / SubmissionUnlock）
 * 是「触发状态迁移的指令」而不是「实体的字段补丁」，映射成实体只会诱导
 * 调用方拿它去 updateById，把状态机交给前端，所以本接口刻意不提供它们的方法。
 *
 * <p>方法名不是清一色 {@code to}：MapStruct 不允许两个只差泛型的同名方法
 * （{@code List<A> to(List<A>)} 与 {@code List<B> to(List<B>)} 擦除后签名相同，编译期直接冲突），
 * 所以列表方法统一加 {@code List} 后缀。
 *
 * <p>派生字段（batchName / batchStage / current / yearName / majorName / collegeName / ownerName /
 * statusLabel / progress / actionLabel / operatorName）由服务层 join 与字典翻译回填，此处显式 ignore，
 * 避免 MapStruct 以后匹配到同名字段时「悄悄映射出一个 null」，也顺带说明它们不是实体列。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SubmissionMapping
{
    SubmissionMapping INSTANCE = Mappers.getMapper(SubmissionMapping.class);

    /**
     * 册子实体转视图对象
     *
     * @param submission 册子实体
     * @return 册子视图对象（派生字段为空，待服务层回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "batchStage", ignore = true)
    @Mapping(target = "current", ignore = true)
    @Mapping(target = "yearName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    @Mapping(target = "ownerName", ignore = true)
    @Mapping(target = "statusLabel", ignore = true)
    @Mapping(target = "progress", ignore = true)
    SubmissionVo to(EvalSubmission submission);

    /**
     * 册子实体列表转视图对象列表
     *
     * @param submissions 册子实体列表
     * @return 册子视图对象列表
     */
    List<SubmissionVo> to(List<EvalSubmission> submissions);

    /**
     * 流转日志实体转视图对象
     *
     * @param log 流转日志实体
     * @return 流转日志视图对象（actionLabel / operatorName 为空，待服务层回填）
     */
    @Mapping(target = "actionLabel", ignore = true)
    @Mapping(target = "operatorName", ignore = true)
    SubmissionLogVo to(EvalSubmissionLog log);

    /**
     * 流转日志实体列表转视图对象列表
     *
     * @param logs 流转日志实体列表
     * @return 流转日志视图对象列表
     */
    List<SubmissionLogVo> toLogs(List<EvalSubmissionLog> logs);
}
