package com.ruoyi.sztb.fill.service;

/**
 * 填报派生列回填服务（模块 04）
 *
 * <p>四图一表的表上有一批<b>不通过接口直接改、只由服务端算出来的列</b>：
 * <ul>
 *   <li>{@code fill_industry_map.evidence_count / evidence_ok_flag} —— 证据企业数与是否达标</li>
 *   <li>{@code fill_post_map.sample_count / sample_ok_flag} —— 样本企业数与是否达标</li>
 *   <li>{@code fill_post_map.edu_warn_flag} —— 本科定位偏差（跨全部岗位判定）</li>
 *   <li>{@code fill_post_map.bias_warn_flag} —— 岗位与切入环节偏离</li>
 *   <li>{@code fill_ability_self.sys_tip_flag / sys_tip_text} —— 低星提醒与诊断文案</li>
 * </ul>
 *
 * <p><b>为什么单独抽一个服务</b>：这些列有两个写入时机——子表增删时（让列表黄标实时正确）
 * 与提交时（黄标要持久化）。若两处各写一遍判定逻辑，改阈值时必然只改一处，
 * 结果是「列表显示达标、提交却说不足」这类最难查的不一致。判定只此一份。
 *
 * <p>判定阈值一律走 {@code IEvalParamService}（evidenceFloor.* / ability.tipBelowStar），
 * 不在本类出现硬编码数字。
 *
 * <p>本服务只写派生列，<b>不校验、不拦截、不写审计</b>——它由各业务服务在自己的事务里调用。
 *
 * @author ocy
 */
public interface IFillDerivedColumnService
{
    /**
     * 重算某条产业图挂接行的证据企业统计
     *
     * <p>维护 {@code evidence_count} 与 {@code evidence_ok_flag}
     * （数量达标<b>且</b>含龙头/龙头配套 ≥1 才算达标，BR-FILL-02）。
     *
     * @param mapId 产业图挂接行ID
     */
    void refreshIndustryMap(Long mapId);

    /**
     * 重算某份册子的全部产业图统计（挂接行批量增删后调它）
     *
     * @param submissionId 册子ID
     */
    void refreshIndustryMaps(Long submissionId);

    /**
     * 重算某条岗位的样本企业统计与两类软提醒
     *
     * <p>样本数只数本岗位的子表行；但 {@code edu_warn_flag} 要看<b>本册子全部岗位</b>
     * 的学历是否都偏低，因此本方法会顺带刷新同册子的其他岗位。
     *
     * @param postId 岗位行ID
     */
    void refreshPost(Long postId);

    /**
     * 重算某份册子的全部岗位统计与软提醒
     *
     * @param submissionId 册子ID
     */
    void refreshPosts(Long submissionId);

    /**
     * 重算某条能力表自评的低星提醒与诊断文案
     *
     * @param abilityId 能力表自评行ID
     */
    void refreshAbility(Long abilityId);

    /**
     * 重算某份册子的全部派生列（提交时调它，让黄标随提交持久化）
     *
     * @param submissionId 册子ID
     */
    void refreshAll(Long submissionId);
}
