<!--
  图谱表格（产业图 / 岗位图 共用）

  两张图的骨架完全一样：首列（产业链 / 链段）+ N 个多值列，每格多条可增删。
  差别只有首列形态和列定义，所以首列由父页面用 `#first` 插槽接管，其余全部复用这里。
  插槽额外传出 `readonly`，父页面据此给首列输入框/下拉上只读态。
  表格底部的动作按钮（清空 / 保存）走 `#foot-actions` 插槽，按钮逻辑仍留在页面里。

  ★ 为什么不用 el-table：单元格要塞「可增删的输入框组」，行高随条目数撑开时
    表格布局会错位；自定义 grid 的列宽由 CSS 固定，更稳。
  ★ 只读模式不是「把按钮禁灰」而是**不渲染**增删入口：校领导/专家看到一排灰按钮
    只会以为「我权限不够，点一下也许能过」，干脆不出现。
-->
<template>
  <div class="atlas-scroll">
    <div class="atlas-board" :class="[boardClass, readonly ? 'is-readonly' : '']">
      <div class="atlas-row atlas-head-row">
        <div v-for="h in heads" :key="h" class="cell head-cell">{{ h }}</div>
      </div>

      <div v-for="(row, ri) in rows" :key="row.id" class="atlas-row" :class="rowClassOf ? rowClassOf(row) : ''">
        <div class="cell cell-first" :class="firstClassOf ? firstClassOf(row) : ''">
          <div class="first-main">
            <span class="seq">{{ ri + 1 }}</span>
            <slot name="first" :row="row" :index="ri" :readonly="readonly" />
          </div>
          <el-button v-if="!readonly && rowRemovable" link class="row-del" @click="emit('remove-row', ri)">
            删除本行
          </el-button>
        </div>

        <div v-for="(col, ci) in cols" :key="col.key" class="cell" :class="'col-' + (ci + 2)">
          <div v-for="(item, ii) in itemsOf(row, col.key)" :key="item.id" class="item-line">
            <!--
              只读态用普通文本节点，不再套 textarea：
              html2canvas 截图导出 PDF 时会把 textarea 里的文字按**单行**排布绘制
              （不按控件内实际换行），长文本于是两端一起被裁 ——
              这正是 2026-11 测试反馈「输出的 PDF 里部分文字显示不完整」的成因。
              换成文本节点后，换行由 CSS 排版，屏幕和截图里都能完整显示。
            -->
            <div v-if="readonly" class="ro-text">{{ item.text }}</div>
            <el-input
              v-else
              v-model="item.text"
              type="textarea"
              :autosize="{ minRows: 1, maxRows: 3 }"
              resize="none"
              size="small"
              :placeholder="col.placeholder"
            />
            <!-- 企业佐证入口：企业名仍可直接改，佐证走这个按钮（见 AtlasEvidenceDialog） -->
            <el-button
              v-if="evidenceKey && col.key === evidenceKey"
              link
              class="item-ev"
              :class="{ 'has-ev': filesOf(item).length }"
              :title="evTitle(item)"
              @click="emit('evidence', row, col.key, item)"
            >
              <el-icon><Paperclip /></el-icon>
              <span v-if="filesOf(item).length" class="ev-num">{{ filesOf(item).length }}</span>
            </el-button>
            <el-button
              v-if="!readonly"
              link
              class="item-del"
              :icon="Close"
              title="删除本条"
              @click="emit('remove-item', row, col.key, ii)"
            />
          </div>
          <el-button
            v-if="!readonly"
            link
            class="add-item"
            :icon="Plus"
            @click="emit('add-item', row, col.key)"
          >
            新增
          </el-button>
        </div>
      </div>

      <!-- 表格底部：左边「+ 新增」，右边页面塞进来的动作（清空 / 保存）。
           动作放在表格末尾而不是页头 —— 一路填到最后一个格子时，手就在最下面，
           不用再滚回顶部去找按钮。只读时整条不渲染（那时也没有可执行的动作）。 -->
      <div v-if="!readonly" class="atlas-foot">
        <!-- 加到上限时整块不渲染：不摆灰按钮，也不留说明文字占位 -->
        <el-button v-if="!addDisabled" class="add-row" :icon="Plus" @click="emit('add-row')">
          {{ footText }}
        </el-button>
        <div v-if="$slots['foot-actions']" class="foot-actions">
          <slot name="foot-actions" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { Close, Paperclip, Plus } from '@element-plus/icons-vue'

defineProps({
  /** 多值列定义：[{ key, label, placeholder }]（不含首列） */
  cols: { type: Array, required: true },
  /** 表头文字（含首列标题） */
  heads: { type: Array, required: true },
  /** 行数组 */
  rows: { type: Array, required: true },
  /** 首列单元格的附加 class（岗位图用来按上游/中游/下游着色） */
  firstClassOf: { type: Function, default: null },
  /**
   * 整行附加 class（岗位图传 `stage-up` 这类）。
   * 四图一表的第二列（典型企业）要跟着链段染色，而它拿不到首列的状态 ⇒ 只能由行上带下来。
   */
  rowClassOf: { type: Function, default: null },
  /** 表格宽度档位：industry-board / post-board */
  boardClass: { type: String, default: 'industry-board' },
  /** 底部新增按钮文案 */
  footText: { type: String, default: '新增一条产业链' },
  /** 底部新增按钮是否禁用（岗位图三段占满后不能再加行） */
  addDisabled: { type: Boolean, default: false },
  /** 只读（无保存权限 / 册子已锁定）：隐藏全部增删入口，输入框只读 */
  readonly: { type: Boolean, default: false },
  /**
   * 行能不能删。岗位图的链段行是固定的三段（上/中/下游），
   * 删掉一行就等于把某一段清空了，所以那边传 false 直接不渲染删除入口。
   */
  rowRemovable: { type: Boolean, default: true },
  /**
   * 哪一列带「企业佐证」入口（列 key，目前两张图都是 `companies`）。
   * 空串 = 不开附件入口；只读时仍显示（可点开查看/下载已有附件）。
   */
  evidenceKey: { type: String, default: '' }
})

const emit = defineEmits(['remove-row', 'add-item', 'remove-item', 'add-row', 'evidence'])

/** 防御：老数据里某列缺失时按空数组渲染，避免 v-for 报错白屏 */
function itemsOf(row, key) {
  if (!Array.isArray(row[key])) row[key] = []
  return row[key]
}

/** 条目上的附件数组（历史数据可能没有 files 字段） */
function filesOf(item) {
  return Array.isArray(item?.files) ? item.files : []
}

function evTitle(item) {
  const n = filesOf(item).length
  return n ? `${n} 份佐证（点击查看 / 上传）` : '上传佐证文件'
}
</script>
