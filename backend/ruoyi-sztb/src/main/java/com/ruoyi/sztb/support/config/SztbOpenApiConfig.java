package com.ruoyi.sztb.support.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.ruoyi.sztb.expert.domain.vo.BatchReviewProgressVo;
import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiHit;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.entity.EvalScoreDim;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.entity.OutThreeListItem;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.entity.EvalParamLog;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.domain.dto.ParamValueChangeBo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiSurveyVo;
import com.ruoyi.sztb.expert.domain.vo.EvalConflictLogVo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertAccountVo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertVo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertRelationVo;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignVo;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreVo;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderVo;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskVo;
import com.ruoyi.sztb.output.domain.vo.OutThreeListVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalSnapshotVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictVo;
import com.ruoyi.sztb.support.domain.vo.BizAuditLogVo;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;

/**
 * 四图一表业务接口的 OpenAPI 模型定制（模块 08 支撑 · 横切两线）
 *
 * <p><b>解决什么问题</b>：若依的 {@code AjaxResult} 继承自 {@code HashMap}，springdoc 推断不出它的真实结构，
 * 只会把它那几个 {@code isError()/isSuccess()/isWarn()/isEmpty()} 方法当成属性，于是所有接口的「响应示例」
 * 都退化成 {@code {"error":true,"success":true,"warn":true,"empty":true}} —— 一眼假、前端没法照着写。
 *
 * <p><b>怎么解决</b>：用 {@link OpenApiCustomizer} 在文档生成后覆盖/补充模型：
 * <ol>
 *   <li>把 {@code AjaxResult} 定型为真实的 {@code {code, msg, data}}；</li>
 *   <li>为每个业务实体预生成三种「带包装」的模型，供 Controller 用
 *       {@code @ApiResponse(content = @Content(schema = @Schema(ref = "#/components/schemas/xxx")))} 精确引用：</li>
 * </ol>
 * <table border="1">
 *   <caption>预生成的模型命名规则</caption>
 *   <tr><th>模型名</th><th>含义</th><th>用在哪</th></tr>
 *   <tr><td>{@code AjaxResultOfXxx}</td><td>AjaxResult，且 data 是单个 Xxx</td><td>详情类接口</td></tr>
 *   <tr><td>{@code AjaxResultOfXxxList}</td><td>AjaxResult，且 data 是 Xxx 数组</td><td>返回列表的 AjaxResult</td></tr>
 *   <tr><td>{@code TableDataInfoOfXxx}</td><td>TableDataInfo，且 rows 是 Xxx 数组</td><td>分页列表接口</td></tr>
 * </table>
 * 另外提供 {@code AjaxResultOfLong}（data 是数字，如返回新增ID/条数）与 {@code AjaxResultOfObject}（data 结构不定）。
 *
 * <p><b>新增实体后要做什么</b>：把实体类补进下面的 {@link #ENTITIES} 列表，
 * 然后在对应的 Controller 方法上加一行 {@code @ApiResponse} 引用新模型即可（写法见任意 Controller）。
 *
 * @author yly
 */
@Configuration
public class SztbOpenApiConfig
{
    /**
     * 需要预生成响应模型的业务实体（新增实体请补到这里）
     */
    private static final List<Class<?>> ENTITIES = Arrays.asList(
            EvalExpert.class, EvalExpertRelation.class, EvalExpertAccount.class, EvalReviewAssign.class,
            EvalCoiSurvey.class, EvalCoiHit.class, EvalConflictLog.class, EvalScore.class, EvalScoreDim.class,
            CoiMatchVo.class,
            EvalSnapshot.class, EvalSubmission.class, EvalRuleScore.class, EvalVerdict.class,
            WfVerdictAudit.class,
            OutThreeList.class, OutThreeListItem.class, DecisionOrder.class,
            DecisionTask.class,
            BizFile.class, BizAuditLog.class, EvalParamDef.class, EvalParamValue.class, EvalParamLog.class,
            ParamValueChangeBo.class,
            // 列表行 VO（list 接口响应模型）
            BatchReviewProgressVo.class,
            EvalCoiSurveyVo.class,
            EvalConflictLogVo.class,
            EvalExpertAccountVo.class,
            EvalExpertVo.class,
            EvalExpertRelationVo.class,
            EvalReviewAssignVo.class,
            EvalScoreVo.class,
            DecisionOrderVo.class,
            DecisionTaskVo.class,
            OutThreeListVo.class,
            EvalSnapshotVo.class,
            EvalVerdictVo.class,
            BizAuditLogVo.class,
            BizFileVo.class);

    /**
     * 分组文档：登录认证（与 A 线/B 线无关，保持原样）
     *
     * <p>⚠️ 原来配在 `application.yml` 的 `springdoc.group-configs` 里。
     * 搬到这里的原因是：<b>分组文档不会应用全局的 {@link OpenApiCustomizer}</b>
     * （实测 `/v3/api-docs` 的 AjaxResult 已修正为 code/msg/data，而 `/v3/api-docs/sztb` 仍是错的），
     * 必须用 {@code addOpenApiCustomizer} 挂到分组上才生效。
     *
     * @param customizer 响应模型定制器
     * @return 分组
     */
    @Bean
    public GroupedOpenApi loginApiGroup(
            @Qualifier("sztbResponseSchemaCustomizer") OpenApiCustomizer customizer)
    {
        return GroupedOpenApi.builder()
                .group("default")
                .displayName("登录认证")
                .pathsToMatch("/login")
                .packagesToScan("com.ruoyi.web.controller.system")
                .addOpenApiCustomizer(customizer)
                .build();
    }

    /**
     * 分组文档：四图一表业务（A 线 /sztb/org|batch|imp|fill，B 线 /sztb/expert|snapshot|output|file|param|audit）
     *
     * @param customizer 响应模型定制器
     * @return 分组
     */
    @Bean
    public GroupedOpenApi sztbApiGroup(
            @Qualifier("sztbResponseSchemaCustomizer") OpenApiCustomizer customizer)
    {
        return GroupedOpenApi.builder()
                .group("sztb")
                .displayName("四图一表业务")
                .pathsToMatch("/sztb/**")
                .packagesToScan("com.ruoyi.sztb")
                .addOpenApiCustomizer(customizer)
                .build();
    }

    /**
     * 统一响应模型的定制器
     *
     * @return 定制器
     */
    @Bean
    public OpenApiCustomizer sztbResponseSchemaCustomizer()
    {
        org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SztbOpenApiConfig.class);
        log.info("[SztbOpenApi] OpenApiCustomizer Bean 已创建（springdoc 若未收集它，就不会有下面的定制日志）");
        return openApi -> {
            try
            {
                Components components = openApi.getComponents() == null ? new Components() : openApi.getComponents();

            // ① 修正统一响应包装（AjaxResult 是 HashMap 派生，不修正就是那四个 boolean）
            components.addSchemas("AjaxResult", ajaxResultSchema(new ObjectSchema()));
            components.addSchemas("AjaxResultOfObject", ajaxResultSchema(new ObjectSchema()));
            components.addSchemas("AjaxResultOfLong", ajaxResultSchema(
                    new IntegerSchema().format("int64").description("业务数据：ID 或条数")));

            // ② 为每个实体预生成三种带包装的模型
            List<String> generated = new ArrayList<>();
            for (Class<?> entity : ENTITIES)
            {
                String name = entity.getSimpleName();
                Schema<?> ref = new Schema<>().$ref("#/components/schemas/" + name);
                components.addSchemas("AjaxResultOf" + name, ajaxResultSchema(ref));
                components.addSchemas("AjaxResultOf" + name + "List",
                        ajaxResultSchema(new ArraySchema().items(ref).description("业务数据：" + name + " 列表")));
                components.addSchemas("TableDataInfoOf" + name, tableDataInfoSchema(ref, name));
                generated.add(name);
            }
            openApi.setComponents(components);
                log.info("[SztbOpenApi] 响应模型已定制：AjaxResult 定型 + 为 {} 个实体生成带包装模型", generated.size());
            }
            catch (RuntimeException e)
            {
                log.error("[SztbOpenApi] 定制响应模型失败：{}", e.getMessage(), e);
            }
        };
    }

    /**
     * 统一响应体：code / msg / data
     *
     * @param dataSchema data 字段的模型
     * @return schema
     */
    private Schema<?> ajaxResultSchema(Schema<?> dataSchema)
    {
        Schema<?> schema = new ObjectSchema();
        schema.setDescription("统一响应体（若依 AjaxResult）：code=200 表示成功，其他为业务错误码，msg 为提示文案");
        schema.addProperty("code", new IntegerSchema().format("int32").description("状态码：200 成功 / 401 未认证 / 403 无权限 / 500 业务错误")
                ._default(200));
        schema.addProperty("msg", new StringSchema().description("提示信息，失败时是可直接展示给用户的中文原因")
                ._default("操作成功"));
        schema.addProperty("data", dataSchema.description(dataSchema.getDescription() == null
                ? "业务数据；无返回体时为 null" : dataSchema.getDescription()));
        return schema;
    }

    /**
     * 分页列表响应体：total / rows / code / msg
     *
     * @param rowSchema rows 元素的模型
     * @param entityName 实体名（写说明用）
     * @return schema
     */
    private Schema<?> tableDataInfoSchema(Schema<?> rowSchema, String entityName)
    {
        Schema<?> schema = new ObjectSchema();
        schema.setDescription("分页列表响应体（若依 TableDataInfo）");
        schema.addProperty("total", new IntegerSchema().format("int64").description("总记录数"));
        schema.addProperty("rows", new ArraySchema().items(rowSchema).description("当前页数据：" + entityName + " 列表"));
        schema.addProperty("code", new IntegerSchema().format("int32").description("状态码，列表成功恒为 200")._default(200));
        schema.addProperty("msg", new StringSchema().description("提示信息")._default("查询成功"));
        return schema;
    }
}
