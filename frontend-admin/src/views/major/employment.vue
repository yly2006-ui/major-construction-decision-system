<!--
  就业图（对应 v2 MVP P08 `ProfileEmployment.vue`）

  【数据源 · 已有后端只读接口】
    · 指标口径   GET /sztb/org/indicator/list   → dim_indicator（全量取回，按 pageCode=P08 本地过滤）
    · 逐年数值   GET /sztb/imp/row/list?majorId={majorId}         → imp_row_data
      ★ `compare_value` / `compare_year` 就是**省均对标值**，逐年给（如 2023/2024/2025 各一条）。
  实际存在的维度（dev 库实测，非设计稿的 6 维）：
    毕业去向落实率(%) / 专业对口率(%) / 升学深造率(%) / 起薪中位数(元)

  【为什么柱状图只画 %】
    起薪中位数单位是「元」（6800~7600），其余是「%」（14~94），
    同轴会把百分比柱压成一条线 ⇒ 柱状图只放 % 维度，起薪中位数单独出一张折线图。

  【红线为什么是「未判定」而不是「无红线」】
    红线阈值（去向落实率 < 60%、对口就业率 < 50%）对应参数键 `redLine.*`，
    但 `eval_param_def` 里**根本没有 redLine 系列参数**（实测全表 30 行，无一条 redLine.*；
    dim_indicator 里已删除的 8025 引用过 `redLine.employmentMatchRate`，是悬空引用）。
    阈值未配置 ⇒ 只能如实报「红线未启用」，不能拿设计稿数字当已生效阈值去判定。
    页面改为给出**可复核**的对照：本值 vs 省均对标值（compare_value），这是接口真有的数据。

  【权限】同招生图：专业负责人未授 sztb:impRow:list / sztb:indicator:list ⇒ silent + 三态降级。
-->
<template>
  <div class="app-container" v-loading="loading">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: `/profile/${majorId}` }">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>就业图</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">就业图</h2>
      </div>
      <p class="mju-head-sub">
        {{ majorName }} · {{ trend.series.length || '—' }} 维 × {{ trend.years.length || '—' }} 年 · 省均对标
      </p>
    </div>

    <el-alert
      v-if="denied"
      type="error"
      :closable="false"
      show-icon
      class="tip"
      title="就业指标接口未授权"
    />
    <el-alert
      v-else-if="empty"
      type="info"
      :closable="false"
      show-icon
      class="tip"
      title="该专业尚无就业指标数据"
    />

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Histogram /></el-icon></span>
        <h3 class="card-title">就业维度分析</h3>
        <div class="card-head-extra">
        </div>
      </div>

      <template v-if="hasData">
        <trend-kpi :items="kpis" />
        <mju-chart v-if="percentSeries.length" :option="barOption" height="320px" />
        <p v-if="!percentSeries.length" class="table-note">该专业就业指标均为非百分比口径，柱状图不适用。</p>
        <mju-chart v-if="moneySeries" :option="moneyOption" height="220px" />
      </template>
      <empty-state v-else text="暂无就业维度数据" :sub="emptySub" />
    </div>

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Warning /></el-icon></span>
        <h3 class="card-title">红线状态</h3>
      </div>

      <el-table :data="dimRows" stripe size="small" border class="dim-table">
        <el-table-column label="维度" width="170">
          <template #default="{ row }">
            <span>{{ row.label }}</span>
            <el-tag v-if="row.unit" size="small" effect="plain" class="unit-tag">{{ row.unit }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="note" label="口径说明" min-width="280" />
        <el-table-column label="本年值" width="110" align="right">
          <template #default="{ row }">
            <span :class="{ muted: row.latestText === '—' }">{{ row.latestText }}</span>
          </template>
        </el-table-column>
        <el-table-column label="省均" width="110" align="right">
          <template #default="{ row }">
            <span :class="{ muted: !row.compareText }">{{ row.compareText || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="红线" width="120" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.compareTag" :type="row.compareTag.type" size="small" effect="plain">
              {{ row.compareTag.text }}
            </el-tag>
            <el-tag v-else type="info" size="small" effect="plain">待数据</el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup name="ProfileEmployment">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Histogram, Warning } from '@element-plus/icons-vue'
import EmptyState from '@/components/Mju/EmptyState.vue'
import MjuChart from '@/components/Mju/MjuChart.vue'
import TrendKpi from '@/components/Mju/TrendKpi.vue'
import { getMajor } from '@/api/sztb/org/major'
import { useMajorTrend } from '@/composables/useMajorTrend'
import {
  buildDimBarOption,
  buildSingleLineOption,
  formatIndicatorValue
} from '@/utils/mjuTrend'

const route = useRoute()
const majorId = computed(() => route.params.majorId || '')
const majorName = ref('')

const { trend, loading, denied, empty, load } = useMajorTrend('P08')

const hasData = computed(() => trend.value.hasData)
const emptySub = computed(() =>
  denied.value ? '接口未授权，无法取数（sztb:impRow:list）' : '按专业ID查询 /sztb/imp/row/list 无记录'
)

/** 百分比维度（柱状图）与「元」维度（单独折线）分开 —— 量级不同不能同轴 */
const percentSeries = computed(() => trend.value.series.filter((s) => s.unit === '%' && s.latest))
const moneySeries = computed(
  () => trend.value.series.find((s) => s.unit === '元' && s.points.some((p) => p.value !== null)) || null
)

const barOption = computed(() => buildDimBarOption(trend.value, { unit: '%' }))
const moneyOption = computed(() => (moneySeries.value ? buildSingleLineOption(moneySeries.value) : null))

/** 顶部 KPI：每个维度最新一年值 */
const kpis = computed(() =>
  trend.value.series
    .filter((s) => s.latest)
    .map((s) => ({
      code: s.code,
      name: s.name,
      valueText: formatIndicatorValue(s.latest.value, s.unit),
      subText: `${s.latest.year} 年`
    }))
)

/** 红线表：本值 / 省均 / 对照结论（只用接口真有的 compare_value，不用未配置的 redLine 参数） */
const dimRows = computed(() =>
  trend.value.series.map((s) => {
    const cur = s.latest?.value ?? null
    const cmp = s.compareLatest?.value ?? null
    let compareTag = null
    if (cur != null && cmp != null && cmp !== 0) {
      const diff = cur - cmp
      const better = s.direction === 'down' ? diff < 0 : diff > 0
      const same = Math.abs(diff) / Math.abs(cmp) < 0.005
      compareTag = same
        ? { type: 'info', text: '与省均持平' }
        : { type: better ? 'success' : 'warning', text: better ? '高于省均' : '低于省均' }
    }
    return {
      label: s.name,
      unit: s.unit,
      note: s.caliber || '—',
      latestText: cur == null ? '—' : formatIndicatorValue(cur, s.unit),
      compareText: cmp == null ? '' : formatIndicatorValue(cmp, s.unit),
      compareTag
    }
  })
)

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

  code {
    background: rgba(0, 0, 0, 0.05);
    padding: 1px 4px;
    border-radius: 3px;
  }
}

.muted {
  color: var(--mju-text-muted);
}

.dim-table {
  margin-top: 12px;
}

.unit-tag {
  margin-left: 6px;
}

.table-note {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);

  code {
    background: rgba(0, 0, 0, 0.05);
    padding: 1px 4px;
    border-radius: 3px;
  }
}
</style>
