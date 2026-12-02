<!--
  产业图（v2 MVP F01 `prof/FillIndustry.vue` 的填报版式，P05 画像只读复用）

  【一个页面、两个语境】
    按角色切换页头（见 `fillView`），表单正文完全一致，差别只在页头文案与可编辑性：
      · 专业负责人 → 填报语境：面包屑「专业填报 / 产业链挂接」，标题「产业链挂接」+ 编号 F01
      · 其余角色   → 画像语境：面包屑「专业台账 / 专业画像 / 产业图」，标题「产业图」+ 编号 P05
    之所以不做成两个文件：v2 的 `ProfileIndustry.vue`(P05) 与 `FillIndustry.vue`(F01) 是同一份
    数据的只读/可写两种呈现，拆成两页后「只读态也要能看明细」这件事会被复制两遍。

  【版式对齐 v2 `prof/FillIndustry.vue`】
    页头（标题 + 编号徽标 + BR 徽标 + 副标题）
      → 进度卡（册子状态 + 四步进度条，节点可点击跳转）
      → 每条链一张 page-card：产业链（含环节序列 chips）· 切入位置 6 宫格 · 环节定位 ·
        增长环节 · 三年趋势 · 技术场景 · 信息来源 · 证据企业（标签多选）· 佐证材料
      → 虚线「添加产业链挂接」卡 → 提交预检 → 底部动作栏

  ★★ 与 v2 的三处刻意差异（都是后端契约决定的，不是漏做）
    1. 信息来源取字典 `eval_trend_source`（产业报告 / 政策文件 / 企业调研 / 校友访谈 / 其他），
       **不是** v2 硬编码的「行业报告 / 自主调研 / 协会数据 / 政府规划」：
       后端 `IndustryRequiredCheck` 按字典校验取值，写死非字典值必然挂科。
       切入位置同理，取值是 product_design / intelligent_mfg / industrial_ctrl /
       industrial_software / digital_ops / tech_service（与 v2 的字面值不同）。
       —— 因此「值」一律来自字典，「说明文案」才是本页的展示层常量（POSITION_DESC）。
    2. 佐证附件**只能挂在证据企业行**（`IndustryEvidenceVo.fileId`，挂接行没有文件列），
       所以 v2 的「卡级上传按钮」落成「每家企业一行，各自上传 / 替换 / 下载」。
    3. 后端契约比 v2 多两个字段：增长环节（growthLinkId）、技术场景（techScenario）。
       本页保留（否则这两列在管理端无处填写），版式与前后的字段一致。

  【加载链路】刻意避开 `sztb:submission:query` 的角色限制：
    1. GET /sztb/fill/submission/list?majorId=N   取该专业的册子（多批次时页面内可切换）
    2. GET /sztb/fill/industryMap/list            按册子取挂接行（≥2 条、不设上限）
    3. GET /sztb/fill/industryMap/{mapId}         逐条补证据企业（列表接口刻意不回填，避免 N+1）
    4. GET /sztb/fill/submission/detail/{id}      **可选**：运行时阈值 / 进度 / 预检报告

  ★ 第 4 步要 `sztb:submission:query`，实测只授给 102/103/107 —— 100 校领导与 108 院长没有。
    该接口失败不影响正文（正文来自 industryMap 族），只是阈值与预检报告不可得；
    因此页面按 `canCheck` 决定调不调，**不用本地常量兜底阈值**（后端口径：阈值必须服务端下发）。
  ★ 行级权限在服务层完成（专业负责人只看本专业、学院管理员只看本院），前端不做二次过滤。
  ★ 写权限：sztb:industryMap:add/edit/remove 等只授给 103 专业负责人；
    且册子必须处于 draft / rejected 才可写（BR-FILL-05 提交即锁）。
  ★ BR-FILL-02（证据企业 ≥N 家且含龙头或配套 ≥1 家）后端是 **BLOCK 硬校验**，
    虽然 Controller 的 javadoc 写着「软提醒不阻断」，但 `IndustryEvidenceCheck.level()`
    返回的是 `FillCheckLevel.BLOCK` —— 以代码为准，故本页用「不达标会阻断提交」的措辞。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item v-if="fillView" :to="{ path: '/prof/my-major' }">专业填报</el-breadcrumb-item>
        <template v-else>
          <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
          <el-breadcrumb-item :to="{ path: `/profile/${majorId}` }">专业画像</el-breadcrumb-item>
        </template>
        <el-breadcrumb-item>产业图</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">产业图</h2>
      </div>
      <p class="mju-head-sub">{{ subtitle }}</p>
    </div>

    <!-- ===== 册子状态 + 四步进度 ===== -->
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

      <!-- 进度节点来自服务端 progress.steps；无 `sztb:submission:query` 的角色取不到，
           此时整条不画 —— 不用前端常量冒充节点集合与完成度 -->
      <fill-tracker v-if="progressSteps.length" :steps="progressSteps" current="industry" @go="goTab" />

      <div class="status-meta">
        <span>负责人：{{ submission.ownerName || '未认领' }}</span>
        <span>内容版本：v{{ submission.contentVersion ?? 1 }}</span>
        <span>驳回次数：{{ submission.rejectCount ?? 0 }}</span>
        <span>最近提交：{{ formatDateTime(submission.lastSubmitTime) }}</span>
        <span v-if="submission.lockTime">锁定于：{{ formatDateTime(submission.lockTime) }}</span>
        <span v-if="submission.elapsedMinutes != null">净编辑耗时：{{ submission.elapsedMinutes }} 分钟</span>
      </div>
    </div>

    <el-alert
      v-if="submission && !canEdit"
      type="warning"
      :closable="false"
      show-icon
      class="tip"
    >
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

    <!-- 未挂链提示（对齐 v2 的空链告警） -->
    <el-alert v-if="canEdit && !maps.length" type="warning" :closable="false" show-icon class="tip">
      <template #title>未挂接产业链时无法提交。请在下方添加挂接，并选择切入环节。</template>
    </el-alert>

    <!-- ===== 链挂接卡片 ===== -->
    <div v-for="(m, idx) in maps" :key="m._key" class="page-card chain-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Share /></el-icon></span>
        <h3 class="card-title">
          产业链挂接 {{ idx + 1 }}
          <span v-if="m.chainId" class="card-title-sub">· {{ chainNameOf(m.chainId) }}</span>
        </h3>
        <div class="card-head-extra">
          <el-tag v-if="m.chainCode" size="small" type="info" effect="light">{{ m.chainCode }}</el-tag>
          <el-tag
            v-if="m.mapId"
            :type="m.evidenceOkFlag === '1' ? 'success' : 'warning'"
            size="small"
            effect="light"
          >
            {{ m.evidenceOkFlag === '1' ? '证据达标' : '证据未达标' }}
          </el-tag>
          <el-button v-if="canEdit" type="danger" link @click="removeMap(m)">删除挂接</el-button>
        </div>
      </div>

      <el-form :disabled="!canEdit" label-width="88px" label-position="right" class="chain-form">
        <!-- 1. 产业链（环节序列以 chips 预览，点即选切入环节） -->
        <el-form-item label="产业链" required>
          <el-select
            v-model="m.chainId"
            :disabled="!canEdit || !!m.mapId"
            placeholder="请选择产业链"
            class="w-full"
            @change="onChainChange(m)"
          >
            <el-option v-for="c in chainOptions" :key="c.chainId" :value="c.chainId" :label="c.chainName">
              <span class="opt-name">{{ c.chainName }}</span>
              <span class="opt-meta">{{ c.chainCode }} · {{ c.linkCount ?? 0 }} 个环节</span>
            </el-option>
          </el-select>
          <div v-if="canEdit && canApplyChain" class="apply-chain-line">
            <span class="apply-chain-hint">列表里没有需要的产业链？</span>
            <el-button link type="primary" size="small" :icon="Plus" @click="openChainApply">
              提报新链
            </el-button>
          </div>
          <div v-if="linksOf(m.chainId).length" class="seg-chips">
            <span
              v-for="l in linksOf(m.chainId)"
              :key="l.linkId"
              class="seg-chip"
              :class="{ 'is-on': isPicked(m, l), 'is-pickable': canEdit }"
              @click="canEdit ? pickLink(m, l) : null"
            >{{ l.linkOrder }} {{ l.linkName }}</span>
          </div>
        </el-form-item>

        <!-- 2. 切入位置：6 宫格卡片式**多选**（说明文案见 POSITION_DESC）
             ★ 2026-10-30 后端 `028d1e0` 起 schoolPosition 是「英文逗号分隔的多值串」，
               同一环节一行可挂多个位置。控件随之改多选：提交时 join(',')，回显优先取
               `schoolPositionList`（服务端拆好、保序），旧数据没有该字段时退 `split(',')`。 -->
        <el-form-item label="切入位置" required>
          <el-checkbox-group v-model="m.schoolPositions" class="pos-group" @change="m._dirty = true">
            <el-checkbox-button v-for="d in eval_school_position" :key="d.value" :value="d.value">
              <span class="opt-label">{{ d.label }}</span>
              <span v-if="POSITION_DESC[d.value]" class="opt-desc">{{ POSITION_DESC[d.value] }}</span>
            </el-checkbox-button>
          </el-checkbox-group>
        </el-form-item>

        <!-- 3. 环节定位 -->
        <el-form-item label="环节定位" required>
          <el-select
            v-model="m.linkId"
            :disabled="!canEdit || !m.chainId"
            :placeholder="m.chainId ? '请选择切入环节' : '请先选择产业链'"
            class="w-full"
            @change="m._dirty = true"
          >
            <el-option
              v-for="l in linksOf(m.chainId)"
              :key="l.linkId"
              :value="l.linkId"
              :label="l.linkName + '（第 ' + l.linkOrder + ' 环节）'"
            />
          </el-select>
        </el-form-item>

        <!-- 4. 增长环节（后端可选字段，v2 无此项） -->
        <el-form-item label="增长环节">
          <el-select
            v-model="m.growthLinkId"
            :disabled="!canEdit || !m.chainId"
            class="w-full"
            placeholder="未选（保持现状）"
            @change="m._dirty = true"
          >
            <el-option :value="0" label="未选（保持现状）" />
            <el-option
              v-for="l in linksOf(m.chainId)"
              :key="'g-' + l.linkId"
              :value="l.linkId"
              :label="l.linkName + '（第 ' + l.linkOrder + ' 环节）'"
            />
          </el-select>
        </el-form-item>

        <!-- 5. 三年趋势 -->
        <el-form-item label="三年趋势" required>
          <el-input
            v-model="m.trendText"
            type="textarea"
            :rows="3"
            :maxlength="500"
            show-word-limit
            :disabled="!canEdit"
            placeholder="≤500 字，描述三年产业趋势研判（须注明信息来源类型）"
            @input="m._dirty = true"
          />
        </el-form-item>

        <!-- 6. 技术场景（后端可选字段，v2 无此项） -->
        <el-form-item label="技术场景">
          <el-input
            v-model="m.techScenario"
            type="textarea"
            :rows="2"
            :maxlength="300"
            show-word-limit
            :disabled="!canEdit"
            placeholder="≤300 字，描述专业对接该产业切入点的具体技术场景"
            @input="m._dirty = true"
          />
        </el-form-item>

        <!-- 7. 信息来源（字典驱动，取值必须命中 eval_trend_source，否则预检会判非法） -->
        <el-form-item label="信息来源" required>
          <el-radio-group v-model="m.trendSource" class="src-group" @change="m._dirty = true">
            <el-radio-button v-for="d in eval_trend_source" :key="d.value" :value="d.value">
              {{ d.label }}
            </el-radio-button>
          </el-radio-group>
        </el-form-item>

        <!-- 8. 证据企业：标签多选，**本地草稿**（2026-10-29 起不再逐次落库） -->
        <el-form-item label="证据企业" required>
          <!-- ★ 刻意不加 collapse-tags：v2 的口径是「已选企业全部平铺展示」，
               折叠成「+N」会让申报人看不到自己到底挂了几家、哪几家——而 BR-FILL-02
               的「≥N 家」是硬校验，看得见数量比省一行高度重要。
               配套样式见 .ev-select（解除 tags-text 省略号 + 让 wrapper 纵向长高）。
               ★ 2026-10-29：选择只改本地草稿，点「保存」时随挂接行一起提交（/industryMap/save）。
                 所以不再要求「先保存挂接」——只要选了产业链就能选企业。 -->
          <el-select
            :model-value="evIdsOf(m)"
            multiple
            filterable
            :disabled="!canEdit || !m.chainId"
            class="w-full ev-select"
            :placeholder="evPlaceholder(m, idx)"
            @change="(v) => onEvidencesChange(m, v)"
          >
            <el-option v-for="e in entsOf(m.chainId)" :key="e.entId" :value="e.entId" :label="e.entName">
              <span class="opt-name">{{ e.entName }}</span>
              <span class="opt-meta">{{ e.uscc }}</span>
            </el-option>
          </el-select>
          <div class="field-hint" :class="evHintCls(m)">{{ evHintText(m) }}</div>

          <!-- 本链角色：BR-FILL-02 的「龙头 / 龙头配套 ≥N 家」判定就读这一列。
               ★ 2026-10-26 用户口径：**只读**。角色来自「样本企业库」该企业的「属性」
                 （entAttr），本页不提供改写入口 —— 两处都能改会变成两个真相源。
                 要调角色请到「样本企业库 → 修改」改企业属性。 -->
          <div v-if="(m.evidences || []).length" class="ev-roles">
            <!-- <span class="ev-roles-label">本链角色</span> -->
            <!-- ★ key 用 entId 而非 evidenceId：草稿行还没落库、evidenceId 为 null，
                 多行 null 会撞 key（Vue 只报警但会复用错节点）。 -->
            <span v-for="ev in m.evidences" :key="'ev-' + ev.entId" class="ev-chip">
              <span class="ev-chip-name">{{ ev.entName || entNameOf(m, ev.entId) }}</span>
              <el-tag size="small" :type="tagOf(eval_ent_attr, ev.entRole)" effect="plain">
                {{ ev.entRoleLabel || labelOf(eval_ent_attr, ev.entRole) || '未设角色' }}
              </el-tag>
            </span>
          </div>
        </el-form-item>

        <!-- 9. 佐证材料：契约挂在证据企业行上 → 一家一行，各自上传/替换/下载 -->
        <el-form-item label="佐证材料">
          <div class="attach-block">
            <div class="field-hint muted-hint">
              仅支持 PDF / JPG / PNG / XLSX / ZIP，单文件 ≤20MB
            </div>
            <ul v-if="(m.evidences || []).length" class="attach-list">
              <li v-for="ev in m.evidences" :key="'f-' + ev.entId" class="attach-row">
                <el-icon class="att-ico"><Document /></el-icon>
                <span class="att-name">{{ attachLabel(ev) }}</span>
                <span class="att-ent">{{ ev.entName || entNameOf(m, ev.entId) }}</span>
                <span class="att-ops">
                  <!-- ★ 2026-10-29：附件挂在**证据行**上（biz_file.biz_id = evidenceId），
                       所以判定从「有没有 mapId」换成「有没有 evidenceId」——
                       保存本链后当场就有，不必再多存一次。草稿行先提示保存。 -->
                  <el-upload
                    v-if="canEdit && ev.evidenceId"
                    :show-file-list="false"
                    :accept="EVI_ACCEPT"
                    :http-request="(opt) => uploadEvidenceFile(m, ev, opt)"
                  >
                    <el-button link type="primary" size="small">{{ ev.fileId ? '替换' : '上传' }}</el-button>
                  </el-upload>
                  <span v-else-if="canEdit" class="muted">保存后可上传</span>
                  <el-button v-if="ev.fileId" link type="primary" size="small" @click="downloadEvidence(ev)">
                    下载
                  </el-button>
                  <span v-else-if="!canEdit" class="muted">未上传</span>
                </span>
              </li>
            </ul>
            <div v-else class="field-hint">先挂上证据企业，再为每家企业上传佐证材料。</div>
          </div>
        </el-form-item>
      </el-form>

      <div v-if="canEdit" class="chain-actions">
        <el-button type="primary" :loading="m._saving" @click="saveMap(m)">
          {{ m.mapId ? '保存本链' : '保存挂接' }}
        </el-button>
        <span v-if="hasUnsaved(m)" class="field-hint is-warn">有未保存的修改</span>
        <span v-else-if="m.mapId" class="field-hint is-ok">已保存</span>
      </div>
    </div>

    <!-- ===== 添加挂接 ===== -->
    <div v-if="canEdit" class="page-card add-chain-card">
      <el-button type="primary" plain class="add-chain-btn" :icon="Plus" @click="addChain">
        添加产业链挂接
      </el-button>
    </div>
    <div v-if="canEdit && canApplyChain && !maps.length" class="page-card apply-chain-empty">
      <span class="apply-chain-hint">产业链下拉里没有需要的链？</span>
      <el-button link type="primary" :icon="Plus" @click="openChainApply">提报新链</el-button>
    </div>

    <!-- ===== 提交预检 ===== -->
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
        </div>
      </div>
      <ul class="check-list">
        <li
          v-for="(it, i) in checkItems"
          :key="it.code + '-' + i"
          :class="it.level === 'BLOCK' ? 'is-block' : 'is-warn'"
        >
          <el-tag :type="it.level === 'BLOCK' ? 'danger' : 'warning'" size="small" effect="light">
            {{ it.level === 'BLOCK' ? '阻断' : '提醒' }}
          </el-tag>
          <span class="ck-msg">{{ it.message }}</span>
          <span v-if="it.target" class="ck-target">{{ it.target }}</span>
        </li>
      </ul>
    </div>

    <!-- ===== 底部动作 ===== -->
    <!-- ★ 「提交册子（提交即锁）」**不在这里**：本页是四图的第一张图，提交是整条填报链的
         终局动作，已移到能力表页（`views/major/capability.vue`，四图最后一步）。
         这里只保留「预检 / 保存并进入下一图」。 -->
    <div v-if="submission" class="action-bar">
      <el-button v-if="canCheck" size="large" :icon="Refresh" @click="runCheck">重新预检</el-button>
      <el-button v-if="canEdit" type="primary" size="large" :loading="savingAll" @click="saveAndNext">
        保存并进入岗位图 →
      </el-button>
      <span v-if="!canEdit" class="action-hint">当前册子只读，无可执行动作</span>
    </div>

    <!-- ===== 提报新链（下拉里没有需要的链时就地提报，走「专业提报 → 教务处审批」） =====
         表单字段对齐 DimChainApplyCreate：chainName 必填；gbId / gbCode、linksJson、remark 选填；
         applyMajorId / applyUserId 后端 @NotNull 必填，但**用户不用选** —— 由本页上下文静默带上。 -->
    <el-dialog
      v-model="chainApplyVisible"
      title="提报新产业链"
      width="760px"
      append-to-body
      destroy-on-close
      class="chain-apply-dialog"
    >
      <!-- <el-alert
        type="info"
        :closable="false"
        show-icon
        class="ca-alert"
        title="提报后进入教务处审批；审批通过后，新链才会出现在产业链下拉里。"
      /> -->
      <el-form ref="chainApplyRef" :model="chainApplyForm" :rules="chainApplyRules" label-width="104px">
        <el-form-item label="申请链名" prop="chainName">
          <el-input
            v-model="chainApplyForm.chainName"
            maxlength="100"
            show-word-limit
            placeholder="请输入链名"
          />
        </el-form-item>
        <el-form-item label="拟挂行业">
          <el-select
            v-model="chainApplyForm.gbId"
            placeholder="请选择拟挂行业"
            clearable
            filterable
            class="w-full"
            @change="onApplyGbChange"
          >
            <el-option v-for="item in gbOptions" :key="item.gbId" :label="gbLabel(item)" :value="item.gbId" />
          </el-select>
        </el-form-item>
        <el-form-item label="拟建环节">
          <div class="ca-links">
            <el-table :data="chainApplyLinkRows" size="small" border max-height="240">
              <el-table-column label="序号" align="center" width="88">
                <template #default="scope">
                  <el-input-number
                    v-model="scope.row.link_order"
                    :min="1"
                    :max="99"
                    controls-position="right"
                    size="small"
                    style="width: 100%"
                  />
                </template>
              </el-table-column>
              <el-table-column label="环节编码" min-width="110">
                <template #default="scope">
                  <el-input v-model="scope.row.link_code" size="small" placeholder="选填，如 L-01" />
                </template>
              </el-table-column>
              <el-table-column label="环节名称" min-width="210">
                <template #default="scope">
                  <el-input v-model="scope.row.link_name" size="small" placeholder="如 研发设计" />
                </template>
              </el-table-column>
              <el-table-column label="操作" align="center" width="68">
                <template #default="scope">
                  <el-button link type="danger" :icon="Delete" size="small" @click="removeApplyLinkRow(scope.$index)">
                    删除
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-button class="ca-links-add" size="small" :icon="Plus" @click="addApplyLinkRow">增加环节</el-button>
          </div>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="chainApplyForm.remark"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="选填，如提报依据、拟对接的本地产业集聚区"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="chainApplySubmitting" @click="submitChainApply">
            提交提报
          </el-button>
          <el-button @click="chainApplyVisible = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="MajorIndustry">
import { computed, getCurrentInstance, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { saveAs } from 'file-saver'
import { Delete, Document, Download, Plus, Refresh, Share, WarningFilled } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import useYearStore from '@/store/modules/year'
import EmptyState from '@/components/Mju/EmptyState.vue'
import FillTracker from '@/components/Mju/FillTracker.vue'
import { formatDateTime } from '@/utils/mju'
import { visibleCheckItems } from '@/utils/fillCheck'
import { resolveMenuRole } from '@/utils/roleMenu'
import { useSztbDict } from '@/utils/sztbDict'
import { getMajor } from '@/api/sztb/org/major'
import { addChainApply } from '@/api/sztb/org/chainApply'
import { listGbIndustry } from '@/api/sztb/org/gbIndustry'
import { listSubmission, openSubmissionDetail, checkSubmission } from '@/api/sztb/fill/submission'
import {
  delIndustryMap,
  getIndustryMap,
  listChainLinkOptions,
  listChainOptions,
  listEnterpriseOptions,
  listIndustryMap,
  syncSaveIndustryMap,
  updateIndustryEvidence
} from '@/api/sztb/fill/industryMap'
import { downloadBizFile, getBizFile, uploadBizFile } from '@/api/sztb/support/bizFile'
/* 可编辑判定只认服务端下发（SubmissionDetailVo#editable）—— 见该文件头部的口径说明 */
import { createEditState } from '@/utils/submissionEditable'

/**
 * 链上证据企业数下限的**镜像默认值**（参数 `evidenceFloor.chainEvidence` 取不到时用）
 *
 * ★ 权威源在后端：`IndustryMapServiceImpl.DEFAULT_CHAIN_EVIDENCE_MIN = 3`
 *   （与 `FillCheckEngine.DEFAULT_CHAIN_EVIDENCE_MIN` 同值）。
 *   前端只拿它当「本链企业池够不够硬判」的**兜底门槛**，不当业务阈值用 ——
 *   真正的下限判定仍由服务端按参数下发（见 `evidenceMin`）。
 */
const DEFAULT_CHAIN_EVIDENCE_MIN = 3

/**
 * 六分类的说明文案 —— **展示层常量，不是业务数据**
 *
 * 字典 `eval_school_position` 只有「值 + 标签」，没有描述列；v2 设计稿里六个卡片
 * 各带一行说明，文案取自 v2 `prof/FillIndustry.vue#SCHOOL_POSITION_OPTIONS`。
 * 字典里没出现的取值不渲染说明行（不臆造），故用可选查表而非固定数组。
 */
const POSITION_DESC = {
  product_design: '面向终端产品的工业设计/UX/系统架构',
  intelligent_mfg: '智能产线/工业机器人/数字孪生',
  industrial_ctrl: 'PLC/SCADA/工业控制/嵌入式',
  industrial_software: 'CAD/CAE/MES/PLM 等工业软件',
  digital_ops: '数据分析/商业智能/电商运营/数字营销',
  tech_service: '技术支持/认证培训/外包服务'
}

const route = useRoute()
const router = useRouter()
const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const yearStore = useYearStore()

const { eval_school_position, eval_trend_source, eval_ent_attr, eval_submission_status } =
  useSztbDict(
    'eval_school_position',
    'eval_trend_source',
    'eval_ent_attr',
    'eval_submission_status'
  )

/** 路由里的专业ID（无参路径 `/profile/industry` 时为空，由册子回填） */
const routeMajorId = computed(() => (route.params.majorId ? String(route.params.majorId) : ''))
const majorName = ref('')

const loading = ref(true)
const loadError = ref('')

const submissions = ref([])
const submissionId = ref(null)
const submission = ref(null)
/** 列表里有册子、但都不属于顶部选中的学年 → 空态提示切学年（不再退回全量，见 pickSubmission） */
const yearEmpty = ref(false)

/** 运行时阈值（FillRuntimeParamVo）；未下发时为 null，不用本地常量兜底 */
const runtimeParams = ref(null)
const progress = ref(null)
const checkReport = ref(null)

const maps = ref([])
const chainOptions = ref([])
/** chainId → 环节选项（按需拉取并缓存） */
const linkCache = reactive({})
/** chainId → 该链的**证据企业候选**（按需拉取并缓存；证据企业只能选自本链） */
const entCache = reactive({})
/** fileId → 附件逻辑文件名（佐证材料行要显示真实文件名） */
const fileNames = reactive({})
const savingAll = ref(false)

/* ---------------- 角色 / 页头语境 ---------------- */

const roleId = computed(() => resolveMenuRole(userStore.roles))
const fillView = computed(() => roleId.value === 'major')

/**
 * 页头副标题
 *
 * ★ 2026-11-02：去掉「链上证据企业 ≥N 家」——该阈值口径的需求已取消
 *   （产业图改表格填报，校验改按有效内容判定，不再挂条数/家数指标）。
 */
const subtitle = computed(() => `${displayMajorName.value} · 产业链挂接、切入位置与环节定位`)

/* ---------------- 权限 / 状态派生 ---------------- */

function hasPerm(code) {
  const list = userStore.permissions || []
  return list.includes('*:*:*') || list.includes(code)
}
const canWriteMap = computed(() => hasPerm('sztb:industryMap:add'))
const canCheck = computed(() => hasPerm('sztb:submission:query'))
/**
 * 「提报新链」是**另一条权限串**：`sztb:chainApply:add`（后端把提报 2236 与审批 2239 分开授权，
 * 103 专业负责人有 add、没有 audit）。所以不能拿产业图的写权限当判据 ——
 * 两者任一缺失，入口要么点了 403，要么本该提报的人看不见入口。
 */
const canApplyChain = computed(() => hasPerm('sztb:chainApply:add'))
/**
 * ★★ 可编辑判定**只认服务端**（`SubmissionDetailVo#editable`），不再按 `submission.status` 自算。
 * 后端把「行级归属 → 批次阶段 → 册子状态」三道合一下发；前端各算一遍会与工作台漂移
 * （实锤 2026-10-08/09：批次到快照时工作台说「没有可填批次」，本页按 draft 说「可编辑」且能落库）。
 * 本页还叠加「账号有没有产业图写权限」这一维 —— 那是**角色**问题，服务端 editable 不覆盖。
 * 服务端未表态（详情取不到 / 无 sztb:submission:query）时按只读处理（fail-closed）。
 */
const { editable: serverEditable, editableError, applyDetail: applyEditState, reset: resetEditState } =
  createEditState()
/** 服务端明确允许改（未知态 false） */
const editableByServer = computed(() => serverEditable.value === true)
const canEdit = computed(() => editableByServer.value && canWriteMap.value)
/**
 * 只读原因：优先后端 `editableError`（阶段类原因只有后端知道）；取不到时退回本地句子。
 * 本地句子拆两档：确实是权限问题 / 只是册子状态或阶段不允许。
 */
const readOnlyReason = computed(() => {
  if (editableError.value) return editableError.value
  if (!canWriteMap.value) {
    return '本账号无产业图写入权限，本页以只读方式呈现。'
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

/** ★ 产业图 / 岗位图已改表格填报，老表口径的降级提醒不再展示（见 utils/fillCheck.js） */
const blocks = computed(() => visibleCheckItems(checkReport.value?.blocks))
const warns = computed(() => visibleCheckItems(checkReport.value?.warns))
const checkItems = computed(() => blocks.value.concat(warns.value))

/** 阈值仅在上游下发时用于提示文案，缺失则整句不显示 */
const evidenceMin = computed(() => runtimeParams.value?.chainEvidenceMin ?? null)
const dragonMin = computed(() => runtimeParams.value?.chainDragonMin ?? null)

/* ---------------- 字典取值 ---------------- */

/**
 * 取字典项。
 * ★ 入参有两种形态，必须都兼容：
 *   · 模板里：`useSztbDict()` 返回的 setup ref 会被 Vue 自动解包，传进来直接是**数组**
 *   · JS 里（computed）：传的是 ref 本身，要读 `.value`
 *   早期只写 `refObj?.value` ⇒ 模板调用恒拿到 undefined ⇒ 查不到任何字典项，
 *   标签直接漏出 dict_value（dragon / normal / dragon_support），颜色也恒为默认灰。
 */
function findDict(refObj, value) {
  const list = Array.isArray(refObj) ? refObj : refObj?.value
  if (!Array.isArray(list)) return undefined
  return list.find((d) => String(d.value) === String(value))
}
function labelOf(refObj, value) {
  if (value === null || value === undefined || value === '') return '—'
  const hit = findDict(refObj, value)
  if (hit) return hit.label
  // 字典没有这一档（或字典还没回来）时也不要把英文码漏到界面上
  return /^[A-Za-z0-9_-]+$/.test(String(value)) ? '—' : String(value)
}
function tagOf(refObj, value) {
  const hit = findDict(refObj, value)
  return hit && hit.elTagType ? hit.elTagType : 'info'
}

/* ---------------- 选项 ---------------- */

function chainNameOf(chainId) {
  const hit = chainOptions.value.find((c) => String(c.chainId) === String(chainId))
  return hit ? hit.chainName : ''
}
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

/**
 * 证据企业候选：**按链取**（`dim_enterprise_chain`），不再出全量。
 *
 * ★ 2026-10-09：后端已把「证据企业必须挂在本链上」落成**硬校验**
 *   （`IndustryMapServiceImpl#validateEvidence` ← `enforceableChainEnts(map.chainId)`）。
 *   前端若还出全量，用户能选到链外企业、却只在**保存时**才被拒 ——
 *   与其让人白填一次，不如让下拉里根本不出现。
 *
 * ★ 但后端那条校验**带兜底门槛**：本链企业池 < `evidenceFloor.chainEvidence` 时不判
 *   （主数据没维护的链一旦硬判，「≥N 家」就成了永远不可满足的条件，册子直接死锁）。
 *   所以这里必须**镜像同一门槛**：池子不够时退回全量口径，与后端行为保持同构 ——
 *   否则用户在本链只能看到 0~N 家企业，却要凑出 ≥N 家的硬指标。
 *   （两条 SQL 同源同口径，都走 `dim_enterprise_chain` + `del_flag='0'` 且去重，
 *     故前端用返回条数判定与后端 `pool.size()` 等价。）
 */
function entsOf(chainId) {
  return chainId ? entCache[chainId] || [] : []
}

async function ensureEnts(chainId) {
  if (!chainId || entCache[chainId]) return
  try {
    const res = await listEnterpriseOptions(chainId)
    let list = res.data || []
    // 镜像 `enforceableChainEnts`：池子低于门槛 → 后端不硬判 → 下拉退回全量
    const floor = evidenceMin.value ?? DEFAULT_CHAIN_EVIDENCE_MIN
    if (list.length < floor) {
      const all = await listEnterpriseOptions().catch(() => null)
      if (all) list = all.data || list
    }
    entCache[chainId] = list
  } catch (e) {
    entCache[chainId] = []
  }
}

/**
 * 证据企业下拉的占位文案。
 *
 * ★ 2026-10-29 去掉了「请先保存本条挂接，再挂证据企业」那一档 —— 选择已是本地草稿，
 *   点保存时随挂接行一起提交（`/industryMap/save`），不再需要先落库。
 */
function evPlaceholder(m, idx) {
  if (!m.chainId) return '请先选择产业链'
  return `为「挂接 ${idx + 1}」选择证据企业（可多选，仅限本链企业）`
}

function isPicked(m, l) {
  return String(l.linkId) === String(m.linkId)
}
function pickLink(m, l) {
  if (String(m.linkId) === String(l.linkId)) return
  m.linkId = l.linkId
  m._dirty = true
}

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

/**
 * 服务端已落库的证据企业快照（entId + fileId + entName）。
 *
 * ★ 用途有二：
 *   1. 「有未保存的修改」黄标 —— 草稿与快照的 entId 集合不一致时也算脏（不只靠 `_dirty` 标记）；
 *   2. 保存前判断「这次要删掉的证据行里有没有带附件」→ 触发二次确认
 *      （删证据行不会删 biz_file，附件会变孤儿，这是现状口径）。
 */
function snapshotEvidence(evidences) {
  return (evidences || []).map((e) => ({
    entId: e.entId,
    fileId: e.fileId ?? null,
    entName: e.entName || ''
  }))
}

/**
 * 切入位置回显 → 数组。
 * 优先用服务端拆好的 `schoolPositionList`（保序、已去重）；老数据 / 老接口没有该字段时，
 * 退化成对 `schoolPosition` 逗号串做拆分（顺带 trim + 去空项，与后端 SchoolPositionUtils 同口径）。
 */
function positionsOfRow(row) {
  if (Array.isArray(row?.schoolPositionList)) return [...row.schoolPositionList]
  return String(row?.schoolPosition || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean)
}

function toForm(row) {
  return {
    _key: 'm' + (row.mapId != null ? row.mapId : Math.random().toString(36).slice(2)),
    _dirty: false,
    _saving: false,
    mapId: row.mapId ?? null,
    seqNo: row.seqNo ?? null,
    chainId: row.chainId ?? null,
    chainCode: row.chainCode || '',
    linkId: row.linkId ?? null,
    schoolPositions: positionsOfRow(row),
    growthLinkId: row.growthLinkId ?? 0,
    techScenario: row.techScenario || '',
    trendText: row.trendText || '',
    trendSource: row.trendSource || '',
    evidenceCount: row.evidenceCount ?? 0,
    evidenceOkFlag: row.evidenceOkFlag ?? null,
    evidences: row.evidences || [],
    _savedEvidences: snapshotEvidence(row.evidences)
  }
}

async function init() {
  loading.value = true
  loadError.value = ''
  maps.value = []
  submission.value = null
  submissions.value = []
  runtimeParams.value = null
  progress.value = null
  checkReport.value = null
  try {
    // 产业链下拉：全校公用主数据，失败不阻断正文。
    // ★ 证据企业候选**不在这里拉**：它必须按链取（见 `ensureEnts`）——
    //   全局全量会让用户选到链外企业，而保存时被后端硬校验拒绝。
    const chains = await listChainOptions().catch(() => null)
    chainOptions.value = chains?.data || []
    await loadSubmissions()
  } catch (e) {
    loadError.value = e?.message || '产业图数据加载失败，请稍后重试'
  } finally {
    loading.value = false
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
  maps.value = []
  runtimeParams.value = null
  progress.value = null
  checkReport.value = null
  // 未知态按只读渲染，等详情回来再定（别把上一份册子的结论带过来）
  resetEditState()
  await Promise.all([loadMaps(id), loadDetailExtras(id)])
  // ★ 证据企业候选按链取，而门槛判定要用 `evidenceMin`（来自 runtimeParams）——
  //   必须等 loadDetailExtras 回来之后再拉，否则阈值还没到位、兜底判断会失真。
  const withChain = maps.value.filter((m) => m.chainId)
  await Promise.all(withChain.map((m) => ensureEnts(m.chainId)))
}

async function loadMaps(id) {
  const res = await listIndustryMap({ submissionId: id, pageNum: 1, pageSize: 50 })
  const rows = res.rows || []
  // 列表接口刻意不回填 evidences（避免 N+1）→ 逐条补明细；条数已不设上限，实际量级小，代价可接受
  const full = await Promise.all(
    rows.map((r) => getIndustryMap(r.mapId).then((d) => d.data || r).catch(() => r))
  )
  maps.value = full
    .slice()
    .sort((a, b) => Number(a.seqNo || 0) - Number(b.seqNo || 0))
    .map(toForm)
  await Promise.all(maps.value.filter((m) => m.chainId).map((m) => ensureLinks(m.chainId)))
  ensureFileNames()
}

/**
 * 佐证附件只存 fileId，文件名要另查（`getBizFile`）。
 * 数量＝证据企业行数（≤ 几条），逐条补名；失败就回落占位文案，不影响正文。
 */
async function ensureFileNames() {
  const ids = []
  maps.value.forEach((m) => {
    (m.evidences || []).forEach((e) => {
      if (e.fileId && !fileNames[e.fileId]) ids.push(e.fileId)
    })
  })
  if (!ids.length) return
  await Promise.all(
    ids.map(async (id) => {
      try {
        const res = await getBizFile(id)
        fileNames[id] = res.data?.fileName || ''
      } catch (e) {
        fileNames[id] = ''
      }
    })
  )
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
    // 静默降级：正文已由 industryMap 接口加载，阈值与预检报告不可得而已
  }
}

/* ---------------- 导航 ---------------- */

/**
 * 跳转到四图一表的某个子页。
 * ★ 带参路由旁边有一整套无参 Legacy 路由，`majorId` 为空时**必须**走无参路径 ——
 *   拼 `/profile//post` 会被 `:majorId` 判成空段而落 catch-all 404。
 */
function goTab(tab) {
  const id = majorId.value
  router.push(id ? `/profile/${id}/${tab}` : `/profile/${tab}`)
}

/* ---------------- 编辑动作 ---------------- */

/**
 * 接口失败时全局拦截器已经弹过错误提示（业务性拒绝如「链下已挂 N 个岗位」也走这条路），
 * 这里把 promise 收口，避免未处理的 rejection 冒到控制台。
 */
async function guard(fn) {
  try {
    return await fn()
  } catch (e) {
    console.warn('[industry] 操作未完成：', (e && e.message) || e)
    return null
  }
}

function addChain() {
  const last = maps.value[maps.value.length - 1]
  maps.value.push({
    _key: 'new-' + Date.now(),
    _dirty: true,
    _saving: false,
    mapId: null,
    seqNo: null,
    chainId: null,
    chainCode: '',
    linkId: null,
    // 同一专业多条链的切入位置通常一致，沿用上一条减少重复点击（拷贝数组，别共享引用）
    schoolPositions: [...(last?.schoolPositions || [])],
    growthLinkId: 0,
    techScenario: '',
    trendText: '',
    trendSource: '',
    evidenceCount: 0,
    evidenceOkFlag: null,
    evidences: [],
    _savedEvidences: []
  })
}

async function onChainChange(m) {
  m.linkId = null
  m.growthLinkId = 0
  m._dirty = true
  // 换链后证据企业候选随之切到新链；已选证据企业**不动** —— 它是服务端真值，
  // 跨链残留由后端校验在保存时拒（存量脏数据不做前端静默清理）。
  await Promise.all([ensureLinks(m.chainId), ensureEnts(m.chainId)])
}

/**
 * 组装同步保存入参：挂接行字段 + 证据企业**整体声明**。
 *
 * ★ 2026-10-29：改用 `/industryMap/save`（后端 `d8b14f4`）——一次请求同时落挂接行与证据企业，
 *   服务端在同一事务里先建主键再绑企业。旧的 `addIndustryMap` + `addIndustryEvidenceBatch`
 *   两步路径因此退役（前端不再调用，接口仍在，供其它调用方/兼容期使用）。
 */
function buildSyncPayload(m) {
  return {
    // 空 = 新增；有值 = 修改（修改**不许换链**，传了 chainId 必须与库中一致）
    mapId: m.mapId || null,
    submissionId: submissionId.value,
    chainId: m.chainId || null,
    linkId: m.linkId || null,
    // 多选 → 英文逗号分隔串（后端 IndustryMapCreate 的 @Size(max=128) 按整串计长度）
    schoolPosition: (m.schoolPositions || []).join(',') || null,
    growthLinkId: m.growthLinkId ?? 0,
    techScenario: m.techScenario || null,
    trendText: m.trendText || null,
    trendSource: m.trendSource || null,
    // 整体声明语义：不传=不动证据 / [] = 清空 / 有值 = 交集保留（角色变则改）、新增、缺失删除。
    // 这里始终传当前草稿 —— 用户看到什么就提交什么，不搞「没动就不传」的暗规则。
    // ⚠ 不传 evidenceId：服务端按 entId 匹配已有行；已存在的行只更新角色，**不动 fileId**，
    //   所以这里 fileId 为空也不会把已上传的附件清掉。
    evidences: (m.evidences || []).map((e) => ({
      entId: e.entId,
      entRole: e.entRole || null,
      fileId: e.fileId || null,
      fileUrl: e.fileUrl || null
    }))
  }
}

/** 本次保存将删除、且**已挂佐证附件**的证据企业（删证据行不会删 biz_file，附件会变孤儿） */
function removedEvidenceWithFile(m) {
  const cur = new Set((m.evidences || []).map((e) => String(e.entId)))
  return (m._savedEvidences || []).filter((s) => s.fileId && !cur.has(String(s.entId)))
}

/**
 * 用服务端返回的整行**原地覆盖**表单对象。
 *
 * ★ 必须原地 `Object.assign`，不能 `splice(i, 1, fresh)` 换对象：
 *   调用方（`doSave` / 模板里的 `m`）手里握的是同一个引用，换掉之后后续读 `m.xxx` 全是旧值。
 * ★ 覆盖范围包括 `mapId`（新增转修改）、`evidenceCount` / `evidenceOkFlag`（服务端重算的派生列）
 *   与 `evidences`（带 evidenceId 的真值）—— 之后就能直接传佐证附件，不必再存一次。
 */
function applySaved(m, data) {
  const fresh = toForm(data)
  delete fresh._key
  Object.assign(m, fresh, { _key: m._key, _saving: false, _dirty: false })
  ensureFileNames()
}

/**
 * 保存单条挂接（挂接行 + 证据企业一起提交）。`silent` 用于「保存并进入岗位图」的批量保存：
 * 逐条静默保存，只在最后汇总提示，不弹 N 次成功框。
 * @returns {Promise<boolean>} 是否保存成功
 */
async function doSave(m, silent = false) {
  if (!m.chainId) {
    if (!silent) proxy.$modal.msgWarning('请先选择产业链')
    return false
  }
  if (!m.schoolPositions?.length) {
    if (!silent) proxy.$modal.msgWarning('请选择学校切入位置')
    return false
  }
  if (!m.linkId) {
    if (!silent) proxy.$modal.msgWarning('请选择切入环节')
    return false
  }
  // ★ 2026-10-11 补：后端 `IndustryMapCreate` 已加 `@NotBlank`（三年产业趋势研判 + 信息来源类型），
  //   但**只加在 create 上**（`IndustryMapUpdate` 没有）—— 这里与后端口径对齐，
  //   只在新增分支提前拦下，避免「填完点保存才吃一个 400」。
  //   修改分支刻意不拦：存量行可能是「留空保存」时代写进去的，强制补填会把
  //   「只想改个技术场景」变成「改不动」，且与后端 update 的宽松口径不一致。
  //   （`syncSave` 新增分支同样按 create 口径校验，前端这层只是提前把话说清楚。）
  if (!m.mapId) {
    if (!m.trendText) {
      if (!silent) proxy.$modal.msgWarning('请填写三年产业趋势研判')
      return false
    }
    if (!m.trendSource) {
      if (!silent) proxy.$modal.msgWarning('请选择信息来源')
      return false
    }
  }

  // ★ 删除带附件的证据企业 → 二次确认。口径：删证据行**不会**删 biz_file，
  //   已上传的附件会变成孤儿文件（后端本次也没改），所以必须让人知道再点确定。
  const losing = removedEvidenceWithFile(m)
  if (losing.length && !silent) {
    const names = losing.map((e) => e.entName || '企业 #' + e.entId).join('、')
    try {
      await proxy.$modal.confirm(
        `将移除「${names}」的证据企业记录，其已上传的佐证附件会变成孤儿文件（不会自动删除）。确定保存？`
      )
    } catch (e) {
      return false
    }
  }

  const isNew = !m.mapId
  m._saving = true
  let ok = false
  await guard(async () => {
    const res = await syncSaveIndustryMap(buildSyncPayload(m))
    const data = res.data
    if (!data) throw new Error('保存未返回挂接行')
    // ★ 原地覆盖：新增时 mapId 由服务端回填，证据企业带 evidenceId 回来 —— 当场就能传附件
    applySaved(m, data)
    if (!silent) proxy.$modal.msgSuccess(isNew ? '已添加挂接' : '已保存')
    ok = true
  })
  m._saving = false
  return ok
}

function saveMap(m) {
  return doSave(m, false)
}

/** 对齐 v2 的「暂存并进入岗位图」：先把改动落库，再跳岗位图 */
async function saveAndNext() {
  const pending = maps.value.filter((m) => hasUnsaved(m) && m.chainId)
  savingAll.value = true
  for (const m of pending) {
    await doSave(m, true)
  }
  savingAll.value = false
  // 只看落库后的最新状态：还有脏行说明有必填项没过，此时不跳转
  const stillDirty = maps.value.some((m) => hasUnsaved(m))
  if (stillDirty) {
    return proxy.$modal.msgWarning('有挂接未保存成功，请检查必填项后再进入岗位图')
  }
  proxy.$modal.msgSuccess(pending.length ? '产业图已保存' : '产业图无改动')
  goTab('post')
}

/**
 * 「有未保存的修改」判定。
 *
 * ★ 2026-10-29：判据从单看 `_dirty` 标记，改成「表单变过 **或** 证据草稿与服务端快照不一致」。
 *   后者是兜底：证据现在是本地草稿，万一某条路径漏置 `_dirty`，黄标也不会漏报。
 */
function hasUnsaved(m) {
  if (m._dirty) return true
  const saved = new Set((m._savedEvidences || []).map((s) => String(s.entId)))
  const cur = new Set((m.evidences || []).map((e) => String(e.entId)))
  if (saved.size !== cur.size) return true
  for (const id of cur) {
    if (!saved.has(id)) return true
  }
  return false
}

async function removeMap(m) {
  if (!m.mapId) {
    maps.value = maps.value.filter((x) => x._key !== m._key)
    return
  }
  try {
    await proxy.$modal.confirm(
      '删除后该链下的证据企业会一并删除；若链下已挂岗位，后端会拒绝并提示先移除岗位。确定删除？'
    )
  } catch (e) {
    return
  }
  await guard(async () => {
    await delIndustryMap(m.mapId)
    proxy.$modal.msgSuccess('已删除挂接')
    await loadMaps(submissionId.value)
  })
}

/* ---------------- 证据企业 ---------------- */

function evIdsOf(m) {
  return (m.evidences || []).map((e) => e.entId)
}

/** 龙头 / 龙头配套计数 —— 口径与后端 `IndustryEvidenceCheck` 完全一致 */
function dragonCountOf(m) {
  return (m.evidences || []).filter((e) => e.entRole === 'dragon' || e.entRole === 'dragon_support').length
}

/** 达标判定（阈值缺省时返回 known=false，不做本地推断） */
function evStatus(m) {
  const n = (m.evidences || []).length
  const min = evidenceMin.value
  const dmin = dragonMin.value
  const dragons = dragonCountOf(m)
  if (min == null && dmin == null) return { known: false, ok: false, n, dragons }
  const ok = (min == null || n >= min) && (dmin == null || dragons >= dmin)
  return { known: true, ok, n, dragons, min, dmin }
}

/**
 * 已选证据企业的计数提示
 *
 * ★ 2026-11-02：阈值口径的需求已取消 —— 不再显示「N / 下限」「已达标 / 不达标会阻断提交」，
 *   只客观报数量（含龙头或龙头配套的条数），避免让人以为还差几家才能提交。
 */
function evHintText(m) {
  const s = evStatus(m)
  const parts = [`已选 ${s.n} 家`]
  if (s.dragons) parts.push(`含龙头或龙头配套 ${s.dragons} 家`)
  return parts.join('，')
}

/** 计数提示不再着色（原按达标/不达标分红绿，阈值取消后没有“不达标”这回事） */
function evHintCls() {
  return ''
}

/**
 * 证据企业多选变更 → **只改本地草稿**（2026-10-29 起）。
 *
 * ★ 为什么不再逐次落库：证据表 `map_id` 是 NOT NULL，挂接行没落库就拿不到 ID，
 *   所以旧实现必须「先存挂接、再回来选企业」，而且每加一家都发一次请求、触发一次父链派生列重算。
 *   现在由 `/industryMap/save` 在同一事务里先建主键再绑企业，草稿期间零请求。
 * ★ 角色仍取「样本企业库」该企业的属性（`entAttr`，与样本企业库「属性」列同源、同一套字典），
 *   本页不提供改写入口 —— 两处都能改会变成两个真相源（2026-10-26 口径）。
 * ★ 不乐观更新服务端派生列：`evidenceCount` / `evidenceOkFlag` 等保存返回后由 `applySaved` 覆盖。
 */
function onEvidencesChange(m, vals) {
  const next = Array.isArray(vals) ? vals : []
  const byId = new Map((m.evidences || []).map((e) => [String(e.entId), e]))
  m.evidences = next.map((entId) => {
    const hit = byId.get(String(entId))
    // 已选过的保留原对象：里面可能带着 evidenceId（已落库）与 fileId（已传附件）
    if (hit) return hit
    const opt = entsOf(m.chainId).find((e) => String(e.entId) === String(entId))
    // 草稿行：evidenceId 为空（还没落库），entRole 先按企业库属性预填
    return {
      evidenceId: null,
      entId: entId,
      entName: opt?.entName || '',
      entRole: opt?.entAttr || null,
      entRoleLabel: '',
      fileId: null,
      fileUrl: null
    }
  })
  m._dirty = true
}

/** 企业名兜底：草稿行 / 新增行的 `entName` 可能为空，从链上企业候选里捞一次 */
function entNameOf(m, entId) {
  const hit = entsOf(m.chainId).find((e) => String(e.entId) === String(entId))
  return hit?.entName || '企业 #' + entId
}

/* ---------------- 佐证附件（挂在证据企业行） ---------------- */

/**
 * 佐证材料允许的扩展名（2026-10-29）
 *
 * ★ 必须与后端 `sys_config.file.allowExt` 保持一致（当前值 `pdf,jpg,png,xlsx,zip`）。
 *   前端这一层只做「提前拦截 + 说清原因」：不拦的话用户传了 doc/docx，要等后端
 *   返回格式错误才知道，提示还未必点明允许哪些格式。
 * ★ 注意**不含 xls**（老版 Excel）—— 后端白名单里没有，别想当然加进来。
 */
const EVI_ALLOW_EXT = ['pdf', 'jpg', 'png', 'xlsx', 'zip']
/** 单文件大小上限（MB）：与页面提示、后端 `file.maxSize` 同口径 */
const EVI_MAX_MB = 20
/** 文件选择器过滤（只是便利，用户仍可切「所有文件」，真正的把关在 uploadEvidenceFile） */
const EVI_ACCEPT = EVI_ALLOW_EXT.map((e) => '.' + e).join(',')

function attachLabel(ev) {
  if (!ev.fileId) return '尚未上传'
  return fileNames[ev.fileId] || '佐证附件'
}

async function uploadEvidenceFile(m, row, opt) {
  // ★ 附件挂在**证据行**上（biz_file.biz_id = evidenceId），草稿行还没有 ID，先保存再传
  if (!row.evidenceId) {
    proxy.$modal.msgWarning('请先保存本条挂接，再上传佐证材料')
    if (opt.onError) opt.onError(new Error('尚未保存'))
    return
  }
  const file = opt.file
  const dot = file.name.lastIndexOf('.')
  const ext = dot >= 0 ? file.name.slice(dot + 1).toLowerCase() : ''
  if (!EVI_ALLOW_EXT.includes(ext)) {
    proxy.$modal.msgWarning(`「${file.name}」格式不支持，仅支持 PDF / JPG / PNG / XLSX / ZIP`)
    if (opt.onError) opt.onError(new Error('不支持的格式'))
    return
  }
  if (file.size > EVI_MAX_MB * 1024 * 1024) {
    const mb = (file.size / 1024 / 1024).toFixed(1)
    proxy.$modal.msgWarning(`「${file.name}」${mb}MB，超过 ${EVI_MAX_MB}MB 上限，请压缩后再上传`)
    if (opt.onError) opt.onError(new Error('文件过大'))
    return
  }
  try {
    const res = await uploadBizFile(opt.file, 'industry_evidence', '产业图', row.evidenceId)
    const info = res.data || {}
    if (!info.fileId) throw new Error('上传未返回附件ID')
    await updateIndustryEvidence({ evidenceId: row.evidenceId, fileId: info.fileId, fileUrl: info.fileUrl })
    // ★ 原地回填，不整行重拉：重拉会用服务端值覆盖整张卡（含同卡其它尚未保存的草稿）
    row.fileId = info.fileId
    row.fileUrl = info.fileUrl
    if (info.fileName) fileNames[info.fileId] = info.fileName
    // 快照同步：否则「删除带附件的证据企业」的二次确认会漏判这一家
    const saved = (m._savedEvidences || []).find((s) => String(s.entId) === String(row.entId))
    if (saved) saved.fileId = info.fileId
    ensureFileNames()
    proxy.$modal.msgSuccess('佐证附件已上传')
    if (opt.onSuccess) opt.onSuccess(res)
  } catch (e) {
    if (opt.onError) opt.onError(e)
  }
}

async function downloadEvidence(row) {
  if (!row.fileId) return
  try {
    const info = await getBizFile(row.fileId)
    const blob = await downloadBizFile(row.fileId)
    saveAs(blob instanceof Blob ? blob : new Blob([blob]), info.data?.fileName || '佐证附件')
  } catch (e) {
    proxy.$modal.msgError('附件下载失败')
  }
}

/* ---------------- 提报新链（下拉里没有需要的链时的出口） ---------------- */

const chainApplyVisible = ref(false)
const chainApplySubmitting = ref(false)
const chainApplyRef = ref()
/** 拟挂行业下拉（选填；懒加载一次，失败不阻断提报） */
const gbOptions = ref([])
const chainApplyForm = ref(blankChainApply())
const chainApplyLinkRows = ref([])

const chainApplyRules = {
  chainName: [
    { required: true, message: '申请链名不能为空', trigger: 'blur' },
    { max: 100, message: '申请链名长度不能超过 100 个字符', trigger: 'blur' }
  ],
  remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
}

function blankChainApply() {
  // 刻意用空串而不是 undefined：el-input 绑 undefined 会变非受控告警
  return { chainName: '', gbId: undefined, gbCode: undefined, remark: '' }
}

function gbLabel(item) {
  return item.gbCode ? `${item.gbCode} ${item.gbName || ''}`.trim() : item.gbName || String(item.gbId)
}

async function openChainApply() {
  chainApplyForm.value = blankChainApply()
  chainApplyLinkRows.value = [{ link_code: '', link_name: '', link_order: 1 }]
  chainApplyVisible.value = true
  nextTick(() => chainApplyRef.value?.clearValidate())
  if (gbOptions.value.length) return
  try {
    const res = await listGbIndustry({ pageNum: 1, pageSize: 500 })
    gbOptions.value = res.rows || []
  } catch (e) {
    // 行业是选填项：取不到只提示一次，不让它挡住提报
    proxy.$modal.msgWarning('拟挂行业下拉加载失败，本次可先不填行业')
  }
}

/** 选行业  */
function onApplyGbChange(gbId) {
  const hit = gbOptions.value.find((g) => g.gbId === gbId)
  chainApplyForm.value.gbCode = hit ? hit.gbCode : undefined
}

function addApplyLinkRow() {
  chainApplyLinkRows.value.push({
    link_code: '',
    link_name: '',
    link_order: chainApplyLinkRows.value.length + 1
  })
}

function removeApplyLinkRow(index) {
  chainApplyLinkRows.value.splice(index, 1)
}

async function submitChainApply() {
  try {
    await chainApplyRef.value.validate()
  } catch (e) {
    return
  }
  // 环节行：**编码与名称须成对**（后端 `validateChainApply` 硬校验，缺一即整单拒绝）
  const dirtyRows = chainApplyLinkRows.value.filter(
    (r) => String(r.link_name || '').trim() || String(r.link_code || '').trim()
  )
  if (dirtyRows.some((r) => !String(r.link_name || '').trim())) {
    return proxy.$modal.msgWarning('拟建环节填了编码就必须填名称，请补齐「环节名称」后再提交')
  }
  const links = dirtyRows.map((r, i) => ({
    // 编码留空时按 L-01/L-02… 自动编号（格式取自 DimChainApplyCreate 的示例）
    link_code: String(r.link_code || '').trim() || 'L-' + String(i + 1).padStart(2, '0'),
    link_name: String(r.link_name || '').trim(),
    link_order: Number(r.link_order) || i + 1
  }))
  chainApplySubmitting.value = true
  await guard(async () => {
    await addChainApply({
      chainName: String(chainApplyForm.value.chainName || '').trim(),
      gbId: chainApplyForm.value.gbId,
      gbCode: chainApplyForm.value.gbCode,
      linksJson: JSON.stringify(links),
      remark: chainApplyForm.value.remark || undefined,
      // ★ applyMajorId / applyUserId 在后端是 @NotNull 必填（DimChainApplyCreate + 参数级 @Validated），
      //   但**用户不该手选** —— 提报只能以本人绑定的专业名义发起（后端 submitError 还会复核），
      //   故这里静默带上本页上下文：专业取当前册子的专业，人取当前登录用户。
      applyMajorId: majorId.value ? Number(majorId.value) : undefined,
      applyUserId: userStore.id
    })
    chainApplyVisible.value = false
    proxy.$modal.msgSuccess('已提交，待学院审批通过')
  })
  chainApplySubmitting.value = false
}

/* ---------------- 预检 ---------------- */

/** 只跑预检、不提交：本页没有提交入口（`提交册子` 在能力表页，见底部动作区注释） */
async function runCheck() {
  if (!submissionId.value) return
  await guard(async () => {
    const res = await checkSubmission(submissionId.value)
    checkReport.value = res.data || null
    if (checkReport.value?.passed) proxy.$modal.msgSuccess('预检通过')
    else proxy.$modal.msgWarning('预检未通过，请查看「提交预检」')
  })
}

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

watch(routeMajorId, () => init())
onMounted(() => init())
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

.w-full {
  width: 100%;
}

.mono {
  font-variant-numeric: tabular-nums;
}

/* ---------- 册子状态 + 进度卡 ---------- */
.status-card {
  margin-bottom: 16px;
}

.status-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.status-main {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 1;
  min-width: 0;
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
  gap: 8px;
}

.batch-picker {
  width: 260px;
}

.status-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 20px;
  margin-top: 8px;
  padding-top: 10px;
  border-top: 1px dashed var(--mju-border);
  font-size: 12px;
  color: var(--mju-text-secondary);
}

/* ---------- 预检报告 ---------- */
.check-card {
  margin-bottom: 16px;
}

.check-list {
  list-style: none;
  margin: 0;
  padding: 0;

  li {
    display: flex;
    align-items: flex-start;
    gap: 8px;
    padding: 6px 0;
    border-top: 1px dashed var(--mju-border);

    &:first-child {
      border-top: none;
    }
  }

  .ck-msg {
    flex: 1;
    font-size: 13px;
    color: var(--mju-text-primary);
    line-height: 1.6;
  }

  .ck-target {
    font-size: 11px;
    color: var(--mju-text-muted);
    white-space: nowrap;
  }
}

/* ---------- 链卡片 ---------- */
.chain-card {
  margin-bottom: 16px;

  .card-title-sub {
    font-size: 14px;
    font-weight: 500;
    color: var(--mju-primary);
    margin-left: 4px;
  }
}

.chain-form {
  :deep(.el-form-item:last-child) {
    margin-bottom: 0;
  }
}

/* 环节序列预览（对齐 v2 ChainSelector 的 preview；点即选「环节定位」）
   ★ width:100% 是必要的：`el-form-item__content` 本身是 flex 行，
     不占满一整行的话，下面的「不支持换链」提示会挤在同一行的末尾。 */
.seg-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  width: 100%;
  margin-top: 6px;
}

.seg-chip {
  display: inline-flex;
  align-items: center;
  padding: 1px 9px;
  border-radius: 10px;
  border: 1px solid var(--mju-card-edge);
  background: #f7faff;
  color: var(--mju-text-secondary);
  font-size: 11px;
  line-height: 1.7;
  transition: all 0.2s;

  &.is-pickable {
    cursor: pointer;

    &:hover {
      border-color: var(--mju-primary);
      color: var(--mju-primary);
    }
  }

  &.is-on {
    background: #eaf2ff;
    border-color: #c2d6fa;
    color: var(--mju-primary);
    font-weight: 600;
  }
}

/* 切入位置：6 宫格卡片式多选（v2 版式，含说明文案）
 * ★ 2026-10-30 后端改多值后，控件从 el-radio-button 换成 el-checkbox-button：
 *   EP 2.13 的实际类名是 `el-checkbox-button__original`（不是 `__original-checkbox`），
 *   选中态类名是 `is-checked`（radio 那边是 `is-active`）——三处选择器必须一起换，
 *   漏一处就会出现「选中了但字还是深灰、落在浅蓝底上看不清」。
 *   3 列 grid 布局与卡片内排版保持不变。 */
.pos-group {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  width: 100%;

  :deep(.el-checkbox-button) {
    height: auto;
  }

  :deep(.el-checkbox-button__inner) {
    width: 100%;
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: flex-start;
    justify-content: flex-start;
    padding: 10px 14px;
    line-height: 1.5;
    text-align: left;
    white-space: normal;
    border-radius: 6px;
  }

  .opt-label {
    display: block;
    font-size: 14px;
    font-weight: 600;
    line-height: 1.4;
    color: var(--mju-text-primary);
  }

  .opt-desc {
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
    min-height: 32px;
    margin-top: 2px;
    font-size: 11px;
    line-height: 1.45;
    color: var(--mju-text-muted);
  }

  /**
   * ★★ 必须显式改选中态：Element Plus 的按钮型选择器选中是「主色实底 + 白字」，
   *   而本页每个卡片里是「加粗标题 + 灰色说明」两个 span —— EP 的 `color: #fff`
   *   打在 `__inner` 上，被 `.opt-label` / `.opt-desc` 各自显式声明颜色覆盖掉，
   *   结果是**深灰文字落在深蓝底上**，实测截图里整块看不见字。
   *   这里按 v2 的观感改成「浅蓝底 + 主色描边 + 主色字」。
   */
  :deep(.el-checkbox-button.is-checked .el-checkbox-button__inner) {
    background: #eaf2ff;
    border-color: var(--mju-primary);
    color: var(--mju-primary);
    box-shadow: none;
  }

  :deep(.el-checkbox-button__original:checked + .el-checkbox-button__inner .opt-label) {
    color: var(--mju-primary);
  }

  :deep(.el-checkbox-button__original:checked + .el-checkbox-button__inner .opt-desc) {
    color: rgba(10, 87, 240, 0.7);
  }
}

.src-group {
  display: inline-flex;
  flex-wrap: wrap;

  /* 与「切入位置」卡片同一口径：v2 的信息来源 segmented 选中是浅蓝底 + 主色描边，
     不用 EP 默认的实底主色（那会和同页的卡片式单选框风格打架） */
  :deep(.el-radio-button.is-active .el-radio-button__inner) {
    background: #eaf2ff;
    border-color: var(--mju-primary);
    color: var(--mju-primary);
    box-shadow: none;
  }
}

.field-hint {
  /* ★ `el-form-item__content` 是 flex 行：同一条 form-item 里放了 select + 提示 + 本链角色，
     不给 width:100% 的话这三块会并排挤在一行，标签一多就互相压缩。 */
  width: 100%;
  margin-top: 6px;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.5;

  &.is-warn {
    color: #ff7d00;
  }

  &.is-ok {
    color: #00b42a;
  }

  &.muted-hint {
    margin-top: 0;
  }

  code {
    color: var(--mju-text-muted);
    font-size: 12px;
  }
}

/* 下拉项：名称 + 次要信息 */
.opt-name {
  margin-right: 10px;
}

.opt-meta {
  float: right;
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* ---------- 证据企业多选：全部平铺展示（不折叠成「+N」） ---------- */
/* 实测 EP 2.9 的 DOM 与自带样式（node_modules/element-plus/theme-chalk/src/select.scss）：
     .el-select__wrapper        display:flex; align-items:center;   min-height:32px
       └ .el-select__selection  display:flex; flex-wrap:wrap;        ← 自带换行
           └ .el-select__selected-item  display:flex; flex-wrap:wrap
               └ .el-tag                height:32px; white-space:nowrap
                   └ .el-select__tags-text   @include utils-ellipsis ← 真正截断处
   所以只需补三处自带没做的：① wrapper 允许纵向长高 ② tags-text 解除省略号
   ③ 输入框在换行后仍占满整行。selection / selected-item 的 flex-wrap 自带，无需重写。 */
.ev-select :deep(.el-select__wrapper) {
  /* 自带只有 min-height + align-items:center，多行时行高会被压扁；改 stretch 让每行各占其高 */
  align-items: stretch;
  height: auto;
  min-height: 32px;
  padding-top: 4px;
  padding-bottom: 4px;
}

.ev-select :deep(.el-select__selection) {
  align-items: flex-start;
  row-gap: 4px;
}

.ev-select :deep(.el-select__selected-item) {
  /* 标签按内容宽度排；默认会参与 flex 收缩，长企业名就被压窄了 */
  flex: 0 0 auto;
  max-width: 100%;
}

/* ★ 关键：tags-text 自带 utils-ellipsis（overflow:hidden + text-overflow:ellipsis + nowrap），
   企业名被截成「华为技术有限…」就无法核对是哪个法人主体，这里解除省略号让它完整显示。 */
.ev-select :deep(.el-select__tags-text) {
  display: inline;
  max-width: none;
  overflow: visible;
  text-overflow: clip;
  white-space: nowrap;
}

.ev-select :deep(.el-tag) {
  max-width: none;
}

/* 输入框换行后要能独占新行剩余宽度，否则光标挤在最后一个标签后面 */
.ev-select :deep(.el-select__input) {
  flex: 1 1 80px;
  min-width: 80px;
}

/* ---------- 本链角色（BR-FILL-02 龙头判定列） ---------- */
.ev-roles {
  /* 同 .field-hint：不占满整行就会与上面的 select / 提示挤在同一 flex 行 */
  width: 100%;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  margin-top: 8px;
}

.ev-roles-label {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.ev-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 2px 8px 2px 10px;
  border: 1px solid var(--mju-card-edge);
  border-radius: 14px;
  background: #f7faff;
  font-size: 12px;
}

.ev-chip-name {
  color: var(--mju-text-secondary);
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ---------- 佐证材料（挂在证据企业行，一家一行） ---------- */
.attach-block {
  width: 100%;
}

.attach-list {
  list-style: none;
  margin: 4px 0 0;
  padding: 0;
}

.attach-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 5px 0;
  font-size: 13px;

  & + .attach-row {
    border-top: 1px dashed var(--mju-border);
  }
}

.att-ico {
  color: var(--mju-primary);
  flex-shrink: 0;
}

.att-name {
  color: var(--mju-text-primary);
  max-width: 320px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.att-ent {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.att-ops {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

/* ---------- 链内保存 ---------- */
.chain-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 12px;
  padding-left: 100px;
}

/* ---------- 提报新链（下拉出口 + 弹窗） ---------- */
.apply-chain-line {
  /* 同 .field-hint：`el-form-item__content` 是 flex 行，不占满会与 select 挤在同一行 */
  width: 100%;
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 2px;
}

.apply-chain-hint {
  font-size: 12px;
  color: var(--mju-text-muted);
}

.apply-chain-empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-bottom: 16px;
  padding: 12px 0;
}

.ca-alert {
  margin-bottom: 14px;
}

.ca-links {
  width: 100%;
}

.ca-links-add {
  margin-top: 8px;
}

/* ---------- 添加挂接 ---------- */
.add-chain-card {
  display: flex;
  justify-content: center;
  align-items: center;
  padding: 0;
  border: 1.5px dashed var(--mju-card-edge);
  box-shadow: none;
  margin-bottom: 16px;

  .add-chain-btn {
    width: 100%;
    height: 48px;
    border: none;
    background: transparent;
    color: var(--mju-primary);
    font-weight: 500;
    font-size: 14px;
    box-shadow: none;

    &:hover {
      background: rgba(10, 87, 240, 0.06);
    }
  }
}

/* ---------- 底部动作 ---------- */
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
