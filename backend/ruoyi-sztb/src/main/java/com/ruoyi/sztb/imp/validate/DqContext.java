package com.ruoyi.sztb.imp.validate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;

/**
 * 一次导入校验所需的参照数据（全部由服务层预先取好，校验规则只读不查库）
 *
 * 为什么要把参照数据集中在这里：5000 行的模板如果让每条规则自己去查库，
 * 就是几万次查询，非功能需求「导入 5000 行模板校验 &lt; 60s」直接没戏。
 * 服务层一次取回专业档案、指标字典与学院名录，规则在内存里比对。
 *
 * 除「编码 → ID」的精确匹配外，本类还负责把 Excel 里**填中文名的写法**翻译成编码
 * （2026-11-01 甲方反馈：模板里全是 employ.matchRate 这种点号码，填表人不知道对应哪个指标）：
 * <ul>
 *   <li>先按编码精确匹配（大小写、前后空格不敏感，老模板不用改）；</li>
 *   <li>匹配不上再按**名称**精确匹配；</li>
 *   <li>名称命中多条时（库里有同名的专业档案），允许写成「名称（学院）」，用括号里的学院名消歧；</li>
 *   <li>仍匹配不到或多条命中，返回带候选清单的失败说明，由 DqRuleEnum 原样抛给用户。</li>
 * </ul>
 *
 * 刻意**不做模糊匹配**：名称里少一个字就静默挂到别的专业上，比直接报错危险得多。
 *
 * @author ocy
 */
public class DqContext
{
    /** 未删除的专业：major_code → 专业档案 */
    private final Map<String, OrgMajor> majorByCode;

    /** 归一后的专业编码 → 原始编码（兼容大小写、前后空格） */
    private final Map<String, String> majorCodeByKey;

    /** 归一的专业名称 → 同名专业档案（通常只有一条，重名时用于消歧与报错） */
    private final Map<String, List<OrgMajor>> majorsByName;

    /** 学院ID → 学院名称（重名专业靠它消歧，报错时也用它展示候选） */
    private final Map<Long, String> collegeNameById;

    /** 未删除的指标：indicator_code → 指标实体（校验用 unit / direction，落库用 indicator_id） */
    private final Map<String, DimIndicator> indicatorByCode;

    /** 归一后的指标编码 → 原始编码 */
    private final Map<String, String> indicatorCodeByKey;

    /** 归一的指标名称 → 指标（名称在未删除记录里唯一，留 List 是为了将来兜住脏数据） */
    private final Map<String, List<DimIndicator>> indicatorsByName;

    /**
     * 跨表一致校验的容差（百分点），参数 imp.crossTableTolerance，默认 1。
     * 库里没配这一行时由服务层回退默认值，不影响导入。
     */
    private final BigDecimal crossTableTolerance;

    /** 学年起始年（如学年号 2026-2027 → 2026）；取不到时为 null，时效性规则会跳过 */
    private final Integer yearStartYear;

    /**
     * @param majors 未删除的专业档案
     * @param indicators 未删除的指标字典
     * @param collegeNameById 学院ID → 学院名称，可为 null（此时「名称（学院）」写法消不了歧义）
     * @param crossTableTolerance 跨表一致容差（百分点）
     * @param yearStartYear 学年起始年，可为 null
     */
    public DqContext(List<OrgMajor> majors, List<DimIndicator> indicators,
            Map<Long, String> collegeNameById, BigDecimal crossTableTolerance, Integer yearStartYear)
    {
        Map<String, OrgMajor> majorByCodeTmp = new LinkedHashMap<>();
        Map<String, String> majorCodeByKeyTmp = new LinkedHashMap<>();
        Map<String, List<OrgMajor>> majorsByNameTmp = new LinkedHashMap<>();
        for (OrgMajor major : majors == null ? Collections.<OrgMajor>emptyList() : majors)
        {
            if (major == null || StringUtils.isEmpty(major.getMajorCode()))continue;
            String code = major.getMajorCode().trim();
            majorByCodeTmp.putIfAbsent(code, major);
            majorCodeByKeyTmp.putIfAbsent(normalizeKey(code), code);
            if (StringUtils.isNotEmpty(major.getMajorName()))
            {
                majorsByNameTmp.computeIfAbsent(normalizeKey(major.getMajorName()), k -> new ArrayList<>())
                        .add(major);
            }
        }

        Map<String, DimIndicator> indicatorByCodeTmp = new LinkedHashMap<>();
        Map<String, String> indicatorCodeByKeyTmp = new LinkedHashMap<>();
        Map<String, List<DimIndicator>> indicatorsByNameTmp = new LinkedHashMap<>();
        for (DimIndicator indicator : indicators == null ? Collections.<DimIndicator>emptyList() : indicators)
        {
            if (indicator == null || StringUtils.isEmpty(indicator.getIndicatorCode()))continue;
            String code = indicator.getIndicatorCode().trim();
            indicatorByCodeTmp.putIfAbsent(code, indicator);
            indicatorCodeByKeyTmp.putIfAbsent(normalizeKey(code), code);
            if (StringUtils.isNotEmpty(indicator.getIndicatorName()))
            {
                indicatorsByNameTmp
                        .computeIfAbsent(normalizeKey(indicator.getIndicatorName()), k -> new ArrayList<>())
                        .add(indicator);
            }
        }

        this.majorByCode = Collections.unmodifiableMap(majorByCodeTmp);
        this.majorCodeByKey = Collections.unmodifiableMap(majorCodeByKeyTmp);
        this.majorsByName = Collections.unmodifiableMap(majorsByNameTmp);
        this.collegeNameById =
                collegeNameById == null ? Collections.<Long, String>emptyMap() : collegeNameById;
        this.indicatorByCode = Collections.unmodifiableMap(indicatorByCodeTmp);
        this.indicatorCodeByKey = Collections.unmodifiableMap(indicatorCodeByKeyTmp);
        this.indicatorsByName = Collections.unmodifiableMap(indicatorsByNameTmp);
        this.crossTableTolerance = crossTableTolerance;
        this.yearStartYear = yearStartYear;
    }

    /**
     * 把「专业编码」单元格翻译成专业档案
     *
     * 先认编码，再认名称；名称重名时支持「数字媒体艺术（新闻传播学院）」这种写法。
     *
     * @param text 单元格原文（编码或名称）
     * @return 匹配结果，失败时 message 是可以直接放进 imp_error_row 的中文说明
     */
    public Match matchMajor(String text)
    {
        String raw = text == null ? "" : text.trim();
        if (raw.isEmpty())return Match.fail("专业编码不能为空");

        // ① 编码精确匹配（大小写 / 空格不敏感）
        String code = majorCodeByKey.get(normalizeKey(raw));
        OrgMajor major = code == null ? null : majorByCode.get(code);
        if (major != null)return Match.ok(major.getMajorId(), major.getMajorCode());

        // ② 名称匹配，允许「名称（学院）」的写法
        String[] parts = splitQualifier(raw);
        List<OrgMajor> candidates = majorsByName.get(normalizeKey(parts[0]));
        if (candidates == null || candidates.isEmpty())
            return Match.fail(StringUtils.format(
                    "专业编码在专业档案中不存在或已删除：{}（可填专业编码，或填专业名称）", raw));

        String qualifier = parts[1];
        if (qualifier != null)
        {
            List<OrgMajor> filtered = new ArrayList<>();
            for (OrgMajor candidate : candidates)
            {
                if (matchesQualifier(candidate, qualifier))filtered.add(candidate);
            }
            if (filtered.size() == 1)return Match.ok(filtered.get(0).getMajorId(), filtered.get(0).getMajorCode());
            return Match.fail(StringUtils.format(
                    "专业名称「{}」按「{}」找不到唯一专业档案，请核对括号里的学院名或改填专业编码。候选：{}",
                    parts[0], qualifier, describeMajors(candidates)));
        }

        if (candidates.size() == 1)return Match.ok(candidates.get(0).getMajorId(), candidates.get(0).getMajorCode());
        return Match.fail(StringUtils.format(
                "专业名称「{}」匹配到多个专业档案，请改用专业编码，或写成「专业名称（学院）」区分。候选：{}",
                parts[0], describeMajors(candidates)));
    }

    /**
     * 把「指标编码」单元格翻译成指标
     *
     * 先认编码，再认名称（如「毕业去向落实率」）。
     *
     * @param text 单元格原文（编码或名称）
     * @return 匹配结果，失败时 message 可以直接落 imp_error_row
     */
    public Match matchIndicator(String text)
    {
        String raw = text == null ? "" : text.trim();
        if (raw.isEmpty())return Match.fail("指标编码不能为空");

        String code = indicatorCodeByKey.get(normalizeKey(raw));
        DimIndicator indicator = code == null ? null : indicatorByCode.get(code);
        if (indicator != null)return Match.ok(indicator.getIndicatorId(), indicator.getIndicatorCode());

        String[] parts = splitQualifier(raw);
        List<DimIndicator> candidates = indicatorsByName.get(normalizeKey(parts[0]));
        if (candidates == null || candidates.isEmpty())
            return Match.fail(StringUtils.format(
                    "指标编码在指标字典中不存在或已删除：{}（可填指标编码，或填指标名称）", raw));
        if (candidates.size() == 1)return Match.ok(candidates.get(0).getIndicatorId(), candidates.get(0).getIndicatorCode());

        StringBuilder sb = new StringBuilder();
        for (DimIndicator candidate : candidates)
        {
            if (sb.length() > 0)sb.append("、");
            sb.append(candidate.getIndicatorCode()).append(' ').append(candidate.getIndicatorName());
        }
        return Match.fail(StringUtils.format(
                "指标名称「{}」匹配到多个指标，请改用指标编码。候选：{}", raw, sb));
    }

    /** 未删除的专业编码映射（major_code → major_id），保留旧口径给需要 ID 的调用方 */
    public Map<String, Long> getMajorIdByCode()
    {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Map.Entry<String, OrgMajor> entry : majorByCode.entrySet())
            map.put(entry.getKey(), entry.getValue().getMajorId());
        return map;
    }

    /**
     * 未删除的指标编码映射（保留旧口径）
     *
     * @return indicator_code → 指标实体
     */
    public Map<String, DimIndicator> getIndicatorByCode()
    {
        return indicatorByCode;
    }

    public BigDecimal getCrossTableTolerance()
    {
        return crossTableTolerance;
    }

    public Integer getYearStartYear()
    {
        return yearStartYear;
    }

    // ------------------------------------------------------------------
    // 内部：归一与消歧
    // ------------------------------------------------------------------

    /**
     * 归一：去全部空白（含全角）、中文括号转英文、转小写
     *
     * @param text 原文
     * @return 归一键，null 入参返回空串
     */
    private static String normalizeKey(String text)
    {
        if (text == null)return "";
        return text.replace(" ", "").replace("　", "").replace("（", "(").replace("）", ")").trim()
                .toLowerCase();
    }

    /**
     * 拆「名称（学院）」写法
     *
     * @param text 原文
     * @return 长度为 2 的数组：[名称, 括号里的限定词或 null]
     */
    private static String[] splitQualifier(String text)
    {
        String value = text == null ? "" : text.trim();
        int open = value.indexOf('(');
        int close = value.lastIndexOf(')');
        String halfOpen = "（";
        if (open < 0)
        {
            open = value.indexOf(halfOpen);
            close = value.lastIndexOf("）");
        }
        if (open > 0 && close > open)
        {
            String base = value.substring(0, open).trim();
            String qualifier = value.substring(open + 1, close).trim();
            if (!base.isEmpty() && !qualifier.isEmpty())return new String[] { base, qualifier };
        }
        return new String[] { value, null };
    }

    /**
     * 判断专业档案是否匹配括号里的限定词（学院名或专业编码）
     *
     * @param major 候选专业
     * @param qualifier 括号里的内容
     * @return true 表示对得上
     */
    private boolean matchesQualifier(OrgMajor major, String qualifier)
    {
        String key = normalizeKey(qualifier);
        if (normalizeKey(major.getMajorCode()).equals(key))return true;
        String collegeName = collegeNameById.get(major.getCollegeId());
        return collegeName != null && normalizeKey(collegeName).contains(key);
    }

    /**
     * 把候选专业拼成一句人话，用于报错
     *
     * @param majors 候选专业
     * @return 形如「130508 数字媒体艺术（新闻传播学院）、130507 数字媒体艺术（大数据与人工智能学院）」
     */
    private String describeMajors(List<OrgMajor> majors)
    {
        StringBuilder sb = new StringBuilder();
        for (OrgMajor major : majors)
        {
            if (sb.length() > 0)sb.append("、");
            String collegeName = collegeNameById.get(major.getCollegeId());
            sb.append(major.getMajorCode()).append(' ').append(major.getMajorName());
            if (StringUtils.isNotEmpty(collegeName))sb.append('（').append(collegeName).append('）');
        }
        return sb.toString();
    }

    /**
     * 一次翻译的结果：成功带 ID 与规范编码，失败带一句中文说明
     *
     * 不做异常：错误要落到 imp_error_row 的 error_msg 里，逐行报告比整批抛异常有用。
     */
    public static final class Match
    {
        private final boolean ok;

        private final Long id;

        private final String code;

        private final String message;

        private Match(boolean ok, Long id, String code, String message)
        {
            this.ok = ok;
            this.id = id;
            this.code = code;
            this.message = message;
        }

        /**
         * @param id 专业ID / 指标ID
         * @param code 规范编码（落库冗余列用）
         * @return 匹配成功的结果
         */
        public static Match ok(Long id, String code)
        {
            return new Match(true, id, code, null);
        }

        /**
         * @param message 失败说明
         * @return 匹配失败的结果
         */
        public static Match fail(String message)
        {
            return new Match(false, null, null, message);
        }

        public boolean isOk()
        {
            return ok;
        }

        public Long getId()
        {
            return id;
        }

        public String getCode()
        {
            return code;
        }

        public String getMessage()
        {
            return message;
        }
    }
}
