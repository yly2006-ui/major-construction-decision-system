<!--
  招生图（对应 v2 MVP P07 `ProfileEnrollment.vue`）

  【数据源 · 全部走已有的后端只读接口，未改后端】
    · 指标口径   GET /sztb/org/indicator/list   → dim_indicator（全量取回，按 pageCode=P07 本地过滤）
    · 逐年数值   GET /sztb/imp/row/list?majorId={majorId}         → imp_row_data
    · 专业名称   GET /sztb/org/major/{majorId}
  实际存在的指标（dev 库实测，非设计稿的 5 项）：
    招生计划数(人) / 实际录取数(人) / 计划完成率(%) / 新生报到率(%)
  ★ 页面按**接口返回的指标**渲染，不写死指标清单 —— 指标字典增删后页面自动跟随。

  【为什么分两张 Y 轴】
    「人」与「%」量级差两个数量级，画一根轴上百分比会被压成直线；
    `utils/mjuTrend.js` 按 unit 分组，图形侧自动升为双轴。

  【权限】两个接口都受保护，专业负责人（major_leader）**未授** sztb:impRow:list / sztb:indicator:list
    ⇒ 生产环境本页会拿到 403。故走 `silent` 请求 + 三态降级（未授权 / 无数据 / 有数据），
    不把 403 弹成全局报错。修法见页面底部提示与 MEMORY。
-->
<template>
  <div class="app-container" v-loading="loading || employLoading">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: `/profile/${majorId}` }">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>招生图</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">招生图</h2>
      </div>

    </div>

    <el-alert
      v-if="denied"
      type="error"
      :closable="false"
      show-icon
      class="tip"
      title="招生指标接口未授权"
    />
    <el-alert
      v-else-if="empty"
      type="info"
      :closable="false"
      show-icon
      class="tip"
      title="该专业尚无招生指标数据"
    />

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><TrendCharts /></el-icon></span>
        <h3 class="card-title">招生指标趋势</h3>
        <div class="card-head-extra">
        </div>
      </div>

      <template v-if="hasData">
        <trend-kpi :items="kpis" />
        <mju-chart :option="lineOption" height="320px" />
      </template>
      <empty-state v-else text="暂无招生指标数据"  />
    </div>

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><WarningFilled /></el-icon></span>
        <h3 class="card-title">组合异常检测</h3>
      </div>

      <!-- 逐指标体检：值 + 5 年极差 + 趋势方向，全部来自接口，不预设结论 -->
      <el-table :data="checkRows" stripe size="small" border>
        <el-table-column prop="code" label="指标" width="200" />
        <el-table-column prop="label" label="名称" width="150" />
        <el-table-column prop="note" label="口径说明" min-width="260" />
        <el-table-column label="最新值" width="110" align="right">
          <template #default="{ row }">
            <span :class="{ muted: row.latestText === '—' }">{{ row.latestText }}</span>
          </template>
        </el-table-column>
        <el-table-column label="5 年变化" width="130" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.directionTag" :type="row.directionTag.type" size="small" effect="plain">
              {{ row.directionTag.text }}
            </el-tag>
            <span v-else class="muted">数据不足</span>
          </template>
        </el-table-column>
      </el-table>

      <!-- 组合结论：规则写在明面上，命中与否都给出实际数值，便于复核 -->
      <div class="rule-list">
        <el-alert
          v-for="r in rules"
          :key="r.key"
          :type="r.type"
          :closable="false"
          show-icon
          class="rule-item"
        >
          <template #title>
            <b>{{ r.title }}</b>：{{ r.text }}
          </template>
        </el-alert>
      </div>
    </div>
  </div>
</template>

<script setup name="ProfileEnrollment">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { TrendCharts, WarningFilled } from '@element-plus/icons-vue'
import EmptyState from '@/components/Mju/EmptyState.vue'
import MjuChart from '@/components/Mju/MjuChart.vue'
import TrendKpi from '@/components/Mju/TrendKpi.vue'
import { getMajor } from '@/api/sztb/org/major'
import { useMajorTrend } from '@/composables/useMajorTrend'
import {
  buildTrendLineOption,
  formatIndicatorValue,
  rangeOf,
  trendDirection
} from '@/utils/mjuTrend'

const route = useRoute()
const majorId = computed(() => route.params.majorId || '')
const majorName = ref('')

/** 招生指标（P07） */
const { trend, loading, denied, empty, load } = useMajorTrend('P07')
/** 就业指标（P08）—— 只为「招生强 × 就业弱」这条组合规则取对口率 */
const {
  trend: employTrend,
  loading: employLoading,
  denied: employDenied,
  load: loadEmploy
} = useMajorTrend('P08')

const hasData = computed(() => trend.value.hasData)
const employHasData = computed(() => employTrend.value.hasData)

const emptySub = computed(() =>
  denied.value ? '接口未授权，无法取数（sztb:impRow:list）' : '按专业ID查询 /sztb/imp/row/list 无记录'
)

const lineOption = computed(() => buildTrendLineOption(trend.value))

/** 顶部 KPI：每个指标的最新一年值 + 同比 */
const kpis = computed(() =>
  trend.value.series
    .filter((s) => s.latest)
    .map((s) => {
      const valued = s.points.filter((p) => p.value !== null)
      const prev = valued.length > 1 ? valued[valued.length - 2] : null
      let sub = `${s.latest.year} 年`
      if (prev) {
        const delta = s.latest.value - prev.value
        const sign = delta > 0 ? '+' : ''
        sub += ` · 同比 ${sign}${delta.toFixed(s.unit === '%' ? 1 : 0)}${s.unit === '%' ? 'pp' : s.unit}`
      }
      return {
        code: s.code,
        name: s.name,
        valueText: formatIndicatorValue(s.latest.value, s.unit),
        subText: sub
      }
    })
)

/** 「组合异常检测」表：每个招生指标一行 */
const checkRows = computed(() =>
  trend.value.series.map((s) => {
    const dir = trendDirection(s.points)
    const rng = rangeOf(s.points)
    return {
      code: s.code,
      label: s.name,
      note: s.caliber || '—',
      latestText: s.latest ? formatIndicatorValue(s.latest.value, s.unit) : '—',
      // 方向标签只描述事实（上升/下降/持平），好坏交给下面的规则说明
      directionTag:
        rng == null
          ? null
          : {
              up: { type: 'danger', text: `上升 ${fmtRange(rng, s.unit)}` },
              down: { type: 'success', text: `下降 ${fmtRange(rng, s.unit)}` },
              flat: { type: 'info', text: `基本持平 ${fmtRange(rng, s.unit)}` }
            }[dir]
    }
  })
)

function fmtRange(rng, unit) {
  if (unit === '%') return `${rng.toFixed(1)}pp`
  return `${Math.round(rng)}${unit || ''}`
}

function seriesBySuffix(list, suffix) {
  return list.find((s) => s.code && s.code.endsWith(suffix)) || null
}

/**
 * 组合规则：全部按接口真实值判定，命中与未命中都写清实际数值（便于复核，也避免「看起来像没算」）
 */
const rules = computed(() => {
  const out = []
  const complete = seriesBySuffix(trend.value.series, '.completeRate')
  const report = seriesBySuffix(trend.value.series, '.reportRate')
  const match = seriesBySuffix(employTrend.value.series, '.matchRate')

  // ① 招生强 × 就业弱（跨图组合，需要两张图都有值）
  if (complete?.latest && match?.latest) {
    const strong = complete.latest.value >= 95
    const weak = match.latest.value < 60
    out.push({
      key: 'cross',
      type: strong && weak ? 'warning' : 'success',
      title: strong && weak ? '招生强 × 就业弱' : '组合未见异常',
      text: strong
        ? `计划完成率 ${formatIndicatorValue(complete.latest.value, complete.unit)}（≥95%），就业对口率 ${formatIndicatorValue(match.latest.value, match.unit)}${weak ? '（<60%）' : '（≥60%，未触发）'}。`
        : `计划完成率 ${formatIndicatorValue(complete.latest.value, complete.unit)} 未达 95%，不构成「招生强」，规则未触发。`
    })
  } else if (complete?.latest) {
    out.push({
      key: 'cross',
      type: 'info',
      title: '组合检测待补充数据',
      text: employHasData.value
        ? '就业图缺少对口率指标，无法与招生图联判。'
        : '该专业尚无就业指标数据，需就业图有值后才能判定「招生强 × 就业弱」。'
    })
  }

  // ② 招生自身稳定性：完成率 5 年极差
  if (complete) {
    const rng = rangeOf(complete.points)
    if (rng != null) {
      const stable = rng <= 5
      out.push({
        key: 'stable',
        type: stable ? 'info' : 'warning',
        title: stable ? '招生规模稳定' : '招生规模波动偏大',
        text: `${complete.name} ${trend.value.years[0]}–${trend.value.years[trend.value.years.length - 1]} 年极差 ${rng.toFixed(1)} 个百分点${stable ? '（≤5pp，未见异常）' : '（>5pp，建议核对计划下达与实际录取差异）'}。`
      })
    }
  }

  // ③ 报到端：报到率是否低于完成率（录取了但没来）—— 用两个真实指标相减，不引入新阈值
  if (complete?.latest && report?.latest) {
    const gap = complete.latest.value - report.latest.value
    out.push({
      key: 'report',
      type: gap > 3 ? 'warning' : 'info',
      title: '录取—报到衔接',
      text: `最新年计划完成率 ${formatIndicatorValue(complete.latest.value, complete.unit)}、新生报到率 ${formatIndicatorValue(report.latest.value, report.unit)}，差值 ${gap.toFixed(1)} 个百分点${gap > 3 ? '（>3pp，建议关注录取后流失）' : '（衔接正常）'}。`
    })
  }

  return out
})

watch(
  majorId,
  async (id) => {
    if (!id) {
      majorName.value = ''
      return
    }
    try {
      const res = await getMajor(id)
      majorName.value = res.data?.majorName || ''
    } catch (e) {
      majorName.value = ''
    }
    await load(id)
    // 组合规则要用到就业对口率；这一路失败不影响本页主图
    await loadEmploy(id)
  },
  { immediate: true }
)
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 12px;
}

.tip {
  margin-bottom: 14px;
}

.table-note {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.rule-list {
  margin-top: 14px;
}

.rule-item {
  margin-bottom: 8px;

  &:last-child {
    margin-bottom: 0;
  }

  :deep(.el-alert__content) {
    display: block;
  }
}

.muted {
  color: var(--mju-text-muted);
}
</style>
