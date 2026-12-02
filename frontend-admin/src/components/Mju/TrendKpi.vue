<!--
  趋势 KPI 卡（招生图 / 就业图 / 评分页图 3、图 4 共用）

  只做展示：把 `buildTrend` 出来的「最新年值」摆成一排大字卡。
  数值格式化交给调用方（用 `utils/mjuTrend.js#formatIndicatorValue`），
  因为单位（% / 人 / 元）与是否显示同比由各页自己决定。
-->
<template>
  <div class="trend-kpi" :class="{ compact }">
    <div v-for="item in items" :key="item.code" class="kpi-card">
      <div class="kpi-value">{{ item.valueText }}</div>
      <div class="kpi-label">{{ item.name }}</div>
      <div v-if="item.subText" class="kpi-sub">{{ item.subText }}</div>
    </div>
  </div>
</template>

<script setup name="TrendKpi">
defineProps({
  /** [{ code, name, valueText, subText }] */
  items: { type: Array, default: () => [] },
  /** 评分页右栏窄，用紧凑版 */
  compact: { type: Boolean, default: false }
})
</script>

<style lang="scss" scoped>
.trend-kpi {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 12px;
  margin-bottom: 14px;

  &.compact {
    gap: 8px;
    margin-bottom: 10px;

    .kpi-card {
      padding: 8px 6px;
    }

    .kpi-value {
      font-size: 18px;
    }

    .kpi-label {
      font-size: 12px;
    }

    .kpi-sub {
      font-size: 11px;
    }
  }
}

.kpi-card {
  padding: 12px 10px;
  text-align: center;
  background: var(--mju-card-bg);
  border: 1px solid var(--mju-card-border);
  border-radius: 10px;
}

.kpi-value {
  font-size: 22px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--mju-primary, #0a57f0);
  font-variant-numeric: tabular-nums;
}

.kpi-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--mju-text-primary);
}

.kpi-sub {
  margin-top: 2px;
  font-size: 12px;
  color: var(--mju-text-muted);
}
</style>
