import request from '@/utils/request'

/**
 * 查看专业的四图一表评审材料（专家评分前先看材料）
 *
 * 会议口径（2026-09-12）：「四图一表就是给评审专家去看的」—— 专家评分前先看材料。
 * 本接口按**册子**一次聚合：四张图 + 能力表五维自评 + 册子佐证附件，
 * 省掉原先「册子详情 + 指标口径 + 逐年指标 + 附件」四五个请求的前端拼装。
 *
 * ── 返回结构（data）
 *   · submissionId   册子ID
 *   · charts         ChartVo 四图渲染载荷（**后端只出数据、不出图**，不生成 ECharts option）：
 *       - industry ChartRowVo[]    产业图：**一个环节一行**，7 列（产业链 / 典型企业 / 核心岗位 /
 *                                  典型工作任务 / 知识模块 / 技能模块 / 核心课程），列内都是并集且去重
 *       - post     ChartStageVo[]  岗位图：**一个链段一行**（上游 → 中游 → 下游 → 未配置排序），
 *                                  6 列（链段 / 典型企业 / 岗位链 / 典型项目 / 技术能力链 / 课程链）
 *       - enroll   ImpTrendVo[]    招生图（P07）：指标趋势序列，挂在**专业**上而非册子上
 *       - employ   ImpTrendVo[]    就业图（P08）：同上，点位带省均对标 compareValue
 *       - hasUnstagedLinks         true = 有环节尚未配置链段，应提示「请教务处到产业链环节维护补分段」，
 *                                  而不是渲染一个空白分组
 *       - tips                     空数据类提示（如「该专业尚未导入招生数据」），**要展示给用户，不是错误**
 *     ★ 前两张图随册子变；后两张图的不变量是「专业」，同专业换批次看是一样的。
 *       trends 可直接喂给 utils/mjuTrend.js 的 trendFromVoList() 转成图表口径。
 *   · abilitySelf    AbilitySelfVo[] 能力表五维自评（dimCode / dimLabel / anchorLevel / scaleVersion / descText）
 *   · evidenceFiles  BizFile[]       册子佐证附件
 *
 * ── 2026-11-02 新增：整包读快照 + 段级时点（后端按 payload 的 schemaVersion 分流）
 *   · chartSheets    { industry, post }  表格填报原文（ChartSheetBlockVo：present / payloadJson /
 *                                          rowCount / version / payloadHash / updateTime / warnings）
 *   · chartSheetFiles ChartFileRefVo[]   表格单元格里挂的附件引用（fileId / fileName / fileExt /
 *                                          fileSize / sheetType / rowId / cellKey / itemName）
 *   · contentSource  'snapshot' | 'mixed' | 'live'      整页口径
 *   · sections       { charts, chartSheets, abilitySelf, evidenceFiles } → 'snapshot' | 'live'
 *   · missingSections string[]          有快照但该段未封存的键（**必须标出来，不能静默降级**）
 *   · payloadSchemaVersion string       快照载荷结构版本（snapshot/v3 起四图+能力表+佐证齐全）
 *   · notes          string[]           后端给的解释性提示（早期快照、未冻结等）
 *   ★ chartSheetsSource 仍保留（'snapshot'|'live'），只为兼容老前端；新代码用 sections.chartSheets。
 *
 * ── 权限
 *   需 `sztb:expert:query`；册子不存在或**行级不可见**（不是分派给自己的册子）时
 *   返回失败而不是空数据，取不到就走空态并在页面上明说 —— 不伪造材料。
 *   ★ 与四图渲染出口 `/sztb/fill/submission/chart` 的行级守卫是同一套
 *     （FillPermissionSupport.visibleError：按 专业 / 学院 / 专家 三分支收窄），
 *     差别只在**端点权限**：那个要 `sztb:submission:query`（评审专家角色未授予），
 *     这个要 `sztb:expert:query` —— 专家端应当用本接口，不要再用 submissions/detail。
 *   ⚠ **上线前必须核对**：`sztb:expert:query` 同时被管理端的专家库控制器
 *     （EvalExpertController）使用，而前端此前从未引用过该权限码 ⇒ 大概率只挂给了
 *     教务处/管理员角色。若 `sys_role_menu` 里评审专家角色（review_expert）没有这条，
 *     dev 下因 `sztb.security.permission-enabled=false` 能通、**上线会 403**。
 *     处置二选一：后端把该菜单授权给 review_expert，或后端为该端点换用专家端已有权限码。
 *
 * @param {number} submissionId 册子ID
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方自行降级（专家端材料区用）
 * @returns {Promise} data 为 { submissionId, charts, abilitySelf, evidenceFiles }
 */
export function getExpertMaterial(submissionId, silent = false) {
  return request({
    url: '/sztb/expert/material/' + submissionId,
    method: 'get',
    headers: silent ? { silent: true } : {}
  })
}
