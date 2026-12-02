package com.ruoyi.sztb.imp.validate;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 导入模板「编码 / 中文名称」翻译单元测试（模块 03）
 *
 * <p>驱动这件事的背景（2026-11-01）：甲方看到的导入模板里，专业列是 080902、
 * 指标列是 employ.employmentRate 这类点号码，填表人不知道每个编码对应什么指标，
 * 要求「Excel 里写中文、导入时系统自己映射成编码」。列数不许变，所以是同一列认两种写法。
 *
 * <p>纯内存对象，不连库：{@link DqContext} 的构造只吃实体清单，正好可以把
 * 真实的档案形状（含两条同名的「数字媒体艺术」）摆出来。
 *
 * @author ocy
 */
class DqContextMatchTest
{
    private DqContext ctx;

    @BeforeEach
    void setUp()
    {
        OrgMajor software = major(1L, "080902", "软件工程", 1L);
        // 库里真实存在的重名对：130508 在新闻传播学院、130507 在大数据与人工智能学院
        OrgMajor dma1 = major(14L, "130508", "数字媒体艺术", 26L);
        OrgMajor dma2 = major(16L, "130507", "数字媒体艺术", 20L);

        Map<Long, String> collegeNameById = new HashMap<>();
        collegeNameById.put(1L, "计算机与信息工程学院");
        collegeNameById.put(20L, "大数据与人工智能学院");
        collegeNameById.put(26L, "新闻传播学院");

        ctx = new DqContext(Arrays.asList(software, dma1, dma2), Arrays.asList(
                indicator(8011L, "employ.employmentRate", "毕业去向落实率"),
                indicator(8009L, "enroll.completeRate", "计划完成率")), collegeNameById,
                BigDecimal.ONE, 2026);
    }

    @Test
    @DisplayName("专业：编码仍是最稳的写法，前后空格与大小写不影响")
    void majorByCode()
    {
        assertThat(ctx.matchMajor("080902").isOk()).isTrue();
        assertThat(ctx.matchMajor("080902").getId()).isEqualTo(1L);

        // 带前导空格的编码（Excel 里常见）也能认
        assertThat(ctx.matchMajor(" 080902 ").getId()).isEqualTo(1L);
        // 大小写不敏感：130508T 这类带字母后缀的国标码
        assertThat(ctx.matchMajor("130507").getCode()).isEqualTo("130507");
    }

    @Test
    @DisplayName("专业：名称唯一时直接认中文名")
    void majorByUniqueName()
    {
        DqContext.Match match = ctx.matchMajor("软件工程");
        assertThat(match.isOk()).isTrue();
        assertThat(match.getId()).isEqualTo(1L);
        assertThat(match.getCode()).isEqualTo("080902");
    }

    @Test
    @DisplayName("专业：同名时给出候选与学院，不瞎猜")
    void majorAmbiguous()
    {
        DqContext.Match match = ctx.matchMajor("数字媒体艺术");
        assertThat(match.isOk()).isFalse();
        assertThat(match.getMessage()).contains("多个专业档案").contains("130508 数字媒体艺术（新闻传播学院）")
                .contains("130507 数字媒体艺术（大数据与人工智能学院）");
    }

    @Test
    @DisplayName("专业：同名可用「名称（学院）」消歧，全角括号也认")
    void majorByNameWithCollege()
    {
        assertThat(ctx.matchMajor("数字媒体艺术（新闻传播学院）").getId()).isEqualTo(14L);
        assertThat(ctx.matchMajor("数字媒体艺术(大数据与人工智能学院)").getId()).isEqualTo(16L);
        // 学院名写简称也算「包含」得上
        assertThat(ctx.matchMajor("数字媒体艺术（新闻传播）").getId()).isEqualTo(14L);
    }

    @Test
    @DisplayName("专业：名称对不上时报错要说清能填什么，而不是只说编码不存在")
    void majorNotFound()
    {
        DqContext.Match match = ctx.matchMajor("数字媒体");
        assertThat(match.isOk()).isFalse();
        assertThat(match.getMessage()).contains("数字媒体").contains("可填专业编码，或填专业名称");
    }

    @Test
    @DisplayName("指标：编码与中文名都能翻成规范编码")
    void indicatorBothWays()
    {
        assertThat(ctx.matchIndicator("employ.employmentRate").getCode()).isEqualTo("employ.employmentRate");
        assertThat(ctx.matchIndicator("employ.employmentrate").getCode()).isEqualTo("employ.employmentRate");
        DqContext.Match byName = ctx.matchIndicator("毕业去向落实率");
        assertThat(byName.isOk()).isTrue();
        assertThat(byName.getCode()).isEqualTo("employ.employmentRate");
        assertThat(byName.getId()).isEqualTo(8011L);
    }

    @Test
    @DisplayName("指标：认不出的名称给出候选提示")
    void indicatorNotFound()
    {
        DqContext.Match match = ctx.matchIndicator("就业率");
        assertThat(match.isOk()).isFalse();
        assertThat(match.getMessage()).contains("就业率").contains("可填指标编码，或填指标名称");
    }

    @Test
    @DisplayName("空单元格：交给必填规则报，翻译层先说不能为空")
    void blank()
    {
        assertThat(ctx.matchMajor("").isOk()).isFalse();
        assertThat(ctx.matchIndicator("  ").isOk()).isFalse();
    }

    @Test
    @DisplayName("没有学院名录时，名称仍可用，只是同名消不了歧义")
    void withoutCollegeNames()
    {
        DqContext noCollege = new DqContext(
                Collections.singletonList(major(1L, "080902", "软件工程", 1L)),
                Collections.singletonList(indicator(8011L, "employ.employmentRate", "毕业去向落实率")), null,
                BigDecimal.ONE, 2026);
        assertThat(noCollege.matchMajor("软件工程").getId()).isEqualTo(1L);
        assertThat(noCollege.matchIndicator("毕业去向落实率").getCode()).isEqualTo("employ.employmentRate");
    }

    // ------------------------------------------------------------------
    // 造对象
    // ------------------------------------------------------------------

    private OrgMajor major(Long id, String code, String name, Long collegeId)
    {
        OrgMajor major = new OrgMajor();
        major.setMajorId(id);
        major.setMajorCode(code);
        major.setMajorName(name);
        major.setCollegeId(collegeId);
        return major;
    }

    private DimIndicator indicator(Long id, String code, String name)
    {
        DimIndicator indicator = new DimIndicator();
        indicator.setIndicatorId(id);
        indicator.setIndicatorCode(code);
        indicator.setIndicatorName(name);
        return indicator;
    }
}
