package com.ruoyi.sztb.common.convert;

import org.mapstruct.MapperConfig;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * sztb 业务模块 MapStruct 映射的统一约定（共享配置，非映射接口，不生成实现类）
 *
 * <p>所有 {@code XxxConvert} 一律以 {@code @Mapper(config = SztbMapperConfig.class)} 引用本配置，
 * 保证全模块映射行为一致，不在各个接口里重复声明组件模型。
 *
 * <p><b>本类是转换层规范的唯一出处</b>：分层、命名、方法名、职责边界只在这里写一遍，
 * 各个 {@code XxxConvert} 的类注释只写「本聚合特有」的信息（对应表、使用方、关键字段说明），
 * 不再重复照抄规范——避免改规范时漏改二十多处，也避免注释喧宾夺主。
 *
 * <p><b>一、分层结构</b>
 * <pre>
 * com.ruoyi.sztb.&lt;模块&gt;.convert          ← 转换层（只做字段搬运）
 *     └── &lt;实体名&gt;Convert                ← 一个聚合（实体）一个接口
 * com.ruoyi.sztb.common.convert           ← 转换层共享约定（本配置）
 * </pre>
 * 模块 = {@code expert}（05）/ {@code snapshot}（06）/ {@code output}（07）/ {@code support}（08）。
 * 转换接口置于对应业务模块的 {@code convert} 包内，与 {@code domain/mapper/service/controller} 平级，
 * 不跨模块堆放，也不把多个聚合塞进同一个接口。
 *
 * <p><b>二、职责边界</b>
 * <ul>
 *   <li>只做「字段搬运」：入参 → 实体、实体 → 响应。</li>
 *   <li>不写业务规则：状态机、幂等、查重、字典校验、权限判断一律留在 Service。</li>
 *   <li>不查库、不调其他 Service，保持为无状态纯函数式接口。</li>
 * </ul>
 *
 * <p><b>三、方法命名约定（四类，全模块统一）</b>
 * <table border="1">
 *   <caption>方法命名</caption>
 *   <tr><th>方法名</th><th>方向</th><th>用途</th></tr>
 *   <tr><td>{@code toEntity(Bo)}</td><td>Bo → 实体</td><td>写入路径：新增 / 修改入参</td></tr>
 *   <tr><td>{@code toEntityList(List&lt;Bo&gt;)}</td><td>Bo 列表 → 实体列表</td><td>批量写入路径（仅批量场景声明）</td></tr>
 *   <tr><td>{@code toQueryEntity(QueryDto)}</td><td>QueryDto → 实体</td><td>查询路径：仅作 MyBatis-Plus 的 WHERE 条件载体，不落库</td></tr>
 *   <tr><td>{@code toVo} / {@code toVoList}</td><td>实体 → 响应</td><td>输出路径：单条 / 列表</td></tr>
 * </table>
 * 列表方法统一叫 {@code toVoList}：拆分到「一聚合一接口」后，同一接口内不再出现泛型擦除
 * 导致的 {@code toVoList(List<A>)} 与 {@code toVoList(List<B>)} 签名冲突，
 * 因此不再需要在方法名里重复实体名（旧写法 {@code toOutThreeListItemVoList} 等已废弃）。
 *
 * <p><b>四、映射策略</b>
 * <ul>
 *   <li>字段名对齐即自动映射，不写冗余 {@code @Mapping}；仅在字段名不一致或需常量/表达式时才显式声明。</li>
 *   <li>全局 {@code unmappedTargetPolicy = WARN}：目标对象有字段没被赋值就编译告警，
 *       用来兜住「静默丢字段」。</li>
 *   <li><b>有意不全映射的方法显式标注</b>：写入路径（{@code toEntity} / {@code toEntityList}）与查询路径
 *       （{@code toQueryEntity}）只搬入参带过来的字段，目标实体上其余字段（审计字段、服务端补全字段、
 *       筛选条件之外的业务字段）本来就不该由入参带来，因此这三个方法统一加
 *       {@code @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)}，把「有意」写在方法上。
 *       <b>输出路径（{@code toVo} / {@code toVoList}）不加</b>——它必须全字段映射，
 *       继续受全局 WARN 约束。</li>
 *   <li>由此得到一条可执行的验收标准：<b>整个模块编译期应当零告警</b>。一旦出现
 *       {@code Unmapped target properties}，就是真丢了字段（通常是 VO 加了字段忘了搬），
 *       而不是「可忽略的噪音」。</li>
 *   <li>审计字段（{@code create_by/create_time/update_by/update_time/remark}）不进 Bo/VO，
 *       由 MyBatis-Plus 自动填充处理。</li>
 * </ul>
 *
 * @author yly
 */
@MapperConfig(
        componentModel = MappingConstants.ComponentModel.SPRING,
        unmappedTargetPolicy = ReportingPolicy.WARN)
public interface SztbMapperConfig
{
}
