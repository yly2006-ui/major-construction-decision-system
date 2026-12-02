<!--
  岗位图（对应 v2 MVP P06 `ProfilePost.vue` + F02 `FillPosition.vue`）

  数据源：模块 04 填报已落地（`ruoyi-sztb/.../fill/`），岗位图是「提报册子」下的子资源。
  加载链路（刻意避开 `sztb:submission:query` 的角色限制，理由同产业图页）：
    1. GET /sztb/fill/submission/list?majorId=N   取该专业的册子（多批次时页内可切换）
    2. GET /sztb/fill/industryMap/list            取**本册子已挂接的链** —— 岗位的「所属链」只能从
       这里选（BR-FILL-03：岗位必须挂在本册子已挂接的链上），所以它不是可选项而是必读项
    3. GET /sztb/fill/postMap/list + GET /sztb/fill/postMap/{postId}
       列表不回填样本企业（避免 N+1）→ 逐条补明细拿 enterprises
    4. GET /sztb/fill/postCourseMap/list?postId=  每岗的「岗位 → 能力点 → 课程」三级映射
    5. GET /sztb/fill/submission/detail/{id}      **可选**：运行时阈值 / 填报进度 / 预检报告

  ★ 三级映射**画在岗位卡片内部**（展开面板），不做成平铺全表：映射行天然属于某一个岗位
    （(post_id, cap_id, course_id) 唯一），摊平后用户看不出「这条缺口是谁的」。
  ★ 佐证附件：产业图的证据企业有 `fileId/fileUrl` 写入端点，**岗位样本企业没有** ——
    PostEnterpriseBatchCreate 只收 { postId, entIds }，后端不给改 file_id 的入口，
    所以「样本企业佐证」这一列是只读展示（有值才显示），不在页面上做上传。
  ★ 岗位名不可改（PostMapUpdate 不含 postName）：(submission_id, post_name) 是唯一键，
    要改名只能删旧增新 —— 页面把已保存行的名称置为只读并说明原因。
  ★ courseId = 0 是「暂无对应课程」的哨兵值（库里 NOT NULL DEFAULT 0）。
    `/options/course` **自身下发**哨兵项（data[0] = courseId 0），页面防重复兜底：
    后端没给才补（见 courseSelectOptions）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: `/profile/${majorId}` }">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>岗位图</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">岗位图</h2>
      </div>
      <p class="mju-head-sub">
        {{ displayMajorName }} · 核心岗位、样本企业与「岗位 → 能力点 → 课程」三级映射
      </p>
    </div>

    <!-- ===== 册子状态 ===== -->
    <div v-if="submission" class="page-card status-card">
      <div class="status-row">
        <div class="status-main">
          <el-tag :type="statusTag" effect="light" size="large">{{ statusLabel }}</el-tag>
          <span class="st-batch">{{ submission.batchName || '批次 #' + submission.batchId }}</span>
          <span class="st-dot">·</span>
          <span class="st-sub">{{ submission.yearName || '—' }}</span>
          <span class="st-dot">·</span>
          <span class="st-sub mono">{{ submission.batchName || '—' }}</span>
        </div>
        <div class="status-side">
          <el-select
            v-if="submissions.length > 1"
            v-model="submissionId"
            size="small"
            class="batch-picker"
            @change="onSwitchSubmission"
          >
            <el-option
              v-for="s in submissions"
              :key="s.submissionId"
              :value="s.submissionId"
              :label="(s.batchName || '批次 #' + s.batchId) + '（' + (s.statusLabel || s.status) + '）'"
            />
          </el-select>
          <el-button size="small" plain :icon="Refresh" :loading="loading" @click="reload">刷新</el-button>
        </div>
      </div>

      <div class="status-meta">
        <span>负责人：{{ submission.ownerName || '未认领' }}</span>
        <span>岗位数：{{ posts.length }}</span>
        <span>本册子已挂接链：{{ chainsOfSubmission.length }}</span>
        <span>内容版本：v{{ submission.contentVersion ?? 1 }}</span>
        <span>最近提交：{{ formatDateTime(submission.lastSubmitTime) }}</span>
      </div>

      <div v-if="progressSteps.length" class="status-progress">
        <div class="pg-head">
          <span class="pg-title">填报进度</span>
          <el-progress :percentage="progressPercent" :stroke-width="8" class="pg-bar" />
        </div>
        <state-stepper :stages="progressSteps" :current="currentStepKey" />
      </div>
    </div>

    <el-alert v-if="submission && !canEdit" type="warning" :closable="false" show-icon class="tip">
      <template #title>{{ readOnlyReason }}</template>
    </el-alert>

    <el-alert v-if="loadError" type="warning" :closable="false" show-icon class="tip" :title="loadError" />

    <div v-if="!loading && !submission" class="page-card">
      <empty-state
        :text="yearEmpty ? '本学年暂无该专业的提报册子' : '未找到该专业的提报册子'"
        :sub="
          yearEmpty
            ? '本专业在顶部选中的这个学年里没有册子。请用顶部学年切换器换一个学年，或联系教务处按批次派发。'
            : '册子由专业负责人在填报工作台发起，或由教务处按批次批量生成'
        "
      />
    </div>

    <!-- ===== 提交预检报告 ===== -->
    <div v-if="blocks.length || warns.length" class="page-card check-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><WarningFilled /></el-icon></span>
        <h3 class="card-title">提交预检</h3>
        <div class="card-head-extra">
          <el-tag v-if="blocks.length" type="danger" size="small" effect="light">
            硬校验未通过 {{ blocks.length }} 项
          </el-tag>
          <el-tag v-else type="success" size="small" effect="light">硬校验通过</el-tag>
          <el-tag v-if="warns.length" type="warning" size="small" effect="light">
            软提醒 {{ warns.length }} 项
          </el-tag>
          <el-button size="small" plain :loading="checking" @click="runCheck">重新预检</el-button>
        </div>
      </div>
      <ul class="check-list">
        <li v-for="(it, i) in checkItems" :key="it.code + '-' + i" :class="'lv-' + (it.level || '').toLowerCase()">
          <span class="ck-dot"></span>
          <span class="ck-msg">{{ it.message }}</span>
          <span v-if="it.target" class="ck-target">{{ targetLabel(it.target) }}</span>
          <span class="ck-code">{{ it.code }}</span>
        </li>
      </ul>
    </div>

    <!-- ===== 核心岗位清单 ===== -->
    <div v-if="submission" class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><User /></el-icon></span>
        <h3 class="card-title">
          核心岗位清单
          <span class="card-title-sub">（每岗须关联样本企业 ≥{{ sampleMin }} 家，不足只黄标不阻断）</span>
        </h3>
        <div class="card-head-extra">
          <el-tag size="small" :type="sampleOkCount === posts.length && posts.length ? 'success' : 'warning'" effect="light">
            样本达标 {{ sampleOkCount }} / {{ posts.length }}
          </el-tag>
          <el-button v-if="canEdit" type="primary" size="small" :icon="Plus" @click="addPost">新增岗位</el-button>
        </div>
      </div>

      <empty-state
        v-if="!posts.length"
        text="尚未填写核心岗位"
        :sub="canEdit
          ? '至少添加 1 个核心岗位：岗位名称 + 所属链与环节 + 学历需求 + 典型工作任务 + 数据来源'
          : '本册子暂无岗位数据'"
      />

      <div v-else class="pos-list">
        <div v-for="p in posts" :key="p._key" class="pos-item">
          <!-- 岗位信息行 -->
          <div class="pos-row">
            <div class="pos-row-main">
              <div class="pos-field">
                <label class="pos-label">岗位名称</label>
                <el-input
                  v-if="canEdit && !p.postId"
                  v-model="p.postName"
                  placeholder="岗位名称"
                  maxlength="150"
                  @change="p._dirty = true"
                />
                <span v-else class="plain-text strong">{{ p.postName || '—' }}</span>
                <!-- <span v-if="canEdit && p.postId" class="field-hint">
                  菜单内不可改名（唯一键约束），需改名请删旧增新
                </span> -->
              </div>

              <div class="pos-field">
                <label class="pos-label">所属链</label>
                <el-select
                  v-if="canEdit"
                  v-model="p.chainId"
                  placeholder="选本册子已挂接的链"
                  clearable
                  style="width: 100%"
                  @change="onPostChainChange(p)"
                >
                  <el-option
                    v-for="c in chainsOfSubmission"
                    :key="c.chainId"
                    :value="c.chainId"
                    :label="c.chainName"
                  />
                </el-select>
                <span v-else-if="p.chainName" class="plain-text">{{ p.chainName }}</span>
                <span v-else class="muted">—</span>
              </div>

              <div class="pos-field">
                <label class="pos-label">链上环节</label>
                <el-select
                  v-if="canEdit"
                  v-model="p.linkId"
                  placeholder="选环节"
                  clearable
                  :disabled="!p.chainId"
                  style="width: 100%"
                  @change="p._dirty = true"
                >
                  <el-option
                    v-for="l in linkOptionsOf(p.chainId)"
                    :key="l.linkId"
                    :value="l.linkId"
                    :label="l.linkName"
                  >
                    <span class="opt-name">{{ l.linkName }}</span>
                    <el-tag v-if="l.__linked" size="small" type="success" effect="plain" class="opt-flag">
                      已切入
                    </el-tag>
                  </el-option>
                </el-select>
                <span v-else-if="p.linkName" class="plain-text">{{ p.linkName }}</span>
                <span v-else class="muted">—</span>
              </div>

              <div class="pos-field">
                <label class="pos-label">学历需求</label>
                <el-select
                  v-if="canEdit"
                  v-model="p.eduReq"
                  placeholder="学历需求"
                  clearable
                  style="width: 100%"
                  @change="p._dirty = true"
                >
                  <el-option
                    v-for="d in optionsWithFallback(eval_post_edu_req, 'eval_post_edu_req')"
                    :key="d.value"
                    :value="d.value"
                    :label="d.label"
                  />
                </el-select>
                <el-tag
                  v-else-if="p.eduReq"
                  :type="tagOf(eval_post_edu_req, p.eduReq)"
                  size="small"
                  effect="light"
                >
                  {{ p.eduReqLabel || labelOf(eval_post_edu_req, p.eduReq, 'eval_post_edu_req') }}
                </el-tag>
                <span v-else class="muted">—</span>
              </div>

              <div class="pos-field is-wide">
                <label class="pos-label">典型工作任务</label>
                <el-input
                  v-if="canEdit"
                  v-model="p.postTaskDesc"
                  placeholder="如：嵌入式固件的设计、编码与联调"
                  maxlength="1000"
                  @change="p._dirty = true"
                />
                <span v-else class="muted">{{ p.postTaskDesc || '—' }}</span>
              </div>

              <div class="pos-field is-wide">
                <label class="pos-label">岗位需求趋势</label>
                <el-input
                  v-if="canEdit"
                  v-model="p.trendText"
                  placeholder="如：新岗位 / 稳定 / 需求量上升"
                  maxlength="600"
                  @change="p._dirty = true"
                />
                <span v-else class="muted">{{ p.trendText || '—' }}</span>
              </div>

              <div class="pos-field is-wide">
                <label class="pos-label">
                  数据来源
                  <span class="pos-label-sub">（≥{{ sourceKindsMin }} 类判定证据充分）</span>
                </label>
                <el-select
                  v-if="canEdit"
                  v-model="p.sourceFlagList"
                  multiple
                  placeholder="企业调研 / 招聘平台数据 / 校友访谈"
                  style="width: 100%"
                  @change="p._dirty = true"
                >
                  <el-option
                    v-for="d in optionsWithFallback(eval_post_source, 'eval_post_source')"
                    :key="d.value"
                    :value="d.value"
                    :label="d.label"
                  />
                </el-select>
                <div v-else class="tag-list">
                  <el-tag
                    v-for="sf in p.sourceFlagList || []"
                    :key="sf"
                    size="small"
                    :type="tagOf(eval_post_source, sf)"
                    effect="light"
                  >
                    {{ labelOf(eval_post_source, sf, 'eval_post_source') }}
                  </el-tag>
                  <span v-if="!(p.sourceFlagList || []).length" class="muted">—</span>
                </div>
              </div>
            </div>

            <div class="pos-row-side">
              <span class="count-chip" :class="(p.enterprises || []).length >= sampleMin ? 'is-ok' : 'is-warn'">
                {{ (p.enterprises || []).length }} 家
              </span>
              <span class="status-chip" :class="p.sampleOkFlag === '1' ? 'is-done' : 'is-pending'">
                {{ p.sampleOkFlag === '1' ? '样本达标' : '样本不足' }}
              </span>
              <span v-if="p.sourceEnoughFlag === '1'" class="status-chip is-done">来源充分</span>
            </div>

            <div class="pos-row-actions">
              <el-button v-if="canEdit" type="primary" link :loading="p._saving" @click="savePost(p)">
                {{ p.postId ? '保存' : '保存岗位' }}
              </el-button>
              <span v-if="canEdit && p._dirty" class="field-hint is-warn">有未保存的修改</span>
              <el-button type="primary" link @click="toggleExpand(p)">
                {{ p._expanded ? '收起' : '展开映射与样本' }}
              </el-button>
              <el-button v-if="canEdit" type="danger" link @click="removePost(p)">删除</el-button>
            </div>
          </div>

          <!-- 三级映射 + 样本企业（2.3 起默认展开，随岗位行常显；右侧「收起」可折叠） -->
          <div v-show="p._expanded" class="mapping-panel">
            <div v-if="!p.postId" class="field-hint is-warn">
              该岗位尚未保存，三级映射与样本企业都要挂在已落库的岗位上 —— 请先点「保存岗位」。
            </div>

            <template v-else>
              <div class="mapping-title">
                <span class="mapping-title-bar"></span>
                <span class="mapping-title-text">
                  岗位 → 能力点 → 课程 · {{ p.postName || '岗位' }}
                </span>
                <div class="mt-extra">
                  <el-tag v-if="gapCountOf(p) " type="danger" size="small" effect="light">
                    缺口 {{ gapCountOf(p) }} 条
                  </el-tag>
                </div>
              </div>

              <el-table :data="mapsOf(p)" size="small" class="pos-table" :empty-text="'暂无能力点映射，请添加'">
                <el-table-column label="能力点" min-width="200">
                  <template #default="{ row }">
                    <el-select
                      v-if="canEdit"
                      v-model="row.capId"
                      filterable
                      placeholder="选能力点"
                      style="width: 100%"
                      @change="onCapChange(row)"
                    >
                      <el-option-group
                        v-for="g in capGroups"
                        :key="g.type"
                        :label="g.label"
                      >
                        <el-option
                          v-for="c in g.items"
                          :key="c.capId"
                          :value="c.capId"
                          :label="c.capName"
                        >
                          <div class="opt-row">
                            <span>{{ c.capName }}</span>
                            <el-tag v-if="c.__public" size="small" type="info" effect="plain">公共</el-tag>
                          </div>
                        </el-option>
                      </el-option-group>
                    </el-select>
                    <span v-else class="plain-text">{{ row.capName || row.capNameSnap || '—' }}</span>
                  </template>
                </el-table-column>

                <el-table-column label="对应课程" min-width="190">
                  <template #default="{ row }">
                    <el-select
                      v-if="canEdit"
                      v-model="row.courseId"
                      filterable
                      style="width: 100%"
                      @change="onCourseChange(row)"
                    >
                      <el-option
                        v-for="d in courseSelectOptions"
                        :key="d.courseId"
                        :value="d.courseId"
                        :label="d.courseName"
                      >
                        <div class="opt-row">
                          <span>{{ d.courseName }}</span>
                          <el-tag v-if="d.__public" size="small" type="info" effect="plain">公共</el-tag>
                        </div>
                      </el-option>
                    </el-select>
                    <span v-else class="plain-text">
                      {{ row.courseId ? (row.courseName || row.courseNameSnap || '—') : '暂无对应课程' }}
                    </span>
                  </template>
                </el-table-column>

                <el-table-column label="支撑程度" width="180">
                  <template #default="{ row }">
                    <el-radio-group
                      v-if="canEdit"
                      v-model="row.supportLevel"
                      size="small"
                      @change="row._dirty = true"
                    >
                      <el-radio-button
                        v-for="d in fill_support_level"
                        :key="d.value"
                        :value="d.value"
                      >
                        {{ d.label }}
                      </el-radio-button>
                    </el-radio-group>
                    <el-tag v-else :type="tagOf(fill_support_level, row.supportLevel)" size="small" effect="light">
                      {{ labelOf(fill_support_level, row.supportLevel) }}
                    </el-tag>
                  </template>
                </el-table-column>

                <el-table-column label="缺口动作" min-width="220">
                  <template #default="{ row }">
                    <el-input
                      v-if="canEdit"
                      v-model="row.gapAction"
                      :placeholder="row.supportLevel === 'gap' ? '必填：如增设 Python 数据分析模块（2027 方案）' : '支撑为「缺」时必填'"
                      maxlength="500"
                      @change="row._dirty = true"
                    />
                    <span v-else class="muted">{{ row.gapAction || '—' }}</span>
                  </template>
                </el-table-column>

                <el-table-column v-if="canEdit" label="操作" width="140" fixed="right">
                  <template #default="{ row }">
                    <el-button type="primary" link :loading="row._saving" @click="saveMapping(p, row)">保存</el-button>
                    <el-button type="danger" link @click="removeMapping(p, row)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>

              <el-button v-if="canEdit" type="primary" plain size="small" class="mini-add-btn" :icon="Plus" @click="addMapping(p)">
                添加能力点
              </el-button>

              <!-- 样本企业 -->
              <div class="mapping-subsection">
                <div class="mapping-subtitle">
                  关联样本企业
                  <span class="mapping-subtitle-sub">
                    当前 {{ (p.enterprises || []).length }} 家，≥{{ sampleMin }} 家达标
                    <template v-if="!(p.enterprises || []).length">（不足只黄标，不阻断提交）</template>
                  </span>
                </div>

                <div v-if="canEdit" class="sample-edit">
                  <el-select
                    v-model="sampleSel[p._key]"
                    multiple
                    filterable
                    placeholder="选择样本企业"
                    class="sample-select"
                  >
                    <el-option
                      v-for="e in enterpriseOptions"
                      :key="e.entId"
                      :value="e.entId"
                      :label="e.entName"
                    >
                      <span class="opt-name">{{ e.entName }}</span>
                      <span class="opt-meta">{{ e.uscc }}</span>
                    </el-option>
                  </el-select>
                  <el-button type="primary" :loading="p._savingSample" @click="saveSamples(p)">保存样本</el-button>
                  <!-- <span class="field-hint">整体替换语义：下拉里就是该岗位的全部样本；清空后保存 = 移除全部</span> -->
                </div>

                <div v-else class="tag-list">
                  <el-tag v-for="e in p.enterprises || []" :key="e.id" size="small" effect="light">
                    {{ e.entName || ('企业 #' + e.entId) }}
                  </el-tag>
                  <span v-if="!(p.enterprises || []).length" class="muted">（未选）</span>
                </div>
              </div>
            </template>
          </div>
        </div>
      </div>
    </div>

    <!-- ===== 支撑度分布 / 学历需求分布 ===== -->
    <el-row v-if="submission" :gutter="16">
      <el-col :xs="24" :lg="12">
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Connection /></el-icon></span>
            <h3 class="card-title">支撑程度分布</h3>
            <div class="card-head-extra">
              <span class="field-hint">共 {{ mappingTotal }} 条三级映射，缺口 {{ gapTotal }} 条</span>
            </div>
          </div>
          <div class="mapping-rows">
            <div v-for="d in fill_support_level" :key="d.value" class="m-row">
              <span class="m-lbl">{{ d.label }}</span>
              <el-progress
                :percentage="distPercent(d.value)"
                :stroke-width="10"
                :color="supportColor(d.value)"
              />
              <span class="m-val">{{ supportDist[d.value] || 0 }} 条</span>
            </div>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :lg="12">
        <div class="page-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><PieChart /></el-icon></span>
            <h3 class="card-title">学历需求分布</h3>
            <div class="card-head-extra">
              <el-tag v-if="eduWarnFlag" type="warning" size="small" effect="light">本科定位偏差待复核</el-tag>
            </div>
          </div>
          <empty-state v-if="!posts.length" text="暂无学历需求分布" sub="填写核心岗位后自动统计" />
          <div v-else class="mapping-rows">
            <div v-for="d in eduDist" :key="d.value" class="m-row">
              <span class="m-lbl">{{ d.label }}</span>
              <el-progress
                :percentage="d.percent"
                :stroke-width="10"
                :color="tagColor(d.tagType)"
              />
              <span class="m-val">{{ d.count }} 个岗位</span>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- ===== 学历定位复核（软提醒，不阻断） ===== -->
    <div v-if="submission && posts.length" class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><InfoFilled /></el-icon></span>
        <h3 class="card-title">学历定位复核</h3>
      </div>
      <div class="card-body-text">
        <div class="field-hint muted-hint">
          按每个岗位的「学历需求」自动复核：若本册子全部岗位都是「高中及以下 / 专科为主」，
          提示本科定位偏差复核 —— 这是**软提醒，永不阻断提交**，意在让教务处关注，不是阻止专业提交。
        </div>
        <div v-if="eduWarnFlag" class="big-hint is-warn">
          <el-icon><WarningFilled /></el-icon>
          本科定位偏差：本册子全部岗位的学历需求均为高中及以下或专科为主，请复核专业的本科培养目标定位。
        </div>
        <div v-else class="big-hint is-ok">
          <el-icon><CircleCheckFilled /></el-icon>
          学历需求分布未见异常。
        </div>
        <div v-if="biasPosts.length" class="big-hint is-warn">
          <el-icon><WarningFilled /></el-icon>
          岗位—切入环节偏离：{{ biasPosts.map((p) => p.postName).join('、') }}
          所挂环节既不是本专业产业图的切入环节、也不是增长环节，请复核岗位归属（软提醒，不卡提交）。
        </div>
      </div>
    </div>

    <!-- ===== 填报说明 ===== -->
    <div v-if="submission" class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Document /></el-icon></span>
        <h3 class="card-title">填报说明</h3>
      </div>
      <div class="card-body-text">
        <ul class="desc-list">
          <li>岗位的「所属链」只能从**本册子已挂接的产业链**中选——先去产业图挂链，再来建岗位；</li>
          <li>每岗位样本企业 ≥{{ sampleMin }} 家为达标，不足只显示黄色标记、影响评审证据分，不阻断提交；</li>
          <li>数据来源可多选：企业调研 / 招聘平台数据 / 校友访谈（≥{{ sourceKindsMin }} 类为「证据充分」，判定阈值由服务端下发）；</li>
          <li>
            三级映射的支撑程度分三级（强 / 中 / 缺）：「缺」时**缺口动作必填**，该标记会自动汇入能力表
            的课程维度缺口汇总与决策单行动项；
          </li>
          <li>岗位名不可改名（同册子唯一键）；要换链或换岗位归属请删旧增新，避免历史映射挂到错误岗位上。</li>
        </ul>
      </div>
    </div>

    <!-- ===== 底部动作 ===== -->
    <div v-if="submission" class="action-bar">
      <el-button type="primary" size="large" @click="goCapability">
        下一步：填报能力表 →
      </el-button>
      <!-- <span class="action-hint">能力表填的是五维锚点自评，与岗位图同属一份册子</span> -->
    </div>
  </div>
</template>

<script setup name="ProfilePost">
import { computed, getCurrentInstance, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { saveAs } from 'file-saver'
import {
  CircleCheckFilled,
  Connection,
  Document,
  InfoFilled,
  PieChart,
  Plus,
  Refresh,
  User,
  WarningFilled
} from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import useYearStore from '@/store/modules/year'
import EmptyState from '@/components/Mju/EmptyState.vue'
import StateStepper from '@/components/Mju/StateStepper.vue'
import { formatDateTime } from '@/utils/mju'
import { useSztbDict } from '@/utils/sztbDict'
import { DICT_LABEL_FALLBACK, fallbackLabel } from '@/utils/voDictLabel'
import { getMajor } from '@/api/sztb/org/major'
import { downloadBizFile, getBizFile } from '@/api/sztb/support/bizFile'
import { checkSubmission, listSubmission, openSubmissionDetail } from '@/api/sztb/fill/submission'
import {
  listChainLinkOptions,
  listChainOptions,
  listEnterpriseOptions,
  listIndustryMap
} from '@/api/sztb/fill/industryMap'
import {
  addPostCourseMap,
  addPostMap,
  delPostCourseMap,
  delPostMap,
  delPostSample,
  getPostMap,
  listCapabilityPointOptions,
  listCourseOptions,
  listPostCourseMap,
  listPostMap,
  replacePostSamples,
  updatePostCourseMap,
  updatePostMap
} from '@/api/sztb/fill/postMap'
/* 可编辑判定只认服务端下发（SubmissionDetailVo#editable）—— 见该文件头部的口径说明 */
import { createEditState } from '@/utils/submissionEditable'

/** 样本企业默认达标线（BR-FILL-03）；服务端下发 postSampleMin 时以服务端为准 */
const SAMPLE_MIN_FALLBACK = 3
/** 数据来源类别数默认门槛；服务端下发 postSourceKinds 时以服务端为准 */
const SOURCE_KINDS_FALLBACK = 2
/** courseId = 0 是「暂无对应课程」哨兵值（库 NOT NULL DEFAULT 0） */
const NO_COURSE = 0

const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const yearStore = useYearStore()

const { eval_post_edu_req, eval_post_source, fill_support_level, eval_submission_status, eval_cap_type } =
  useSztbDict('eval_post_edu_req', 'eval_post_source', 'fill_support_level', 'eval_submission_status', 'eval_cap_type')

const routeMajorId = computed(() => (route.params.majorId ? String(route.params.majorId) : ''))
const majorName = ref('')

const loading = ref(true)
const checking = ref(false)
const loadError = ref('')

const submissions = ref([])
const submissionId = ref(null)
const submission = ref(null)
/** 列表里有册子、但都不属于顶部选中的学年 → 空态提示切学年（不再退回全量，见 pickSubmission） */
const yearEmpty = ref(false)

/** 运行时阈值（FillRuntimeParamVo）；未下发时为 null，不用本地常量假装是服务端口径 */
const runtimeParams = ref(null)
const progress = ref(null)
const checkReport = ref(null)

const posts = ref([])
/** 本册子已挂接的链（岗位「所属链」的候选，来自产业图） */
const submissionChains = ref([])
/** 全校公用主数据 */
const chainOptions = ref([])
const enterpriseOptions = ref([])
const capabilityPoints = ref([])
const courseOptions = ref([])
/** chainId → 环节选项（按需拉取并缓存） */
const linkCache = reactive({})
/** postKey → 三级映射行数组 */
const mapsByPost = reactive({})
/** postKey → 样本企业多选缓冲 */
const sampleSel = reactive({})

/* ---------------- 权限 / 状态派生 ---------------- */

function hasPerm(code) {
  const list = userStore.permissions || []
  return list.includes('*:*:*') || list.includes(code)
}
const canWritePost = computed(() => hasPerm('sztb:postMap:add'))
const canCheck = computed(() => hasPerm('sztb:submission:query'))
/**
 * ★★ 可编辑判定**只认服务端**（`SubmissionDetailVo#editable`），不再按 `submission.status` 自算 ——
 * 口径见 `utils/submissionEditable.js`。本页再叠加「账号有没有岗位图写权限」这一维
 * （角色问题，服务端 editable 不覆盖）；服务端未表态时按只读处理（fail-closed）。
 */
const { editable: serverEditable, editableError, applyDetail: applyEditState, reset: resetEditState } =
  createEditState()
const editableByServer = computed(() => serverEditable.value === true)
const canEdit = computed(() => editableByServer.value && canWritePost.value)
/** 只读原因（服务端 editableError 优先；取不到时退回本地句子） */
const readOnlyReason = computed(() => {
  if (editableError.value) return editableError.value
  if (!canWritePost.value) {
    return '本账号无岗位图写入权限，本页以只读方式呈现。'
  }
  return `册子状态为「${statusLabel.value}」，内容已锁定只读。需修改请联系学院驳回或教务处解锁。`
})

const majorId = computed(() => routeMajorId.value || submission.value?.majorId || '')
const displayMajorName = computed(() => submission.value?.majorName || majorName.value || '本专业')
const statusLabel = computed(
  () => submission.value?.statusLabel || labelOf(eval_submission_status, submission.value?.status)
)
const statusTag = computed(() => tagOf(eval_submission_status, submission.value?.status))

const progressSteps = computed(() => progress.value?.steps || [])
const progressPercent = computed(() => progress.value?.percent ?? 0)
const currentStepKey = computed(() => {
  const steps = progressSteps.value
  if (!steps.length) return ''
  const firstUndone = steps.find((s) => !s.done)
  return (firstUndone || steps[steps.length - 1]).key
})

const blocks = computed(() => checkReport.value?.blocks || [])
const warns = computed(() => checkReport.value?.warns || [])
const checkItems = computed(() => blocks.value.concat(warns.value))

const sampleMin = computed(() => runtimeParams.value?.postSampleMin ?? SAMPLE_MIN_FALLBACK)
const sourceKindsMin = computed(() => runtimeParams.value?.postSourceKinds ?? SOURCE_KINDS_FALLBACK)

/**
 * 本册子已挂接的链（岗位「所属链」的候选）
 *
 * ★ 必须按 chainId 去重（2026-10-29）：submissionChains 来自产业图的**挂接行**，
 *   一条链挂了两个切入环节就有两行；照原样渲染会出现两个同名选项，
 *   而且 :key 重复会触发 Vue 的 duplicate key 警告。
 *   「链挂没挂」本就是布尔语义，去重不动任何既有数据、也不涉及后端。
 */
const chainsOfSubmission = computed(() => {
  const seen = new Set()
  const list = []
  for (const c of submissionChains.value || []) {
    const id = Number(c.chainId)
    if (seen.has(id)) continue
    seen.add(id)
    list.push(c)
  }
  return list
})
const sampleOkCount = computed(() => posts.value.filter((p) => p.sampleOkFlag === '1').length)
const eduWarnFlag = computed(() => posts.value.some((p) => p.eduWarnFlag === '1'))
const biasPosts = computed(() => posts.value.filter((p) => p.biasWarnFlag === '1'))

/* ---------------- 字典取值 ---------------- */

/** 取字典项。入参可能是 ref（JS 里）或已解包的数组（模板里 setup ref 自动解包） */
function findDict(refObj, value) {
  const list = Array.isArray(refObj) ? refObj : refObj?.value
  if (!Array.isArray(list)) return undefined
  return list.find((d) => String(d.value) === String(value))
}
/**
 * 字典值 → 中文标签。字典接口缺项 / 未就绪时，走 voDictLabel 的静态兜底表
 * （传 dictType 才启用兜底，避免影响无静态表的字典），仍查不到才回落原码。
 * 场景：岗位图「数据来源」曾把 job_platform / enterprise_survey 裸显给用户
 * （2026-09-30 用户截图反馈「应该是文字，不是英文」）。
 */
function labelOf(refObj, value, type) {
  const hit = findDict(refObj, value)
  if (hit) return hit.label
  if (type) {
    const fb = fallbackLabel(type, value)
    if (fb) return fb
  }
  return value || '—'
}
/**
 * 编辑态下拉选项 = 字典项 + 静态兜底表中字典缺失的项。
 * 后端 sys_dict_data 漏配某码值（或字典接口失败）时，multiple select 里已保存的
 * 码值只能裸显英文；把兜底项并入 options 保证中文回显，且**不改变保存的码值**。
 */
function optionsWithFallback(dictRef, type) {
  // ★ 模板里传进来的可能是解包后的数组（setup ref 自动解包），不能只读 .value
  const fromDict = Array.isArray(dictRef) ? dictRef : dictRef?.value
  const items = (Array.isArray(fromDict) ? fromDict : []).map((d) => ({ ...d }))
  const table = DICT_LABEL_FALLBACK[type] || {}
  Object.keys(table).forEach((v) => {
    if (!items.some((d) => String(d.value) === String(v))) {
      items.push({ label: table[v], value: v, elTagType: 'info' })
    }
  })
  return items
}
function tagOf(refObj, value) {
  const hit = findDict(refObj, value)
  return hit && hit.elTagType ? hit.elTagType : 'info'
}
function tagColor(tagType) {
  return (
    {
      primary: '#0a57f0',
      success: '#00b42a',
      warning: '#ff7d00',
      danger: '#f53f3f',
      info: '#86909c'
    }[tagType] || '#86909c'
  )
}
function supportColor(level) {
  return { strong: '#00b42a', medium: '#ff7d00', gap: '#f53f3f' }[level] || '#86909c'
}

/* ---------------- 选项 ---------------- */

function linksOf(chainId) {
  return chainId ? linkCache[chainId] || [] : []
}
async function ensureLinks(chainId) {
  if (!chainId || linkCache[chainId]) return
  try {
    const res = await listChainLinkOptions(chainId)
    linkCache[chainId] = res.data || []
  } catch (e) {
    linkCache[chainId] = []
  }
}

/** chainId → 该链在本册子里已被产业图切入的环节ID集合 */
const linkedLinkIdsByChain = computed(() => {
  const out = {}
  for (const c of submissionChains.value || []) {
    if (c.linkId == null) continue
    const k = String(c.chainId)
    ;(out[k] || (out[k] = new Set())).add(Number(c.linkId))
  }
  return out
})

/**
 * 岗位「链上环节」的候选：**整条链的环节都在**，已切入的置顶并打标
 *
 * ★ 刻意不裁剪成「只留已切入环节」：产业图的环节是「学校从哪切入」，
 *   岗位图的环节是「岗位分布在哪些环节」，两回事 —— 学校从干线运输切入，
 *   不等于岗位上没有仓储管理岗。后端也只校验「环节属于这条链」，从不校验
 *   「必须已切入」。现网 51 个岗位里有 22 个挂在未切入的环节上，
 *   一旦收窄，这些岗位回显为空、用户一保存就被清掉。
 */
function linkOptionsOf(chainId) {
  const list = linksOf(chainId)
  const linked = linkedLinkIdsByChain.value[String(chainId)]
  if (!linked || !linked.size) return list
  return list
    .map((l) => Object.assign({}, l, { __linked: linked.has(Number(l.linkId)) }))
    // 稳定排序：同为「已切入」或同为「未切入」的项保持后端原顺序
    .sort((a, b) => (b.__linked ? 1 : 0) - (a.__linked ? 1 : 0))
}

/** 能力点按 capType（知识 / 技能 / 素养）分组展示 */
const capGroups = computed(() => {
  const order = (eval_cap_type.value || []).map((d) => d.value)
  const map = {}
  capabilityPoints.value.forEach((c) => {
    const t = c.capType || 'other'
    ;(map[t] || (map[t] = [])).push(c)
  })
  return Object.keys(map)
    .sort((a, b) => order.indexOf(a) - order.indexOf(b))
    .map((t) => ({ type: t, label: labelOf(eval_cap_type, t), items: map[t] }))
})

/** 课程下拉哨兵项：courseId=0 =「暂无对应课程」（库 NOT NULL DEFAULT 0）。
 * ★ 后端 /options/course 现在**自己下发**哨兵项（实测 data[0] 即 courseId=0），
 *   页面不能盲补——否则下拉出现两条「暂无对应课程」（2026-09-28 用户实测截图）。
 *   这里做成防重复：后端没给才补，给了就直接用。 */
const courseSelectOptions = computed(() => {
  const list = courseOptions.value || []
  const hasSentinel = list.some((c) => Number(c.courseId) === NO_COURSE)
  return hasSentinel ? list : [{ courseId: NO_COURSE, courseName: '暂无对应课程' }, ...list]
})

/* ---------------- 分布统计 ---------------- */

const allMappings = computed(() => Object.keys(mapsByPost).reduce((acc, k) => acc.concat(mapsByPost[k] || []), []))
const supportDist = computed(() => {
  const dist = { strong: 0, medium: 0, gap: 0 }
  allMappings.value.forEach((m) => {
    if (m.supportLevel && dist[m.supportLevel] !== undefined) dist[m.supportLevel] += 1
  })
  return dist
})
const mappingTotal = computed(() => Object.keys(supportDist.value).reduce((n, k) => n + supportDist.value[k], 0))
const gapTotal = computed(() => supportDist.value.gap || 0)
function distPercent(level) {
  const t = mappingTotal.value
  if (!t) return 0
  return Math.round(((supportDist.value[level] || 0) / t) * 100)
}
function gapCountOf(p) {
  return mapsOf(p).filter((m) => m.supportLevel === 'gap').length
}

/** 学历需求分布（按字典顺序，只列出现过的档位） */
const eduDist = computed(() => {
  const total = posts.value.length
  return (eval_post_edu_req.value || [])
    .map((d) => {
      const count = posts.value.filter((p) => p.eduReq === d.value).length
      return {
        value: d.value,
        label: d.label,
        tagType: d.elTagType,
        count: count,
        percent: total ? Math.round((count / total) * 100) : 0
      }
    })
    .filter((d) => d.count > 0)
})

/* ---------------- 加载 ---------------- */

/**
 * 多册子时选哪一份：**先按顶部学年切换器收窄，再取该学年内批次号最大的一份**。
 *
 * `listSubmission` 未声明 yearScope，服务端一次返回该专业**全部学年**的册子，
 * 所以这里必须自己按 `yearStore.selectedYearId` 过滤 —— 否则会像以前那样越过顶部
 * 学年、滑到别的学年的册子（实锤：2026-2027 学年被 907（2025-2026 学年 · batch2）
 * 顶掉，而正确的应是 913（2026-2027 学年 · batch6））。
 *
 * ⚠ 早先的规则是「可编辑优先」（`status ∈ draft/rejected`）。但当前批次的册子一旦已提交
 *   （`college_audit` / `locked` / `snapshot` …），该规则会**静默跳到老批次的草稿** ——
 *   同样以 913/907 为实例。现在：已提交的册子照常展示（由 `canEdit` 降级为只读，判据为服务端下发的 `editable`）；
 *   要改某份老草稿，用状态行右侧的册子下拉切换。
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

function toPostForm(row) {
  return {
    _key: 'p' + (row.postId != null ? row.postId : Math.random().toString(36).slice(2)),
    _dirty: false,
    _saving: false,
    _savingSample: false,
    // 2.3（甲方 2026-10 反馈）：映射与样本默认展开 —— 原来要点「映射与样本」才显示，
    // 不熟悉系统的人容易整块忽略掉（甲方原话：直接显示在岗位清单下方，直观明了）。
    // 仍保留右侧「收起」按钮，岗位多时用户可以折叠，避免页面过长。
    _expanded: true,
    postId: row.postId ?? null,
    postName: row.postName || '',
    chainId: row.chainId ?? null,
    chainName: row.chainName || '',
    linkId: row.linkId ?? null,
    linkName: row.linkName || '',
    eduReq: row.eduReq || '',
    eduReqLabel: row.eduReqLabel || '',
    postTaskDesc: row.postTaskDesc || '',
    trendText: row.trendText || '',
    sourceFlagList: Array.isArray(row.sourceFlagList) ? row.sourceFlagList.slice() : [],
    sourceEnoughFlag: row.sourceEnoughFlag ?? null,
    sampleCount: row.sampleCount ?? 0,
    sampleOkFlag: row.sampleOkFlag ?? null,
    eduWarnFlag: row.eduWarnFlag ?? null,
    biasWarnFlag: row.biasWarnFlag ?? null,
    enterprises: row.enterprises || []
  }
}

function toMapForm(row) {
  return {
    _key: 'm' + (row.mapId != null ? row.mapId : Math.random().toString(36).slice(2)),
    _dirty: false,
    _saving: false,
    mapId: row.mapId ?? null,
    capId: row.capId ?? null,
    capName: row.capName || '',
    capNameSnap: row.capNameSnap || '',
    courseId: row.courseId ?? NO_COURSE,
    courseName: row.courseName || '',
    courseNameSnap: row.courseNameSnap || '',
    supportLevel: row.supportLevel || 'medium',
    gapAction: row.gapAction || '',
    isGapFlag: row.isGapFlag ?? null,
    seqNo: row.seqNo ?? null
  }
}

async function init() {
  loading.value = true
  loadError.value = ''
  posts.value = []
  submission.value = null
  submissions.value = []
  submissionChains.value = []
  runtimeParams.value = null
  progress.value = null
  checkReport.value = null
  Object.keys(mapsByPost).forEach((k) => delete mapsByPost[k])
  Object.keys(sampleSel).forEach((k) => delete sampleSel[k])
  try {
    // 两个全校公用主数据下拉：失败不阻断正文
    const [chains, ents] = await Promise.all([
      listChainOptionsSafe(),
      listEnterpriseOptions().catch(() => null)
    ])
    chainOptions.value = chains
    enterpriseOptions.value = ents?.data || []
    await loadSubmissions()
  } catch (e) {
    loadError.value = e?.message || '岗位图数据加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

/**
 * 链下拉来自产业图 Controller 的 options 端点。它的权限串是 `sztb:industryMap:query`
 * （实测五个业务角色都有），但万一某角色缺该串，岗位图正文不该整页报错 → 静默降级。
 */
async function listChainOptionsSafe() {
  try {
    const res = await listChainOptions()
    return res.data || []
  } catch (e) {
    return []
  }
}

async function loadSubmissions() {
  const params = { pageNum: 1, pageSize: 50 }
  if (routeMajorId.value) params.majorId = routeMajorId.value
  const res = await listSubmission(params)
  const rows = res.rows || []
  submissions.value = rows
  yearEmpty.value = false
  if (!rows.length) {
    submissionId.value = null
    submission.value = null
    if (routeMajorId.value) await loadMajorName(routeMajorId.value)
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
    submissionId.value = null
    submission.value = null
    if (routeMajorId.value) await loadMajorName(routeMajorId.value)
    return
  }
  submissionId.value = picked.submissionId
  await openSubmission(picked.submissionId)
}

async function loadMajorName(id) {
  try {
    const res = await getMajor(id)
    majorName.value = res.data?.majorName || ''
  } catch (e) {
    majorName.value = ''
  }
}

async function openSubmission(id) {
  const hit = submissions.value.find((s) => s.submissionId === id)
  submission.value = hit || null
  posts.value = []
  submissionChains.value = []
  runtimeParams.value = null
  progress.value = null
  checkReport.value = null
  Object.keys(mapsByPost).forEach((k) => delete mapsByPost[k])
  // 未知态按只读渲染，等详情回来再定（别把上一份册子的结论带过来）
  resetEditState()
  await Promise.all([loadChains(id), loadPosts(id), loadDetailExtras(id)])
  await loadCapabilityOptions()
}

/** 本册子已挂接的链 —— 岗位「所属链」的唯一候选来源（BR-FILL-03） */
async function loadChains(id) {
  try {
    const res = await listIndustryMap({ submissionId: id, pageNum: 1, pageSize: 50 })
    submissionChains.value = res.rows || []
    await Promise.all(submissionChains.value.map((c) => ensureLinks(c.chainId)))
  } catch (e) {
    submissionChains.value = []
  }
}

async function loadPosts(id) {
  const res = await listPostMap({ submissionId: id, pageNum: 1, pageSize: 200 })
  const rows = res.rows || []
  // 列表接口不回填 enterprises → 逐条补明细（岗位数通常个位数，代价可接受）
  const full = await Promise.all(
    rows.map((r) => getPostMap(r.postId).then((d) => d.data || r).catch(() => r))
  )
  posts.value = full.map(toPostForm)
  // 2.3：映射面板默认展开 ⇒ 样本企业多选缓冲必须同步初始化，
  // 否则 el-select 的 v-model 拿到 undefined（原来只在 toggleExpand 里懒初始化）。
  posts.value.forEach((p) => {
    if (sampleSel[p._key] === undefined) {
      sampleSel[p._key] = (p.enterprises || []).map((e) => e.entId)
    }
  })
  await Promise.all(posts.value.map((p) => loadMappings(p, id)))
}

async function loadMappings(p, sid) {
  const id = sid || submissionId.value
  if (!id || !p.postId) {
    mapsByPost[p._key] = []
    return
  }
  try {
    const res = await listPostCourseMap({ submissionId: id, postId: p.postId, pageNum: 1, pageSize: 200 })
    mapsByPost[p._key] = (res.rows || [])
      .slice()
      .sort((a, b) => Number(a.seqNo || 0) - Number(b.seqNo || 0))
      .map(toMapForm)
  } catch (e) {
    mapsByPost[p._key] = []
  }
}

function mapsOf(p) {
  return mapsByPost[p._key] || []
}

/**
 * 公共主数据的 major_id 约定值 —— dim_capability_point / dim_course 里
 * 校级公共行挂在 major_id=0 上（实例：能力点「通用数字素养」「信息社会与职业素养」、
 * 课程「大学英语」）。后端 options 接口按 majorId 硬过滤（eq major_id），不会自动带出
 * 公共行 ⇒ 前端并发拉「本专业 + 0」两份自行合并（后端一行不动）。
 */
const PUBLIC_MAJOR_ID = 0

/**
 * 按 id 合并「本专业 + 公共」两份下拉：本专业在前，公共只补缺（id 不在主列表才追加），
 * 追加项打 __public 标记供下拉打标。课程列表头部的 courseId=0 哨兵两侧都有 ⇒ 按同键去重，不重不漏。
 */
function mergeMajorOptions(primary, pub, key) {
  const list = (primary || []).slice()
  const seen = new Set(list.map((x) => Number(x[key])))
  ;(pub || []).forEach((x) => {
    if (!seen.has(Number(x[key]))) list.push(Object.assign({}, x, { __public: true }))
  })
  return list
}

async function loadCapabilityOptions() {
  const mid = majorId.value
  if (!mid) return
  const [caps, pubCaps, courses, pubCourses] = await Promise.all([
    listCapabilityPointOptions(mid).catch(() => null),
    listCapabilityPointOptions(PUBLIC_MAJOR_ID).catch(() => null),
    listCourseOptions(mid).catch(() => null),
    listCourseOptions(PUBLIC_MAJOR_ID).catch(() => null)
  ])
  capabilityPoints.value = mergeMajorOptions(caps?.data, pubCaps?.data, 'capId')
  courseOptions.value = mergeMajorOptions(courses?.data, pubCourses?.data, 'courseId')
}

/**
 * 运行时阈值 / 进度 / 预检报告 —— 依赖 `sztb:submission:query`。
 * 无该权限的角色（100 校领导 / 108 院长）跳过，页面正常展示正文。
 */
async function loadDetailExtras(id) {
  if (!canCheck.value) return
  try {
    const res = await openSubmissionDetail(id)
    const d = res.data || {}
    // ★ 可编辑判定由服务端唯一下发
    applyEditState(d)
    if (d.submission) {
      submission.value = Object.assign({}, submission.value, d.submission)
      progress.value = d.submission.progress || null
    }
    runtimeParams.value = d.params || null
    checkReport.value = d.checkReport || null
  } catch (e) {
    // 静默降级：正文已由 postMap 接口加载，阈值与预检报告不可得而已
  }
}

/* ---------------- 岗位编辑 ---------------- */

/**
 * 接口失败时全局拦截器已经弹过错误提示（业务性拒绝如「岗位须挂在本册子已挂接的链上」
 * 也走这条路），这里把 promise 收口，避免未处理的 rejection 冒到控制台。
 */
async function guard(fn) {
  try {
    return await fn()
  } catch (e) {
    console.warn('[post] 操作未完成：', (e && e.message) || e)
    return null
  }
}

async function addPost() {
  // ★ 一律空白新建（2026-10-30 甲方反馈：新增岗位带着上一个岗位的信息）。
  //   此前从最后一条复制 chainId / linkId / eduReq / sourceFlagList，理由是「同一专业
  //   多个岗位的链路归属通常一致，减少重复点击」。但这四个字段性质不同：
  //   · chainId 是归属类，沿用还算合理；
  //   · linkId 是业务判断，同一链条下不同岗位的环节通常不同，预填等于替用户做选择；
  //   · eduReq / sourceFlagList 是**事实性字段**（这条岗位自己的学历门槛与数据来源），
  //     被静默预填后用户会误以为「卡是空的」，直接保存就把上一个岗位的值写成自己的。
  //   ⇒ 宁可多选一次链，也不要带错数据。如需恢复「沿用」，请只考虑 chainId。
  const form = toPostForm({})
  form._dirty = true
  form._expanded = true
  posts.value.push(form)
}

function onPostChainChange(p) {
  // 换了链，环节必须重选（环节属于链）
  p.linkId = null
  p._dirty = true
  ensureLinks(p.chainId)
}

function buildPostPayload(p) {
  return {
    chainId: p.chainId || null,
    linkId: p.linkId || null,
    eduReq: p.eduReq || null,
    postTaskDesc: p.postTaskDesc || null,
    trendText: p.trendText || null,
    sourceFlags: (p.sourceFlagList || []).join(',') || null
  }
}

async function savePost(p) {
  if (!p.postName) return proxy.$modal.msgWarning('请填写岗位名称')
  p._saving = true
  await guard(async () => {
    if (p.postId) {
      await updatePostMap(Object.assign({ postId: p.postId }, buildPostPayload(p)))
      proxy.$modal.msgSuccess('已保存')
      await reloadPost(p)
    } else {
      await addPostMap(Object.assign({ submissionId: submissionId.value, postName: p.postName }, buildPostPayload(p)))
      proxy.$modal.msgSuccess('已新增岗位')
      // 新增接口不返回新行 → 重新拉一次拿 postId
      const sid = submissionId.value
      await loadPosts(sid)
    }
  })
  p._saving = false
}

async function reloadPost(p) {
  if (!p.postId) return null
  try {
    const res = await getPostMap(p.postId)
    const fresh = toPostForm(res.data || {})
    fresh._key = p._key
    fresh._expanded = p._expanded
    const i = posts.value.findIndex((x) => x._key === p._key)
    if (i > -1) posts.value.splice(i, 1, fresh)
    if (sampleSel[p._key] === undefined) sampleSel[p._key] = []
    // ★ 必须把新对象返回出去：splice 之后传进来的 p 就是孤儿了，
    //   调用方若接着读 p.enterprises，拿到的是**替换前**的旧数据
    return fresh
  } catch (e) {
    // 单条刷新失败不影响其它卡片的编辑态
    return null
  }
}

async function removePost(p) {
  if (!p.postId) {
    posts.value = posts.value.filter((x) => x._key !== p._key)
    return
  }
  try {
    await proxy.$modal.confirm('删除岗位会连带删除它的样本企业与三级映射（不可逆）。确定删除？')
  } catch (e) {
    return
  }
  await guard(async () => {
    await delPostMap(p.postId)
    proxy.$modal.msgSuccess('已删除岗位')
    await loadPosts(submissionId.value)
  })
}

function toggleExpand(p) {
  p._expanded = !p._expanded
  if (p._expanded && sampleSel[p._key] === undefined) {
    sampleSel[p._key] = (p.enterprises || []).map((e) => e.entId)
  }
}

/* ---------------- 三级映射 ---------------- */

async function addMapping(p) {
  if (!p.postId) return proxy.$modal.msgWarning('请先保存岗位')
  const last = mapsOf(p)[mapsOf(p).length - 1]
  const row = toMapForm({
    // 同一岗位下多条映射的支撑程度常不同，但课程缺省沿用「暂无对应课程」更安全
    supportLevel: last?.supportLevel || 'medium'
  })
  row._dirty = true
  mapsByPost[p._key] = mapsOf(p).concat(row)
}

function onCapChange(row) {
  const hit = capabilityPoints.value.find((c) => String(c.capId) === String(row.capId))
  row.capName = hit?.capName || ''
  row._dirty = true
}
function onCourseChange(row) {
  const hit = courseOptions.value.find((c) => String(c.courseId) === String(row.courseId))
  row.courseName = hit?.courseName || ''
  row._dirty = true
}

async function saveMapping(p, row) {
  if (!row.capId) return proxy.$modal.msgWarning('请选择能力点')
  if (!row.supportLevel) return proxy.$modal.msgWarning('请选择支撑程度')
  if (row.supportLevel === 'gap' && !row.gapAction) {
    return proxy.$modal.msgWarning('支撑程度为「缺」时，缺口动作必填')
  }
  const cap = capabilityPoints.value.find((c) => String(c.capId) === String(row.capId))
  const course = courseOptions.value.find((c) => String(c.courseId) === String(row.courseId))
  const payload = {
    capId: row.capId,
    // 留痕快照：能力点允许专业自填、课程可能被改名，主数据变了还能解释历史册子里的旧名
    capNameSnap: cap?.capName || row.capName || null,
    courseId: row.courseId ?? NO_COURSE,
    courseNameSnap: course?.courseName || row.courseName || null,
    supportLevel: row.supportLevel,
    gapAction: row.gapAction || null
  }
  row._saving = true
  await guard(async () => {
    if (row.mapId) {
      await updatePostCourseMap(Object.assign({ mapId: row.mapId }, payload))
    } else {
      await addPostCourseMap(Object.assign({ submissionId: submissionId.value, postId: p.postId }, payload))
    }
    proxy.$modal.msgSuccess('已保存映射')
    await loadMappings(p)
  })
  row._saving = false
}

async function removeMapping(p, row) {
  if (!row.mapId) {
    mapsByPost[p._key] = mapsOf(p).filter((x) => x._key !== row._key)
    return
  }
  try {
    await proxy.$modal.confirm('删除该条三级映射？删完会刷新能力表的课程维度缺口汇总。')
  } catch (e) {
    return
  }
  await guard(async () => {
    await delPostCourseMap(row.mapId)
    proxy.$modal.msgSuccess('已删除映射')
    await loadMappings(p)
  })
}

/* ---------------- 样本企业 ---------------- */

async function saveSamples(p) {
  if (!p.postId) return proxy.$modal.msgWarning('请先保存岗位')
  const ids = (sampleSel[p._key] || []).map((v) => Number(v))
  const existing = (p.enterprises || []).map((e) => e.id)
  if (!ids.length) {
    if (!existing.length) return
    // PUT /sample 的 entIds 有 @NotEmpty 校验，清空必须走 DELETE
    try {
      await proxy.$modal.confirm('样本企业清空后本岗位会立刻变为「样本不足」，确定移除全部？')
    } catch (e) {
      return
    }
    p._savingSample = true
    await guard(async () => {
      await delPostSample(existing)
      proxy.$modal.msgSuccess('已移除全部样本企业')
      const fresh = await reloadPost(p)
      sampleSel[p._key] = ((fresh || p).enterprises || []).map((e) => e.entId)
    })
    p._savingSample = false
    return
  }
  p._savingSample = true
  await guard(async () => {
    await replacePostSamples({ postId: p.postId, entIds: ids })
    proxy.$modal.msgSuccess('样本企业已保存')
    const fresh = await reloadPost(p)
    // ★ 按 reload 回来的新对象对齐，**不能读 p**：reloadPost 已把 posts.value 里这一行
    //   整体替换，p 成了孤儿，它的 enterprises 还是「保存前」的列表。读 p 会把这次
    //   新勾选的那几家从多选框里抹掉 —— 表现为「计数还是 5 家、标签只剩 4 个」，
    //   刷新后 loadPosts 从服务端重新初始化才恢复，正是甲方反馈的现象。
    sampleSel[p._key] = ((fresh || p).enterprises || []).map((e) => e.entId)
  })
  p._savingSample = false
}

async function downloadSampleFile(row) {
  if (!row.fileId) return
  try {
    const info = await getBizFile(row.fileId)
    const blob = await downloadBizFile(row.fileId)
    saveAs(blob instanceof Blob ? blob : new Blob([blob]), info.data?.fileName || '样本企业佐证')
  } catch (e) {
    proxy.$modal.msgError('附件下载失败')
  }
}

/* ---------------- 预检 ---------------- */

async function runCheck() {
  if (!submissionId.value) return
  checking.value = true
  await guard(async () => {
    const res = await checkSubmission(submissionId.value)
    checkReport.value = res.data || null
    if (checkReport.value?.passed) proxy.$modal.msgSuccess('预检通过')
    else proxy.$modal.msgWarning('预检未通过，请查看上方「提交预检」')
  })
  checking.value = false
}

/** 预检项的定位串：industry:1 / post:嵌入式软件工程师 / ability:faculty */
function targetLabel(target) {
  if (!target) return ''
  const [scope, key] = String(target).split(':')
  const name = { industry: '产业图', post: '岗位图', ability: '能力表' }[scope] || scope
  return key ? name + ' · ' + key : name
}

/* ---------------- 切换 / 刷新 ---------------- */

async function onSwitchSubmission(id) {
  // ★ 2026-10-09：把选中的册子同步进地址（`?submissionId=`）。不同步的话一刷新就
  //   又回到「按 current / 学年猜一份」的结果，用户会以为切换没生效。
  router.replace({ query: Object.assign({}, route.query, { submissionId: id }) })
  loading.value = true
  try {
    await openSubmission(id)
  } catch (e) {
    loadError.value = e?.message || '切换批次失败'
  } finally {
    loading.value = false
  }
}

async function reload() {
  loading.value = true
  try {
    await loadSubmissions()
  } catch (e) {
    loadError.value = e?.message || '刷新失败'
  } finally {
    loading.value = false
  }
}

/* ---------------- 四图一表子页导航 ---------------- */

/**
 * 跳到「能力表」填报页（四图一表的下一步：产业图 → 岗位图 → 能力表 → 提交预检）
 *
 * ★ 带参路由旁有一整套无参 Legacy 路由（`/profile/capability`），`majorId` 为空时
 *   **必须**走无参路径 —— 拼 `/profile//capability` 会被 `:majorId` 判成空段而落
 *   catch-all 404（同 `industry.vue#goTab`、`portrait.vue#goTab`）。
 * ★ 目的页按 `submissionId` 之外只认 `majorId`；册子的选择在能力表页自己做
 *   （它同样按 `listSubmission` 取该专业的册子），所以这里不必带上 submissionId。
 */
function goCapability() {
  const id = majorId.value
  router.push(id ? `/profile/${id}/capability` : '/profile/capability')
}

watch(routeMajorId, () => init())
onMounted(() => init())
</script>

<style lang="scss" scoped>
/* 下拉选项行：名称 + 「公共」标（下拉项 teleport 到 body，scoped 需 :deep 透传） */
:deep(.opt-row) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

/* 样本企业下拉项：企业名在左，统一社会信用代码在右做副文本 */
:deep(.opt-name) {
  margin-right: 10px;
}

:deep(.opt-meta) {
  float: right;
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* 环节下拉里「已切入」标记：靠右对齐，与选项文字拉开距离 */
:deep(.opt-flag) {
  float: right;
  margin-top: 2px;
}

.head-crumb {
  margin-bottom: 12px;
}

.tip {
  margin-bottom: 14px;
}

.inner-tip {
  margin: 12px 20px 0;
}

.muted {
  color: var(--mju-text-muted);
}

.mono {
  font-family: 'DM Sans', monospace;
}

/* ---------------- 册子状态条 ---------------- */

.status-card {
  padding-bottom: 14px;
}

.status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.status-main {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.st-batch {
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary);
}

.st-dot {
  color: var(--mju-text-muted);
}

.st-sub {
  font-size: 13px;
  color: var(--mju-text-secondary);
}

.status-side {
  display: flex;
  align-items: center;
  gap: 10px;
}

.batch-picker {
  width: 260px;
}

.status-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 20px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.status-progress {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--mju-card-edge);
}

.pg-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 10px;
}

.pg-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--mju-text-secondary);
  white-space: nowrap;
}

.pg-bar {
  flex: 1;
}

/* ---------------- 预检清单 ---------------- */

.check-card {
  padding-bottom: 8px;
}

.check-list {
  list-style: none;
  margin: 0;
  padding: 0 20px 12px;

  li {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    padding: 7px 0;
    font-size: 13px;
    line-height: 1.6;
    border-bottom: 1px dashed rgba(202, 214, 238, 0.5);

    &:last-child {
      border-bottom: none;
    }
  }
}

.ck-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  margin-top: 7px;
  flex-shrink: 0;
  background: #ff7d00;
}

.lv-block .ck-dot {
  background: #f53f3f;
}

.ck-msg {
  flex: 1;
  min-width: 0;
  color: var(--mju-text-primary);
}

.ck-target,
.ck-code {
  flex-shrink: 0;
  font-size: 11px;
  color: var(--mju-text-muted);
  background: rgba(235, 243, 255, 0.8);
  border: 1px solid rgba(194, 214, 250, 0.8);
  border-radius: 4px;
  padding: 1px 6px;
  font-family: 'DM Sans', monospace;
}

/* ---------------- 岗位卡片 ---------------- */

.pos-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 12px 20px 20px;
}

.pos-item {
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid var(--mju-card-edge);
  border-radius: 10px;
  overflow: hidden;
  transition: box-shadow 0.2s ease;

  &:hover {
    box-shadow: 0 2px 10px rgba(120, 135, 160, 0.14);
  }
}

.pos-row {
  display: flex;
  align-items: flex-start;
  gap: 14px;
  padding: 14px 16px;
}

.pos-row-main {
  flex: 1;
  min-width: 0;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px 16px;

  @media (max-width: 1200px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  @media (max-width: 768px) {
    grid-template-columns: 1fr;
  }
}

.pos-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;

  &.is-wide {
    grid-column: span 2;

    @media (max-width: 768px) {
      grid-column: span 1;
    }
  }
}

.pos-label {
  font-size: 12px;
  font-weight: 500;
  color: var(--mju-text-muted);
  line-height: 1;
}

.pos-label-sub {
  font-weight: 400;
  color: var(--mju-text-muted);
}

.plain-text {
  font-size: 14px;
  color: var(--mju-text-primary);
  word-break: break-all;

  &.strong {
    font-weight: 600;
  }
}

.pos-row-side {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: center;
  flex-shrink: 0;
}

.pos-row-actions {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-end;
  flex-shrink: 0;
  min-width: 92px;
}

.count-chip,
.status-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.count-chip {
  min-width: 52px;

  &.is-ok {
    background: #e8ffea;
    color: #00b42a;
    border: 1px solid #b7ebbe;
  }

  &.is-warn {
    background: #fff7e6;
    color: #ff7d00;
    border: 1px solid #ffe7ba;
  }
}

.status-chip {
  min-width: 62px;
  font-weight: 500;

  &.is-done {
    background: #e8ffea;
    color: #00b42a;
    border: 1px solid #b7ebbe;
  }

  &.is-pending {
    background: #fff7e6;
    color: #ff7d00;
    border: 1px solid #ffe7ba;
  }
}

/* ---------------- 展开面板 ---------------- */

.mapping-panel {
  padding: 14px 16px 18px;
  border-top: 1px dashed var(--mju-card-edge);
  background: linear-gradient(180deg, rgba(10, 87, 240, 0.02) 0%, #f8fafe 100%);
}

.mapping-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.mapping-title-bar {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background: linear-gradient(180deg, #0a57f0, #347af0);
}

.mapping-title-text {
  font-size: 14px;
  font-weight: 600;
  color: var(--mju-text-primary);
}

.mt-extra {
  margin-left: auto;
}

.pos-table {
  border-radius: 8px;
  overflow: hidden;
}

.sample-table {
  margin-top: 10px;
}

.mini-add-btn {
  margin-top: 10px;
}

.mapping-subsection {
  margin-top: 16px;
}

.mapping-subtitle {
  font-size: 13px;
  font-weight: 600;
  color: var(--mju-text-secondary);
  margin-bottom: 8px;
}

.mapping-subtitle-sub {
  font-weight: 400;
  font-size: 12px;
  color: var(--mju-text-muted);
  margin-left: 6px;
}

.sample-edit {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.sample-select {
  flex: 1;
  min-width: 260px;
}

/**
 * 样本企业多选：已选企业全部平铺展示（不折叠成「+N」）
 *
 * 实测 EP 2.9 自带样式（theme-chalk/src/select.scss）：
 *   .el-select__wrapper      display:flex; align-items:center; min-height:32px
 *     └ .el-select__selection        display:flex; flex-wrap:wrap  ← 自带换行
 *         └ .el-select__selected-item                  display:flex; flex-wrap:wrap
 *             └ .el-tag                height:32px; white-space:nowrap
 *                 └ .el-select__tags-text  utils-ellipsis      ← 真正截断处
 * 所以只需补三处自带没做的：① wrapper 允许纵向长高 ② tags-text 解除省略号
 * ③ 输入框换行后仍能占满整行。selection / selected-item 的 flex-wrap 自带，不重写。
 */
.sample-select :deep(.el-select__wrapper) {
  align-items: stretch;
  height: auto;
  min-height: 32px;
  padding-top: 4px;
  padding-bottom: 4px;
}

.sample-select :deep(.el-select__selection) {
  align-items: flex-start;
  row-gap: 4px;
}

.sample-select :deep(.el-select__selected-item) {
  /* 标签按内容宽度排；默认参与 flex 收缩，长企业名会被压窄 */
  flex: 0 0 auto;
  max-width: 100%;
}

/* ★ 关键：tags-text 自带 utils-ellipsis（overflow:hidden + ellipsis + nowrap），
   企业名会被截成「福建新大陆软件工…」，核对企业主体就失去意义，这里解除省略号 */
.sample-select :deep(.el-select__tags-text) {
  display: inline;
  max-width: none;
  overflow: visible;
  text-overflow: clip;
  white-space: nowrap;
}

.sample-select :deep(.el-tag) {
  max-width: none;
}

/* 输入框换行后要能独占新行剩余宽度，否则光标挤在最后一个标签后面 */
.sample-select :deep(.el-select__input) {
  flex: 1 1 80px;
  min-width: 80px;
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  align-items: center;
  min-height: 24px;
}

/* ---------------- 分布 ---------------- */

.mapping-rows {
  padding: 4px 20px 18px;
}

.m-row {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;

  &:last-child {
    margin-bottom: 0;
  }

  .el-progress {
    flex: 1;
  }
}

.m-lbl {
  width: 64px;
  flex-shrink: 0;
  font-size: 13px;
  color: var(--mju-text-secondary);
}

.m-val {
  width: 76px;
  flex-shrink: 0;
  text-align: right;
  font-size: 13px;
  color: var(--mju-text-muted);
  font-variant-numeric: tabular-nums;
}

/* ---------------- 通用提示 ---------------- */

.field-hint {
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.5;

  &.is-warn {
    color: #ff7d00;
  }
}

.muted-hint {
  margin-bottom: 8px;
}

.big-hint {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 10px;
  padding: 10px 14px;
  border-radius: 8px;
  font-size: 13px;
  line-height: 1.6;

  &.is-warn {
    background: #fff7e6;
    border: 1px solid #ffe7ba;
    color: #b25e00;
  }

  &.is-ok {
    background: #e8ffea;
    border: 1px solid #b7ebbe;
    color: #0a7f2e;
  }
}

.card-body-text {
  padding: 14px 20px 20px;
}

.desc-list {
  margin: 0;
  padding-left: 18px;
  line-height: 1.9;
  color: var(--mju-text-secondary);
  font-size: 13px;
}

/* ---------------- 底部动作（与 industry.vue 同版式） ---------------- */

.action-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 16px 0;
}

.action-hint {
  font-size: 13px;
  color: var(--mju-text-muted);
}
</style>
