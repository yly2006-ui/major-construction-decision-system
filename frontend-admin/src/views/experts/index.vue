<!-- 专家库总览（原型见 mvp/web/src/views/Experts.vue）
     数据源：模块 05 专家与评审（docs/module/MODULE-05-DESCRIPTION.md §3.1 / §3.3 / §3.5） -->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">评审专家库</h2>
        <!-- 写操作入口：单条走表单弹窗，多条走「批量」（可粘贴 Excel 区块） -->
        <div class="head-actions">
          <el-button type="primary" :icon="Plus" @click="openSingle" v-hasPermi="['sztb:expert:add']">新增专家</el-button>
          <el-button type="primary" plain :icon="Upload" @click="openBatch" v-hasPermi="['sztb:expert:add']">批量新增</el-button>
          <el-button :icon="Key" @click="openAccountBatch" v-hasPermi="['sztb:expertAccount:batchAdd']">批量建号</el-button>
        </div>
      </div>
      <p class="mju-head-sub">专家档案 · 企业挂靠关系 · COI 申报状态</p>
    </div>

      <DataFallbackAlert :show="degraded" />

      <div class="page-card filter-card filters">
        <el-select v-model="filterType" placeholder="按类型" clearable style="width: 150px; margin-right: 12px">
          <el-option v-for="d in eval_expert_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
        <el-select v-model="filterCoi" placeholder="按 COI 状态" clearable style="width: 160px; margin-right: 12px">
          <el-option v-for="d in eval_coi_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
        <el-select v-model="filterStatus" placeholder="按专家状态" clearable style="width: 150px; margin-right: 12px">
          <el-option v-for="d in eval_expert_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
        <el-input v-model="search" placeholder="搜索专家姓名 / 单位" style="width: 240px" clearable />
        <span class="filters-count">
          共 {{ filtered.length }} / {{ list.length }} 名
          <template v-if="industryText"> · {{ industryText }}</template>
        </span>
      </div>

      <div class="page-card table-card">
        <div class="card-header">
          <span class="card-title-icon"><el-icon><UserFilled /></el-icon></span>
          <span class="card-title">专家列表</span>
          <div class="card-head-extra"></div>
        </div>
      <el-table :data="filtered" border v-loading="loading" style="width: 100%">
        <el-table-column prop="expertCode" label="专家编码" width="120" />
        <el-table-column prop="expertName" label="姓名" width="110" />
        <el-table-column prop="expertType" label="类型" width="110">
          <template #default="{ row }">
            <dict-tag :options="eval_expert_type" :value="row.expertType" />
          </template>
        </el-table-column>
        <el-table-column prop="titleName" label="职称" width="110">
          <template #default="{ row }">{{ row.titleName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="specialty" label="专业领域" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.specialty || '—' }}</template>
        </el-table-column>
        <el-table-column prop="orgName" label="单位" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.orgName || '—' }}</template>
        </el-table-column>
        <el-table-column label="企业挂靠" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="relationsOf(row.expertId).length">
              <el-tag type="warning" size="small" style="margin-right: 6px">
                {{ relationsOf(row.expertId).length }} 条
              </el-tag>
              {{ relationsOf(row.expertId).map(relationEnt).join('、') }}
            </span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="COI 申报" width="120">
          <template #default="{ row }">
            <dict-tag :options="eval_coi_status" :value="coiStatusOf(row.expertId)" />
          </template>
        </el-table-column>
        <el-table-column label="专家状态" width="110">
          <template #default="{ row }">
            <dict-tag :options="eval_expert_status" :value="row.expertStatus" />
          </template>
        </el-table-column>
        <!-- 评审端登录账号：一名专家最多一个账号（expertId 一对一），未建号显示灰标签 -->
        <el-table-column label="评审账号" width="120">
          <template #default="{ row }">
            <el-tooltip
              v-if="accountOf(row.expertId)"
              :content="'登录名：' + (accountOf(row.expertId).loginName || '—')"
              placement="top"
            >
              <dict-tag :options="eval_expert_account_status" :value="accountOf(row.expertId).accountStatus" />
            </el-tooltip>
            <el-tag v-else type="info" size="small" effect="plain">未建号</el-tag>
          </template>
        </el-table-column>
        <!-- 账号操作直接落在行内：有账号给「详情 / 修改 / 删除」，无账号给「建号」 -->
        <el-table-column label="操作" width="230" align="center" fixed="right">
          <template #default="{ row }">
            <template v-if="accountOf(row.expertId)">
              <el-button link type="primary" :icon="View" @click="openAccountDetail(accountOf(row.expertId))" v-hasPermi="['sztb:expertAccount:query']">详情</el-button>
              <el-button link type="primary" :icon="Edit" @click="openAccountEdit(accountOf(row.expertId))" v-hasPermi="['sztb:expertAccount:edit']">修改</el-button>
              <el-button link type="danger" :icon="Delete" @click="removeAccount(accountOf(row.expertId))" v-hasPermi="['sztb:expertAccount:remove']">删除</el-button>
            </template>
            <el-button v-else link type="primary" :icon="Key" @click="openAccountAddFor(row)" v-hasPermi="['sztb:expertAccount:add']">建号</el-button>
          </template>
        </el-table-column>
      </el-table>

    </div>
  </div>

  <!-- 单条新增 -->
  <el-dialog title="新增专家" v-model="singleOpen" width="640px" append-to-body>
    <el-form ref="singleFormRef" :model="singleForm" :rules="expertRules" label-width="100px">
      <el-row>
        <el-col :span="12">
          <el-form-item label="专家编码" prop="expertCode">
            <el-input v-model="singleForm.expertCode" placeholder="留空则自动生成" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="专家姓名" prop="expertName">
            <el-input v-model="singleForm.expertName" placeholder="请输入专家姓名" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-row>
        <el-col :span="12">
          <el-form-item label="专家类型" prop="expertType">
            <el-select v-model="singleForm.expertType" placeholder="请选择" style="width: 100%">
              <el-option v-for="d in eval_expert_type" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="专家状态" prop="expertStatus">
            <el-select v-model="singleForm.expertStatus" placeholder="请选择" style="width: 100%">
              <el-option v-for="d in eval_expert_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item label="所在单位" prop="orgName">
        <el-input v-model="singleForm.orgName" placeholder="请输入所在单位/学校" />
      </el-form-item>
      <el-row>
        <el-col :span="12">
          <el-form-item label="职称" prop="titleName">
            <el-input v-model="singleForm.titleName" placeholder="如 教授 / 高级工程师" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="专业领域" prop="specialty">
            <el-input v-model="singleForm.specialty" placeholder="如 软件工程" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-row>
        <el-col :span="12">
          <el-form-item label="手机号" prop="phone">
            <el-input v-model="singleForm.phone" placeholder="请输入手机号" maxlength="11" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="singleForm.email" placeholder="请输入邮箱" />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>
    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="singleSubmitting" @click="submitSingle">确 定</el-button>
        <el-button @click="singleOpen = false">取 消</el-button>
      </div>
    </template>
  </el-dialog>

  <!-- 批量新增：多行录入 + 可粘贴 Excel 区块；后端只有单条 POST /sztb/expert，
       故「批量」= 前端逐条提交并汇总成功/失败明细 -->
  <el-dialog title="批量新增专家" v-model="batchOpen" width="1080px" append-to-body>

    <div class="batch-toolbar">
      <el-button type="primary" plain :icon="Plus" @click="addBatchRow">增加一行</el-button>
      <el-button type="primary" plain :icon="Document" @click="pasteVisible = !pasteVisible">
        {{ pasteVisible ? '收起粘贴框' : '粘贴 Excel 数据' }}
      </el-button>
      <el-button plain :icon="Delete" :disabled="!batchRows.length" @click="batchRows = []">清空</el-button>
      <span class="batch-count">共 {{ batchRows.length }} 行，其中有效 {{ validRows.length }} 行</span>
    </div>

    <div v-if="pasteVisible" class="paste-box">
      <el-input
        v-model="pasteText"
        type="textarea"
        :rows="4"
        placeholder="在此粘贴 Excel 区块（Tab 分隔）；首行若是表头会自动跳过"
      />
      <div class="paste-actions">
        <el-button type="primary" size="small" @click="parsePaste">解析为行</el-button>
        <el-button size="small" @click="pasteText = ''">清空输入</el-button>
      </div>
    </div>

    <el-table :data="batchRows" border size="small" max-height="360" class="batch-table">
      <el-table-column label="#" type="index" width="50" align="center" />
      <el-table-column label="姓名 *" min-width="120">
        <template #default="{ row }">
          <el-input v-model="row.expertName" size="small" placeholder="必填" />
        </template>
      </el-table-column>
      <el-table-column label="类型 *" min-width="150">
        <template #default="{ row }">
          <el-select v-model="row.expertType" size="small" placeholder="必填" style="width: 100%">
            <el-option v-for="d in eval_expert_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="所在单位" min-width="180">
        <template #default="{ row }">
          <el-input v-model="row.orgName" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="职称" min-width="130">
        <template #default="{ row }">
          <el-input v-model="row.titleName" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="专业领域" min-width="150">
        <template #default="{ row }">
          <el-input v-model="row.specialty" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="手机号" min-width="130">
        <template #default="{ row }">
          <el-input v-model="row.phone" size="small" maxlength="11" />
        </template>
      </el-table-column>
      <el-table-column label="邮箱" min-width="180">
        <template #default="{ row }">
          <el-input v-model="row.email" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="80" align="center" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="batchRows.splice($index, 1)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="还没有数据行，点「增加一行」或粘贴 Excel 区块" :image-size="70" />
      </template>
    </el-table>

    <div v-if="batchResult" class="batch-result">
      <el-alert
        :type="batchResult.failed.length ? 'warning' : 'success'"
        show-icon
        :closable="false"
        :title="`提交完成：成功 ${batchResult.ok} 条，失败 ${batchResult.failed.length} 条`"
      >
        <template v-if="batchResult.failed.length">
          <div v-for="f in batchResult.failed.slice(0, 8)" :key="f.index" class="fail-line">
            第 {{ f.index }} 行「{{ f.name }}」：{{ f.reason }}
          </div>
          <div v-if="batchResult.failed.length > 8" class="fail-line">
            …… 其余 {{ batchResult.failed.length - 8 }} 条已省略
          </div>
        </template>
      </el-alert>
    </div>

    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="batchSubmitting" :disabled="!validRows.length" @click="submitBatch">
          提交 {{ validRows.length }} 行
        </el-button>
        <el-button @click="batchOpen = false">关 闭</el-button>
      </div>
    </template>
  </el-dialog>

  <!-- 专家账号不再用抽屉列表：账号的 详情 / 修改 / 删除 直接放在专家列表操作列，
       仅「批量建号」因为是跨多专家的一次性操作，留在页头按钮上。 -->

  <!-- 账号新增 / 修改：字段对齐 EvalExpertAccountBo
       ⚠ destroy-on-close 必须留着：新增/修改共用这一个 el-form，
         el-form-item 的 initialValue 只在挂载时取一次，若表单常驻，
         resetFields() 会把「新增」刷回上一次「修改」的旧值（曾把账号6的数据当新增提交出去）。 -->
  <el-dialog :title="accDialogTitle" v-model="accDialogOpen" width="640px" append-to-body destroy-on-close>
    <el-form ref="accFormRef" :model="accForm" :rules="accRules" label-width="100px">
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="专家" prop="expertId">
            <el-select v-if="list.length" v-model="accForm.expertId" filterable clearable placeholder="请选择专家" style="width: 100%">
              <el-option v-for="e in list" :key="e.expertId" :label="expertOptionLabel(e)" :value="e.expertId" />
            </el-select>
            <el-input-number v-else v-model="accForm.expertId" :min="1" controls-position="right" placeholder="专家ID" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="若依用户" prop="userId">
            <el-select
              v-model="accForm.userId"
              filterable
              clearable
              placeholder="批量建号后回填"
              :loading="userOptionsLoading"
              style="width: 100%"
            >
              <el-option v-for="opt in userOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="批次" prop="batchId">
            <el-select v-if="batchOptions.length" v-model="accForm.batchId" filterable clearable placeholder="请选择评审批次" style="width: 100%">
              <el-option v-for="b in batchOptions" :key="b.batchId" :label="batchOptionLabel(b)" :value="b.batchId" />
            </el-select>
            <el-input-number v-else v-model="accForm.batchId" :min="1" controls-position="right" placeholder="批次ID" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="登录名" prop="loginName">
            <el-input v-model="accForm.loginName" placeholder="批次内唯一，手机号或专家编码" maxlength="64" />
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :span="12">
          <el-form-item label="登录方式" prop="loginMode">
            <el-select v-model="accForm.loginMode" placeholder="请选择" style="width: 100%">
              <el-option v-for="d in eval_login_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="账号状态" prop="accountStatus">
            <el-select v-model="accForm.accountStatus" placeholder="请选择" style="width: 100%">
              <el-option v-for="d in eval_expert_account_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item label="启用时间" prop="enableAt">
        <el-date-picker
          v-model="accForm.enableAt"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="状态改为「已启用」时服务端自动写入"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="到期时间" prop="expireAt">
        <el-date-picker
          v-model="accForm.expireAt"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="到期后由定时任务自动停用"
          style="width: 100%"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="accSubmitting" @click="submitAccount">确 定</el-button>
        <el-button @click="accDialogOpen = false">取 消</el-button>
      </div>
    </template>
  </el-dialog>

  <!-- 账号详情（只读） -->
  <el-dialog title="专家账号详情" v-model="accDetailOpen" width="640px" append-to-body>
    <el-descriptions :column="2" border>
      <el-descriptions-item label="账号ID">{{ accDetail.id ?? '—' }}</el-descriptions-item>
      <el-descriptions-item label="专家">
        {{ accDetail.expertName ? accDetail.expertName + '（专家ID ' + accDetail.expertId + '）' : (accDetail.expertId ?? '—') }}
      </el-descriptions-item>
      <el-descriptions-item label="若依用户ID">{{ accDetail.userId ?? '—' }}</el-descriptions-item>
      <el-descriptions-item label="评审批次">{{ accDetail.batchName || accDetail.batchId || '—' }}</el-descriptions-item>
      <el-descriptions-item label="登录名">{{ accDetail.loginName || '—' }}</el-descriptions-item>
      <el-descriptions-item label="登录方式">
        <dict-tag :options="eval_login_mode" :value="accDetail.loginMode" />
      </el-descriptions-item>
      <el-descriptions-item label="账号状态">
        <dict-tag :options="eval_expert_account_status" :value="accDetail.accountStatus" />
      </el-descriptions-item>
      <el-descriptions-item label="启用时间">{{ accDetail.enableAt || '—' }}</el-descriptions-item>
      <el-descriptions-item label="到期时间">{{ accDetail.expireAt || '—' }}</el-descriptions-item>
      <el-descriptions-item label="停用时间">{{ accDetail.disabledAt || '—' }}</el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <div class="dialog-footer">
        <el-button @click="accDetailOpen = false">关 闭</el-button>
        <el-button type="primary" @click="editFromAccountDetail" v-hasPermi="['sztb:expertAccount:edit']">修 改</el-button>
      </div>
    </template>
  </el-dialog>

  <!-- 批量建号：整批全成功或全回滚，走真正的 /sztb/expert/account/batch -->
  <el-dialog title="批量建号" v-model="accBatchOpen" width="980px" append-to-body>
    <el-form :inline="true" class="acc-batch-head">
      <el-form-item label="批次">
        <el-select v-if="batchOptions.length" v-model="accBatchForm.batchId" filterable placeholder="请选择评审批次" style="width: 240px">
          <el-option v-for="b in batchOptions" :key="b.batchId" :label="batchOptionLabel(b)" :value="b.batchId" />
        </el-select>
        <el-input-number v-else v-model="accBatchForm.batchId" :min="1" controls-position="right" placeholder="批次ID" style="width: 240px" />
      </el-form-item>
      <el-form-item label="登录方式">
        <el-select v-model="accBatchForm.loginMode" placeholder="请选择" style="width: 160px">
          <el-option v-for="d in eval_login_mode" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="到期时间">
        <el-date-picker
          v-model="accBatchForm.expireAt"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="本批统一到期时间"
          style="width: 220px"
        />
      </el-form-item>
    </el-form>

    <div class="batch-toolbar">
      <el-button type="primary" plain :icon="Plus" @click="addAccBatchRow">增加一行</el-button>
      <el-button type="primary" plain :icon="Document" @click="accPasteVisible = !accPasteVisible">
        {{ accPasteVisible ? '收起粘贴框' : '粘贴 Excel 数据' }}
      </el-button>
      <el-button plain :icon="Delete" :disabled="!accBatchRows.length" @click="accBatchRows = []">清空</el-button>
      <span class="batch-count">共 {{ accBatchRows.length }} 行，其中有效 {{ validAccRows.length }} 行</span>
    </div>

    <div v-if="accPasteVisible" class="paste-box">
      <el-input
        v-model="accPasteText"
        type="textarea"
        :rows="4"
        placeholder="在此粘贴 Excel 区块（Tab 分隔）；列序：专家姓名或专家ID / 登录名；首行若是表头会自动跳过"
      />
      <div class="paste-actions">
        <el-button type="primary" size="small" @click="parseAccPaste">解析为行</el-button>
        <el-button size="small" @click="accPasteText = ''">清空输入</el-button>
      </div>
    </div>

    <el-table :data="accBatchRows" border size="small" max-height="360" class="batch-table">
      <el-table-column label="#" type="index" width="50" align="center" />
      <el-table-column label="专家 *" min-width="260">
        <template #default="{ row }">
          <el-select
            v-if="list.length"
            v-model="row.expertId"
            filterable
            clearable
            size="small"
            placeholder="选择专家"
            style="width: 100%"
          >
            <el-option v-for="e in list" :key="e.expertId" :label="expertOptionLabel(e)" :value="e.expertId" />
          </el-select>
          <el-input-number v-else v-model="row.expertId" :min="1" size="small" controls-position="right" style="width: 100%" />
        </template>
      </el-table-column>
      <el-table-column label="登录名 *" min-width="180">
        <template #default="{ row }">
          <el-input v-model="row.loginName" size="small" placeholder="批次内唯一" maxlength="64" />
        </template>
      </el-table-column>
      <el-table-column label="格式检查" min-width="140">
        <template #default="{ row }">
          <span v-if="accRowReason(row)" class="acc-row-bad">{{ accRowReason(row) }}</span>
          <span v-else class="acc-row-ok">可提交</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="80" align="center" fixed="right">
        <template #default="{ $index }">
          <el-button link type="danger" @click="accBatchRows.splice($index, 1)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="还没有数据行，点「增加一行」或粘贴 Excel 区块" :image-size="70" />
      </template>
    </el-table>

    <template #footer>
      <div class="dialog-footer">
        <el-button type="primary" :loading="accBatchSubmitting" :disabled="!validAccRows.length" @click="submitAccBatch">
          提交 {{ validAccRows.length }} 行
        </el-button>
        <el-button @click="accBatchOpen = false">关 闭</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<script setup name="Experts">
import { UserFilled, Plus, Upload, Document, Delete, Key, Edit, View } from '@element-plus/icons-vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useBusinessBundle } from '@/composables/useBusinessData'
import { listExpert, addExpert } from '@/api/sztb/expert/expert'
import { listExpertRelation } from '@/api/sztb/expert/expertRelation'
import { listCoiSurvey } from '@/api/sztb/expert/coiSurvey'
import {
  listExpertAccount,
  getExpertAccount,
  addExpertAccount,
  batchAddExpertAccount,
  updateExpertAccount,
  delExpertAccount
} from '@/api/sztb/expert/expertAccount'
import { listBatch } from '@/api/sztb/batch/batch'
import { useSztbDict } from '@/utils/sztbDict'
import { loadUserOptions as fetchUserOptions } from '@/utils/optionSources'

const { eval_expert_type, eval_expert_status, eval_coi_status, eval_login_mode, eval_expert_account_status } = useSztbDict(
  'eval_expert_type',
  'eval_expert_status',
  'eval_coi_status',
  'eval_login_mode',
  'eval_expert_account_status'
)

// 三路并行：专家档案为主表，关系与问卷为关联数据源。
// fetcher 直接返回 R 包装体，接口正常但业务无数据时不会误报降级。
const biz = useBusinessBundle({
  experts: { fetcher: () => listExpert({ pageNum: 1, pageSize: 500 }) },
  relations: { fetcher: () => listExpertRelation({ pageNum: 1, pageSize: 500 }) },
  surveys: { fetcher: () => listCoiSurvey({ pageNum: 1, pageSize: 500 }) }
})

const loading = biz.loading
const degraded = biz.degraded
const load = biz.load

/** 取 R<PageResult<T>>.data.rows（模块 05 统一返回，取 res.rows 会恒为空） */
function rowsOf(wrapper) {
  return (wrapper && wrapper.data && wrapper.data.rows) || []
}

const list = computed(() => rowsOf(biz.experts.value))

/** 专家ID → 企业关系列表 */
const relationsByExpert = computed(() => {
  const m = new Map()
  rowsOf(biz.relations.value).forEach((r) => {
    const arr = m.get(r.expertId) || []
    arr.push(r)
    m.set(r.expertId, arr)
  })
  return m
})

/** 专家ID → 最新一份 COI 问卷 */
const surveyByExpert = computed(() => {
  const m = new Map()
  rowsOf(biz.surveys.value).forEach((s) => {
    const prev = m.get(s.expertId)
    if (!prev) {
      m.set(s.expertId, s)
      return
    }
    // 取最新：已提交的优先，再按 surveyId 大者优先
    const prevRank = (prev.submitTime ? 1 : 0) * 1e15 + Number(prev.surveyId || 0)
    const nextRank = (s.submitTime ? 1 : 0) * 1e15 + Number(s.surveyId || 0)
    if (nextRank > prevRank) m.set(s.expertId, s)
  })
  return m
})

function relationsOf(expertId) {
  return relationsByExpert.value.get(expertId) || []
}

/** 企业显示名：entId>0 用企业ID，否则用企业名称文本（契约：entId=0 时必须填 entNameText） */
function relationEnt(r) {
  return Number(r.entId) > 0 ? `企业#${r.entId}` : r.entNameText || '未命名企业'
}

/** COI 三态（字典 eval_coi_status）：无问卷或未提交 → 未申报；命中 → 命中回避；否则无冲突 */
function coiStatusOf(expertId) {
  const s = surveyByExpert.value.get(expertId)
  if (!s || !s.submitTime) return 'unfilled'
  return String(s.hitFlag) === '1' ? 'hit' : 'cleared'
}

const filterType = ref('')
const filterCoi = ref('')
const filterStatus = ref('')
const search = ref('')

const filtered = computed(() =>
  list.value.filter((e) => {
    if (filterType.value && e.expertType !== filterType.value) return false
    if (filterStatus.value && e.expertStatus !== filterStatus.value) return false
    if (filterCoi.value && coiStatusOf(e.expertId) !== filterCoi.value) return false
    if (search.value) {
      const q = search.value.toLowerCase()
      const name = String(e.expertName || '').toLowerCase()
      const org = String(e.orgName || '').toLowerCase()
      if (!name.includes(q) && !org.includes(q)) return false
    }
    return true
  })
)

/** BR-REV-01：产业专家占比需 ≥ 1/3 */
const industryText = computed(() => {
  const total = list.value.length
  if (!total) return ''
  const industry = list.value.filter((e) => e.expertType === 'industry').length
  const pct = ((industry / total) * 100).toFixed(0)
  return `产业专家 ${industry} 名（${pct}%，要求 ≥ 33%）`
})

const { proxy } = getCurrentInstance()

// ---------------- 新增专家（单条） ----------------
/** 与后端 EvalExpertBo 的 Create 组对齐：expertName / expertType 必填 */
const expertRules = {
  expertName: [{ required: true, message: '专家姓名不能为空', trigger: 'blur' }],
  expertType: [{ required: true, message: '专家类型不能为空', trigger: 'change' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}

function emptyExpert() {
  return {
    expertCode: undefined,
    expertName: undefined,
    expertType: undefined,
    orgName: undefined,
    titleName: undefined,
    specialty: undefined,
    phone: undefined,
    email: undefined,
    sourceType: 'manual',
    expertStatus: 'active'
  }
}

const singleOpen = ref(false)
const singleSubmitting = ref(false)
const singleForm = ref(emptyExpert())

function openSingle() {
  singleForm.value = emptyExpert()
  singleOpen.value = true
  proxy.$nextTick(() => proxy.resetForm('singleFormRef'))
}

function submitSingle() {
  proxy.$refs['singleFormRef'].validate(valid => {
    if (!valid) return
    singleSubmitting.value = true
    addExpert(singleForm.value)
      .then(() => {
        proxy.$modal.msgSuccess('新增成功')
        singleOpen.value = false
        load()
      })
      .finally(() => {
        singleSubmitting.value = false
      })
  })
}

// ---------------- 批量新增 ----------------
/**
 * 后端只有单条 POST /sztb/expert（无 batch），所以批量 = 前端逐条提交：
 * 成功 n 条、失败 m 条都要回给用户，失败的行留在表格里方便改完重提——
 * 不做「一条失败就整批回滚」，否则用户明明录了 30 行却因为第 7 行重名全丢。
 */
const batchOpen = ref(false)
const batchSubmitting = ref(false)
const batchRows = ref([])
const batchResult = ref(null)
const pasteVisible = ref(false)
const pasteText = ref('')

/**
 * 类型列的字典 label → value：贴进来的是人写的词，不是字典 label
 *  —— 「产业」要认成 value=industry（字典 label 是「产业专家」），
 *     「academic」也要认成 value=academic。只对 label 做全等匹配会静默丢行，
 *     所以我这里放宽松一点：先全等，再双向包含。
 */
function normalizeType(raw) {
  const s = String(raw || '').trim()
  if (!s) return ''
  const lower = s.toLowerCase()
  const hit = eval_expert_type.value.find(d => {
    const label = String(d.label || '')
    const value = String(d.value || '').toLowerCase()
    return label === s || value === lower || label.includes(s) || s.includes(label)
  })
  return hit ? hit.value : ''
}

function emptyRow() {
  return {
    expertName: '',
    expertType: '',
    orgName: '',
    titleName: '',
    specialty: '',
    phone: '',
    email: ''
  }
}

function addBatchRow() {
  batchRows.value.push(emptyRow())
}

function openBatch() {
  batchRows.value = [emptyRow(), emptyRow(), emptyRow()]
  batchResult.value = null
  pasteText.value = ''
  pasteVisible.value = false
  batchOpen.value = true
}

/** 行级校验：行能否提交（姓名 + 类型 必填，手机号可选但填了就要合规） */
function reasonOf(row) {
  if (!String(row.expertName || '').trim()) return '姓名为空'
  if (!row.expertType) return '未选专家类型'
  if (row.phone && !/^1[3-9]\d{9}$/.test(row.phone)) return '手机号格式不正确'
  if (row.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(row.email)) return '邮箱格式不正确'
  return ''
}

const validRows = computed(() => batchRows.value.filter(r => !reasonOf(r)))

/** 解析粘贴的 Excel 区块：Tab / 多空格分隔都兼容，首行像表头就丢掉 */
function parsePaste() {
  const text = String(pasteText.value || '').trim()
  if (!text) {
    proxy.$modal.msgWarning('请先粘贴内容')
    return
  }
  const lines = text.split(/\r?\n/).filter(l => l.trim())
  const headIsHeader = /姓名|expertName|name/i.test(lines[0])
  const body = headIsHeader ? lines.slice(1) : lines
  let added = 0
  body.forEach(line => {
    const cells = line.split('\t').length > 1 ? line.split('\t') : line.split(/\s{2,}|\t/)
    const [
      expertName = '', expertType = '', orgName = '', titleName = '',
      specialty = '', phone = '', email = ''
    ] = cells.map(c => String(c || '').trim())
    if (!expertName && !expertType && !orgName) return
    batchRows.value.push({
      expertName,
      expertType: normalizeType(expertType) || '',
      orgName,
      titleName,
      specialty,
      phone,
      email
    })
    added += 1
  })
  batchResult.value = null
  proxy.$modal.msgSuccess(`已解析 ${added} 行`)
  pasteText.value = ''
}

/** 逐条提交，汇总成功/失败；失败行保留在表格里 */
async function submitBatch() {
  const targets = []
  batchRows.value.forEach((row, i) => {
    const reason = reasonOf(row)
    if (!reason) targets.push({ index: i + 1, row })
  })
  if (!targets.length) {
    proxy.$modal.msgWarning('没有可提交的有效行')
    return
  }
  batchSubmitting.value = true
  const failed = []
  const okIndexes = []
  try {
    const results = await Promise.allSettled(
      targets.map(t =>
        addExpert({
          expertName: String(t.row.expertName).trim(),
          expertType: t.row.expertType,
          orgName: t.row.orgName || undefined,
          titleName: t.row.titleName || undefined,
          specialty: t.row.specialty || undefined,
          phone: t.row.phone || undefined,
          email: t.row.email || undefined,
          sourceType: 'manual',
          expertStatus: 'active'
        })
      )
    )
    results.forEach((r, k) => {
      const t = targets[k]
      if (r.status === 'fulfilled') okIndexes.push(t.index)
      else {
        failed.push({
          index: t.index,
          name: t.row.expertName,
          reason: (r.reason && (r.reason.msg || r.reason.message)) || '保存失败'
        })
      }
    })
    // 成功表号从表格里移除（倒序 splice 免得下标串位），失败表号留着改
    const successSet = new Set(okIndexes)
    batchRows.value = batchRows.value.filter((_, i) => !successSet.has(i + 1))
    batchResult.value = { ok: okIndexes.length, failed }
    if (okIndexes.length) load()
  } finally {
    batchSubmitting.value = false
  }
}

// ==================== 专家账号管理（评审端登录凭据） ====================
/**
 * 专家账号是评审端登录凭据，属教务处职责：一名专家最多一个账号、同一批次内登录名唯一。
 * 数据源 /sztb/expert/account（模块 05，B 线信封 → res.data.rows）。
 */
/** 全量账号：专家列表「评审账号」列与行内账号操作都从这里按 expertId 取 */
const accAll = ref([])

/** 专家ID → 账号 */
const accByExpert = computed(() => {
  const m = new Map()
  accAll.value.forEach((a) => {
    if (a.expertId) m.set(a.expertId, a)
  })
  return m
})

function accountOf(expertId) {
  return accByExpert.value.get(expertId)
}

/** 兼容 A 线（res.rows）与 B 线（res.data.rows）两种分页信封 */
function rowsAny(wrapper) {
  if (!wrapper) return []
  if (Array.isArray(wrapper.rows)) return wrapper.rows
  if (wrapper.data && Array.isArray(wrapper.data.rows)) return wrapper.data.rows
  return []
}

/** 拉全量账号，供专家列表显示「评审账号」列 */
function loadAllAccounts() {
  listExpertAccount({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      accAll.value = rowsAny(res)
    })
    .catch(() => {})
}

/** 行内「建号」：新增账号弹窗，专家预填为当前行 */
function openAccountAddFor(row) {
  accForm.value = emptyAccount()
  accForm.value.expertId = row.expertId
  accDialogTitle.value = '新增专家账号'
  accDialogOpen.value = true
  clearAccValidate()
}

/** 专家下拉文案：姓名（编码） */
function expertOptionLabel(e) {
  return (e.expertName || '专家#' + e.expertId) + (e.expertCode ? '（' + e.expertCode + '）' : '')
}

/** 批次下拉文案 */
function batchOptionLabel(b) {
  const name = b.batchName || b.batchNameText || b.name || b.batchCode || '批次#' + b.batchId
  return name + ' #' + b.batchId
}

// ---- 批次下拉（账号表单用） ----
const batchOptions = ref([])

function loadBatchOptions() {
  listBatch({ pageNum: 1, pageSize: 200 })
    .then((res) => {
      batchOptions.value = rowsAny(res)
    })
    .catch(() => {})
}

// ---- 若依用户下拉（账号表单回填 userId 用） ----
// 走 user-role/bindings 只读聚合，教务处亦可读；失败静默降级为空。
const userOptions = ref([])
const userOptionsLoading = ref(false)
fetchUserOptions().then(list => {
  userOptions.value = list
}).finally(() => { userOptionsLoading.value = false })

// ---- 账号新增 / 修改（字段对齐 EvalExpertAccountBo） ----
const accDialogOpen = ref(false)
const accDialogTitle = ref('')
const accSubmitting = ref(false)
const accFormRef = ref(null)
const accForm = ref(emptyAccount())

/** 与后端 Create 分组对齐：expertId / batchId / loginName 必填 */
const accRules = {
  expertId: [{ required: true, message: '请选择专家', trigger: 'change' }],
  batchId: [{ required: true, message: '请选择评审批次', trigger: 'change' }],
  loginName: [
    { required: true, message: '登录名不能为空', trigger: 'blur' },
    { max: 64, message: '登录名最长 64 个字符', trigger: 'blur' }
  ],
  loginMode: [{ required: true, message: '登录方式不能为空', trigger: 'change' }],
  accountStatus: [{ required: true, message: '账号状态不能为空', trigger: 'change' }]
}

function emptyAccount() {
  return {
    id: undefined,
    expertId: undefined,
    userId: undefined,
    batchId: undefined,
    loginName: undefined,
    loginMode: 'password',
    accountStatus: 'created',
    enableAt: undefined,
    expireAt: undefined,
    disabledAt: undefined
  }
}

/** 只保留 BO 字段，避免把 expertName / batchName 等展示字段回传 */
function fillAccountForm(vo) {
  accForm.value = {
    id: vo.id,
    expertId: vo.expertId,
    userId: vo.userId,
    batchId: vo.batchId,
    loginName: vo.loginName,
    loginMode: vo.loginMode,
    accountStatus: vo.accountStatus,
    enableAt: vo.enableAt,
    expireAt: vo.expireAt,
    disabledAt: vo.disabledAt
  }
}

/** 只清校验态，不用 resetFields —— 后者会把 model 刷回挂载时的旧值（见弹窗上的注释） */
function clearAccValidate() {
  proxy.$nextTick(() => {
    if (accFormRef.value) accFormRef.value.clearValidate()
  })
}

function openAccountEdit(row) {
  if (!row || row.id === undefined || row.id === null) return
  getExpertAccount(row.id).then((res) => {
    fillAccountForm((res && res.data) || {})
    accDialogTitle.value = '修改专家账号'
    accDialogOpen.value = true
    clearAccValidate()
  })
}

function submitAccount() {
  accFormRef.value.validate((valid) => {
    if (!valid) return
    accSubmitting.value = true
    const isEdit = accForm.value.id !== undefined && accForm.value.id !== null
    const req = isEdit ? updateExpertAccount(accForm.value) : addExpertAccount(accForm.value)
    req
      .then(() => {
        proxy.$modal.msgSuccess(isEdit ? '修改成功' : '新增成功')
        accDialogOpen.value = false
        loadAllAccounts()
      })
      .finally(() => {
        accSubmitting.value = false
      })
  })
}

// ---- 账号详情（只读） ----
const accDetailOpen = ref(false)
const accDetail = ref({})

function openAccountDetail(row) {
  accDetail.value = {}
  accDetailOpen.value = true
  getExpertAccount(row.id)
    .then((res) => {
      accDetail.value = (res && res.data) || {}
    })
    .catch(() => {})
}

function editFromAccountDetail() {
  const vo = accDetail.value
  if (!vo || vo.id === undefined || vo.id === null) return
  accDetailOpen.value = false
  fillAccountForm(vo)
  accDialogTitle.value = '修改专家账号'
  accDialogOpen.value = true
  clearAccValidate()
}

// ---- 删除账号（行内单条） ----
function removeAccount(row) {
  if (!row || row.id === undefined || row.id === null) return
  const who = row.expertName || '专家#' + row.expertId
  proxy.$modal
    .confirm(`是否确认删除专家「${who}」的评审账号（登录名：${row.loginName || '—'}）？删除后该专家将无法登录评审端。`)
    .then(() => delExpertAccount(row.id))
    .then(() => {
      proxy.$modal.msgSuccess('删除成功')
      loadAllAccounts()
    })
    .catch(() => {})
}

// ---- 批量建号（走真批量接口，整批全成功或全回滚） ----
const accBatchOpen = ref(false)
const accBatchSubmitting = ref(false)
const accBatchRows = ref([])
const accPasteVisible = ref(false)
const accPasteText = ref('')
const accBatchForm = reactive({ batchId: undefined, loginMode: 'password', expireAt: undefined })

function emptyAccRow() {
  return { expertId: undefined, loginName: '' }
}

function addAccBatchRow() {
  accBatchRows.value.push(emptyAccRow())
}

function openAccountBatch() {
  accBatchRows.value = [emptyAccRow(), emptyAccRow(), emptyAccRow()]
  accBatchForm.batchId = undefined
  accBatchForm.loginMode = 'password'
  accBatchForm.expireAt = undefined
  accPasteText.value = ''
  accPasteVisible.value = false
  accBatchOpen.value = true
}

function accRowReason(row) {
  if (!row.expertId) return '未选择专家'
  if (!String(row.loginName || '').trim()) return '登录名为空'
  return ''
}

const validAccRows = computed(() => accBatchRows.value.filter((r) => !accRowReason(r)))

/** 粘贴解析：列序「专家姓名或专家ID / 登录名」；姓名按专家库匹配 */
function parseAccPaste() {
  const text = String(accPasteText.value || '').trim()
  if (!text) {
    proxy.$modal.msgWarning('请先粘贴内容')
    return
  }
  const lines = text.split(/\r?\n/).filter((l) => l.trim())
  const body = /姓名|专家|login/i.test(lines[0]) ? lines.slice(1) : lines
  let added = 0
  let unmatched = 0
  body.forEach((line) => {
    const cells = (line.indexOf('\t') >= 0 ? line.split('\t') : line.split(/[,，]|\s{2,}/)).map((c) => String(c || '').trim())
    const [first = '', second = ''] = cells
    if (!first && !second) return
    let expertId
    if (/^\d+$/.test(first)) {
      expertId = Number(first)
    } else {
      const hit = list.value.find((e) => e.expertName === first)
      if (hit) expertId = hit.expertId
      else unmatched += 1
    }
    accBatchRows.value.push({ expertId, loginName: second })
    added += 1
  })
  accPasteText.value = ''
  proxy.$modal.msgSuccess(`已解析 ${added} 行` + (unmatched ? `，其中 ${unmatched} 行未匹配到专家姓名，请手工选择` : ''))
}

async function submitAccBatch() {
  if (!accBatchForm.batchId) {
    proxy.$modal.msgWarning('请选择评审批次')
    return
  }
  const rows = validAccRows.value
  if (!rows.length) {
    proxy.$modal.msgWarning('没有可提交的有效行')
    return
  }
  // 本次提交内部先自查重复，给出比后端「第 N 条」更直观的定位
  const seenLogin = new Set()
  const seenExpert = new Set()
  for (const r of rows) {
    const ln = String(r.loginName).trim()
    if (seenLogin.has(ln)) {
      proxy.$modal.msgError(`本次提交内登录名「${ln}」重复`)
      return
    }
    seenLogin.add(ln)
    if (seenExpert.has(r.expertId)) {
      proxy.$modal.msgError(`本次提交内专家ID ${r.expertId} 重复`)
      return
    }
    seenExpert.add(r.expertId)
  }
  accBatchSubmitting.value = true
  const payload = rows.map((r) => ({
    expertId: r.expertId,
    loginName: String(r.loginName).trim(),
    batchId: accBatchForm.batchId,
    loginMode: accBatchForm.loginMode,
    expireAt: accBatchForm.expireAt
  }))
  try {
    const res = await batchAddExpertAccount(payload)
    const created = res && res.data !== undefined && res.data !== null ? res.data : payload.length
    proxy.$modal.msgSuccess(`成功创建 ${created} 个专家账号`)
    accBatchOpen.value = false
    loadAllAccounts()
  } finally {
    accBatchSubmitting.value = false
  }
}

onMounted(() => {
  load()
  loadAllAccounts()
  loadBatchOptions()
})
</script>

<style lang="scss" scoped>
.filters {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.filters-count {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

.muted {
  color: var(--mju-text-muted, #9ca3af);
}

/* 页头动作区：标题在左、新增在右 */
.mju-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;

  .head-actions {
    display: flex;
    gap: 8px;
  }
}

.batch-tip {
  margin-bottom: 12px;
}

.batch-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;

  .batch-count {
    margin-left: auto;
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }
}

.paste-box {
  margin-bottom: 12px;
  padding: 10px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;

  .paste-actions {
    margin-top: 8px;
    display: flex;
    gap: 8px;
  }
}

.batch-table {
  width: 100%;
}

.batch-result {
  margin-top: 12px;

  .fail-line {
    font-size: 12px;
    line-height: 1.8;
    color: var(--el-text-color-regular);
  }
}

/* ---- 专家账号（行内操作 + 批量建号） ---- */
.acc-batch-head {
  margin-bottom: 4px;
}

.acc-row-bad {
  font-size: 12px;
  color: var(--el-color-danger);
}

.acc-row-ok {
  font-size: 12px;
  color: var(--el-color-success);
}
</style>
