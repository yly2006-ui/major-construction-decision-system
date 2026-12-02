package com.ruoyi.sztb.batch.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.batch.domain.create.EvalSchoolYearCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import com.ruoyi.sztb.batch.domain.update.EvalSchoolYearUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearOptionVo;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearVo;

/**
 * 学年对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping。
 * is_current 不在 Create/Update 里（主时钟由 setCurrent 接口维护），
 * 映射时天然为 null，不会覆盖库中原值。
 *
 * @author ocy
 */
@Mapper
public interface EvalSchoolYearMapping {

    EvalSchoolYearMapping INSTANCE = Mappers.getMapper(EvalSchoolYearMapping.class);

    EvalSchoolYear to(EvalSchoolYearCreate create);

    EvalSchoolYear to(EvalSchoolYearUpdate update);

    EvalSchoolYearVo to(EvalSchoolYear evalSchoolYear);

    List<EvalSchoolYearVo> to(List<EvalSchoolYear> evalSchoolYears);

    /**
     * 转学年下拉项（只取 yearId / yearCode）
     *
     * 方法名不叫 to，与上面两个 to 区分：目标类型不同，重载在 MapStruct 里易读性差。
     */
    EvalSchoolYearOptionVo toOption(EvalSchoolYear evalSchoolYear);

    List<EvalSchoolYearOptionVo> toOptions(List<EvalSchoolYear> evalSchoolYears);
}
