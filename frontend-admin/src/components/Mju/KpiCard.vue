<!-- 四图一表 · KPI 指标卡（驾驶舱 / 评审进度页共用）
     · 版式（设计稿 P02）：左侧为「标签 → 大数值 → 口径说明」，右上角为图标 / 插画位；
     · illustration 传入图片地址时优先渲染插画。设计稿的等距插画已落地，
       素材放在 src/assets/dashboard-btn/，由 components/Mju/dashboardArt.js 按卡片 key 映射；
       没对应素材时自动回落到「图标 + 低透明度渐变底」，不会出现裂图；
     · muted 用于契约显式标注「无数据源」的卡片：数值显示 —，说明走提示色，不臆造数字。
       ★ muted 只压暗数值与图标位，**不作用到插画**——插画是纯装饰，与数据语义无关。 -->
<template>
  <div
    class="kpi-card"
    :class="{ 'is-muted': muted, 'is-clickable': clickable }"
    :role="clickable ? 'button' : null"
    :tabindex="clickable ? 0 : null"
    @click="onActivate"
    @keydown.enter.prevent="onActivate"
    @keydown.space.prevent="onActivate"
  >
    <div class="kpi-body">
      <div class="kpi-label">{{ label }}</div>
      <div class="kpi-value">
        <span class="value">{{ displayValue }}</span>
        <span v-if="suffix" class="suffix">{{ suffix }}</span>
      </div>
      <div v-if="meta" class="kpi-meta">
        <span v-if="meta.dir === 'up'" class="trend">&uarr;</span>
        <span v-else-if="meta.dir === 'down'" class="trend">&darr;</span>
        <span :class="meta.dir">{{ meta.text }}</span>
      </div>
    </div>

    <!-- 图标 / 插画位 -->
    <div class="kpi-art">
      <img v-if="illustration" :src="illustration" alt="" />
      <div v-else class="art-tile" :style="artStyle">
        <el-icon :size="26" :color="color">
          <component :is="iconComp" />
        </el-icon>
      </div>
    </div>

    <!-- 可下钻提示（右侧中部的箭头）：只有 caller 声明 clickable 才出现，
         没权限的卡保持静态，不给出会 403 的假入口 -->
    <el-icon v-if="clickable" class="kpi-go">
      <component :is="goIcon" />
    </el-icon>
  </div>
</template>

<script setup>
import * as ElIcons from '@element-plus/icons-vue'

const props = defineProps({
  label: {
    type: String,
    default: ''
  },
  value: {
    type: [String, Number],
    default: ''
  },
  suffix: {
    type: String,
    default: ''
  },
  icon: {
    type: String,
    default: 'DataAnalysis'
  },
  color: {
    type: String,
    default: '#2B5BFF'
  },
  meta: {
    type: Object,
    default: null
  },
  decimals: {
    type: Number,
    default: 0
  },
  illustration: {
    type: String,
    default: ''
  },
  muted: {
    type: Boolean,
    default: false
  },
  /**
   * 是否可点击下钻（驾驶舱用）
   *
   * ★ 默认 false —— 本组件同时被「评审进度页」复用，那边每张卡都没有下钻目标，
   *   不声明就保持纯展示，不会突然冒出指针手型和箭头。
   * ★ 是否「有权限下钻」由调用方判定（拿不到目标页权限就别传 true），
   *   组件本身不查权限，避免一个纯展示组件绑死 auth。
   */
  clickable: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['click'])

/** 点击 / 回车 / 空格统一走这里；不可点时什么都不做 */
function onActivate() {
  if (!props.clickable) return
  emit('click')
}

const goIcon = computed(() => ElIcons.DArrowRight || ElIcons.ArrowRight)

const iconComp = computed(() => ElIcons[props.icon] || ElIcons.DataAnalysis)

/** 图标底色：取卡片主色的低透明度渐变，避免每张卡单独配色 */
const artStyle = computed(() => ({
  background: `linear-gradient(135deg, ${props.color}29, ${props.color}0f)`
}))

const displayValue = computed(() => {
  if (typeof props.value !== 'number') return props.value
  // 约定：suffix 为 % 时入参是 0~1 的小数
  if (props.suffix === '%') return (props.value * 100).toFixed(props.decimals)
  return Number(props.value).toFixed(props.decimals)
})
</script>

<style lang="scss" scoped>
.kpi-card {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  height: 100%;
  /* 上下收窄到 20px：给放大后的插画让出行高，避免顶到卡片上下边缘 */
  padding: 20px 24px;
  background: linear-gradient(to right, #f0f6ff, #fff);

  border: 1px solid var(--mju-card-border, #e8eef7);
  border-radius: 10px;
  transition: box-shadow 0.2s;

  &:hover {
    box-shadow: var(--mju-shadow-hover, 0 4px 12px rgba(0, 0, 0, 0.06));
  }

  /* 可下钻态：加指针手型 + 轻微上浮，箭头默认淡、hover 才亮，
     轻量提示「这里能点」，不做成按钮以免抢走数值的视觉重心 */
  &.is-clickable {
    cursor: pointer;

    &:hover,
    &:focus-visible {
      box-shadow: var(--mju-shadow-hover, 0 6px 16px rgba(43, 91, 255, 0.12));
      outline: none;

      .kpi-go {
        color: var(--mju-primary, #2b5bff);
        opacity: 1;
        transform: translateX(2px);
      }
    }
  }

  &.is-muted {
    background: var(--mju-bg-soft, #f8fafc);

    .value {
      color: var(--mju-text-muted, #9ca3af);
    }

    .art-tile {
      opacity: 0.45;
    }
  }
}

.kpi-body {
  flex: 1;
  min-width: 0;
}

.kpi-label {
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

.kpi-value {
  display: flex;
  align-items: baseline;
  gap: 3px;
  margin-top: 6px;
}

.value {
  font-size: 30px;
  font-weight: 700;
  line-height: 1.1;
  letter-spacing: -0.5px;
  color: var(--mju-text-primary, #1f2937);
}

.suffix {
  font-size: 14px;
  font-weight: 600;
  color: var(--mju-text-secondary, #6b7280);
}

.kpi-meta {
  display: flex;
  align-items: center;
  gap: 3px;
  margin-top: 8px;
  font-size: 12px;
  line-height: 1.4;

  .trend {
    font-weight: 600;
  }

  .up {
    color: #16a34a;
  }

  .down {
    color: #dc2626;
  }

  .flat {
    color: var(--mju-text-secondary, #6b7280);
  }

  .muted {
    color: #b45309;
  }
}

.kpi-art {
  flex: none;
  margin-left: 10px;

  /* 插画尺寸（默认 100px，原为 80px）。素材是 2048×2048 正方形，
     用 object-fit: contain 保证换成非正方形素材也不变形。
     ★ 想再调大小：改这里一个值即可全量生效；父级也可在断点里覆写
       --kpi-art-size（CSS 变量可继承，不会被 scoped 样式挡住）。
     ★ .art-tile（无素材时的回落图标位）刻意不跟着放大：
       评审进度页用 el-col span=6 排布，放大图标位会挤压文字。 */
  img {
    display: block;
    width: var(--kpi-art-size, 100px);
    height: var(--kpi-art-size, 100px);
    object-fit: contain;
  }
}

.art-tile {
  display: grid;
  place-items: center;
  width: 52px;
  height: 52px;
  border-radius: 14px;
}

.kpi-go {
  align-self: center;
  flex: none;
  margin-left: 6px;
  font-size: 14px;
  color: var(--mju-text-muted, #9ca3af);
  opacity: 0.55;
  transition: color 0.15s ease, opacity 0.15s ease, transform 0.15s ease;
}
</style>
