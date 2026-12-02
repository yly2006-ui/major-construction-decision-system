/**
 * 招生图 / 就业图趋势取数（模块 03：`imp_row_data` × `dim_indicator`）
 *
 * 三处页面共用同一份取数与图形装配，避免各写一套：
 *   · P07 招生图  `views/major/enrollment.vue`（components P07）
 *   · P08 就业图  `views/major/employment.vue`（components P08）
 *   · S01 评分页  `views/review/score.vue` 的图 3 / 图 4
 *
 * ── 接口与信封（★ 都是 A 线**平铺**分页 `{code,msg,rows,total}` → 取 `res.rows`）
 *   · 指标口径  GET /sztb/org/indicator/list（全量）→ DimIndicatorVo[]，按 Vo.pageCode 本地过滤
 *   · 逐年数值  GET /sztb/imp/row/list?majorId={id}&pageNum&pageSize → ImpRowDataVo[]
 *     ★ `listImpRowData` 是**只读**接口：行数据由导入引擎产生，要改只能驳回批次后重传。
 *
 * ── 为什么必须去重（实测 2026-09-29，dev 库）
 *   `imp_row_data` **没有 (专业, 指标, 年份) 唯一约束**：同一个专业同一指标同一年份，
 *   在不同导入批次里会各存一行。实测 majorId=1 的 enroll.* 每个 (指标,年份) 都有 **2 行**
 *   （批次 1 与 9001、批次 2 与 9002 成对），76 行里 32 组是重复的 ——
 *   但**重复行数值完全相同**（`MIN(value_num) = MAX(value_num)`）。
 *   所以这里按 `indicatorCode + dataYear` 去重是安全的；不去重则折线图上每个点会翻倍。
 *   ★ 若将来两批数值真的不同，本函数会**保留先出现的那条**（后端已按专业/指标/年份升序），
 *     届时应改成「按批次状态取生效批次」——不要靠这里的隐式顺序。
 *
 * ── 单位不同不能画同一根 Y 轴
 *   招生的「招生计划数 / 实际录取数」单位是**人**，而「计划完成率 / 新生报到率」是 **%**；
 *   就业的「起薪中位数」单位是**元**，其余是 **%**。混在一根轴上小值会被压成一条直线，
 *   故本文件按 `unit` 分组，图形侧自动升为**双 Y 轴**。
 */

/** 图表配色：主色取项目主题 #0a57f0，其余为同族可辨识色 */
export const TREND_PALETTE = ['#0a57f0', '#00b42a', '#ff7d00', '#14c9c9', '#f53f3f', '#722ed1']

const AXIS_LABEL_COLOR = '#4e5969'
const AXIS_LINE_COLOR = '#c9cdd4'
const SPLIT_LINE_COLOR = '#f0f2f5'
const TITLE_TEXT_COLOR = '#1d2129'

/** 指标值格式化：百分比 1 位小数；人/元 取整并加千分位；其它原样带单位 */
export function formatIndicatorValue(value, unit) {
  if (value === null || value === undefined || value === '') return '—'
  const n = Number(value)
  if (!Number.isFinite(n)) return '—'
  const u = unit || ''
  if (u === '%') return `${n.toFixed(1)}%`
  if (u === '人') return `${Math.round(n).toLocaleString('zh-CN')} 人`
  if (u === '元') return `${Math.round(n).toLocaleString('zh-CN')} 元`
  return `${n}${u ? ' ' + u : ''}`
}

/** 轴名（给 Y 轴用）：把单位翻成轴标题 */
function axisNameOf(unit) {
  if (unit === '%') return '百分比（%）'
  if (unit === '人') return '人数（人）'
  if (unit === '元') return '金额（元）'
  return unit || ''
}

/**
 * 组装「指标 × 年份」趋势结构
 *
 * @param {Array} rows        `listImpRowData` 返回的 res.rows（imp_row_data）
 * @param {Array} indicators  `listIndicator` 返回的 res.rows（dim_indicator）
 * @param {Object} [opts]
 * @param {string} [opts.pageCode] 只保留该归属图的指标（`P07` 招生 / `P08` 就业 …）
 *   ★ 后端 2026-10-05 废弃 `componentCode`、改由编码前缀判定 `pageCode`，且 `list` 接口
 *     不提供按图过滤的参数 ⇒ 这里拿到全量后本地过滤。取值用 `pageCode ?? componentCode`
 *     双字段兼容，后端进程新旧都能出图（旧进程只有 componentCode）。
 * @returns {{series:Array, years:Array<number>, hasData:boolean, pageCode:string}}
 *   series 每项：`{ code, name, unit, direction, trendYears, caliber, points:[{year,value}],
 *                  compares:[{year,value}], latest:{year,value}|null, compareLatest:{year,value}|null }`
 */
export function buildTrend(rows, indicators, opts = {}) {
  const { pageCode } = opts
  const metaList = (indicators || []).filter(
    (i) => i && (!pageCode || (i.pageCode || i.componentCode) === pageCode)
  )
  const metaByCode = new Map(metaList.map((i) => [i.indicatorCode, i]))

  // 去重：(指标, 年份) 只留第一条
  const cell = new Map()
  ;(rows || []).forEach((r) => {
    if (!r || !r.indicatorCode) return
    if (pageCode && !metaByCode.has(r.indicatorCode)) return
    const key = `${r.indicatorCode}#${r.dataYear}`
    if (cell.has(key)) return
    cell.set(key, r)
  })

  const present = new Set([...cell.values()].map((r) => r.indicatorCode))
  // 指标顺序以 dim_indicator 定义为准（同名组件下顺序稳定）；口径表缺失时退化为「数据里出现过谁」
  const codes = metaList.length
    ? metaList.map((i) => i.indicatorCode).filter((c) => present.has(c))
    : [...present]

  const yearsSet = new Set()
  const series = codes.map((code) => {
    const meta = metaByCode.get(code) || {}
    const points = []
    const compares = []
    ;[...cell.values()]
      .filter((r) => r.indicatorCode === code)
      .forEach((r) => {
        const year = Number(r.dataYear)
        points.push({ year, value: r.valueNum == null ? null : Number(r.valueNum) })
        yearsSet.add(year)
        if (r.compareValue != null) {
          compares.push({ year: Number(r.compareYear ?? r.dataYear), value: Number(r.compareValue) })
        }
      })
    points.sort((a, b) => a.year - b.year)
    compares.sort((a, b) => a.year - b.year)

    const valued = points.filter((p) => p.value !== null)
    return {
      code,
      name: meta.indicatorName || code,
      unit: meta.unit || '',
      direction: meta.direction || 'up',
      trendYears: meta.trendYears ?? points.length,
      caliber: meta.caliber || '',
      refParamKey: meta.refParamKey || '',
      points,
      compares,
      latest: valued.length ? valued[valued.length - 1] : null,
      // 省均对标：compareValue 是**逐年**的（compareYear 标注来源年份），取最后一条当「对标值」
      compareLatest: compares.length ? compares[compares.length - 1] : null
    }
  })

  const years = [...yearsSet].sort((a, b) => a - b)
  return {
    pageCode: pageCode || '',
    series,
    years,
    hasData: series.some((s) => s.points.some((p) => p.value !== null))
  }
}

/** 按单位分组（决定要不要上第二根 Y 轴） */
export function groupByUnit(series) {
  const map = new Map()
  ;(series || []).forEach((s) => {
    const u = s.unit || ''
    if (!map.has(u)) map.set(u, [])
    map.get(u).push(s)
  })
  return [...map.entries()].map(([unit, list]) => ({ unit, series: list }))
}

/** 趋势方向：比较末值与首值（同单位内比较，仅用于展示箭头） */
export function trendDirection(points) {
  const valued = (points || []).filter((p) => p.value !== null)
  if (valued.length < 2) return 'flat'
  const delta = valued[valued.length - 1].value - valued[0].value
  // 百分比/比率类，1 个百分点内的波动按「持平」处理，避免噪声箭头
  const scale = Math.max(Math.abs(valued[0].value), 1)
  const ratio = delta / scale
  if (ratio > 0.005) return 'up'
  if (ratio < -0.005) return 'down'
  return 'flat'
}

/** 极差（最大值 − 最小值），用于「是否稳定」这类判断；无值返回 null */
export function rangeOf(points) {
  const values = (points || []).map((p) => p.value).filter((v) => v !== null)
  if (values.length < 2) return null
  return Math.max(...values) - Math.min(...values)
}

/* ------------------------------------------------------------------ */
/* ECharts option 装配                                                 */
/* ------------------------------------------------------------------ */

function baseAxis(extra = {}) {
  return {
    axisLine: { lineStyle: { color: AXIS_LINE_COLOR } },
    axisTick: { show: false },
    axisLabel: { color: AXIS_LABEL_COLOR, fontSize: 11 },
    splitLine: { lineStyle: { color: SPLIT_LINE_COLOR } },
    ...extra
  }
}

function baseTooltip(unitBySeries) {
  return {
    trigger: 'axis',
    // 同一年份可能有多条（不同单位），格式化时各自带自己的单位
    formatter: (params) => {
      const list = Array.isArray(params) ? params : [params]
      const head = list.length ? String(list[0].axisValue) : ''
      const lines = list.map((p) => {
        const unit = unitBySeries?.[p.seriesName] ?? ''
        const v = p.value == null ? '—' : formatIndicatorValue(p.value, unit)
        return `${p.marker}${p.seriesName}　<b>${v}</b>`
      })
      return [head, ...lines].join('<br/>')
    }
  }
}

/**
 * 折线图（X 轴 = 年份，系列 = 指标）—— P07 招生图主图 / S01 图 3 / 图 4
 *
 * 单位不止一种时自动升为双 Y 轴（左 = 第一个单位，右 = 第二个单位）。
 *
 * @param {Object} trend  `buildTrend` 的返回值
 * @param {Object} [opts]
 * @param {number} [opts.maxSeries] 最多画几条（默认全画）
 * @param {boolean} [opts.showLegend] 默认 true
 */
export function buildTrendLineOption(trend, opts = {}) {
  const { maxSeries = 12, showLegend = true } = opts
  const series = (trend?.series || []).filter((s) => s.points.some((p) => p.value !== null)).slice(0, maxSeries)
  const years = trend?.years || []
  const groups = groupByUnit(series)

  const unitBySeries = {}
  series.forEach((s) => { unitBySeries[s.name] = s.unit })

  // 单位 > 1 组 → 双 Y 轴（左 %，右 人/元）
  const dual = groups.length > 1
  const leftUnit = groups[0]?.unit || ''
  const rightUnit = groups[1]?.unit || ''

  const yAxis = dual
    ? [
        baseAxis({
          type: 'value',
          name: axisNameOf(leftUnit),
          nameTextStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 },
          position: 'left'
        }),
        baseAxis({
          type: 'value',
          name: axisNameOf(rightUnit),
          nameTextStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 },
          position: 'right',
          splitLine: { show: false }
        })
      ]
    : [
        baseAxis({
          type: 'value',
          name: axisNameOf(leftUnit),
          nameTextStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 }
        })
      ]

  const seriesOption = series.map((s, i) => {
    const axisIndex = dual && s.unit !== leftUnit ? 1 : 0
    return {
      name: s.name,
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 6,
      yAxisIndex: axisIndex,
      connectNulls: true,
      itemStyle: { color: TREND_PALETTE[i % TREND_PALETTE.length] },
      lineStyle: { width: 2 },
      // 年份可能缺值：按 years 轴对齐，缺的补 null（connectNulls 让线段不断）
      data: years.map((y) => {
        const hit = s.points.find((p) => p.year === y)
        return hit && hit.value !== null ? hit.value : null
      })
    }
  })

  return {
    color: TREND_PALETTE,
    grid: { left: 8, right: dual ? 12 : 8, top: showLegend ? 44 : 24, bottom: 4, containLabel: true },
    legend: showLegend
      ? {
          top: 4,
          itemWidth: 14,
          itemHeight: 8,
          textStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 }
        }
      : { show: false },
    tooltip: baseTooltip(unitBySeries),
    xAxis: baseAxis({ type: 'category', boundaryGap: false, data: years.map(String) }),
    yAxis,
    series: seriesOption
  }
}

/**
 * 分组柱状图 + 省均对标虚线（X 轴 = 维度，系列 = 年份）
 * —— P08 就业图主图
 *
 * ★ 只画同一个单位的指标（默认 `%`）：`元` 量级差两个数量级，混轴会压平。
 *   起薪中位数这类异单位指标由调用方单独出图。
 *
 * @param {Object} trend `buildTrend` 的返回值
 * @param {Object} [opts]
 * @param {string} [opts.unit='%'] 参与柱状图的单位
 * @param {boolean} [opts.compareLine=true] 是否叠加「省均对标」虚线
 */
export function buildDimBarOption(trend, opts = {}) {
  const { unit = '%', compareLine = true } = opts
  const dims = (trend?.series || []).filter(
    (s) => s.unit === unit && s.points.some((p) => p.value !== null)
  )
  const years = trend?.years || []
  const unitBySeries = {}
  const barSeries = years.map((y, i) => {
    const name = `${y} 年`
    unitBySeries[name] = unit
    return {
      name,
      type: 'bar',
      barMaxWidth: 34,
      itemStyle: { color: ['#a8c5f0', '#5b8def', '#0a57f0'][i % 3] || TREND_PALETTE[i % TREND_PALETTE.length] },
      data: dims.map((s) => {
        const hit = s.points.find((p) => p.year === y)
        return hit && hit.value !== null ? hit.value : null
      })
    }
  })

  const out = [...barSeries]
  if (compareLine) {
    // 省均对标：每个维度取 compareYear 那一条（后端 compareValue 是逐年值，此处取最新来源年）
    const hasCompare = dims.some((s) => s.compareLatest)
    if (hasCompare) {
      unitBySeries['省均对标'] = unit
      out.push({
        name: '省均对标',
        type: 'line',
        symbol: 'circle',
        symbolSize: 7,
        smooth: false,
        z: 3,
        itemStyle: { color: '#f53f3f' },
        lineStyle: { color: '#f53f3f', width: 1.5, type: 'dashed' },
        data: dims.map((s) => (s.compareLatest ? s.compareLatest.value : null))
      })
    }
  }

  return {
    color: TREND_PALETTE,
    grid: { left: 8, right: 12, top: 40, bottom: 4, containLabel: true },
    legend: {
      top: 4,
      itemWidth: 14,
      itemHeight: 8,
      textStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 }
    },
    tooltip: baseTooltip(unitBySeries),
    xAxis: baseAxis({
      type: 'category',
      // 维度名 + 单位，避免「这个柱子到底是 % 还是元」的歧义
      data: dims.map((s) => (unit && unit !== '%' ? `${s.name}（${unit}）` : s.name)),
      axisLabel: {
        color: AXIS_LABEL_COLOR,
        fontSize: 11,
        interval: 0,
        width: 120,
        overflow: 'break'
      }
    }),
    yAxis: [
      baseAxis({
        type: 'value',
        name: axisNameOf(unit),
        nameTextStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 }
      })
    ],
    series: out
  }
}

/**
 * 「名义轴」单序列折线（给异单位指标单独出图，如就业的起薪中位数）
 *
 * @param {Object} trendSeries `buildTrend().series` 里的一项
 */
export function buildSingleLineOption(trendSeries, opts = {}) {
  const { colorIndex = 0 } = opts
  const s = trendSeries
  const unitBySeries = s ? { [s.name]: s.unit } : {}
  const points = s?.points || []
  return {
    color: TREND_PALETTE,
    grid: { left: 8, right: 12, top: 34, bottom: 4, containLabel: true },
    legend: { show: false },
    tooltip: baseTooltip(unitBySeries),
    title: s
      ? {
          text: s.unit ? `${s.name}（${s.unit}）` : s.name,
          left: 0,
          top: 0,
          textStyle: { color: TITLE_TEXT_COLOR, fontSize: 12, fontWeight: 500 }
        }
      : undefined,
    xAxis: baseAxis({ type: 'category', boundaryGap: false, data: points.map((p) => String(p.year)) }),
    yAxis: [baseAxis({ type: 'value', name: axisNameOf(s?.unit || '') , nameTextStyle: { color: AXIS_LABEL_COLOR, fontSize: 11 } })],
    series: s
      ? [
          {
            name: s.name,
            type: 'line',
            smooth: true,
            symbol: 'circle',
            symbolSize: 6,
            connectNulls: true,
            itemStyle: { color: TREND_PALETTE[colorIndex % TREND_PALETTE.length] },
            lineStyle: { width: 2 },
            data: points.map((p) => p.value)
          }
        ]
      : []
  }
}

/**
 * 四图渲染载荷里的趋势序列（ImpTrendVo[]）→ 图表口径
 *
 * 后端 `/sztb/fill/submission/chart` 与 `/sztb/expert/material/{id}` 会把「指标元信息 + 数据点」
 * 一次给全（ImpTrendVo：indicatorCode / indicatorName / unit / direction / trendYears / caliber /
 * refParamKey / refParamValue / points[{dataYear, valueNum, valueText, compareValue, compareYear}]），
 * 不用再像 `useMajorTrend` 那样前端拼 `indicator/list` + `imp/row/list` 两个接口。
 * 本函数把它转成与 `buildTrend` **完全一致**的结构，好让 buildTrendLineOption / TrendKpi 原样复用。
 *
 * ★ 与 `buildTrend` 的差别只剩「数据来源」：那边要按 (指标,年份) 去重（imp_row_data 有重复行），
 *   这边后端已聚合好，逐点直取即可，**不要**再去重 —— 同一指标的多点本就是不同年份。
 * ★ `valueNum` 为 null 而 `valueText` 有值（口径备注类非数值场景）时按「无值」处理，
 *   与 buildTrend 保持一致（折线不画该点、KPI 不取它当最新值）。
 *
 * @param {Array} list ImpTrendVo[]（ChartVo.enroll / ChartVo.employ）
 * @param {string} [pageCode] `P07` 招生 / `P08` 就业，仅回填 trend.pageCode（第二个位置参数）
 * @returns {Object} 同 buildTrend 的返回值：{ pageCode, series, years, hasData }
 */
export function trendFromVoList(list, pageCode) {
  const yearsSet = new Set()
  const series = (list || []).map((vo) => {
    const points = []
    const compares = []
    ;(vo.points || []).forEach((p) => {
      const year = Number(p.dataYear)
      if (!Number.isFinite(year)) return
      points.push({ year, value: p.valueNum == null ? null : Number(p.valueNum) })
      yearsSet.add(year)
      if (p.compareValue != null) {
        compares.push({ year: Number(p.compareYear ?? p.dataYear), value: Number(p.compareValue) })
      }
    })
    points.sort((a, b) => a.year - b.year)
    compares.sort((a, b) => a.year - b.year)

    const valued = points.filter((p) => p.value !== null)
    return {
      code: vo.indicatorCode,
      name: vo.indicatorName || vo.indicatorCode,
      unit: vo.unit || '',
      direction: vo.direction || 'up',
      trendYears: vo.trendYears ?? points.length,
      caliber: vo.caliber || '',
      refParamKey: vo.refParamKey || '',
      // {refParamKey, refParamValue} 是政策红线阈值对（阈值走参数表、不硬编码），
      // 页面要画警戒线时直接取 refParamValue，不要在前端写死 60%
      refParamValue: vo.refParamValue ?? null,
      points,
      compares,
      latest: valued.length ? valued[valued.length - 1] : null,
      compareLatest: compares.length ? compares[compares.length - 1] : null
    }
  })

  const years = [...yearsSet].sort((a, b) => a - b)
  return {
    pageCode: pageCode || '',
    series,
    years,
    hasData: series.some((s) => s.points.some((p) => p.value !== null))
  }
}
