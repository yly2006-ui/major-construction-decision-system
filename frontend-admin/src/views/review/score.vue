
<template>
  <div class="app-container" v-loading="loading">
    <el-breadcrumb separator="/" class="head-crumb">
      <el-breadcrumb-item :to="{ path: '/review/tasks' }">评审任务</el-breadcrumb-item>
      <el-breadcrumb-item>评分</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">评分</h2>
      </div>
      <p class="mju-head-sub">{{ headSub }}</p>
    </div>

    <el-alert
      v-if="coiBlocked"
      type="error"
      show-icon
      :closable="false"
      class="banner"
      title="本任务因 COI 已锁定，无法评分"
    />
    <el-alert
      v-if="readonly"
      type="success"
      show-icon
      :closable="false"
      class="banner"
      title="本任务评分已提交并锁定"
    />
    <el-alert
      v-if="!scaleVersion && !loading"
      type="warning"
      show-icon
      :closable="false"
      class="banner"
      title="未能取得量表版本号，评分暂不可提交"
    />
    <el-alert
      v-if="materialDenied && !loading"
      type="info"
      show-icon
      :closable="false"
      class="banner"
      title="左侧材料为空：评审材料接口不可用"
    />

    <!-- 材料区占满整宽：产业图 / 岗位图是 6~7 列的宽表，
         挤在 15 栅格的窄栏里只能横滚，右侧几列直接被裁掉。评分挪到页面最底部。 -->
    <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><InfoFilled /></el-icon></span>
            <span class="card-title">基本信息</span>
          </div>
          <div class="info-grid">
            <div class="info-item">
              <span class="lbl">任务 ID</span>
              <span class="val">{{ assign?.assignCode || assignId || '—' }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">专业</span>
              <span class="val">{{ assign?.majorName || assign?.majorId || '—' }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">批次</span>
              <span class="val">{{ assign?.batchName || assign?.batchId || '—' }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">COI 状态</span>
              <span class="val">
                <el-tag :type="coiBlocked ? 'danger' : (assign?.coiStatus === 'cleared' ? 'success' : 'info')" size="small">
                  {{ coiBlocked ? '冲突锁定' : dictLabel('eval_coi_status', assign?.coiStatus) }}
                </el-tag>
              </span>
            </div>
            <div class="info-item">
              <span class="lbl">任务状态</span>
              <span class="val">{{ dictLabel('eval_assign_status', assign?.assignStatus) }}</span>
            </div>
            <div class="info-item">
              <span class="lbl">截止时间</span>
              <!-- ★ 空值必须与「没加载出来」区分开：deadline_at 是分配时的选填项，
                   历史分配单里可能真的是 NULL（后端无任何兜底）。直接显示 `—` 会让人
                   以为页面坏了；这里明写「未设置」并说明影响（催办不会覆盖本条）。 -->
              <template v-if="assign">
                <span v-if="assign.deadlineAt" class="val">{{ formatDateTime(assign.deadlineAt) }}</span>
                <el-tooltip
                  v-else
                  content="教务处创建本评审任务时未填写截止时间；逾期催办与 SLA 均以该字段为准，本条不会被计入逾期。"
                  placement="top"
                >
                  <span class="val muted sub-hint">未设置</span>
                </el-tooltip>
              </template>
              <span v-else class="val">—</span>
            </div>
          </div>
        </div>

        <el-alert
          v-for="(tip, i) in visibleChartTips"
          :key="'tip-' + i"
          type="info"
          show-icon
          :closable="false"
          class="banner"
          :title="tip"
        />

        <!-- 材料时点：整页是定格还是实时（后端 contentSource / sections / missingSections）
             ★ 不许静默降级：缺哪段就说明哪段是实时数据，别让专家把今天的数字当成定格证据 -->
        <el-alert
          v-if="materialSourceBanner"
          :type="materialSourceBanner.type"
          show-icon
          :closable="false"
          class="banner"
          :title="materialSourceBanner.title"
          :description="materialSourceBanner.desc"
        />
        <el-alert
          v-for="(note, i) in materialNotes"
          :key="'note-' + i"
          type="info"
          show-icon
          :closable="false"
          class="banner"
          :title="note"
        />

        <!-- 图 1 · 产业图（一个环节一行，7 列；列内是并集、去重） -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Share /></el-icon></span>
            <span class="card-title">图 1 · 产业图</span>
            <el-tag v-if="industrySourceTag" size="small" :type="industrySourceTag.type" effect="plain" class="ml8">
              {{ industrySourceTag.text }}
            </el-tag>
            <span class="card-head-extra">
              <template v-if="sheetIndustryPresent">{{ sheetIndustryRowCount }} 条记录</template>
              <template v-else>{{ industryRows.length }} 个环节 · 典型企业 {{ industryEntCount }} 家</template>
            </span>
          </div>
          <el-alert
            v-for="(w, i) in sheetIndustryWarnings"
            :key="'iw-' + i"
            type="warning"
            show-icon
            :closable="false"
            class="banner"
            :title="w"
          />
          <AtlasReadonlyTable
            v-if="sheetIndustryPresent"
            type="industry"
            :payload-json="sheetIndustry.payloadJson"
            empty-text="该专业尚未填写产业图"
            :empty-sub="materialSub"
          />
          <template v-else>
          <template v-if="industryRows.length">
            <el-collapse v-model="industryOpen" accordion>
              <el-collapse-item
                v-for="(row, idx) in industryRows"
                :key="industryKey(row, idx)"
                :name="industryKey(row, idx)"
              >
                <template #title>
                  <strong>{{ row.linkName || (row.linkId != null ? `环节 #${row.linkId}` : '—') }}</strong>
                  <el-tag v-if="row.chainName" size="small" type="primary" effect="plain" class="ml8">
                    {{ row.chainName }}
                  </el-tag>
                  <el-tag v-if="row.stageLevel" size="small" effect="plain" class="ml8" :type="chainStageTagType(row.stageLevel)">
                    {{ stageLabel(row.stageLevel) }}
                  </el-tag>
                </template>
                <div v-if="row.enterprises?.length" class="cell-group">
                  <span class="cell-label">典型企业</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.enterprises" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.posts?.length" class="cell-group">
                  <span class="cell-label">核心岗位</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.posts" :key="t" size="small" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.tasks?.length" class="cell-group">
                  <span class="cell-label">典型工作任务</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.tasks" :key="t" size="small" type="warning" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.knowledgeModules?.length" class="cell-group">
                  <span class="cell-label">知识模块</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.knowledgeModules" :key="t" size="small" type="info" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.skillModules?.length" class="cell-group">
                  <span class="cell-label">技能模块</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.skillModules" :key="t" size="small" type="info" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.literacyModules?.length" class="cell-group">
                  <span class="cell-label">素养模块</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.literacyModules" :key="t" size="small" type="info" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <div v-if="row.courses?.length" class="cell-group">
                  <span class="cell-label">核心课程</span>
                  <span class="cell-tags">
                    <el-tag v-for="t in row.courses" :key="t" size="small" type="danger" effect="plain">{{ t }}</el-tag>
                  </span>
                </div>
                <empty-state v-if="isEmptyRow(row)" text="该环节暂无企业 / 岗位 / 课程挂接" />
              </el-collapse-item>
            </el-collapse>
          </template>
          <empty-state v-else text="该专业尚未填写产业图" :sub="materialSub" />
          </template>
        </div>

        <!-- 图 2 · 岗位图（一个链段一行，6 列） -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><UserFilled /></el-icon></span>
            <span class="card-title">图 2 · 岗位图</span>
            <el-tag v-if="postSourceTag" size="small" :type="postSourceTag.type" effect="plain" class="ml8">
              {{ postSourceTag.text }}
            </el-tag>
            <span class="card-head-extra">
              <template v-if="sheetPostPresent">{{ sheetPostRowCount }} 条记录</template>
              <template v-else>{{ postStages.length }} 个链段</template>
            </span>
          </div>
          <el-alert
            v-if="!sheetPostPresent && hasUnstagedLinks"
            type="warning"
            show-icon
            :closable="false"
            class="banner"
            title="有环节尚未配置链段"
            description="下方「未配置分段」一行里的环节还没标上/中/下游，请教务处到产业链环节维护里补充分段，岗位图才能按链段归位。"
          />
          <el-alert
            v-for="(w, i) in sheetPostWarnings"
            :key="'pw-' + i"
            type="warning"
            show-icon
            :closable="false"
            class="banner"
            :title="w"
          />
          <AtlasReadonlyTable
            v-if="sheetPostPresent"
            type="post"
            :payload-json="sheetPost.payloadJson"
            empty-text="该专业尚未填写岗位图"
            :empty-sub="materialSub"
          />
          <template v-else>
          <el-table v-if="postStages.length" :data="postStages" size="small" stripe>
            <el-table-column label="链段" width="110">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="chainStageTagType(row.stageLevel)">
                  {{ row.stageLabel || '未配置分段' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="产业链" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.chainName || (row.chainId != null ? `链 #${row.chainId}` : '—') }}</template>
            </el-table-column>
            <el-table-column label="链上环节" min-width="150">
              <template #default="{ row }">
                <span v-if="row.linkNames?.length">{{ row.linkNames.join('、') }}</span>
                <span v-else class="muted">—</span>
              </template>
            </el-table-column>
            <el-table-column label="典型企业" min-width="180">
              <template #default="{ row }">
                <div class="tag-cell">
                  <el-tag v-for="t in row.enterprises" :key="t" size="small" type="success" effect="plain">{{ t }}</el-tag>
                  <span v-if="!row.enterprises?.length" class="muted">—</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="岗位链" min-width="160">
              <template #default="{ row }">
                <div class="tag-cell">
                  <el-tag v-for="t in row.posts" :key="t" size="small" effect="plain">{{ t }}</el-tag>
                  <span v-if="!row.posts?.length" class="muted">—</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="典型项目" min-width="200">
              <template #default="{ row }">
                <div class="tag-cell">
                  <el-tag v-for="t in row.tasks" :key="t" size="small" type="warning" effect="plain">{{ t }}</el-tag>
                  <span v-if="!row.tasks?.length" class="muted">—</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="技术能力链" min-width="180">
              <template #default="{ row }">
                <div class="tag-cell">
                  <el-tag v-for="t in row.skillModules" :key="t" size="small" type="info" effect="plain">{{ t }}</el-tag>
                  <span v-if="!row.skillModules?.length" class="muted">—</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="课程链" min-width="180">
              <template #default="{ row }">
                <div class="tag-cell">
                  <el-tag v-for="t in row.courses" :key="t" size="small" type="danger" effect="plain">{{ t }}</el-tag>
                  <span v-if="!row.courses?.length" class="muted">—</span>
                </div>
              </template>
            </el-table-column>
          </el-table>
          <empty-state v-else text="该专业尚未填写岗位图" :sub="materialSub" />
          </template>
        </div>

        <!-- 图 3 · 招生图（charts.enroll：P07 指标趋势） -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><TrendCharts /></el-icon></span>
            <span class="card-title">图 3 · 招生图（趋势）</span>
            <el-tag v-if="chartsSourceTag" size="small" :type="chartsSourceTag.type" effect="plain" class="ml8">
              {{ chartsSourceTag.text }}
            </el-tag>
            <span v-if="enrollTrend.hasData" class="card-head-extra">
              {{ enrollTrend.series.length }} 指标 × {{ enrollTrend.years.length }} 年
            </span>
          </div>
          <template v-if="enrollTrend.hasData">
            <trend-kpi :items="enrollKpis" compact />
            <mju-chart :option="enrollOption" height="200px" />
          </template>
          <empty-state v-else text="暂无招生指标数据" :sub="enrollSub" />
        </div>

        <!-- 图 4 · 就业图（charts.employ：P08 指标趋势，点位带省均对标） -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><DataLine /></el-icon></span>
            <span class="card-title">图 4 · 就业图（趋势）</span>
            <el-tag v-if="chartsSourceTag" size="small" :type="chartsSourceTag.type" effect="plain" class="ml8">
              {{ chartsSourceTag.text }}
            </el-tag>
            <span v-if="employTrend.hasData" class="card-head-extra">
              {{ employTrend.series.length }} 维 × {{ employTrend.years.length }} 年
            </span>
          </div>
          <template v-if="employTrend.hasData">
            <trend-kpi :items="employKpis" compact />
            <mju-chart :option="employOption" height="200px" />
          </template>
          <empty-state v-else text="暂无就业指标数据" :sub="employSub" />
        </div>

        <!-- 表 · 能力表 -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Grid /></el-icon></span>
            <span class="card-title">表 · 能力表（5 维自评）</span>
            <el-tag v-if="abilitySourceTag" size="small" :type="abilitySourceTag.type" effect="plain" class="ml8">
              {{ abilitySourceTag.text }}
            </el-tag>
          </div>
          <el-table v-if="abilities.length" :data="abilities" size="small" stripe>
            <el-table-column label="维度" width="110">
              <template #default="{ row }">{{ row.dimLabel || dictLabel('eval_ability_dim', row.dimCode) }}</template>
            </el-table-column>
            <!-- 佐证小标：与企业图 / 岗位图条目后面的回形针同一套（有附件才出现，点开看清单）。
                 位置按 2026-11-03 的要求放在「维度」列之后，专家扫维度时顺手就能点开佐证。 -->
            <el-table-column label="佐证" width="80" align="center">
              <template #default="{ row }">
                <el-button
                  v-if="abilityEvByDim[row.dimCode]?.length"
                  link
                  class="dim-ev"
                  :title="`查看佐证附件（${abilityEvByDim[row.dimCode].length} 份）`"
                  @click="openAbilityEv(row)"
                >
                  <el-icon><Paperclip /></el-icon>
                  <span class="ev-num">{{ abilityEvByDim[row.dimCode].length }}</span>
                </el-button>
                <span v-else class="cell-empty">—</span>
              </template>
            </el-table-column>
            <el-table-column label="档位" width="150">
              <template #default="{ row }">
                <el-rate :model-value="row.anchorLevel || 0" disabled :max="5" />
              </template>
            </el-table-column>
            <el-table-column prop="scaleVersion" label="量表版本" width="100" />
            <el-table-column prop="descText" label="说明" min-width="220" show-overflow-tooltip />
          </el-table>
          <empty-state v-else text="该专业尚未填写能力表" :sub="materialSub" />
        </div>

        <!-- 佐证附件汇总 -->
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Paperclip /></el-icon></span>
            <span class="card-title">佐证附件汇总</span>
            <el-tag v-if="evidenceSourceTag" size="small" :type="evidenceSourceTag.type" effect="plain" class="ml8">
              {{ evidenceSourceTag.text }}
            </el-tag>
            <span class="card-head-extra">{{ files.length }} 个</span>
          </div>
          <ul v-if="files.length" class="attach-list">
            <li
              v-for="f in files"
              :key="f.fileId"
              class="attach-item"
              role="button"
              tabindex="0"
              :title="'点击预览：' + (f.fileName || '附件')"
              @click="openPreview(f)"
              @keyup.enter="openPreview(f)"
            >
              <el-tag size="small" effect="plain">{{ (f.fileExt || '').toUpperCase() || 'FILE' }}</el-tag>
              <!-- 能力表佐证补挂的维度名（产业图/岗位图不带，故条件渲染），
                   否则汇总里三份「能力表_xxx.jpg」看不出属于哪一维 -->
              <el-tag v-if="f.dimLabel" size="small" effect="plain" type="info" class="file-dim">
                {{ f.dimLabel }}
              </el-tag>
              <span class="file-name">{{ f.fileName || '—' }}</span>
              <span class="file-size">{{ formatSize(f.fileSize) }}</span>
              <span class="file-action"><el-icon><View /></el-icon>预览</span>
            </li>
          </ul>
          <empty-state v-else text="暂无佐证附件" :sub="materialSub" />
        </div>

    <!-- 评分（页面最底部）：占满整宽，左五维锚点、右总分与评语。
         专家读完材料顺势往下滚就能打分，不必在窄栏里翻长表。 -->
    <div class="page-card score-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Star /></el-icon></span>
            <span class="card-title">五维锚点评分（1-5 档）</span>
          </div>

      <div class="score-body">
        <div class="score-dims">
          <el-collapse v-model="activeDim" accordion class="dim-collapse">
            <el-collapse-item v-for="dim in DIMS" :key="dim.key" :name="dim.key">
              <template #title>
                <span class="dim-label">{{ dim.label }}</span>
                <el-rate
                  v-model="form.dims[dim.key]"
                  :max="5"
                  :disabled="formDisabled"
                  class="dim-rate"
                  @click.stop
                />
                <span class="dim-current">
                  {{ form.dims[dim.key] }} 档<template v-if="anchorOf(dim.key)?.levelLabel"> · {{ anchorOf(dim.key).levelLabel }}</template>
                </span>
              </template>
              <div v-if="anchorOf(dim.key)" class="dim-tip">
                <div>{{ anchorOf(dim.key).descriptor || '—' }}</div>
                <div v-if="anchorOf(dim.key).rangeHint" class="range-hint">
                  数据区间：{{ anchorOf(dim.key).rangeHint }}
                </div>
              </div>
              <div v-else class="dim-tip muted">未取到该维度的锚点说明（量表接口未授权）</div>
            </el-collapse-item>
          </el-collapse>
        </div>

        <div class="score-col">
          <el-form label-position="top" class="score-form">
            <el-form-item label="加权总分（专家综合分）">
              <span class="total-level">{{ score?.totalLevel ?? preview }}</span>
            </el-form-item>

            <el-form-item :label="commentUnlimited ? '评语' : `评语（≥${minComment} 字）`">
              <el-input
                v-model="form.commentText"
                type="textarea"
                :rows="5"
                :disabled="formDisabled"
                :placeholder="commentUnlimited ? '请输入评语…' : `请输入至少 ${minComment} 字的评语…`"
              />
              <span class="form-hint">
                已输入 {{ form.commentText.trim().length }} 字{{
                  commentUnlimited ? '（不限字数）' : `（提交下限 ${minComment} 字）`
                }}
              </span>
            </el-form-item>
          </el-form>

          <div class="action-row">
            <el-button
              type="primary"
              :loading="submitting"
              :disabled="formDisabled || coiBlocked || !canSubmit"
              @click="doSubmit"
            >
              提交评分
            </el-button>
            <el-button :disabled="formDisabled" @click="doPreview">试算加权</el-button>
            <!--
              文案是「返回」而不是「取消」：本按钮只是离开本页、不撤销任何已填内容，
              叫「取消」会被误读成「放弃这次评分」（2026-11 测试问题清单第 7 条）。
            -->
            <el-button @click="back">返回</el-button>
          </div>

          <p v-if="!formDisabled && commentTip" class="block-hint">{{ commentTip }}</p>
          <p v-if="!formDisabled && !scaleVersion && !loading" class="block-hint">
            未取得量表版本号，无法提交
          </p>

          <el-card v-if="preview" class="preview-card">
            <p>五维档位（本地等权试算）= <strong>{{ preview }}</strong> / 5</p>
            <p class="muted">正式加权分由服务端按 weights.* 参数计算，以提交后回显的「加权总分」为准。</p>
          </el-card>
        </div>
      </div>
    </div>

    <!-- 能力表 · 某一维的佐证清单（点表格「佐证」列的回形针打开）
         条目点击 = 直接预览（复用下方统一预览弹窗），右侧另有下载出口 -->
    <el-dialog
      v-model="abilityEvOpen"
      :title="`能力表佐证 · ${abilityEvDim.dimLabel || dictLabel('eval_ability_dim', abilityEvDim.dimCode)}`"
      width="560px"
      append-to-body
      class="ability-ev-dialog"
    >
      <div v-if="abilityEvFiles.length" class="ability-ev-list">
        <div
          v-for="f in abilityEvFiles"
          :key="f.fileId"
          class="ability-ev-item"
          role="button"
          tabindex="0"
          :title="'点击预览：' + (f.fileName || '附件')"
          @click="openPreview(f)"
          @keyup.enter="openPreview(f)"
        >
          <el-icon class="ability-ev-icon"><Document /></el-icon>
          <span class="ability-ev-name">{{ f.fileName || `附件 #${f.fileId}` }}</span>
          <span class="ability-ev-size">{{ formatSize(f.fileSize) }}</span>
          <span class="ability-ev-action"><el-icon><View /></el-icon>预览</span>
          <el-button link type="primary" @click.stop="downloadAbilityEv(f)">下载</el-button>
        </div>
      </div>
      <empty-state v-else text="该维度暂无佐证附件" sub="能力表佐证由专业负责人在「能力表」页逐维上传。" />
      <template #footer>
        <el-button @click="abilityEvOpen = false">关 闭</el-button>
      </template>
    </el-dialog>

    <!-- 佐证附件预览：图片 / PDF 直接看，其余格式给下载出口（受控下载需令牌，不能直接甩 fileUrl） -->
    <el-dialog
      v-model="previewOpen"
      :title="previewFile?.fileName || '附件预览'"
      width="900px"
      top="6vh"
      append-to-body
      destroy-on-close
      class="attach-preview-dialog"
      @closed="closePreview"
    >
      <div v-loading="previewLoading" class="attach-preview-body">
        <el-image
          v-if="previewKind === 'image' && previewUrl"
          :src="previewUrl"
          :preview-src-list="[previewUrl]"
          :z-index="3000"
          preview-teleported
          fit="contain"
          class="preview-image"
        />
        <div v-else-if="previewKind === 'pdf' && previewUrl" class="preview-pdf">
          <iframe :src="previewUrl" class="preview-frame" title="PDF 预览" />
          <!-- 少数环境禁用了内置 PDF 阅读器（会白屏），给一条明确出口而不是让专家以为文件坏了 -->
          <p class="preview-pdf-tip">
            上方空白？
            <el-link type="primary" :href="previewUrl" target="_blank" rel="noopener">在新标签打开</el-link>
            或点右下角「下载」。
          </p>
        </div>
        <div v-else-if="previewKind === 'sheet' && previewSheets.length" class="preview-sheet">
          <el-tabs v-if="previewSheets.length > 1" v-model="sheetActive" class="sheet-tabs">
            <el-tab-pane v-for="s in previewSheets" :key="s.name" :label="s.name" :name="s.name" />
          </el-tabs>
          <div class="sheet-html" v-html="previewSheetHtml" />
        </div>
        <div v-else-if="previewKind === 'word' && previewWordHtml" class="preview-word">
          <div class="word-html" v-html="previewWordHtml" />
          <p v-if="previewWordNote" class="preview-word-note">{{ previewWordNote }}</p>
        </div>
        <div v-else-if="previewError" class="preview-fallback">
          <el-icon class="preview-fallback-icon"><WarningFilled /></el-icon>
          <p class="preview-fallback-title">{{ previewError }}</p>
          <p class="preview-fallback-sub">可点击右下角「下载」按钮保存到本地后查看</p>
        </div>
        <div v-else-if="previewKind === 'other'" class="preview-fallback">
          <el-icon class="preview-fallback-icon"><Document /></el-icon>
          <p class="preview-fallback-title">该格式（{{ previewExtLabel }}）不支持在线预览</p>
          <p class="preview-fallback-sub">请点击右下角「下载」按钮保存到本地后查看</p>
          <p class="preview-fallback-sub">{{ formatSize(previewFile?.fileSize) }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="previewOpen = false">关 闭</el-button>
        <el-button type="primary" :loading="downloading" @click="downloadPreviewFile">下 载</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ReviewScore">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  DataLine,
  Document,
  Grid,
  InfoFilled,
  Paperclip,
  Share,
  Star,
  TrendCharts,
  UserFilled,
  View,
  WarningFilled
} from '@element-plus/icons-vue'
import { useSztbDict, chainStageTagType } from '@/utils/sztbDict'
import { labelFromDict, fallbackLabel } from '@/utils/voDictLabel'
import { blobValidate } from '@/utils/ruoyi'
import { saveAs } from 'file-saver'
import { docxFromBlob, extOf, mimeOf, previewKindOf, sheetsFromBlob } from '@/utils/attachPreview'
import EmptyState from '@/components/Mju/EmptyState.vue'
import MjuChart from '@/components/Mju/MjuChart.vue'
import TrendKpi from '@/components/Mju/TrendKpi.vue'
import { buildTrendLineOption, formatIndicatorValue, trendFromVoList } from '@/utils/mjuTrend'
import { getReviewAssign } from '@/api/sztb/expert/reviewAssign'
import {
  getScoreByAssign,
  addScore,
  updateScore,
  submitScore,
  getScoreCommentRule
} from '@/api/sztb/expert/score'
import { getExpertMaterial } from '@/api/sztb/expert/material'
import AtlasReadonlyTable from '@/views/major/atlas/AtlasReadonlyTable.vue'
import { downloadBizFile, getBizFile, listBizFile } from '@/api/sztb/support/bizFile'
import { listAnchorScale } from '@/api/sztb/org/anchorScale'

const { proxy } = getCurrentInstance()
const route = useRoute()
const router = useRouter()

const assignId = Number(route.params.assignId)
/**
 * 本页字典。
 * ★ `eval_ability_dim` 是给「能力表」做**中文兜底**：AbilitySelfVo.dimLabel 由服务层回填，
 *   理论上不缺，但缺了就会把 `faculty` / `cost` 直接甩给专家看，兜一道成本极低。
 *   ⚠ 专家端权限集很窄，字典接口可能无权 → 走 `voDictLabel` 的静态表兜底。
 *   产业图 / 岗位图的取值在新聚合接口里已由后端转成**名称**（chainName / linkName /
 *   stageLabel / enterprises+posts 这些都是字符串），不再需要 school_position /
 *   post_edu_req / ent_attr 那几张兜底表。
 */
const dicts = useSztbDict(
  'eval_assign_status',
  'eval_coi_status',
  'eval_ability_dim'
)

/** 五维（编码与后端 DIM_CODES 一致，顺序固定） */
const DIMS = [
  { key: 'faculty', label: '师资队伍' },
  { key: 'course', label: '课程体系' },
  { key: 'training', label: '实训条件' },
  { key: 'enterprise', label: '企业合作' },
  { key: 'cost', label: '投入产出' }
]

/** 链段层级兜底（ChartRowVo.stageLevel 只有码值，岗位图行的 stageLabel 由后端直接给名） */
const STAGE_LABEL = { up: '上游', mid: '中游', down: '下游' }

/**
 * 评语下限：从后端取（参数 score.commentMinLength），不再写死 50
 *
 * 写死的后果：参数调大 → 前端放行后端拒；参数改 0 取消下限 → 前端反而一直拦着，
 * 甲方在参数里「取消 50 字限制」等于没生效。取不到时按 50 兜底提示。
 */
const minComment = ref(50)
/** 后端是否明确「不设下限」（minLength=0） */
const commentUnlimited = ref(false)

const loading = ref(true)
const submitting = ref(false)

const assign = ref(null)
const score = ref(null)
/** 评审材料聚合结果：{ submissionId, charts, abilitySelf, evidenceFiles } */
const material = ref(null)
const materialDenied = ref(false)
/**
 * 能力表佐证（前端自行补挂）
 *
 * ★ 为什么需要它：后端 `BizFileMapper#selectEvidenceFilesBySubmission` 汇总能力表的那一支
 *   仍按 `bf.biz_id = submissionId` 匹配，而 `ability_evidence.biz_id` 自 2026-10-25 起
 *   已改为**本维自评行 id**（`fill_ability_self.id`）⇒ 新上传的能力表佐证在 material.evidenceFiles
 *   里永远缺席，评审专家看不到就只能盲评（实测册子 932：biz_file 有 3 份，汇总里 0 份）。
 *   前端按自评行 id 反查 biz_file 补齐，后端零改动；后端 SQL 修正后可整块删除。
 * ★ 不查子表 `fill_ability_self_evidence` 作准：932 的子表为空（上传后没点「保存」），
 *   只按子表 join 依然捞不到，必须按自评行 id 直接打 biz_file。
 */
const abilityFiles = ref([])
/** 能力表佐证清单弹窗（按维度打开） */
const abilityEvOpen = ref(false)
const abilityEvDim = ref({})
const scaleRows = ref([])
const activeDim = ref('')
const industryOpen = ref('')
const preview = ref('')

/** 佐证附件预览态（弹窗内） */
const previewOpen = ref(false)
const previewLoading = ref(false)
const downloading = ref(false)
const previewFile = ref(null)
const previewUrl = ref('')
/** image | pdf | other */
const previewKind = ref('')
const previewError = ref('')

const form = reactive({
  dims: { faculty: 3, course: 3, training: 3, enterprise: 3, cost: 3 },
  commentText: '',
  commentRef: ''
})

/* ---------------- 派生状态 ---------------- */

const coiBlocked = computed(() => assign.value?.assignStatus === 'coi_locked')

/** 已提交锁定（eval_score_status: submitted / locked）→ 全表单只读 */
const readonly = computed(() => {
  const s = score.value?.scoreStatus
  return s === 'submitted' || s === 'locked'
})
const formDisabled = computed(() => readonly.value || coiBlocked.value)

/** 当前生效量表版本 = 未停用条目里 scaleVersion 的最大值（与后端 selectLatestScaleVersion 同规则） */
const scaleVersion = computed(() => {
  const versions = scaleRows.value.map((r) => r.scaleVersion).filter(Boolean)
  if (!versions.length) return ''
  return versions.slice().sort()[versions.length - 1]
})

/** dimCode → { 档位: 锚点行 }，只保留当前生效版本 */
const scaleMap = computed(() => {
  const map = {}
  scaleRows.value.forEach((r) => {
    if (!r.dimCode || r.anchorLevel == null) return
    if (scaleVersion.value && r.scaleVersion && r.scaleVersion !== scaleVersion.value) return
    const cell = map[r.dimCode] || (map[r.dimCode] = {})
    cell[r.anchorLevel] = r
  })
  return map
})

function anchorOf(dimCode) {
  const level = Number(form.dims[dimCode])
  if (!level) return null
  return (scaleMap.value[dimCode] || {})[level] || null
}

/* ---------------- 评审材料（一次聚合） ---------------- */

const charts = computed(() => material.value?.charts || {})
const industryRows = computed(() => charts.value.industry || [])
const postStages = computed(() => charts.value.post || [])

/**
 * 2026-11-01 新填报模式：产业图/岗位图以整表 JSON 存在 chartSheets 里。
 * present=true 时优先渲染这张表；老册子仍走 charts.industry / charts.post。
 */
const sheetIndustry = computed(() => material.value?.chartSheets?.industry || {})
const sheetPost = computed(() => material.value?.chartSheets?.post || {})
const sheetIndustryPresent = computed(() => !!sheetIndustry.value.present && !!sheetIndustry.value.payloadJson)
const sheetPostPresent = computed(() => !!sheetPost.value.present && !!sheetPost.value.payloadJson)
const sheetIndustryRowCount = computed(() => sheetIndustry.value.rowCount || 0)
const sheetPostRowCount = computed(() => sheetPost.value.rowCount || 0)
/**
 * 表格读取告警（后端 ChartSheetBlockVo.warnings）
 *
 * payload 损坏、rows 不是数组这类问题后端不抛 500，只记 warning 并返回空表；
 * 前端若不显示，专家看到的就是「该专业尚未填写产业图」，会误判成专业没填。
 */
const sheetIndustryWarnings = computed(() =>
  (sheetIndustry.value.warnings || []).map((w) => `产业图表格读取告警：${w}`)
)
const sheetPostWarnings = computed(() =>
  (sheetPost.value.warnings || []).map((w) => `岗位图表格读取告警：${w}`)
)

/* ---------------- 材料时点（后端 2026-11-02 新增的段级口径） ----------------
 * 后端按快照载荷版本分流：v3 整包读快照；v2 只封了产业/岗位两张表；v1 全回实时。
 * 它把每一段的来源放在 `sections`，缺的段列在 `missingSections`，并给 `notes` 说明原因。
 * 前端要做的只有一件事：**把时点标出来**，让专家知道哪些数字是定格时刻的。
 * 静默降级（缺段仍显示成定格）等于用今天的数字冒充当日证据，这是本页最不能犯的错。
 */
const SECTION_LABEL = {
  charts: '招生图 / 就业图',
  chartSheets: '产业图 / 岗位图表格',
  abilitySelf: '能力表',
  evidenceFiles: '佐证附件'
}

const sections = computed(() => material.value?.sections || {})
const missingSections = computed(() => material.value?.missingSections || [])
const contentSource = computed(() => material.value?.contentSource || 'live')
const payloadSchemaVersion = computed(() => material.value?.payloadSchemaVersion || '')
/** 册子是否已冻结（有快照但可能未封存全部段落，v1 也算） */
const hasSnapshot = computed(
  () => contentSource.value !== 'live' || missingSections.value.length > 0
)

/**
 * 后端提示语
 *
 * 整页实时（contentSource=live）且缺段非空时，后端那两条提示与页头横幅说的是同一件事，
 * 一起显示就是三行重复的黄条；这种情形下交给横幅，其余情形照常如实转达。
 */
const materialNotes = computed(() => {
  const all = material.value?.notes || []
  if (contentSource.value === 'live' && missingSections.value.length > 0) return []
  return all
})

/** 段来源：'snapshot' 定格 / 'live' 实时 */
function srcOf(key) {
  return sections.value[key] || 'live'
}

/**
 * 段落角标：定格绿 / 部分定格时的未封存黄 / 其余不标
 *
 * ★ 只有 `mixed` 才给黄标：整页都实时时，每张卡都挂一个「实时数据」，
 *   页头那条说明就够了，满屏黄标反而像页面出了故障。
 */
function srcTag(key) {
  if (!material.value) return null
  if (srcOf(key) === 'snapshot') return { text: '定格数据', type: 'success' }
  if (contentSource.value === 'mixed' && missingSections.value.includes(key)) {
    return { text: '实时数据', type: 'warning' }
  }
  return null
}

/* 图 1 / 图 2 实际渲染的是哪一段：有表格就读 chartSheets，没表格才回落到 charts */
const industrySourceTag = computed(() => srcTag(sheetIndustryPresent.value ? 'chartSheets' : 'charts'))
const postSourceTag = computed(() => srcTag(sheetPostPresent.value ? 'chartSheets' : 'charts'))
const chartsSourceTag = computed(() => srcTag('charts'))
const abilitySourceTag = computed(() => srcTag('abilitySelf'))
const evidenceSourceTag = computed(() => srcTag('evidenceFiles'))

/** 页头一句化说明：整页是定格 / 部分定格 / 实时 */
const materialSourceBanner = computed(() => {
  if (!material.value) return null
  const ver = payloadSchemaVersion.value ? `（${payloadSchemaVersion.value}）` : ''
  if (contentSource.value === 'snapshot') {
    return {
      type: 'success',
      title: `本页材料为定格数据`,
      desc: '四图、产业图 / 岗位图表格、能力表、佐证附件均取自冻结快照，不随后续修改变化。'
    }
  }
  if (contentSource.value === 'mixed') {
    const miss = missingSections.value.map((k) => SECTION_LABEL[k] || k)
    return {
      type: 'warning',
      title: `部分段落为定格数据`,
      desc: miss.length
        ? `未封存：${miss.join('、')}。这些段落展示的是当前实时数据，不能作为定格时刻的依据。`
        : '部分段落取自快照，其余为实时数据。'
    }
  }
  if (hasSnapshot.value) {
    return {
      type: 'warning',
      title: '本页为实时数据（该快照未封存内容）',
      desc: '快照是早期格式，四图与能力表都没有封存，展示的是当前实时数据；如需按定格口径评审，请联系教务处重新冻结。'
    }
  }
  return {
    type: 'info',
    title: '该册子尚未冻结，本页展示为实时数据',
    desc: ''
  }
})

const abilities = computed(() => material.value?.abilitySelf || [])
/**
 * 能力表佐证按维度分组（供表格「佐证」列的回形针小标）
 *
 * ★ key 用 dimCode 而不是 dimLabel：`AbilitySelfVo` 的 dimLabel 是服务层回填的中文，
 *   字典口径一变（如「投入产出 / 办学成本」）就跟 DIMS 对不上；dimCode（faculty/course/…）
 *   才是稳定主键。
 * ★ 同一维可能有多份（台账 3 份），小标显示份数、点开列清单。
 */
const abilityEvByDim = computed(() => {
  const map = {}
  for (const f of abilityFiles.value || []) {
    const code = f.dimCode || ''
    if (!code) continue
    ;(map[code] || (map[code] = [])).push(f)
  }
  return map
})

/** 当前打开的那一维的附件清单 */
const abilityEvFiles = computed(() => {
  const code = abilityEvDim.value?.dimCode
  return code ? abilityEvByDim.value[code] || [] : []
})

/** 打开某维的佐证清单 */
function openAbilityEv(row) {
  abilityEvDim.value = row || {}
  abilityEvOpen.value = true
}

/** 清单内下载：文件名以详情接口为准（下载流里拿不到响应头文件名） */
async function downloadAbilityEv(f) {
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
 * 佐证附件汇总 = 后端聚合结果 + 前端补挂的能力表佐证（按 fileId 去重）
 *
 * 去重是必须的：老数据里仍有 `biz_id = submissionId` 的能力表附件会被后端那一支捞到，
 * 与本页补挂的结果重叠，不去重就会出现同一份文件两行。
 */
const files = computed(() => {
  const base = material.value?.evidenceFiles || []
  const sheetFiles = material.value?.chartSheetFiles || []
  const extra = abilityFiles.value || []
  const merged = base.concat(sheetFiles)
  const seen = new Set(merged.map((f) => String(f.fileId)))
  const rest = extra.filter((f) => !seen.has(String(f.fileId)))
  return rest.length ? merged.concat(rest) : merged
})
const chartTips = computed(() => charts.value.tips || [])
/** 新表格已接管产业图/岗位图时，老四图接口的“尚未挂接产业链/无内容”提示不再适用 */
const visibleChartTips = computed(() => {
  if (!sheetIndustryPresent.value && !sheetPostPresent.value) return chartTips.value
  return chartTips.value.filter((t) => !/产业链|产业图|岗位图/.test(t))
})
const hasUnstagedLinks = computed(() => !!charts.value.hasUnstagedLinks)

/** 产业图典型企业去重计数（同一企业可能挂在多个环节） */
const industryEntCount = computed(() => {
  const set = new Set()
  industryRows.value.forEach((r) => (r.enterprises || []).forEach((e) => set.add(e)))
  return set.size
})

/** 产业图折叠项 key：同一环节可能来自不同链，链 + 环节一起才唯一 */
function industryKey(row, idx) {
  if (row.linkId != null) return `${row.chainId ?? 0}-${row.linkId}`
  return `row-${idx}`
}

/** 该环节是否七个格子全空（全空时给个说明，而不是展开一片空白） */
function isEmptyRow(row) {
  return !(row.enterprises?.length || row.posts?.length || row.tasks?.length ||
    row.knowledgeModules?.length || row.skillModules?.length ||
    row.literacyModules?.length || row.courses?.length)
}

function stageLabel(code) {
  if (!code) return '未配置分段'
  return STAGE_LABEL[code] || code
}

/** 链段标签色统一取 `utils/sztbDict#chainStageTagType`（上游绿 / 中游蓝 / 下游橙 / 未配置灰）。
 *  本页原先自存一份「上游蓝 / 中游橙 / 下游绿」的反色映射，与四图岗位图撞口径，已删。 */

const materialSub = computed(() => (materialDenied.value ? '评审材料接口不可用或册子未分派给本人' : ''))

/* ---------------- 图 3 / 图 4：招生（P07）与就业（P08） ----------------
 * 数据直接来自 charts.enroll / charts.employ（后端 ImpTrendVo[]），
 * 经 trendFromVoList 转成与 buildTrend 一致的结构后复用图表装配。
 * ★ 空态要分清「材料没取到」和「专业没数据」，含糊成一句「暂无数据」最容易误导排查。
 */
const enrollTrend = computed(() => trendFromVoList(charts.value.enroll, 'P07'))
const employTrend = computed(() => trendFromVoList(charts.value.employ, 'P08'))

const enrollOption = computed(() => buildTrendLineOption(enrollTrend.value))
const employOption = computed(() => buildTrendLineOption(employTrend.value))
const enrollKpis = computed(() => kpiOf(enrollTrend.value))
const employKpis = computed(() => kpiOf(employTrend.value))

const enrollSub = computed(() =>
  materialDenied.value
    ? '评审材料接口不可用，无法读取招生图'
    : '该专业尚无招生指标数据（需教务处在「导入管理」上传后入库）'
)
const employSub = computed(() =>
  materialDenied.value
    ? '评审材料接口不可用，无法读取就业图'
    : '该专业尚无就业指标数据（需教务处在「导入管理」上传后入库）'
)

/** 趋势 → KPI 卡（取最新一年值；评分页紧凑排布） */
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

const canSubmit = computed(
  () =>
    !!scaleVersion.value &&
    form.commentText.trim().length > 0 &&
    form.commentText.trim().length >= minComment.value
)

/** 评语不达标时的提示文案；达标返回空串（与量表缺失的提示分开，避免张冠李戴） */
const commentTip = computed(() => {
  const len = form.commentText.trim().length
  if (commentUnlimited.value) return len > 0 ? '' : '请填写评语后再提交'
  return len >= minComment.value ? '' : `评语未达 ${minComment.value} 字，无法提交`
})

const headSub = computed(() => {
  const code = assign.value?.assignCode || assignId
  const major = assign.value?.majorName
    ? ` · ${assign.value.majorName}${assign.value.majorId ? `（${assign.value.majorId}）` : ''}`
    : ''
  return `任务 ${code}${major} · 五维锚点评分`
})

/* ---------------- 工具 ---------------- */

/**
 * 字典值 → 中文标签：字典接口优先、静态表兜底、最后才回落原始码。
 * 详 `utils/voDictLabel.js` 头部（为什么这页需要兜底）。
 */
function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return '—'
  return labelFromDict(dicts[type], value) || fallbackLabel(type, value) || String(value)
}

function formatDateTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}
function formatSize(bytes) {
  if (bytes == null) return '—'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/* ---------------- 佐证附件预览 ----------------
 * 受控下载 `/sztb/file/download/{fileId}`（BizFileController#download）需要登录令牌，
 * 且响应恒为 `application/octet-stream` ⇒ **不能**把 fileUrl 直接塞进 img/iframe 的 src
 * （不带 Authorization 头会 401），必须先用 downloadBizFile() 取回 Blob，
 * 再按扩展名补上真实 MIME 后 createObjectURL —— PDF 尤其依赖 MIME 才会走浏览器内置阅读器。
 * 令牌由 request 拦截器自动带上；blob 走的是「直接返回 res.data」分支，
 * 失败时后端把 JSON（HTTP 200 + code=403，或 404/500）也包成 Blob ⇒ 必须自己 blobValidate 判。
 *
 * ★ 2026-11-05：图片 / PDF / Excel / Word 的类型判定与解析统一收到
 *   `utils/attachPreview.js`（企业佐证弹窗那边也用它），本页只负责取数和渲染。
 */
const previewExtLabel = computed(() => (extOf(previewFile.value) || '未知').toUpperCase())
/** Excel 预览：多工作表 → 页签切换 */
const previewSheets = ref([])
const sheetActive = ref('')
const previewSheetHtml = computed(() => {
  const cur = previewSheets.value.find((s) => s.name === sheetActive.value)
  return cur ? cur.html : ''
})
/** Word 预览：mammoth 转出来的 HTML */
const previewWordHtml = ref('')
const previewWordNote = ref('')

/** 释放上一次的 objectURL，避免多次预览同一弹窗累积内存 */
function revokePreviewUrl() {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = ''
  }
}

/** 取附件二进制；后端错误也走 blob 通道，这里扒出真实 msg 而不是把 JSON 当图片渲染 */
async function fetchAttachBlob(f) {
  const blob = await downloadBizFile(f.fileId)
  if (blobValidate(blob)) return blob
  let msg = '附件读取失败'
  try {
    const parsed = JSON.parse(await blob.text())
    msg = parsed.msg || (parsed.code === 403 ? '当前账号无附件下载权限（sztb:file:download）' : msg)
  } catch (e) {
    // 解析不出就沿用兜底文案
  }
  throw new Error(msg)
}

/**
 * 点击附件 → 弹窗预览
 *
 * 图片 / PDF 走 objectURL；Excel 用 SheetJS 转表格；Word 用 mammoth 转 HTML；
 * 其余格式（.doc / .zip …）不做无谓下载，直接给下载出口。
 */
async function openPreview(f) {
  if (!f?.fileId) return
  revokePreviewUrl()
  previewFile.value = f
  previewError.value = ''
  previewSheets.value = []
  sheetActive.value = ''
  previewWordHtml.value = ''
  previewWordNote.value = ''

  const ext = extOf(f)
  const kind = previewKindOf(ext)
  previewKind.value = kind
  previewOpen.value = true
  if (kind === 'other') return

  previewLoading.value = true
  try {
    const blob = await fetchAttachBlob(f)
    if (kind === 'image' || kind === 'pdf') {
      previewUrl.value = URL.createObjectURL(new Blob([blob], { type: mimeOf(ext) }))
    } else if (kind === 'sheet') {
      const sheets = await sheetsFromBlob(blob)
      previewSheets.value = sheets
      sheetActive.value = sheets[0]?.name || ''
      if (!sheets.length) previewError.value = '该表格没有可显示的工作表'
    } else if (kind === 'word') {
      const res = await docxFromBlob(blob)
      previewWordHtml.value = res.html
      previewWordNote.value = res.messages.length
        ? '部分样式（字号 / 页边距 / 批注）未在预览中还原，需要原样版式请下载。'
        : ''
      if (!res.html) previewError.value = '该 Word 文档没有可显示的正文'
    }
  } catch (e) {
    previewError.value = e?.message || '附件加载失败'
  } finally {
    previewLoading.value = false
  }
}

/** 弹窗关闭时清干净：URL 必须 revoke，否则 blob 常驻内存 */
function closePreview() {
  revokePreviewUrl()
  previewFile.value = null
  previewKind.value = ''
  previewError.value = ''
  previewSheets.value = []
  sheetActive.value = ''
  previewWordHtml.value = ''
  previewWordNote.value = ''
}

/** 弹窗内「下载」——不受是否可预览影响，图片/PDF/Office 一律能落盘 */
function downloadPreviewFile() {
  const f = previewFile.value
  if (!f?.fileId || downloading.value) return
  downloading.value = true
  fetchAttachBlob(f)
    .then((blob) => {
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = f.fileName || 'attachment'
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      URL.revokeObjectURL(url)
    })
    .catch((e) => {
      proxy.$modal.msgError(e?.message || '附件下载失败')
    })
    .finally(() => {
      downloading.value = false
    })
}

/* ---------------- 载入 ---------------- */

/**
 * 补挂能力表佐证（见 `abilityFiles` 顶部的口径说明）
 *
 * 逐维度一次请求（5 维 ⇒ 5 次），量级固定、可接受。
 * 每条附件打上 `dimLabel`，供汇总列表显示「哪一维的佐证」。
 * 单维失败只丢该维，不拖垮整页 —— 评审专家看得到其他材料比整块报错有用。
 *
 * @param {Array} list material.abilitySelf（后端 AbilitySelfVo[]）
 */
async function loadAbilityEvidence(list) {
  const rows = (list || []).filter((r) => r && r.id)
  if (!rows.length) {
    abilityFiles.value = []
    return
  }
  const collected = []
  await Promise.all(
    rows.map(async (r) => {
      const dimLabel =
        r.dimLabel || DIMS.find((d) => d.key === r.dimCode)?.label || r.dimCode || ''
      // dimCode / dimId 供表格「佐证」列按维度聚合成小标（dimId 是自评行 id，排查时能直接对库）
      const dimMeta = { dimLabel, dimCode: r.dimCode || '', dimId: r.id }
      let items = []
      try {
        const res = await listBizFile({
          bizType: 'ability_evidence',
          bizId: r.id,
          pageNum: 1,
          pageSize: 100
        })
        items = (res.data?.rows || []).map((f) => ({ ...f, ...dimMeta }))
      } catch (e) {
        items = []
      }
      // 子表登记了、但 biz_file 列表没返回的（口径漂移的兜底）：按 fileId 单独补名
      const missing = (r.evidenceFileIds || []).filter(
        (id) => !items.some((f) => String(f.fileId) === String(id))
      )
      for (const id of missing) {
        try {
          const meta = await getBizFile(id)
          if (meta?.data) items.push({ ...meta.data, ...dimMeta })
        } catch (e) {
          /* 单份取不到就跳过 */
        }
      }
      collected.push(...items)
    })
  )
  abilityFiles.value = collected
}

async function load() {
  loading.value = true
  try {
    // ① 任务详情（sztb:assign:query，专家有权限，失败即报错——没有它页面无意义）
    const assignRes = await getReviewAssign(assignId)
    assign.value = assignRes.data || null

    // ② 量表与锚点（silent 降级：专家未授 sztb:anchorScale:list）
    const scaleRes = await listAnchorScale({ pageNum: 1, pageSize: 500 }, true).catch(() => null)
    scaleRows.value = (scaleRes?.rows || []).filter((r) => r.status == null || String(r.status) === '0')

    // ②-补 评语字数口径（sztb:score:list，专家有权限）：取不到就沿用 50 兜底，不阻断页面
    const ruleRes = await getScoreCommentRule().catch(() => null)
    if (ruleRes?.data) {
      const min = Number(ruleRes.data.minLength)
      minComment.value = Number.isFinite(min) ? min : 50
      commentUnlimited.value = minComment.value <= 0
    }

    // ③ 评审材料聚合：四图 + 能力表 + 佐证一次取回
    //    （sztb:expert:query + 行级守卫：专家只能看分派给自己的册子）
    const submissionId = assign.value?.submissionId
    if (submissionId) {
      const materialRes = await getExpertMaterial(submissionId, true).catch(() => null)
      material.value = materialRes?.data || null
      materialDenied.value = !material.value
      // ③-补 能力表佐证前端补挂（后端汇总 SQL 的能力表分支口径已过期，见 abilityFiles 注释）
      await loadAbilityEvidence(material.value?.abilitySelf)
    } else {
      material.value = null
      materialDenied.value = true
      abilityFiles.value = []
    }

    // ④ 已有评分（未评 data=null）
    const scoreRes = await getScoreByAssign(assignId).catch(() => null)
    score.value = scoreRes?.data || null
    if (score.value) {
      // 已评：按 dimCode 回填档位，评语/引用一并回显
      ;(score.value.dims || []).forEach((d) => {
        if (d?.dimCode && DIMS.some((x) => x.key === d.dimCode)) {
          form.dims[d.dimCode] = d.anchorLevel ?? form.dims[d.dimCode]
        }
      })
      form.commentText = score.value.commentText || ''
      form.commentRef = score.value.commentRef || ''
    }
  } catch (e) {
    assign.value = null
  } finally {
    loading.value = false
  }
}

/* ---------------- 写入 ---------------- */

function buildDims() {
  return DIMS.map((d) => ({
    dimCode: d.key,
    anchorLevel: Number(form.dims[d.key]) || 0,
    scaleVersion: scaleVersion.value
  }))
}

/** 五维等权本地试算：仅为让专家对档位有个直观感受，不是服务端口径 */
function doPreview() {
  const levels = DIMS.map((d) => Number(form.dims[d.key]) || 0)
  const avg = levels.reduce((a, b) => a + b, 0) / DIMS.length
  preview.value = avg.toFixed(2)
}

/** 提交评分：先落库（新增或修改），再 submit 锁定 —— 与后端「暂存 → 提交」两步一致 */
async function doSubmit() {
  if (!canSubmit.value) return
  submitting.value = true
  try {
    const payload = {
      dims: buildDims(),
      commentText: form.commentText,
      commentRef: form.commentRef || undefined
    }
    let scoreId = score.value?.scoreId
    if (!scoreId) {
      const res = await addScore({ assignId, ...payload })
      scoreId = res.data?.scoreId
    } else {
      await updateScore({ scoreId, ...payload })
    }
    if (!scoreId) throw new Error('未取得评分ID，无法提交')

    await submitScore(scoreId)
    proxy.$modal.msgSuccess('评分已提交并锁定')
    await load()
  } catch (e) {
    // 失败原因由全局拦截器弹出（后端 msg 为中文）
  } finally {
    submitting.value = false
  }
}

function back() {
  router.push('/review/tasks')
}

load()
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 8px;
}

.banner {
  margin-bottom: 12px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px 24px;
}

.info-item {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.info-item .lbl {
  color: var(--mju-text-secondary);
  font-size: 13px;
  white-space: nowrap;
}

.info-item .val {
  font-size: 14px;
  font-weight: 500;
}

.card-head-extra {
  margin-left: auto;
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* 产业图：一个环节一行，格子里是「小标题 + 一串标签」 */
.cell-group {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 3px 0;
  font-size: 13px;
  line-height: 1.9;
}

.cell-label {
  flex: none;
  min-width: 84px;
  color: var(--mju-text-secondary);
}

.cell-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 6px;

  .el-tag {
    margin: 0;
  }
}

/* 岗位图：数组列 */
.tag-cell {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;

  .el-tag {
    margin: 0;
  }
}

.ml8 {
  margin-left: 8px;
}

/* 评分区（材料之后、页面最底部）：左五维锚点、右总分与评语 */
.score-body {
  display: flex;
  align-items: flex-start;
  gap: 32px;
}

.score-dims {
  flex: 1;
  min-width: 0;
}

.score-col {
  flex: 0 0 380px;
  min-width: 0;
  padding-left: 24px;
  border-left: 1px dashed #e8edf4;
}

/* 窄屏（<1100）退回上下排：右侧 380px 与五维并排会把两栏都挤变形 */
@media (max-width: 1100px) {
  .score-body {
    flex-direction: column;
    gap: 16px;
  }

  .score-col {
    flex: none;
    width: 100%;
    padding-left: 0;
    padding-top: 16px;
    border-top: 1px dashed #e8edf4;
    border-left: none;
  }
}

.dim-collapse {
  border-top: none;
  border-bottom: none;

  :deep(.el-collapse-item__header) {
    background: transparent;
    border-bottom: none;
    padding: 6px 0;
  }

  :deep(.el-collapse-item) {
    border-bottom: 1px dashed #e8edf4;
  }

  :deep(.el-collapse-item__wrap),
  :deep(.el-collapse-item__content) {
    background: transparent;
    border-bottom: none;
  }

  :deep(.el-collapse-item__header) {
    display: flex;
    align-items: center;
    gap: 10px;
  }
}

.dim-label {
  font-weight: 600;
  font-size: 14px;
  white-space: nowrap;
}

.dim-rate {
  margin-left: 4px;

  :deep(.el-rate__icon) {
    font-size: 20px;
    margin-right: 2px;
  }
}

.dim-current {
  margin-left: auto;
  padding-right: 4px;
  font-size: 12px;
  color: var(--mju-text-secondary);
}

.dim-tip {
  font-size: 12px;
  line-height: 1.7;
  color: var(--mju-text-secondary);
}

.range-hint {
  color: var(--mju-text-muted);
}

.muted {
  color: var(--mju-text-muted);
}

/* 「未设置」这类**非错误的空值**：降权显示但仍可读，虚线下划线提示可悬停看原因 */
.sub-hint {
  cursor: help;
  text-decoration: underline dotted;
  text-underline-offset: 3px;
}

.score-form {
  margin-top: 0;
}

.total-level {
  font-size: 18px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.form-hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.action-row {
  display: flex;
  align-items: center;
}

.block-hint {
  margin: 8px 0 0;
  font-size: 12px;
  color: #f53f3f;
}

.preview-card {
  margin-top: 12px;
  border: 1px solid #e5e7eb;
  box-shadow: none;

  :deep(.el-card__body) {
    padding: 12px 14px;
    font-size: 13px;
  }

  p {
    margin: 4px 0;
  }
}

.attach-list {
  list-style: none;
  padding: 0;
  margin: 0;

  li {
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 5px 0;
  }
}

/* 附件行可点：整行做热区，hover 时给底 + 把「预览」点亮，别只让文件名可点。
   选择器要压过 `.attach-list li`（0,1,1），否则 padding 被吃掉。 */
.attach-list .attach-item {
  cursor: pointer;
  border-radius: 4px;
  padding: 6px 8px;
  transition: background-color 0.15s ease;

  &:hover,
  &:focus-visible {
    background-color: var(--el-color-primary-light-9);
    outline: none;

    .file-action {
      color: var(--el-color-primary);
      opacity: 1;
    }
  }
}

.file-action {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  color: var(--mju-text-muted);
  opacity: 0;
  transition: opacity 0.15s ease;
}

/* 能力表「佐证」列的回形针小标：与 charts.vue 同一套视觉（蓝、紧贴维度名右侧） */
.dim-ev {
  margin-left: 4px;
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

.cell-empty {
  color: var(--mju-text-muted);
}

/* 能力表佐证清单（弹窗内）：整行可点预览 */
.ability-ev-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.ability-ev-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 4px;
  cursor: pointer;
  transition: background-color 0.15s ease;

  &:hover,
  &:focus-visible {
    background-color: var(--el-color-primary-light-9);
    outline: none;

    .ability-ev-action {
      opacity: 1;
    }
  }
}

.ability-ev-icon {
  flex: none;
  color: var(--el-color-primary);
}

.ability-ev-name {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ability-ev-size {
  flex: none;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.ability-ev-action {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 12px;
  color: var(--el-color-primary);
  opacity: 0;
  transition: opacity 0.15s ease;
}

.attach-preview-body {
  min-height: 320px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview-image {
  width: 100%;
  max-height: 70vh;
  cursor: zoom-in;
}

.preview-frame {
  width: 100%;
  height: 70vh;
  border: 0;
}

/* PDF：iframe 占满，下面留一条「白屏怎么办」的出口 */
.preview-pdf {
  width: 100%;
  align-self: stretch;
}

.preview-pdf-tip {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  text-align: right;
}

/* Excel：多工作表页签 + 可横向滚动的表格 */
.preview-sheet {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
}

.sheet-tabs {
  position: sticky;
  top: 0;
  z-index: 1;
  background: #fff;
}

.sheet-html {
  padding-bottom: 4px;

  :deep(table) {
    border-collapse: collapse;
    font-size: 12px;
    white-space: nowrap;

    td,
    th {
      border: 1px solid var(--el-border-color-lighter, #ebeef5);
      padding: 3px 6px;
    }

    tr:nth-child(1) td {
      background: #f5f8ff;
      font-weight: 600;
    }
  }
}

/* Word：mammoth 转出的结构（标题 / 段落 / 表格），保留基本排版 */
.preview-word {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
  padding: 4px 8px;
}

.word-html {
  font-size: 14px;
  line-height: 1.8;
  color: var(--mju-text-primary);

  :deep(h1),
  :deep(h2),
  :deep(h3) {
    margin: 12px 0 8px;
    line-height: 1.4;
  }

  :deep(p) {
    margin: 6px 0;
  }

  :deep(table) {
    border-collapse: collapse;
    margin: 8px 0;

    td,
    th {
      border: 1px solid var(--el-border-color-lighter, #ebeef5);
      padding: 4px 8px;
    }
  }

  :deep(img) {
    max-width: 100%;
  }
}

.preview-word-note {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.preview-fallback {
  text-align: center;
  padding: 48px 16px;
  color: var(--mju-text-muted);

  .preview-fallback-icon {
    font-size: 42px;
    color: var(--el-color-warning);
  }

  .preview-fallback-title {
    margin: 12px 0 4px;
    font-size: 14px;
    color: var(--mju-text-primary, #303133);
  }

  .preview-fallback-sub {
    margin: 2px 0;
    font-size: 12px;
  }
}

.file-name {
  font-size: 13px;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 能力表佐证补挂时多出来的「维度」小标，别让它抢文件名的宽度 */
.file-dim {
  flex-shrink: 0;
}

.file-size {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--mju-text-muted);
}
</style>
