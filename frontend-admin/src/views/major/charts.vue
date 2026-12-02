<!--
  四图一表（专业和产业映射图 · 甲方 2026-09-29 需求的「填报完成后输出」侧）

  数据源（后端只出数据不出图，本页负责渲染成甲方样例的映射图版式）：
    · 四图载荷  GET /sztb/fill/submission/chart/{submissionId} → R<ChartVo>，取 res.data
        - industry  一个**环节**一行：产业链/典型企业/核心岗位/典型工作任务/知识模块/技能模块/核心课程
                    （后端另给 literacyModules 素养列 —— 样例图没有这一列，有数据时本页追加，不悄悄并入技能）
        - post      一个**链段**一行：上游→中游→下游→未配置（链段/典型企业/岗位链/典型项目/技术能力链/课程链）
        - enroll    P07 指标趋势（挂**专业**不挂册子，换批次不变）
        - employ    P08 指标趋势（refParamValue 是政策红线阈值，画警戒线，禁止写死 60%）
        - tips      数据缺失类提示 —— 是提示不是错误，展示出来
        - hasUnstagedLinks  有环节没配链段 → 提示教务处补分段，而不是渲染一个空分组
    · 册子清单  GET /sztb/fill/submission/list?majorId=xxx → res.rows（平铺分页信封）
      —— listSubmission 未标 yearScope，服务端一次返回该专业全部学年的册子，
         本页自己按顶部学年收窄（与 industry/post 等四图子页同一套 pickSubmission 规则）。
    · 能力表（一表）GET /sztb/fill/abilitySelf/bySubmission/{submissionId} → R<List<AbilitySelfVo>>，取 res.data
                    GET /sztb/fill/abilitySelf/diagnosis/{submissionId}     → R<List<AbilityDiagnosisVo>>，取 res.data
      —— ★★ **一表不在 ChartVo 里**（该载荷只有四图，后端仓库冻结不能加字段）⇒ 本页用两个现成读接口
         「五维自评行 + 系统差距诊断」在前端拼出这张表。二维数据的用途不同、都不能省：
         `bySubmission` 给档位 / 结构说明 / 确认标记；`diagnosis` 给**档位标签**（如「省级骨干」）。
         ⚠ 两者同权限 `sztb:abilitySelf:list`，**102 学院管理员 / 103 专业负责人 / 107 教务处有，
           100 校领导 / 104 评审专家没有** ⇒ 他们能看四图却读不到一表，必须降级成一句说明，
           不能整页失败（也不要去动 `org/anchorScale/list` —— 那条是 `sztb:anchorScale:list`，
           只有 104/105/107 有，专业负责人反而没有）。
         ★ 尚未自评的维度**不会凭空造行**（返回可能少于 5 条）⇒ 前端按「未自评」渲染，**不要按 0 档**
           （0 不是合法档位，1-5 才是）。

  ★ 权限 sztb:submission:query 与 /detail 同一条；行级收窄在服务层（专业负责人限本专业）。
  ★ 「填报完成后」才看得到完整效果：册子还在 draft 时图也照常可渲染（只读预览），
    只是数据会随后续填报变 —— 状态行如实展示册子状态，不替用户判断「完成」。
-->
<template>
  <div class="app-container" v-loading="loading">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
        <el-breadcrumb-item :to="majorId ? { path: `/profile/${majorId}` } : { path: '/profile' }">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>四图一表</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">四图一表</h2>
        <div class="head-actions">
          <!-- 多册子时才出现切换器；单册子不占位 -->
          <el-select v-if="submissions.length > 1" v-model="submissionId" size="small" style="width: 300px"
            @change="loadChart">
            <el-option v-for="s in submissions" :key="s.submissionId" :value="s.submissionId"
              :label="submissionOptionLabel(s)" />
          </el-select>
          <el-button size="small" :icon="Download" :loading="pdfExporting" :disabled="!hasAnyContent"
            @click="exportPdf">导出 PDF</el-button>
          <el-button size="small" :icon="Printer" :disabled="!hasAnyContent || pdfExporting" @click="printOut">打印</el-button>
        </div>
      </div>
      <p class="mju-head-sub">
        <template v-if="chart">
          {{ chart.majorName || majorName || ('专业 #' + chart.majorId) }}
          <template v-if="pickedSubmission?.batchName"> · {{ pickedSubmission.batchName }}</template>
          <template v-if="pickedSubmission?.yearName"> · {{ pickedSubmission.yearName }}</template>
          · 产业图 {{ sheetIndustryPresent ? sheetIndustryRowCount : industryRows.length }} 条 · 岗位图 {{ sheetPostPresent ? sheetPostRowCount : postStages.length }} 条
          <template v-if="ratedCount"> · 能力表 {{ ratedCount }}/{{ dimRows.length }} 维</template>
        </template>
        <template v-else>专业填报完成后的四张分析图 + 能力自评表（产业图 / 岗位图 / 招生图 / 就业图 / 能力表）</template>
      </p>
    </div>

    <el-alert v-if="!majorId && !loading" type="info" :closable="false" show-icon class="tip">
      <template #title>
        未指定专业。
      </template>
    </el-alert>

    <el-alert v-if="loadError" type="error" :closable="false" show-icon class="tip" :title="loadError" />

    <el-alert v-if="noSubmission && !loading && !loadError" type="info" :closable="false" show-icon class="tip"
      title="该专业还没有填报册子"/>

    <!-- 本学年没有册子：不再退回全量（那会读到别的学年的批次），改为提示切学年 -->
    <el-alert v-if="yearEmpty && !loading && !loadError" type="info" :closable="false" show-icon class="tip"
      title="本学年暂无该专业的填报册子"
      description="本专业在顶部选中的这个学年里没有册子。请用顶部学年切换器换一个学年，或联系教务处按批次派发。" />

    <div v-if="chart" ref="printArea" class="print-area">
      <!-- 打印抬头（2.6）：屏幕上不占位，只有打印/导出 PDF 时出现。
           原来打印只有主体表格，纸上分不清是哪个专业、哪一批 —— 甲方反馈「界面需优化」的首要问题。 -->
      <div class="print-header">
        <div class="print-title">四图一表 · 专业填报材料</div>
        <div class="print-meta">
          <span>专业：{{ chart.majorName || majorName || '—' }}</span>
          <span v-if="pickedSubmission?.batchName">批次：{{ pickedSubmission.batchName }}</span>
          <span v-if="pickedSubmission?.yearName">学年：{{ pickedSubmission.yearName }}</span>
          <span>打印时间：{{ printAt }}</span>
        </div>
      </div>

      <!-- 数据缺失类提示：后端 tips 是「尚未导入招生数据」这类说明，要展示而不是当错误吞掉 -->
      <el-alert v-for="(tip, i) in visibleChartTips" :key="'tip-' + i" type="info" show-icon :closable="false" class="tip"
        :title="tip" />
      <el-alert v-if="hasUnstagedLinks" type="warning" show-icon :closable="false" class="tip"
        title="有环节尚未配置链段" description="请教务处到产业链环节维护里补充分段。" />

      <!-- ===== 映射图标题横幅（对齐甲方样例的橙色渐变横幅） ===== -->
      <div class="map-banner">
        {{ chart.majorName || majorName || '专业' }}：专业和产业映射图 · 能力自评表
      </div>

      <!-- ===== 图 1 · 产业图（一个环节一行） ===== -->
      <div class="map-block">
        <div class="map-block-title">图 1 · 产业图</div>
        <AtlasReadonlyTable
          v-if="sheetIndustryPresent"
          type="industry"
          :payload-json="sheetIndustry.payloadJson"
          empty-text="该册子尚未填写产业图"
        />
        <div v-else-if="industryRows.length" class="map-board industry-board" :class="{ 'with-literacy': showLiteracyCol }">
          <div class="map-row map-head-row">
            <div v-for="h in industryHeads" :key="h" class="map-cell head-cell">{{ h }}</div>
          </div>
          <div v-for="(row, idx) in industryRows" :key="industryKey(row, idx)" class="map-row">
            <div class="map-cell first-cell">
              <div class="chain-name">{{ row.chainName || (row.chainId != null ? '链 #' + row.chainId : '—') }}</div>
              <div class="link-name">{{ row.linkName || (row.linkId != null ? '环节 #' + row.linkId : '—') }}</div>
              <el-tag v-if="row.stageLevel" size="small" effect="plain" class="stage-tag" :type="chainStageTagType(row.stageLevel)">
                {{ stageLabel(row.stageLevel) }}
              </el-tag>
            </div>
            <div class="map-cell">
              <template v-if="row.enterprises?.length">
                <span v-for="t in row.enterprises" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.posts?.length">
                <span v-for="t in row.posts" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.tasks?.length">
                <span v-for="t in row.tasks" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.knowledgeModules?.length">
                <span v-for="t in row.knowledgeModules" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.skillModules?.length">
                <span v-for="t in row.skillModules" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div v-if="showLiteracyCol" class="map-cell">
              <template v-if="row.literacyModules?.length">
                <span v-for="t in row.literacyModules" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.courses?.length">
                <span v-for="t in row.courses" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
          </div>
        </div>
        <empty-state v-else text="该册子尚未挂接产业链" sub="产业图 / 岗位图来自本册子的填报内容（产业链挂接 + 岗位 + 课程映射）。" />
      </div>

      <!-- ===== 图 2 · 岗位图（一个链段一行） ===== -->
      <div class="map-block">
        <div class="map-block-title">图 2 · 岗位图</div>
        <AtlasReadonlyTable
          v-if="sheetPostPresent"
          type="post"
          :payload-json="sheetPost.payloadJson"
          empty-text="该册子尚未填写岗位图"
        />
        <div v-else-if="postStages.length" class="map-board post-board">
          <div class="map-row map-head-row">
            <div v-for="h in postHeads" :key="h" class="map-cell head-cell">{{ h }}</div>
          </div>
          <div v-for="(row, idx) in postStages" :key="postKey(row, idx)" class="map-row" :class="'row-stage-' + (row.stageLevel || 'none')">
            <div class="map-cell first-cell" :class="'stage-bg-' + (row.stageLevel || 'none')">
              <div class="stage-name">{{ row.stageLabel || '未配置分段' }}</div>
              <div v-if="row.linkNames?.length" class="link-name">{{ row.linkNames.join('、') }}</div>
              <div class="chain-name">{{ row.chainName || '—' }}</div>
            </div>
            <div class="map-cell">
              <template v-if="row.enterprises?.length">
                <span v-for="t in row.enterprises" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.posts?.length">
                <span v-for="t in row.posts" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.tasks?.length">
                <span v-for="t in row.tasks" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.skillModules?.length">
                <span v-for="t in row.skillModules" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
            <div class="map-cell">
              <template v-if="row.courses?.length">
                <span v-for="t in row.courses" :key="t" class="chip">{{ t }}</span>
              </template>
              <span v-else class="cell-empty">—</span>
            </div>
          </div>
        </div>
        <empty-state v-else text="该册子尚未填写岗位图" sub="岗位图按链段（上游 / 中游 / 下游）归位，需要在岗位图填报页给岗位挂接环节。" />
      </div>

      <!-- ===== 图 3 · 招生图（P07 指标趋势，挂专业） ===== -->
      <div class="map-block keep-page">
        <div class="map-block-title">图 3 · 招生图</div>
        <template v-if="enrollTrend.hasData">
          <trend-kpi :items="enrollKpis" compact />
            <div class="trend-board">
              <mju-chart :option="enrollOption" height="300px" />
            </div>
          </template>
          <empty-state v-else text="暂无招生指标数据" sub="该专业尚未导入招生数据，教务处在「导入管理」上传后本图自动出数。" />
      </div>

      <!-- ===== 图 4 · 就业图（P08 指标趋势 + 政策红线） ===== -->
      <div class="map-block keep-page">
        <div class="map-block-title">图 4 · 就业图</div>
        <template v-if="employTrend.hasData">
          <trend-kpi :items="employKpis" compact />
            <div class="trend-board">
              <mju-chart :option="employOption" height="300px" />
              <p v-if="redLineNote" class="red-note">{{ redLineNote }}</p>
            </div>
          </template>
          <empty-state v-else text="暂无就业指标数据" sub="该专业尚未导入就业数据，教务处在「导入管理」上传后本图自动出数。" />
      </div>

      <!-- ===== 表 1 · 能力表（一表：专业负责人五维自评） =====
           ★ 数据不在 ChartVo 里，本页用 abilitySelf 的两个读接口现拼（见文件头「能力表（一表）」段）。
           ★ 读不到（100 校领导 / 104 评审专家无 sztb:abilitySelf:list）时只降级本表，不影响上面四图。 -->
      <div class="map-block keep-page">
        <div class="map-block-title">表 1 · 能力表</div>


        <!-- 一维都没自评 → 走空态（与上面四图同一处理：没数据给引导，不甩一张全「未自评」的空表） -->
        <template v-if="ratedCount">
          <div class="dim-summary">
            <span>五维自评 <b>{{ ratedCount }}</b> / {{ dimRows.length }} 维已填</span>
            <span :class="confirmedCount === ratedCount && ratedCount ? 'is-ok' : 'is-mute'">
              诊断确认 <b>{{ confirmedCount }}</b> / {{ ratedCount }} 维
            </span>
            <span v-if="tippedCount" class="is-warn">低档软提醒 <b>{{ tippedCount }}</b> 维</span>
            <span v-if="scaleVersionText" class="is-mute">量表版本 {{ scaleVersionText }}</span>
          </div>

          <div class="dim-board">
            <table class="dim-table">
              <colgroup>
                <col style="width: 110px" />
                <col style="width: 128px" />
                <col style="width: 34%" />
                <col />
                <col style="width: 84px" />
              </colgroup>
              <thead>
                <tr>
                  <th>维度</th>
                  <th>自评档位</th>
                  <th>现状说明（自评依据）</th>
                  <th>系统差距诊断</th>
                  <th>诊断确认</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="d in dimRows" :key="d.code">
                  <td class="dim-name">
                    {{ d.label }}
                    <!-- 佐证小标：与企业图 / 岗位图条目后面的回形针同一套（有附件才出现，点开看清单） -->
                    <el-button
                      v-if="d.files.length"
                      link
                      class="dim-ev"
                      :title="`查看佐证附件（${d.files.length} 份）`"
                      @click="openEv(d)"
                    >
                      <el-icon><Paperclip /></el-icon>
                      <span class="ev-num">{{ d.files.length }}</span>
                    </el-button>
                  </td>
                  <td>
                    <template v-if="d.level">
                      <div class="lv-num">{{ d.level }}<span class="lv-max">/5</span></div>
                      <div class="lv-dots">
                        <i v-for="n in LEVELS" :key="n" :class="['lv-dot', { on: n <= d.level }]" />
                      </div>
                      <div v-if="d.levelLabel" class="lv-label">{{ d.levelLabel }}</div>
                    </template>
                    <span v-else class="cell-empty">未自评</span>
                  </td>
                  <td>
                    <template v-if="d.desc">{{ d.desc }}</template>
                    <span v-else class="cell-empty">—</span>
                  </td>
                  <td>
                    <template v-if="d.tip">{{ d.tip }}</template>
                    <span v-else class="cell-empty">—</span>
                    <el-tag v-if="d.tipped" size="small" type="warning" effect="plain" class="tip-flag">低档提醒</el-tag>
                  </td>
                  <td>
                    <el-tag v-if="d.confirmed" size="small" type="success" effect="plain">已确认</el-tag>
                    <span v-else-if="d.level" class="cell-empty">未确认</span>
                    <span v-else class="cell-empty">—</span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- <p v-if="abilityTipNote" class="red-note">{{ abilityTipNote }}</p> -->
        </template>

        <empty-state v-else-if="!abilityError && !loading"
          text="该册子尚未填写能力自评"
          sub="能力表（一表）由专业负责人在「能力表」页按五维（师资队伍 / 课程体系 / 实训条件 / 企业合作 / 办学成本）锚点档位自评后生成。" />
      </div>
    </div>

    <!-- 能力表佐证清单：只读查看 + 预览 + 下载（附件本身由专业负责人在「能力表」页上传） -->
    <el-dialog v-model="evOpen" :title="`能力表佐证 · ${evDim.label || ''}`" width="560px" append-to-body>
      <div v-if="evFiles.length" class="ev-list">
        <div
          v-for="f in evFiles"
          :key="f.fileId"
          class="ev-row"
          role="button"
          tabindex="0"
          :title="'点击预览：' + (f.fileName || '附件')"
          @click="openAttachPreview(f)"
          @keyup.enter="openAttachPreview(f)"
        >
          <el-icon class="ev-doc"><Document /></el-icon>
          <span class="ev-name" :title="f.fileName">{{ f.fileName || `附件 #${f.fileId}` }}</span>
          <el-button link type="primary" @click.stop="openAttachPreview(f)">预览</el-button>
          <el-button link type="primary" @click.stop="downloadEv(f)">下载</el-button>
        </div>
      </div>
      <p v-else class="ev-empty">该维度暂无佐证附件</p>
      <template #footer>
        <el-button @click="evOpen = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 通用附件预览（与评分页 / 企业佐证弹窗同一套：图片、PDF、Excel、Word 都能看） -->
    <AttachPreview v-model="attachPreviewOpen" :file="attachPreviewFile" />
  </div>
</template>

<script setup name="MajorCharts">
import { computed, getCurrentInstance, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Document, Download, Paperclip, Printer } from '@element-plus/icons-vue'
import { ElLoading } from 'element-plus'
import { saveAs } from 'file-saver'
import { exportPaperPdf } from '@/utils/exportPaperPdf'
import EmptyState from '@/components/Mju/EmptyState.vue'
import MjuChart from '@/components/Mju/MjuChart.vue'
import TrendKpi from '@/components/Mju/TrendKpi.vue'
import useYearStore from '@/store/modules/year'
import { useSztbDict, chainStageTagType } from '@/utils/sztbDict'
import { resolveMyMajorId } from '@/utils/myMajor'
import { listSubmission, getSubmissionChart } from '@/api/sztb/fill/submission'
import { viewChartSheet } from '@/api/sztb/fill/chartSheet'
import AtlasReadonlyTable from '@/views/major/atlas/AtlasReadonlyTable.vue'
import AttachPreview from '@/components/Mju/AttachPreview.vue'
import { getAbilityDiagnosis, listAbilitySelfBySubmission } from '@/api/sztb/fill/abilitySelf'
import { downloadBizFile, getBizFile, listBizFile } from '@/api/sztb/support/bizFile'
import { buildTrendLineOption, formatIndicatorValue, trendFromVoList } from '@/utils/mjuTrend'

/** 能力表佐证的 biz_type（与能力表填报页 capability.vue 同一口径；biz_id = 本维自评行 id） */
const ABILITY_EVI_BIZ_TYPE = 'ability_evidence'

/** 档位取值域 1~5（固定值域，不是字典） */
const LEVELS = [1, 2, 3, 4, 5]
/** 五维标准顺序（字典里若还有别的维度排在后面）——与能力表填报页 capability.vue 同一套 */
const DIM_ORDER = ['faculty', 'course', 'training', 'enterprise', 'cost']
/** 字典缺失时的维度名兜底：**label 一律跟 `sys_dict_data(eval_ability_dim)`**，这里只是字典未到位时的降级 */
const DIM_LABEL_FALLBACK = {
  faculty: '师资队伍',
  course: '课程体系',
  training: '实训条件',
  enterprise: '企业合作',
  cost: '办学成本'
}

const route = useRoute()
const yearStore = useYearStore()

/** 打印抬头里的「打印时间」（每次点打印/导出时刷新，不用页面加载时间） */
const printAt = ref('')

/** PDF 导出中：按钮转圈 + 防重复点击（生成一次要截图 5 个模块，重复点会串） */
const pdfExporting = ref(false)

/** 本地时间 YYYY-MM-DD HH:mm（打印抬头用，够读就行，不引 dayjs） */
function nowText() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

/** 本页字典：册子状态下拉/状态行用（label 跟 sys_dict_data，不硬编码）+ 一表的五维维度名 */
const dicts = useSztbDict('eval_submission_status', 'eval_ability_dim')

const routeMajorId = computed(() => route.params.majorId || '')
const majorId = ref('')
const majorName = ref('')
const loading = ref(false)
const loadError = ref('')
const submissions = ref([])
const submissionId = ref(null)
const chart = ref(null)
/** 2026-11-01 表格填报：chartSheets.industry / chartSheets.post（present=true 时优先渲染） */
const chartSheets = ref(null)
const printArea = ref(null)
/** 列表里有册子、但都不属于顶部选中的学年 → 空态提示切学年（不再退回全量，见 pickSubmission） */
const yearEmpty = ref(false)

/* 表 1 · 能力表（一表）—— 与四图**不是同一条权限**，单独持有，失败只降级本表 */
/** 五维自评原始行 (AbilitySelfVo[]) */
const abilitySelf = ref([])
/** 系统差距诊断 (AbilityDiagnosisVo[])：给档位标签 levelLabel、描述与诊断文案 */
const abilityDiag = ref([])
/** 读取失败的原因（**点名接口**，不静默吞成空表） */
const abilityError = ref('')
/**
 * 能力表佐证附件：`dimCode → [{ fileId, fileName }]`（一维多份）
 *
 * ★ 单独取：`AbilitySelfVo` 只带 `evidenceFileIds`（纯 id，没有文件名、没有大小），
 *   要显示「哪份、几个字」必须落到 `biz_file`，所以按 `bizType=ability_evidence`
 *   + `bizId=本维自评行 id` 查一次台账（5 维 ⇒ 5 次，量级固定）。
 */
const abilityFiles = ref({})
/** 佐证清单弹窗 */
const evOpen = ref(false)
const evDim = ref({})
const evFiles = computed(() => evDim.value.files || [])
/** 通用附件预览弹窗（能力表佐证清单里点条目打开） */
const attachPreviewOpen = ref(false)
const attachPreviewFile = ref(null)
const { proxy } = getCurrentInstance()

const pickedSubmission = computed(() =>
  submissions.value.find((s) => String(s.submissionId) === String(submissionId.value)) || null
)
const noSubmission = computed(() => !!majorId.value && submissions.value.length === 0)

/* ---------------- 派生：产业图 / 岗位图 ---------------- */

const industryRows = computed(() => chart.value?.industry || [])
const postStages = computed(() => chart.value?.post || [])
const chartTips = computed(() => chart.value?.tips || [])

/** 表格填报数据：present=true 时用新表替换老的四图渲染块 */
const sheetIndustry = computed(() => chartSheets.value?.industry || {})
const sheetPost = computed(() => chartSheets.value?.post || {})
/** A 线 ChartSheetVo 没有 present 字段：未填过时 payloadJson 为空、version=0 */
const sheetIndustryPresent = computed(() => !!sheetIndustry.value.payloadJson && Number(sheetIndustry.value.version || 0) > 0)
const sheetPostPresent = computed(() => !!sheetPost.value.payloadJson && Number(sheetPost.value.version || 0) > 0)
const sheetIndustryRowCount = computed(() => sheetIndustry.value.rowCount || 0)
const sheetPostRowCount = computed(() => sheetPost.value.rowCount || 0)

/** 新表格已接管产业图/岗位图时，老四图接口的“尚未挂接产业链/无内容”提示不再适用 */
const visibleChartTips = computed(() => {
  if (!sheetIndustryPresent.value && !sheetPostPresent.value) return chartTips.value
  return chartTips.value.filter((t) => !/产业链|产业图|岗位图/.test(t))
})
/** 后端 ChartServiceImpl 目前从未 setHasUnstagedLinks（恒 false，后端缺口、不能动）——
 *  前端按 ChartStageVo 语义本地等价推导：有链段行 stageLevel 为空即「未配置分段」 */
const hasUnstagedLinks = computed(
  () => !sheetPostPresent.value && (!!chart.value?.hasUnstagedLinks || postStages.value.some((r) => !r.stageLevel))
)

/** 素养列：样例图没有这一列，但后端单独给 —— 任一环节有素养数据就追加，不悄悄并进技能 */
const showLiteracyCol = computed(() => industryRows.value.some((r) => r.literacyModules?.length))

const INDUSTRY_HEADS = ['产业链', '典型企业', '核心岗位', '典型工作任务', '知识模块', '技能模块', '核心课程']
const POST_HEADS = ['产业链（链段）', '典型企业', '岗位链', '典型项目', '技术能力链', '课程链']
const industryHeads = computed(() =>
  showLiteracyCol.value ? [...INDUSTRY_HEADS.slice(0, 6), '素养模块', ...INDUSTRY_HEADS.slice(6)] : INDUSTRY_HEADS
)
const postHeads = POST_HEADS

/* ---------------- 派生：表 1 · 能力表（一表） ---------------- */

/** 五维顺序与维度名：**label 跟字典 `eval_ability_dim`**，字典未到位时退回本地兜底（保证页面可用） */
const dims = computed(() => {
  const dict = dicts.eval_ability_dim?.value || []
  const list = dict.length
    ? dict.map((d) => ({ code: d.value, label: d.label || DIM_LABEL_FALLBACK[d.value] || d.value }))
    : DIM_ORDER.map((k) => ({ code: k, label: DIM_LABEL_FALLBACK[k] }))
  return list.slice().sort((a, b) => {
    const ia = DIM_ORDER.indexOf(a.code)
    const ib = DIM_ORDER.indexOf(b.code)
    return (ia === -1 ? 99 : ia) - (ib === -1 ? 99 : ib)
  })
})

const selfByDim = computed(() => {
  const map = {}
  ;(abilitySelf.value || []).forEach((a) => {
    if (a.dimCode) map[a.dimCode] = a
  })
  return map
})
const diagByDim = computed(() => {
  const map = {}
  ;(abilityDiag.value || []).forEach((d) => {
    if (d.dimCode) map[d.dimCode] = d
  })
  return map
})

/**
 * 一表的行 —— **恒 5 行**（五维按标准顺序列出），未自评的维度按「未自评」渲染。
 *
 * ★ 不按 0 档渲染：0 不是合法档位；服务端对未自评的维度**不会凭空造行**
 *   （`abilitySelf/bySubmission` 返回条数可能少于 5），所以「有行没档位」只能来自
 *   字典/维度列表比自评数据早到，此时如实显示「未自评」而不是猜一个 0。
 * ★ 档位标签（levelLabel）取自 `diagnosis`，不是自己拼的文案（BR-DICT-05 量表版本化，
 *   标签内容随版本变，前端不固化）。
 */
const dimRows = computed(() =>
  dims.value.map((d) => {
    const s = selfByDim.value[d.code] || {}
    const g = diagByDim.value[d.code] || {}
    return {
      code: d.code,
      label: d.label,
      level: Number(s.anchorLevel) || 0,
      levelLabel: g.levelLabel || '',
      desc: s.descText || '',
      tip: s.sysTipText || g.tipText || '',
      confirmed: s.confirmFlag === '1',
      tipped: s.sysTipFlag === '1',
      /** 本维佐证附件（没有就是空数组：模板里据此决定要不要出小标） */
      files: abilityFiles.value[d.code] || []
    }
  })
)

const ratedCount = computed(() => dimRows.value.filter((d) => d.level > 0).length)
const confirmedCount = computed(() => dimRows.value.filter((d) => d.level > 0 && d.confirmed).length)
const tippedCount = computed(() => dimRows.value.filter((d) => d.tipped).length)
/** 量表版本：取服务端自评行带回来的版本号（多版并存时如实并列，不臆造一个） */
const scaleVersionText = computed(() => [
  ...new Set((abilitySelf.value || []).map((a) => a.scaleVersion).filter(Boolean))
].join(' / '))
/** 低档软提醒说明：**只提醒不拦截**（与后端参数 `ability.tipBelowStar` 同口径） */
const abilityTipNote = computed(() =>
  tippedCount.value
    ? `有 ${tippedCount.value} 维档位低于服务端软提醒线（参数 ability.tipBelowStar）—— 只提醒不拦截，档位是否调整由专业负责人判断。`
    : ''
)

const hasAnyContent = computed(
  () =>
    !!(sheetIndustryPresent.value || sheetPostPresent.value || industryRows.value.length || postStages.value.length
      || enrollTrend.value.hasData || employTrend.value.hasData) ||
    ratedCount.value > 0
)

/** 产业图折叠项 key：同一环节可能来自不同链，链 + 环节一起才唯一 */
function industryKey(row, idx) {
  if (row.linkId != null) return `${row.chainId ?? 0}-${row.linkId}`
  return `row-${idx}`
}
function postKey(row, idx) {
  return `${row.chainId ?? 0}-${row.stageLevel ?? 'none'}-${idx}`
}

/** 链段显示名（产业图行上的小标签；岗位图行后端直接给 stageLabel） */
const STAGE_LABEL = { up: '上游', mid: '中游', down: '下游' }
function stageLabel(code) {
  if (!code) return '未配置分段'
  return STAGE_LABEL[code] || code
}
/** 链段标签色统一取 `utils/sztbDict#chainStageTagType`（上游绿 / 中游蓝 / 下游橙 / 未配置灰），
 *  不再在本页另存一份映射——专家评分页曾抄成反色，就是第二处真相惹的祸 */

/* ---------------- 图 3 / 图 4：趋势（ImpTrendVo[] → 图表口径） ---------------- */

const enrollTrend = computed(() => trendFromVoList(chart.value?.enroll, 'P07'))
const employTrend = computed(() => trendFromVoList(chart.value?.employ, 'P08'))

const enrollOption = computed(() => buildTrendLineOption(enrollTrend.value))
/** 就业图叠政策红线：阈值取 refParamValue（参数表下发），一个都不硬编码 */
const employOption = computed(() => withRedLines(buildTrendLineOption(employTrend.value), employTrend.value))

const enrollKpis = computed(() => kpiOf(enrollTrend.value))
const employKpis = computed(() => kpiOf(employTrend.value))

/** 政策红线说明行：把红线指标与阈值点名（取不到阈值时不臆造） */
const redLineNote = computed(() => {
  const lines = (employTrend.value.series || [])
    .filter((s) => s.refParamValue != null && s.refParamValue !== '' && Number.isFinite(Number(s.refParamValue)))
    .map((s) => `${s.name} 红线 ${Number(s.refParamValue)}${s.unit || ''}`)
  return lines.length ? `政策红线：${lines.join('；')}。虚线为警戒阈值，低于红线的年份请在指标口径里核对。` : ''
})

function withRedLines(option, trend) {
  if (!option || !Array.isArray(option.series)) return option
  ;(trend?.series || []).forEach((s) => {
    // ★ refParamValue 可能是 null / ''（后端对无红线指标给空串）——
    //   Number('') === 0 且 isFinite，不挡住就会给每个无红线指标画一条 y=0 的假红线
    if (s.refParamValue == null || s.refParamValue === '') return
    const v = Number(s.refParamValue)
    if (!Number.isFinite(v)) return
    const target = option.series.find((o) => o.name === s.name)
    if (!target) return // 该指标没有有效数据点时 buildTrendLineOption 已剔除，红线也不画
    target.markLine = {
      silent: true,
      symbol: 'none',
      data: [
        {
          yAxis: v,
          name: `${s.name}红线`,
          lineStyle: { color: '#f56c6c', type: 'dashed', width: 1.5 },
          label: { formatter: `红线 ${v}${s.unit || ''}`, position: 'insideEndTop', fontSize: 10, color: '#f56c6c' }
        }
      ]
    }
  })
  return option
}

/** 趋势 → KPI 卡（最新一年值 + 年份 + 口径悬浮） */
function kpiOf(trend) {
  return (trend?.series || [])
    .filter((s) => s.latest)
    .map((s) => ({
      code: s.code,
      name: s.name,
      valueText: formatIndicatorValue(s.latest.value, s.unit),
      subText: `${s.latest.year} 年`
    }))
}

/* ---------------- 取数 ---------------- */

function submissionOptionLabel(s) {
  // list 行与 myBatches 行的状态字段名不同（status / submissionStatus），两者都试
  const label = dictLabelOf('eval_submission_status', s.submissionStatus || s.status)
  return `${s.batchName || '批次 #' + s.batchId}${label ? ' · ' + label : ''}`
}

function dictLabelOf(type, value) {
  if (value == null || value === '') return ''
  const hit = (dicts[type]?.value || []).find((d) => String(d.value) === String(value))
  return hit?.label || String(value)
}

/**
 * 多册子时选哪份：先按顶部学年收窄，再取该学年内批次号最大的一份（与四图子页同规则）
 *
 * 兜底：`selectedYearId == null`（如角色无学年权限而降级）时不按学年收窄，取批次号最大的一份。
 *
 * ★ 2026-10-09 删掉旧兜底「本学年一份都没有 → 退回全量」：那正是把人带到**别的学年**的
 *   那条路 —— 顶部学年停在 2025-2026 时，全量里批次号最大的一份落在该学年的**被驳回**老批次
 *   907 上，页面上就冒出别批次的产业链数据。现在本学年没有册子即返回 null，
 *   由调用方显示空态并提示切学年。
 * ⚠ 学年比较一律 `String()` 化：接口把 `yearId` 回成字符串时严格比较会**静默失配**
 *   （每行都匹不上，看着像「本学年没册子」）。
 */
function pickSubmission(rows) {
  const sorted = rows.slice().sort((a, b) => Number(b.batchId || 0) - Number(a.batchId || 0))
  const yid = yearStore.selectedYearId
  if (yid == null) return sorted[0] || null
  return sorted.find((s) => String(s.yearId) === String(yid)) || null
}

async function init() {
  loading.value = true
  loadError.value = ''
  submissions.value = []
  submissionId.value = null
  chart.value = null
  abilitySelf.value = []
  abilityDiag.value = []
  abilityFiles.value = {}
  abilityError.value = ''
  try {
    // 解析专业：路由带参优先；无参（legacy /profile/charts）由专业负责人认领本专业
    let mid = routeMajorId.value
    if (!mid) mid = await resolveMyMajorId()
    majorId.value = mid || ''
    if (!mid) {
      loading.value = false
      return
    }
    // 学年切换器就位后再筛册子（取不到就降级为不过滤，pickSubmission 有兜底）
    try {
      await yearStore.ensureLoaded()
    } catch (e) {
      /* 学年接口无权限等：selectedYearId 为 null，不过滤 */
    }
    const res = await listSubmission({ majorId: mid, pageNum: 1, pageSize: 50 })
    const rows = res.rows || []
    submissions.value = rows
    yearEmpty.value = false
    if (!rows.length) {
      loading.value = false
      return
    }
    // 取一份的优先级：地址带的批次上下文 → 服务端标的 current → 本学年内批次号最大
    const qid = Number(route.query.submissionId)
    const picked =
      (qid && rows.find((r) => String(r.submissionId) === String(qid))) ||
      rows.find((r) => r.current) ||
      pickSubmission(rows)
    if (!picked) {
      // 列表有行、但本学年一份都没有 → 空态提示切学年（不再退回全量，见 pickSubmission 注释）
      yearEmpty.value = true
      loading.value = false
      return
    }
    submissionId.value = picked.submissionId
    await loadChart(picked.submissionId)
  } catch (e) {
    loadError.value = e?.message || '四图数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function loadChart(id) {
  if (!id) return
  loadError.value = ''
  try {
    const res = await getSubmissionChart(id, null, true)
    if (res.code !== 200) {
      chart.value = null
      loadError.value = res.msg || '四图渲染失败'
      return
    }
    chart.value = res.data
    if (res.data?.majorName) majorName.value = res.data.majorName
  } catch (e) {
    chart.value = null
    loadError.value = e?.message || '四图渲染失败（接口不可用或无权限 sztb:submission:query）'
  } finally {
    // 一表独立取数：与四图**不是同一条权限**，不该互相拖死，所以四图失败也照常去取
    // 表格填报（chartSheets）与能力表同理，单边失败只降级对应区块
    await Promise.allSettled([loadAbility(id), loadChartSheets(id)])
  }
}

/**
 * 取表格填报的两张表（产业图 / 岗位图）
 *
 * <p>2026-11-01 起新填报模式把整表存在 fill_chart_sheet，四图接口仍只读老表；
 * 这里并行取两张表，present=true 时页面优先渲染它们，老册子自然回落到四图。
 * 失败不抛给页面：静默降级，四图块照常显示（老数据/空态）。
 *
 * @param {number} id 册子ID
 */
async function loadChartSheets(id) {
  chartSheets.value = null
  const [industry, post] = await Promise.allSettled([
    viewChartSheet(id, 'industry', true),
    viewChartSheet(id, 'post', true)
  ])
  const pick = (r) => (r.status === 'fulfilled' && r.value?.code === 200 ? r.value.data : null)
  chartSheets.value = { industry: pick(industry), post: pick(post) }
}

/**
 * 取「表 1 · 能力表（一表）」数据：五维自评行 + 系统差距诊断
 *
 * ★ 用 `Promise.allSettled` 而**不是** `.catch(() => ({ data: [] }))`：必须区分
 *   「该册子没填自评」（正常空态）与「本账号读不到」（403，要点名接口给可执行说明）。
 * ★ 两个接口同权限 `sztb:abilitySelf:list`（102 学院管理员 / 103 专业负责人 / 107 教务处有；
 *   100 校领导 / 104 评审专家没有）—— 他们能看四图却读不到一表，这里降级成一句说明。
 * ★ 单边失败（如只有 diagnosis 403）不整块置空，如实标为「部分不完整」，避免把有数据的档位也藏起来。
 */
async function loadAbility(id) {
  abilitySelf.value = []
  abilityDiag.value = []
  abilityFiles.value = {}
  abilityError.value = ''
  const [a, b] = await Promise.allSettled([listAbilitySelfBySubmission(id), getAbilityDiagnosis(id)])
  const failed = []
  if (a.status === 'fulfilled') abilitySelf.value = a.value?.data || []
  else failed.push('abilitySelf/bySubmission')
  if (b.status === 'fulfilled') abilityDiag.value = b.value?.data || []
  else failed.push('abilitySelf/diagnosis')
  if (failed.length === 2) {
    abilityError.value = `能力表（一表）读取失败：${failed.join('、')} 均不可用（接口需要权限 sztb:abilitySelf:list）`
  } else if (failed.length === 1) {
    abilityError.value = `能力表（一表）部分数据读取失败：${failed[0]} 不可用，档位或诊断可能不完整`
  }
  // 佐证清单跟着自评行走：没有自评行就没有行 id，也就无从查附件
  await loadAbilityEvidence()
}

/**
 * 取每维的佐证附件清单（只读展示 + 下载用）
 *
 * 取数顺序（与能力表填报页 capability.vue 同一口径，改了要两边一起改）：
 *   ① `biz_file` 台账：`bizType=ability_evidence` + `bizId=本维自评行 id`
 *      （2026-10-25 起 biz_id 记的是行 id，不再是册子 id）
 *   ② `evidenceFileIds` 里登记了、台账却没返回的（口径漂移的兜底）→ 按 fileId 单独补名
 *   ③ 老册子的 `evidenceFileId` 单值（一份的兼容字段）
 *
 * ★ 单维失败只丢该维（不出小标），不整块报错 —— 评审时看到其它维度的佐证
 *   比整张表报错有用。5 个请求并发，量级固定。
 */
async function loadAbilityEvidence() {
  const rows = (abilitySelf.value || []).filter((r) => r && r.id && r.dimCode)
  if (!rows.length) {
    abilityFiles.value = {}
    return
  }
  const next = {}
  await Promise.all(
    rows.map(async (r) => {
      let list = []
      try {
        const res = await listBizFile({ bizType: ABILITY_EVI_BIZ_TYPE, bizId: r.id, pageNum: 1, pageSize: 100 })
        list = (res.data?.rows || []).map((f) => ({
          fileId: f.fileId,
          fileName: f.fileName || '',
          // 预览要按真实类型选渲染方式，扩展名/大小一并带上（缺了只能从文件名猜）
          fileExt: f.fileExt || '',
          fileSize: f.fileSize
        }))
      } catch (e) {
        list = []
      }
      if (!list.length && r.evidenceFileId) {
        list = [{ fileId: r.evidenceFileId, fileName: '', fileExt: '', fileSize: null }]
      }
      const missing = (r.evidenceFileIds || []).filter(
        (id) => !list.some((f) => String(f.fileId) === String(id))
      )
      for (const id of missing) {
        try {
          const meta = await getBizFile(id)
          if (meta?.data) list.push({
            fileId: id,
            fileName: meta.data.fileName || '',
            fileExt: meta.data.fileExt || '',
            fileSize: meta.data.fileSize
          })
        } catch (e) {
          /* 单份取不到就跳过，不打断其它附件 */
        }
      }
      next[r.dimCode] = list
    })
  )
  abilityFiles.value = next
}

/** 打开某维的佐证清单（列表为空时也给个明确说明，不弹一张空表） */
function openEv(d) {
  evDim.value = d || {}
  evOpen.value = true
}

/** 点清单里的条目 → 通用预览弹窗（图片 / PDF / Excel / Word） */
function openAttachPreview(f) {
  if (!f?.fileId) return
  attachPreviewFile.value = f
  attachPreviewOpen.value = true
}

/** 下载单份佐证：文件名以详情接口为准（下载流里拿不到响应头文件名） */
async function downloadEv(f) {
  if (!f?.fileId) return
  try {
    const meta = await getBizFile(f.fileId).catch(() => null)
    const blob = await downloadBizFile(f.fileId)
    saveAs(blob, meta?.data?.fileName || f.fileName || `能力表佐证_${f.fileId}`)
  } catch (e) {
    proxy.$modal.msgError('附件下载失败')
  }
}

/**
 * 导出 PDF 的默认文件名：专业 + 学年（如「计算机科学与技术-2026-2027学年-四图一表」）
 *
 * ★ 浏览器「另存为 PDF」的默认文件名取的就是 `document.title`，所以不用改下载逻辑，
 *   打印前把标题临时换掉即可（见 printOut）。
 * ★ 学年优先用册子上后端下发的 `yearName`（如「2026-2027 学年」）；没有则用学年 store
 *   按 `yearId` 查，再不行留空 —— 缺专业或学年时降级成剩下的部分，不会拼出空文件名。
 * ★ 去掉文件名非法字符 `\ / : * ? " < > |` 与所有空白：「2026-2027 学年」→「2026-2027学年」。
 */
function printFileName() {
  const sub = pickedSubmission.value
  const major = chart.value?.majorName || majorName.value || ''
  const year = sub?.yearName || (sub?.yearId != null ? yearStore.nameOf(sub.yearId) : '') || ''
  return [major, year, '四图一表']
    .filter(Boolean)
    .join('-')
    .replace(/[\\/:*?"<>|\s]+/g, '')
    .replace(/-{2,}/g, '-')
}

/**
 * 打印（浏览器原生，走纸）
 *
 * 走浏览器原生打印（`window.print()`），用户在打印对话框里选打印机或「另存为 PDF」。
 * ★ 打印期间给 body 加 `mju-print-mode`：非 scoped 的打印样式靠这个类精确隐藏
 *   侧边栏 / 导航 / 标签页（这些框架元素不在本组件作用域内，scoped 选择器命中不了）。
 * ★ 打印前把 `document.title` 换成「专业-学年-四图一表」，用户另存时文件名不用手输；
 *   关闭预览后连同打印类一起还原（`window.print()` 在 Chrome/Edge/Firefox 是阻塞的，
 *   还原时浏览器早已把标题取作默认文件名，不会被改回去）。
 * ★ 打印前刷新抬头时间；结束后用 `afterprint` 摘掉类，并留 3 秒兜底
 *   （少数浏览器不派发 afterprint，不兜底会让页面一直带着打印类）。
 */
function printOut() {
  printAt.value = nowText()
  const prevTitle = document.title
  document.title = printFileName()
  document.body.classList.add('mju-print-mode')
  const cleanup = () => {
    document.body.classList.remove('mju-print-mode')
    document.title = prevTitle
    window.removeEventListener('afterprint', cleanup)
  }
  window.addEventListener('afterprint', cleanup)
  setTimeout(cleanup, 3000)
  window.print()
}

/**
 * 导出 PDF（2026-11-09 起改用 html2canvas + jsPDF，不再依赖打印对话框）
 *
 * 甲方反馈「找不到另存为」：原生打印要自己把目标改成「另存为 PDF」、再选目录，
 * 现在点一下直接落文件，文件名仍是「专业-学年-四图一表」。
 *
 * ★ 截图前给 body 加 `mju-pdf-mode`：把页面切成纸张版式、宽度锁到纸宽 1062px，
 *   否则截的是屏幕版式（提示条、更大的字号、1400px 宽再被缩到七成）。
 * ★ 加类之后要等一帧以上：ECharts 靠 ResizeObserver 监听容器宽度，重排有延迟，
 *   立刻截图会拍到旧尺寸的画布（图 3/图 4 右侧被裁）。
 * ★ 无论成功失败都要摘类，否则页面停在「无侧边栏」的纸面样式上。
 */
async function exportPdf() {
  if (pdfExporting.value || !printArea.value) return
  pdfExporting.value = true
  printAt.value = nowText()
  const loading = ElLoading.service({
    lock: true,
    text: '正在生成 PDF…',
    background: 'rgba(255, 255, 255, 0.85)'
  })
  document.body.classList.add('mju-pdf-mode')
  try {
    // 等纸张版式生效 + ECharts 按 1062px 重排（两帧 + 一点余量）
    await new Promise((r) => setTimeout(r, 450))
    const { pages, size } = await exportPaperPdf({
      root: printArea.value,
      fileName: printFileName(),
      onProgress: (done, total, title) =>
        loading.setText(`正在生成 PDF（${done}/${total}）：${title}`)
    })
    loading.close()
    proxy.$modal.msgSuccess(`已导出 ${pages} 页 PDF（${(size / 1024 / 1024).toFixed(1)} MB）`)
  } catch (e) {
    loading.close()
    console.error('[exportPdf]', e)
    proxy.$modal.msgError(e?.message || '导出失败，请重试')
  } finally {
    document.body.classList.remove('mju-pdf-mode')
    pdfExporting.value = false
  }
}

watch(
  () => [routeMajorId.value, route.fullPath],
  () => init(),
  { immediate: true }
)
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 12px;
}

.head-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;
}

.tip {
  margin-bottom: 14px;
}

/* ===== 映射图版式（对齐甲方样例：橙色渐变横幅 + 列式看板） ===== */

/* 打印抬头：屏幕上完全隐藏、不占位（只有 @media print 里才 display:block） */
.print-header {
  display: none;
}

.print-title {
  font-size: 16px;
  font-weight: 700;
  color: #1f2d3d;
}

.print-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-top: 4px;
  font-size: 11px;
  color: #555;
}

.map-banner {
  margin: 4px 0 16px;
  padding: 12px 20px;
  border-radius: 8px;
  background:linear-gradient(135deg, #0a57f0 0%, #347af0 100%);
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 1px;
  text-align: center;
}

.map-block {
  margin-bottom: 22px;
}

.map-block-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--mju-text, #1f2d3d);
  margin-bottom: 10px;

  .map-block-sub {
    margin-left: 10px;
    font-size: 12px;
    font-weight: 400;
    color: var(--mju-text-muted, #909399);
  }
}

.map-board {
  border: none;
  border-radius: 10px;
  overflow-x: auto;
  background: var(--el-bg-color, #fff);
  box-shadow: 0 6px 18px rgba(16, 68, 145, 0.12);
  -webkit-print-color-adjust: exact;
  print-color-adjust: exact;
}

.trend-board {
  padding: 14px 16px;
  border: 1px solid var(--el-border-color-light, #e4e7ed);
  border-radius: 8px;
  background: var(--el-bg-color, #fff);
}

.map-row {
  display: grid;
  align-items: stretch;
  min-width: 980px;

  & + .map-row {
    border-top: 2px solid #fff;
  }
}

/* 列数与表头一致：`INDUSTRY_HEADS` 是 1 + 6（产业链 + 6 个数据列），
   `with-literacy` 时 1 + 7。原来这里写成 repeat(7) / repeat(8)，
   比实际单元格多一条轨道 —— 右侧空出 ~130px、每列被压窄，导出 PDF 时尤其显眼。 */
.industry-board .map-row {
  grid-template-columns: 150px repeat(6, 1fr);
}

/* 素养列动态出现时：第一列 + 7 数据列 */
.industry-board.with-literacy .map-row {
  grid-template-columns: 150px repeat(7, 1fr);
}

.post-board .map-row {
  grid-template-columns: 170px repeat(5, 1fr);
}

.map-head-row {
  background: #2f7fc1;

  .head-cell {
    font-weight: 700;
    color: #fff;
    font-size: 13px;
    padding: 9px 10px;
    border-right: 2px solid #fff;

    &:last-child {
      border-right: none;
    }
  }
}

.map-cell {
  padding: 10px;
  font-size: 12px;
  line-height: 1.6;
  border-right: 2px solid #fff;
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  align-content: flex-start;

  &:last-child {
    border-right: none;
  }
}

/* ===== 彩色列（对齐甲方样例：图 1 七色、图 2 前两列跟链段） ===== */
.industry-board .map-row:not(.map-head-row) {
  .map-cell:nth-child(1) {
    background: #17a7d5;

    .chain-name,
    .link-name {
      color: #fff;
    }
  }

  .map-cell:nth-child(2) {
    background: #f8d671;
  }

  .map-cell:nth-child(3) {
    background: #fbf6d6;
  }

  .map-cell:nth-child(4) {
    background: #bbdef2;
  }

  .map-cell:nth-child(5) {
    background: #7dc5e9;
  }

  .map-cell:nth-child(6) {
    background: #83c3ea;
  }

  .map-cell:nth-child(7) {
    background: #acd58e;
  }

  .map-cell:nth-child(8) {
    background: #cfe3b5;
  }
}

/* 有「素养模块」列时列序后移：第 7 列是素养（浅绿）、第 8 列才是核心课程（深一档的绿）。
   不写这段就会把核心课程染成素养的浅绿，两列看起来一样。 */
.industry-board.with-literacy .map-row:not(.map-head-row) {
  .map-cell:nth-child(7) {
    background: #cfe3b5;
  }

  .map-cell:nth-child(8) {
    background: #acd58e;
  }
}

.post-board .map-row {
  &.row-stage-up {
    --stage-bg: #bedcae;
    --stage-soft: #e2f0da;
  }

  &.row-stage-mid {
    --stage-bg: #b7d9ea;
    --stage-soft: #e2eef6;
  }

  &.row-stage-down {
    --stage-bg: #f7c95c;
    --stage-soft: #fbe8bd;
  }

  &.row-stage-none {
    --stage-bg: #e4e7ed;
    --stage-soft: #f4f4f5;
  }

  &:not(.map-head-row) {
    .map-cell:nth-child(1) {
      background: var(--stage-bg, #e4e7ed);
    }

    .map-cell:nth-child(2) {
      background: var(--stage-soft, #f4f4f5);
    }

    .map-cell:nth-child(3) {
      background: #fbf9e7;
    }

    .map-cell:nth-child(4) {
      background: #deeef5;
    }

    .map-cell:nth-child(5) {
      background: #cff2fd;
    }

    .map-cell:nth-child(6) {
      background: #aed7ed;
    }
  }
}

.first-cell {
  flex-direction: column;
  gap: 2px;
  justify-content: center;

  .chain-name {
    font-size: 11px;
    color: #33475b;
    text-align: center;
  }

  .link-name {
    font-weight: 700;
    font-size: 13px;
    color: #22303f;
    text-align: center;
  }

  .stage-tag {
    margin-top: 2px;
    align-self: center;
  }
}

/* 岗位图第一列的文字：色块上直接写，不再用深色标签色 */
.stage-bg-up .stage-name,
.stage-bg-mid .stage-name,
.stage-bg-down .stage-name,
.stage-bg-none .stage-name {
  color: #22303f;
  text-align: center;
}

/* 岗位图第一列按链段着色（对齐甲方样例：上游绿 / 中游蓝 / 下游橙 / 未配置灰） */
.stage-bg-up {
  background: #e8f7ec;

  .stage-name {
    color: #3e9e5c;
  }
}

.stage-bg-mid {
  background: #e8f1fc;

  .stage-name {
    color: #2f6fd6;
  }
}

.stage-bg-down {
  background: #fdf3e6;

  .stage-name {
    color: #d68a2f;
  }
}

.stage-bg-none {
  background: #f4f4f5;

  .stage-name {
    color: #909399;
  }
}

.stage-name {
  font-weight: 700;
  font-size: 14px;
}

.chip {
  display: inline-block;
  padding: 2px 8px;
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 4px;
  background: rgba(255, 255, 255, 0.55);
  color: #22303f;
  font-size: 12px;
  line-height: 1.5;
}

.cell-empty {
  color: rgba(34, 48, 63, 0.35);
}

.red-note {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

/* ===== 表 1 · 能力表（一表）：五维自评 ===== */

.dim-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 18px;
  margin-bottom: 8px;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);

  b {
    font-size: 14px;
    color: var(--mju-text, #1f2d3d);
  }

  .is-ok b {
    color: #3e9e5c;
  }

  .is-warn b {
    color: #d68a2f;
  }
}

/* 圆角要靠外层容器裁（table 自身 border-collapse 后 border-radius 不生效） */
.dim-board {
  border: 1px solid var(--el-border-color-light, #e4e7ed);
  border-radius: 8px;
  overflow: hidden;
  background: var(--el-bg-color, #fff);
}

.dim-table {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 12px;

  th {
    padding: 9px 10px;
    text-align: left;
    font-size: 13px;
    font-weight: 700;
    color: #1f4e8c;
    background: #eef4fd;
    border-bottom: 1px solid var(--el-border-color-light, #dcdfe6);
    border-right: 1px dashed var(--el-border-color-light, #dcdfe6);

    &:last-child {
      border-right: none;
    }
  }

  td {
    padding: 10px;
    vertical-align: top;
    line-height: 1.6;
    color: var(--mju-text, #1f2d3d);
    border-top: 1px solid var(--el-border-color-lighter, #ebeef5);
    border-right: 1px dashed var(--el-border-color-lighter, #ebeef5);
    word-break: break-word;

    &:last-child {
      border-right: none;
    }
  }

  tbody tr:first-child td {
    border-top: none;
  }

  .dim-name {
    font-weight: 700;
    color: #1f4e8c;
    background: #f5f8fd;
  }

  .lv-num {
    font-size: 20px;
    font-weight: 700;
    line-height: 1.1;
    color: #1f4e8c;

    .lv-max {
      margin-left: 2px;
      font-size: 11px;
      font-weight: 400;
      color: var(--mju-text-muted, #909399);
    }
  }

  .lv-dots {
    display: flex;
    gap: 3px;
    margin: 3px 0 2px;
  }

  .lv-dot {
    width: 12px;
    height: 6px;
    border-radius: 3px;
    background: var(--el-border-color-light, #e4e7ed);

    &.on {
      background: #0a57f0;
    }
  }

  .lv-label {
    font-size: 11px;
    color: var(--mju-text-muted, #909399);
  }

  .tip-flag {
    margin-top: 4px;
  }
}

/* 能力表佐证小标：跟企业图 / 岗位图条目后面的回形针同一套观感
   （有附件才渲染，所以这里直接是主色，不做「灰 → 蓝」的两态） */
.dim-ev {
  margin-left: 6px;
  padding: 0 2px;
  vertical-align: -2px;
  color: var(--el-color-primary, #0a57f0);

  .ev-num {
    margin-left: 1px;
    font-size: 11px;
    font-weight: 600;
    vertical-align: 1px;
  }
}

/* 佐证清单弹窗 */
.ev-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 46vh;
  overflow-y: auto;
}

.ev-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  font-size: 13px;
  background: #f7f9fc;
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease;

  &:hover,
  &:focus-visible {
    background: var(--el-color-primary-light-9);
    border-color: var(--el-color-primary-light-7);
    outline: none;
  }

  .ev-doc {
    flex: none;
    color: var(--el-color-primary, #0a57f0);
  }

  .ev-name {
    flex: 1;
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.ev-empty {
  margin: 0;
  font-size: 13px;
  color: var(--mju-text-muted, #909399);
}

/* ===== 纸张版式（scoped 部分）=====
 * 这里只管组件内部：抬头显隐、字号压缩、表格不横向溢出。
 * 「隐藏侧边栏/导航」「A4 横向」「分页不断行」要命中布局外壳，统一放在文件末尾的
 * 非 scoped 打印块里 —— 见那里对 scoped 失效原因的说明。
 *
 * ★ 2026-11-09 起做成 mixin，两条输出链路共用同一套版式：
 *   1. `@media print`：浏览器原生打印；
 *   2. `body.mju-pdf-mode`：html2canvas 截图 + jsPDF 导出。
 *   之所以必须复用：html2canvas **不会评估 @media print**，截图时浏览器用的是屏幕样式，
 *   若不共享这套规则，导出的图会带上提示条、更大的字号、更松的行距，和纸质稿完全对不上。 */
@mixin paper-layout {
  .print-header {
    display: block;
    margin-bottom: 12px;
    padding-bottom: 8px;
    border-bottom: 2px solid #0a57f0;
  }

  .tip {
    display: none !important;
  }

  /* 纸上的佐证小标没有「点开」这回事，印出来只会挡住文字 */
  .dim-ev {
    display: none !important;
  }

  .map-board {
    overflow-x: visible;
  }

  /* 打印默认不印背景色，横幅是白字 —— 背景一没，字就剩一条浅灰（甲方截图即如此）。
     图谱表头同理，靠 atlas.scss 里的 print-color-adjust 保住蓝色。 */
  .map-banner {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }

  /* 纸上不需要那圈白底板的边框，否则跨页处会多出两条灰线 */
  .trend-board {
    padding: 0;
    border: none;
  }

  .map-row {
    min-width: 0;
  }

  /* 横向 A4 下 7/8 列表格偏挤：缩一档字号与内边距，尽量让整表落在页宽内 */
  .map-cell {
    font-size: 10px;
    padding: 6px;
    line-height: 1.45;
  }

  .map-block-title {
    font-size: 13px;
  }

  /* ⚠ TrendKpi 是子组件，它的压缩规则不能写在这里：
     scoped 的 `:deep()` 在 `body.mju-pdf-mode` 下会被编译成
     `body.mju-pdf-mode[data-v-x] .trend-kpi`（body 没有组件属性）⇒ 规则静默失效。
     统一放到文件末尾非 scoped 的 `kpi-compact` mixin，打印与截图共用一份。 */

  .chip {
    font-size: 10px;
    padding: 1px 5px;
  }
}

@media print {
  @include paper-layout;
}

/* 截图导出：html2canvas 只认屏幕样式，靠这个类把纸张版式在屏幕态打开 */
body.mju-pdf-mode {
  @include paper-layout;
}
</style>

<!-- 打印专用样式（**故意不加 scoped**）
     sidebar-container / navbar / tags-view-container / app-main 是布局外壳，不在本组件作用域内：
     scoped 会把选择器编译成 `body *[data-v-xxx]`，一条都命中不了外壳元素 ——
     这正是原来「打印/导出 PDF 界面难看」的根因之一（左侧菜单和顶部导航会一起被打出来）。
     只在 printOut() 给 body 加了 .mju-print-mode 时生效，不影响其他页面。 -->
<style lang="scss">
/* 纸张外壳：去掉布局外壳（侧边栏 / 导航 / 标签页 / 内边距），把内容还原成可跨页的静态文档流。
   打印与截图导出共用；见上方 paper-layout mixin 的说明。 */
@mixin paper-shell {
    .sidebar-container,
    .navbar,
    .tags-view-container,
    .mju-page-head {
      display: none !important;
    }

    .app-wrapper,
    .main-container,
    .app-main {
      padding: 0 !important;
      margin: 0 !important;
      height: auto !important;
      min-height: auto !important;
    }

    .app-main {
      overflow: visible !important;
    }

    /* 关键：不要绝对定位 —— 绝对定位的长内容没法跨页，只会印出第一屏 */
    .print-area {
      position: static !important;
      width: 100% !important;
      padding: 0 !important;
    }

    /* 分页控制：标题/表头不落单，单行不被切断。
       ★ 横幅不参与「不落单」：它一旦被绑在图 1 上，图 1 放不下时横幅也跟着跳页，
         第 1 页就只剩页眉（2026-11-08 甲方截图里的空白首屏）。 */
    .map-block-title,
    .map-head-row {
      break-after: avoid;
      page-break-after: avoid;
    }

    .map-row {
      break-inside: avoid;
      page-break-inside: avoid;
    }

    /* ★ 「整块一页」要看模块有多高（A4 横向可打印区 190mm ≈ 718px）：
       - 图 3 / 图 4 / 表 1 高度稳定在一页内 → 模板里标 keep-page，强制不拆；
       - 图 1 / 图 2 是**表格**，行数随产业链环节增长（945 号册子 5 行就 691px，
         再加页眉 50 + 横幅 48 必然超一页），硬绑「不拆」只会先顶出空白页、
         再被拆在更难看的位置 → 允许按行自然续页（行本身仍 break-inside: avoid）。 */
    .map-block.keep-page {
      break-inside: avoid;
      page-break-inside: avoid;
    }
}

/* 纸宽（A4 横向内容区约 1062px）下 TrendKpi 默认按 140px 起排会折行：
   招生图 7 张挤成「6 + 1」、就业图 9 张挤成「8 + 1」，各多占一行高度。
   降到 104px 起 + 1fr 自适应，7/9 张都能排满一行（每张仍 ≥104px，标签不折）。
   ★ 必须写在非 scoped 块里：TrendKpi 是子组件，写在上面的 scoped mixin 会被编译成
     `[data-v-x] .trend-kpi` 这类选择器，在 `body.mju-pdf-mode` 下根本命中不了。 */
@mixin kpi-compact {
  .trend-kpi {
    grid-template-columns: repeat(auto-fit, minmax(104px, 1fr));
    gap: 6px;
    margin-bottom: 8px;
  }

  .kpi-card {
    padding: 6px 4px;
  }

  .kpi-value {
    font-size: 17px;
  }
}

@media print {
  @page {
    size: A4 landscape;
    margin: 10mm 8mm;
  }

  body.mju-print-mode {
    @include paper-shell;

    @include kpi-compact;
  }
}

/* 截图导出：页面切成纸张版式，并把内容宽度锁死到纸宽。
   宽度不锁的话会按视口宽（1400px 左右）排版，再缩到 281mm 时字号只有七成。 */
body.mju-pdf-mode {
  @include paper-shell;

  @include kpi-compact;

  /* ★ html2canvas 在 `inline-flex` + `line-height:1` 的 el-tag 上会**只画边框、丢文字**
     （表 1 的「低档提醒」导出后是个空橙框）。改成 inline-block 让文本按普通行内盒渲染，
     视觉上只差 1~2px，不影响排布。 */
  .el-tag {
    display: inline-block !important;
    line-height: 1.5 !important;
  }

  .el-tag .el-tag__content {
    display: inline-block !important;
  }

  .print-area {
    width: 1062px !important;
    margin: 0 auto !important;
  }
}
</style>
