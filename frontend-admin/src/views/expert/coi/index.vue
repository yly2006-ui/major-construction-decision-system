<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">利益冲突（COI）</h2>
      </div>
    </div>

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Warning /></el-icon></span>
        <span class="card-title">利益冲突管理</span>
      </div>
    <el-tabs v-model="activeTab" class="coi-tabs">
      <el-tab-pane label="COI 申报问卷" name="survey">
        <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch"
          class="filter-card coi-filter-row">
          <el-form-item label="评审任务" prop="assignId">
            <el-select v-model="queryParams.assignId" filterable clearable placeholder="全部"
              style="width: 230px" :loading="assignLoading">
              <el-option v-for="a in assignOptions" :key="a.assignId" :label="a.label" :value="a.assignId" />
            </el-select>
          </el-form-item>
          <el-form-item label="专家" prop="expertId">
            <el-select v-model="queryParams.expertId" filterable clearable placeholder="全部"
              style="width: 120px" :loading="expertLoading">
              <el-option v-for="e in expertOptions" :key="e.expertId" :label="e.label" :value="e.expertId" />
            </el-select>
          </el-form-item>
          <el-form-item label="批次" prop="batchId">
            <el-select v-model="queryParams.batchId" filterable clearable placeholder="全部"
              style="width: 130px" :loading="batchLoading">
              <el-option v-for="b in batchOptions" :key="b.batchId" :label="b.label" :value="b.batchId" />
            </el-select>
          </el-form-item>
          <el-form-item label="专业" prop="majorId">
            <el-select v-model="queryParams.majorId" filterable clearable placeholder="全部"
              style="width: 120px" :loading="majorLoading">
              <el-option v-for="m in majorOptions" :key="m.majorId" :label="m.label" :value="m.majorId" />
            </el-select>
          </el-form-item>
          <el-form-item label="命中" prop="hitFlag">
            <el-select v-model="queryParams.hitFlag" placeholder="全部" clearable style="width: 76px">
              <el-option label="是" value="1" />
              <el-option label="否" value="0" />
            </el-select>
          </el-form-item>
          <el-form-item label="回避" prop="declareAvoid">
            <el-select v-model="queryParams.declareAvoid" placeholder="全部" clearable style="width: 76px">
              <el-option label="是" value="1" />
              <el-option label="否" value="0" />
            </el-select>
          </el-form-item>
          <el-form-item class="coi-filter-actions">
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:coi:add']">新增问卷</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:coi:edit']">修改</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="warning" plain icon="CircleCheck" :disabled="single" @click="handleSubmit" v-hasPermi="['sztb:coi:submit']">提交锁定</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:coi:remove']">删除</el-button>
          </el-col>
          <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
        </el-row>


        <el-table v-loading="loading" :data="surveyList" @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="55" align="center" />
          <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
          <el-table-column label="评审任务" align="center" prop="assignId" width="110">
            <!-- ★ 2026-10-08：原为裸 assignId（如 109）。同表「专家/专业/批次」三列
                 都已是「名称 || ID」的写法，唯独本列漏了 —— 补齐同一口径：
                 有名称就用名称，否则回落裸 ID。 -->
            <template #default="scope">
              <span>{{ scope.row.expertName || scope.row.majorName
                ? assignLabel(scope.row) : scope.row.assignId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专家" align="center" width="100">
            <template #default="scope">
              <span>{{ scope.row.expertName || scope.row.expertId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专业" align="center" width="120" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.majorName || scope.row.majorId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="批次" align="center" width="170" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.batchName || scope.row.batchId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="本校毕业" align="center" prop="qGraduate" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.qGraduate === '1'" type="danger" size="small">是</el-tag>
              <el-tag v-else type="info" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="企业任职" align="center" prop="qEnterprise" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.qEnterprise === '1'" type="danger" size="small">是</el-tag>
              <el-tag v-else type="info" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="横向课题" align="center" prop="qProject" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.qProject === '1'" type="danger" size="small">是</el-tag>
              <el-tag v-else type="info" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="师生关系" align="center" prop="qStudent" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.qStudent === '1'" type="danger" size="small">是</el-tag>
              <el-tag v-else type="info" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="命中" align="center" prop="hitFlag" width="80">
            <template #default="scope">
              <el-tag v-if="scope.row.hitFlag === '1'" type="danger" size="small">命中</el-tag>
              <el-tag v-else type="success" size="small">无</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="主动回避" align="center" prop="declareAvoid" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.declareAvoid === '1'" type="warning" size="small">是</el-tag>
              <el-tag v-else type="info" size="small">否</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="提交时间" align="center" prop="submitTime" width="160" />
          <el-table-column label="操作" align="center" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">明细</el-button>
              <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:coi:edit']">修改</el-button>
              <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:coi:remove']">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
      </el-tab-pane>

      <el-tab-pane label="冲突处置日志" name="conflict">
        <!-- ★ 2026-10-08：专家/批次 ID 输入框改下拉（与「COI 申报问卷」tab 同一套数据源）。
             信封：专家 /sztb/expert/list → R<PageResult>（res.data.rows）；
                   批次 /sztb/batch/batch/list → TableDataInfo 平铺（res.rows）。 -->
        <el-form :model="conflictQuery" ref="conflictQueryRef" :inline="true"
          class="filter-card coi-filter-row">
          <el-form-item label="专家" prop="expertId">
            <el-select v-model="conflictQuery.expertId" filterable clearable placeholder="全部"
              style="width: 140px" :loading="expertLoading">
              <el-option v-for="e in expertOptions" :key="e.expertId" :label="e.label" :value="e.expertId" />
            </el-select>
          </el-form-item>
          <el-form-item label="批次" prop="batchId">
            <el-select v-model="conflictQuery.batchId" filterable clearable placeholder="全部"
              style="width: 150px" :loading="batchLoading">
              <el-option v-for="b in batchOptions" :key="b.batchId" :label="b.label" :value="b.batchId" />
            </el-select>
          </el-form-item>
          <el-form-item label="命中来源" prop="matchSource">
            <el-select v-model="conflictQuery.matchSource" placeholder="全部" clearable style="width: 180px">
              <el-option v-for="dict in eval_coi_source" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="处置动作" prop="actionTaken">
            <el-select v-model="conflictQuery.actionTaken" placeholder="全部" clearable style="width: 160px">
              <el-option v-for="dict in eval_conflict_action" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="getConflictList">搜索</el-button>
            <el-button icon="Refresh" @click="resetConflictQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Plus" @click="handleConflictAdd" v-hasPermi="['sztb:coi:add']">新增处置记录</el-button>
          </el-col>
        </el-row>

        <el-table v-loading="conflictLoading" :data="conflictList">
          <el-table-column label="序号" type="index" :index="seqIndex(conflictQuery)" align="center" width="70" />
          <el-table-column label="批次" align="center" width="170" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.batchName || scope.row.batchId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="评审任务" align="center" prop="assignId" width="110">
            <!-- ★ 2026-10-08：同上，补齐「名称 || ID」口径。冲突日志 VO 里
                 有 expertName / majorName 时显示名称，否则回落裸 ID。 -->
            <template #default="scope">
              <span>{{ scope.row.expertName || scope.row.majorName
                ? assignLabel(scope.row) : scope.row.assignId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专家" align="center" width="100">
            <template #default="scope">
              <span>{{ scope.row.expertName || scope.row.expertId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专业" align="center" width="120" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.majorName || scope.row.majorId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="命中来源" align="center" prop="matchSource" width="140">
            <template #default="scope">
              <dict-tag :options="eval_coi_source" :value="scope.row.matchSource" />
            </template>
          </el-table-column>
          <el-table-column label="匹配方式" align="center" prop="matchType" width="160">
            <template #default="scope">
              <dict-tag :options="eval_match_type" :value="scope.row.matchType" />
            </template>
          </el-table-column>
          <el-table-column label="冲突企业" align="center" min-width="180" :show-overflow-tooltip="true">
            <template #default="scope">
              <!-- matchedEntName 为企业当前名称，conflictEntName 为登记时快照，二者可能不同；优先显示后者（留痕口径） -->
              <span>{{ scope.row.conflictEntName || scope.row.matchedEntName || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="处置动作" align="center" prop="actionTaken" width="120">
            <template #default="scope">
              <dict-tag :options="eval_conflict_action" :value="scope.row.actionTaken" />
            </template>
          </el-table-column>
          <el-table-column label="豁免理由" align="center" prop="exemptReason" :show-overflow-tooltip="true" />
          <el-table-column label="操作人" align="center" width="110">
            <template #default="scope">
              <span>{{ scope.row.operatorName || scope.row.operatorUserId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作时间" align="center" prop="operateTime" width="160" />
        </el-table>

        <pagination v-show="conflictTotal > 0" :total="conflictTotal" v-model:page="conflictQuery.pageNum" v-model:limit="conflictQuery.pageSize" @pagination="getConflictList" />
      </el-tab-pane>
    </el-tabs>
    </div>

    <el-dialog :title="title" v-model="open" width="680px" append-to-body>
      <el-form ref="surveyRef" :model="form" :rules="rules" label-width="auto">
        <el-row>
          <el-col :span="12">
            <!-- ★ 2026-10-08：手填 task_id → 下拉选择评审任务。
                 数据源 `/sztb/expert/assign/list`（门禁 sztb:assign:list）——
                 该接口响应已由服务端批量回填 assignCode / majorName / expertName，
                 无需前端再拼外键。分页信封 R<PageResult<T>> → 取 res.data.rows。
                 取一页 500 条够用（全校 200 专业 × 3 评委 ≈ 600，演示数据远小于此）。 -->
            <el-form-item label="评审任务" prop="assignId">
              <el-select v-model="form.assignId" filterable clearable placeholder="请选择评审任务"
                style="width: 100%" :loading="assignLoading">
                <el-option v-for="a in assignOptions" :key="a.assignId" :label="a.label" :value="a.assignId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="主动申报回避" prop="declareAvoid">
              <el-select v-model="form.declareAvoid" placeholder="请选择" style="width: 100%">
                <el-option label="是" value="1" />
                <el-option label="否" value="0" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">四项强制申报</el-divider>
        <div class="coi-question">
          <el-form-item label="本校毕业" prop="qGraduate">
            <el-radio-group v-model="form.qGraduate">
              <el-radio value="1">是</el-radio>
              <el-radio value="0">否</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="合作企业任职" prop="qEnterprise">
            <el-radio-group v-model="form.qEnterprise">
              <el-radio value="1">是</el-radio>
              <el-radio value="0">否</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="近三年横向课题" prop="qProject">
            <el-radio-group v-model="form.qProject">
              <el-radio value="1">是</el-radio>
              <el-radio value="0">否</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="师生关系" prop="qStudent">
            <el-radio-group v-model="form.qStudent">
              <el-radio value="1">是</el-radio>
              <el-radio value="0">否</el-radio>
            </el-radio-group>
          </el-form-item>
        </div>
        <el-divider content-position="left">
          <span>命中明细</span>
          <el-button link type="primary" icon="Plus" style="margin-left: 8px" @click="handleAddHit">添加一行</el-button>
        </el-divider>
        <el-table :data="form.hits" size="small" border>
          <el-table-column label="命中项" width="200">
            <template #default="scope">
              <el-select v-model="scope.row.itemCode" placeholder="请选择命中项" style="width: 100%">
                <el-option v-for="dict in eval_coi_item" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="明细说明">
            <template #default="scope">
              <el-input v-model="scope.row.detailText" placeholder="请填写命中说明" />
            </template>
          </el-table-column>
          <el-table-column label="关联企业" width="200">
            <!-- ★ 2026-10-08：手填 ent_id → 下拉选样本企业库（与冲突处置弹窗同口径）。
                 选企业名比记 ID 可靠得多；企业名由选择项自带，无需再手输。 -->
            <template #default="scope">
              <el-select v-model="scope.row.matchedEntId" filterable clearable placeholder="可空"
                style="width: 100%" :loading="entLoading">
                <el-option v-for="e in entOptions" :key="e.entId" :label="e.label" :value="e.entId" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70" align="center">
            <template #default="scope">
              <el-button link type="danger" icon="Delete" @click="handleRemoveHit(scope.$index)"></el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="问卷命中明细" v-model="detailOpen" width="620px" append-to-body>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="问卷ID">{{ detail.surveyId }}</el-descriptions-item>
        <el-descriptions-item label="评审任务">
          <span>{{ assignLabel(detail) }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="专家">{{ detail.expertName || detail.expertId }}</el-descriptions-item>
        <el-descriptions-item label="是否命中">
          <el-tag v-if="detail.hitFlag === '1'" type="danger">命中</el-tag>
          <el-tag v-else type="success">未命中</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ detail.submitTime }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="detail.hits" size="small" border style="margin-top: 12px">
        <el-table-column label="命中项" align="center" prop="itemCode">
          <template #default="scope">
            <dict-tag :options="eval_coi_item" :value="scope.row.itemCode" />
          </template>
        </el-table-column>
        <el-table-column label="明细说明" align="center" prop="detailText" :show-overflow-tooltip="true" />
        <el-table-column label="关联企业" align="center" width="200" :show-overflow-tooltip="true">
          <template #default="scope">
            <span v-if="scope.row.matchedEntName">{{ scope.row.matchedEntName }}</span>
            <span v-else-if="scope.row.matchedEntId">{{ scope.row.matchedEntId }}</span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="记录时间" align="center" prop="createTime" width="160" />
      </el-table>
    </el-dialog>

    <el-dialog title="新增冲突处置记录" v-model="conflictOpen" width="600px" append-to-body>
      <!-- ★ 2026-10-08：五个 ID 手填框全改下拉（与搜索栏、新增问卷同一口径）。
           数据源 / 信封 / 权限参见 loadFilterOptions 处的注释；
           关联企业走 /sztb/org/enterprise/list（TableDataInfo 平铺 → res.rows）。 -->
      <el-form ref="conflictRef" :model="conflictForm" :rules="conflictRules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="批次" prop="batchId">
              <el-select v-model="conflictForm.batchId" filterable clearable placeholder="请选择批次"
                style="width: 100%" :loading="batchLoading">
                <el-option v-for="b in batchOptions" :key="b.batchId" :label="b.label" :value="b.batchId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="评审任务" prop="assignId">
              <el-select v-model="conflictForm.assignId" filterable clearable placeholder="请选择评审任务"
                style="width: 100%" :loading="assignLoading">
                <el-option v-for="a in assignOptions" :key="a.assignId" :label="a.label" :value="a.assignId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="专家" prop="expertId">
              <el-select v-model="conflictForm.expertId" filterable clearable placeholder="请选择专家"
                style="width: 100%" :loading="expertLoading">
                <el-option v-for="e in expertOptions" :key="e.expertId" :label="e.label" :value="e.expertId" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专业" prop="majorId">
              <el-select v-model="conflictForm.majorId" filterable clearable placeholder="请选择专业"
                style="width: 100%" :loading="majorLoading">
                <el-option v-for="m in majorOptions" :key="m.majorId" :label="m.label" :value="m.majorId" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="命中来源" prop="matchSource">
              <el-select v-model="conflictForm.matchSource" placeholder="请选择" style="width: 100%">
                <el-option v-for="dict in eval_coi_source" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="匹配方式" prop="matchType">
              <el-select v-model="conflictForm.matchType" placeholder="请选择" style="width: 100%">
                <el-option v-for="dict in eval_match_type" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="冲突企业名称" prop="conflictEntName">
          <el-input v-model="conflictForm.conflictEntName" placeholder="请输入冲突企业名称" />
        </el-form-item>
        <el-form-item label="关联企业" prop="matchedEntId">
          <!-- ★ 2026-10-08：手填 ent_id → 下拉选样本企业库。
               选中的企业名会自动带出到下面「冲突企业名称」便于核对。
               数据源 `/sztb/org/enterprise/list`（TableDataInfo 平铺 → res.rows）。 -->
          <el-select v-model="conflictForm.matchedEntId" filterable clearable placeholder="请选择关联企业（可空）"
            style="width: 100%" :loading="entLoading" @change="handleConflictEntChange">
            <el-option v-for="e in entOptions" :key="e.entId" :label="e.label" :value="e.entId" />
          </el-select>
        </el-form-item>
        <el-form-item label="处置动作" prop="actionTaken">
          <el-select v-model="conflictForm.actionTaken" placeholder="请选择处置动作" style="width: 100%">
            <el-option v-for="dict in eval_conflict_action" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="豁免理由" prop="exemptReason">
          <el-input v-model="conflictForm.exemptReason" type="textarea" :rows="3" placeholder="处置动作为「人工豁免」时必填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitConflictForm">确 定</el-button>
          <el-button @click="conflictOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ExpertCoi">
import { listCoiSurvey, getCoiSurvey, addCoiSurvey, updateCoiSurvey, submitCoiSurvey, delCoiSurvey } from '@/api/sztb/expert/coiSurvey'
import { listConflictLog, addConflictLog } from '@/api/sztb/expert/conflictLog'
import { listReviewAssign } from '@/api/sztb/expert/reviewAssign'
import { listExpert } from '@/api/sztb/expert/expert'
import { listBatch } from '@/api/sztb/batch/batch'
import { listMajor } from '@/api/sztb/org/major'
import { listEnterprise } from '@/api/sztb/org/enterprise'
import { useSztbDict } from '@/utils/sztbDict'
import { Warning } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_coi_item, eval_coi_source, eval_match_type, eval_conflict_action } = useSztbDict('eval_coi_item', 'eval_coi_source', 'eval_match_type', 'eval_conflict_action')

const activeTab = ref('survey')

const surveyList = ref([])
const conflictList = ref([])
const open = ref(false)
const detailOpen = ref(false)
const conflictOpen = ref(false)
const loading = ref(true)
const conflictLoading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const conflictTotal = ref(0)
const title = ref('')
const detail = ref({})

const data = reactive({
  form: {},
  conflictForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    assignId: undefined,
    expertId: undefined,
    batchId: undefined,
    majorId: undefined,
    hitFlag: undefined,
    declareAvoid: undefined
  },
  conflictQuery: {
    pageNum: 1,
    pageSize: 10,
    expertId: undefined,
    batchId: undefined,
    matchSource: undefined,
    actionTaken: undefined
  },
  rules: {
    assignId: [{ required: true, message: '评审任务ID不能为空', trigger: 'change' }],
    qGraduate: [{ required: true, message: '请选择本校毕业', trigger: 'change' }],
    qEnterprise: [{ required: true, message: '请选择合作企业任职', trigger: 'change' }],
    qProject: [{ required: true, message: '请选择近三年横向课题', trigger: 'change' }],
    qStudent: [{ required: true, message: '请选择师生关系', trigger: 'change' }]
  },
  conflictRules: {
    batchId: [{ required: true, message: '批次ID不能为空', trigger: 'blur' }],
    expertId: [{ required: true, message: '专家ID不能为空', trigger: 'blur' }],
    matchSource: [{ required: true, message: '命中来源不能为空', trigger: 'change' }],
    actionTaken: [{ required: true, message: '处置动作不能为空', trigger: 'change' }],
    exemptReason: [{
      validator: function (rule, value, callback) {
        if (conflictForm.value.actionTaken === 'exempted' && !value) {
          callback(new Error('人工豁免时豁免理由必填'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }]
  }
})

const { queryParams, conflictQuery, form, conflictForm, rules, conflictRules } = toRefs(data)

/** 查询 COI 问卷列表 */
function getList() {
  loading.value = true
  listCoiSurvey(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    surveyList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    surveyList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 查询冲突处置日志列表 */
function getConflictList() {
  conflictLoading.value = true
  listConflictLog(conflictQuery.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    conflictList.value = page.rows || []
    conflictTotal.value = page.total || 0
    conflictLoading.value = false
  }).catch(() => {
    conflictList.value = []
    conflictTotal.value = 0
    conflictLoading.value = false
  })
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 表单重置 */
function reset() {
  form.value = {
    surveyId: undefined,
    assignId: undefined,
    qGraduate: '0',
    qEnterprise: '0',
    qProject: '0',
    qStudent: '0',
    declareAvoid: '0',
    hits: []
  }
  proxy.resetForm('surveyRef')
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/** 重置冲突日志查询条件 */
function resetConflictQuery() {
  proxy.resetForm('conflictQueryRef')
  conflictQuery.value.pageNum = 1
  getConflictList()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.surveyId)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/** 新增命中明细行 */
function handleAddHit() {
  // matchedEntId 用 undefined（不是 0）：改下拉后 0 匹配不到 option 会显示空白
  form.value.hits.push({ itemCode: undefined, detailText: undefined, matchedEntId: undefined })
}

// ---- 评审任务下拉（新增 COI 问卷时选 assignId） ----
/**
 * 候选项来自 `/sztb/expert/assign/list`（门禁 `sztb:assign:list`）。
 *
 * ★ 为什么用这个接口：COI 问卷的 `assign_id` 必须指向一条真实的评审任务分配单，
 *   手填数字只能靠人肉记 ID、极易填错。该接口响应已由服务端 `fillDisplayNames()`
 *   批量回填 assignCode / majorName / expertName，可直接拼出可读选项。
 * ★ 分页信封是 `R<PageResult<T>>` —— 取 `res.data.rows`（不是 `res.rows`）。
 * ★ 只取一页 500 条：全校 200 个专业 × 每专业 3 位评委 ≈ 600 条上限，
 *   本页是演示/评审管理场景，不做下拉分页（element 的 el-select 也不天然支持）。
 * ★ 失败静默降级成空列表，不阻塞弹窗打开（与院长下拉同一口径）。
 */
const assignLoading = ref(false)
const assignList = ref([])

const assignOptions = computed(() => {
  const opts = assignList.value.map((a) => {
    // 形如：RA-000123 · 软件工程 / 张伟（第1轮）
    const parts = [a.assignCode || `#${a.assignId}`]
    const who = [a.majorName, a.expertName].filter(Boolean).join(' / ')
    if (who) parts.push(who)
    if (a.roundNo) parts.push(`第${a.roundNo}轮`)
    return { assignId: a.assignId, label: parts.join(' · ') }
  })
  // ★ 兜底：修改态若当前 assignId 不在列表内（任务被删 / 接口降级为空 /
  //   超出 500 条上限），补一条占位项，保证选择框能显示出「有什么值」，
  //   而不是一片空白让人以为数据丢了。
  const currentId = form.value.assignId
  if (currentId !== null && currentId !== undefined && currentId !== ''
    && !opts.some((o) => String(o.assignId) === String(currentId))) {
    opts.unshift({ assignId: currentId, label: `任务 #${currentId}（未在当前列表）` })
  }
  return opts
})

async function loadAssignOptions() {
  assignLoading.value = true
  try {
    const res = await listReviewAssign({ pageNum: 1, pageSize: 500 })
    assignList.value = res?.data?.rows || []
  } catch (e) {
    assignList.value = []
  } finally {
    assignLoading.value = false
  }
}

// ---- 专家 / 批次 / 专业 下拉（搜索栏筛选用） ----
/**
 * 三者共用同一套写法：一次全量取回（演示量级几百条以内）+ 拼可读 label。
 *
 * ★ 信封各不相同，逐条对准（这是最容易踩的坑）：
 *     /sztb/expert/list      → R<PageResult>，取 res.data.rows
 *     /sztb/batch/batch/list → TableDataInfo 平铺，取 res.rows
 *     /sztb/org/major/list   → TableDataInfo 平铺，取 res.rows
 * ★ 全部 catch 静默降级为空列表 —— 下拉空不影响「直接点搜索」等其他筛选路径。
 * ★ 批次列表带 yearScope（拦截器自动注入顶部学年），这里显式传 null 取全部学年，
 *   否则切换学年时会「搜不到去年的批次」——筛选场景要的是全集。
 */
const expertLoading = ref(false)
const expertList = ref([])
const batchLoading = ref(false)
const batchList = ref([])
const majorLoading = ref(false)
const majorList = ref([])

const expertOptions = computed(() =>
  expertList.value.map((e) => ({
    expertId: e.expertId,
    label: `${e.expertName || '未命名'}${e.expertCode ? `（${e.expertCode}）` : ''}`
  }))
)
const batchOptions = computed(() =>
  batchList.value.map((b) => ({
    batchId: b.batchId,
    label: `${b.batchName || b.batchCode || '未命名批次'}`
  }))
)
const majorOptions = computed(() =>
  majorList.value.map((m) => ({
    majorId: m.majorId,
    label: `${m.majorName || '未命名专业'}${m.majorCode ? `（${m.majorCode}）` : ''}`
  }))
)

async function loadExpertOptions() {
  expertLoading.value = true
  try {
    const res = await listExpert({ pageNum: 1, pageSize: 500 })
    expertList.value = res?.data?.rows || []
  } catch (e) {
    expertList.value = []
  } finally {
    expertLoading.value = false
  }
}

async function loadBatchOptions() {
  batchLoading.value = true
  try {
    // yearId: null → 不注入学年作用域，取全部学年（筛选场景要全集）
    const res = await listBatch({ pageNum: 1, pageSize: 500, yearId: null })
    batchList.value = res?.rows || []
  } catch (e) {
    batchList.value = []
  } finally {
    batchLoading.value = false
  }
}

async function loadMajorOptions() {
  majorLoading.value = true
  try {
    const res = await listMajor({ pageNum: 1, pageSize: 500 })
    majorList.value = res?.rows || []
  } catch (e) {
    majorList.value = []
  } finally {
    majorLoading.value = false
  }
}

/** 四个下拉一次性拉齐（页面挂载时调，各自的 loading 独立） */
function loadFilterOptions() {
  loadAssignOptions()
  loadExpertOptions()
  loadBatchOptions()
  loadMajorOptions()
  loadEntOptions()
}

// ---- 关联企业下拉（冲突处置记录用） ----
/**
 * 数据源 `/sztb/org/enterprise/list`（样本企业库）。
 * ★ 信封：TableDataInfo 平铺 → 取 res.rows（不是 res.data.rows）。
 * ★ 选企业后自动回填「冲突企业名称」——两者是同一件事的 ID 与名称两面，
 *   让用户少填一次、也避免 ID 与名称对不上。
 */
const entLoading = ref(false)
const entList = ref([])

const entOptions = computed(() =>
  entList.value.map((e) => ({
    entId: e.entId,
    label: `${e.entName || '未命名企业'}${e.entCode ? `（${e.entCode}）` : ''}`
  }))
)

async function loadEntOptions() {
  entLoading.value = true
  try {
    const res = await listEnterprise({ pageNum: 1, pageSize: 500 })
    entList.value = res?.rows || []
  } catch (e) {
    entList.value = []
  } finally {
    entLoading.value = false
  }
}

/** 选中企业 → 带出企业名称（清空时也同步清掉，避免残留旧值） */
function handleConflictEntChange(entId) {
  if (entId === null || entId === undefined || entId === '') {
    return
  }
  const hit = entList.value.find((e) => String(e.entId) === String(entId))
  if (hit && hit.entName) {
    conflictForm.value.conflictEntName = hit.entName
  }
}

/** 删除命中明细行 */
function handleRemoveHit(index) {
  form.value.hits.splice(index, 1)
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '新增 COI 问卷'
  // ★ 新增态必须加载：否则下拉为空、选不到任务
  if (!assignList.value.length) loadAssignOptions()
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const surveyId = row.surveyId || ids.value[0]
  getCoiSurvey(surveyId).then(response => {
    const data = response.data || {}
    data.hits = data.hits || []
    form.value = data
    open.value = true
    title.value = '修改 COI 问卷'
    // ★ 修改态必须加载：否则 form.assignId 是个数字，下拉里没有对应 option
    //   → 选择框显示空白（看起来像「任务丢了」）
    loadAssignOptions()
  })
}

/** 查看问卷命中明细 */
function handleDetail(row) {
  getCoiSurvey(row.surveyId).then(response => {
    const data = response.data || {}
    data.hits = data.hits || []
    detail.value = data
    detailOpen.value = true
  })
}

/**
 * 把评审任务显示成人能认的文字。
 * VO 里没有 assignCode，但 majorName / expertName 已由服务端批量补名 ——
 * 拼成「软件工程 / 花满楼」；尾部保留 #ID 便于和列表、接口日志对账。
 * 名称全缺（未回填 / 任务已删）时回落成「#ID（任务详情不可用）」，不丢信息。
 */
function assignLabel(row) {
  if (!row || row.assignId === null || row.assignId === undefined) return '—'
  const who = [row.majorName, row.expertName].filter(Boolean).join(' / ')
  return who ? `${who}（#${row.assignId}）` : `#${row.assignId}（任务详情不可用）`
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['surveyRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.surveyId !== undefined) {
      updateCoiSurvey(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addCoiSurvey(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/** 提交问卷（锁定） */
function handleSubmit(row) {
  const surveyId = row.surveyId || ids.value[0]
  proxy.$modal.confirm('提交后问卷将锁定且不可修改，是否继续？').then(function () {
    return submitCoiSurvey(surveyId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('提交成功')
  }).catch(() => {})
}

/** 删除按钮操作 */
function handleDelete(row) {
  const surveyIds = row.surveyId || ids.value
  proxy.$modal.confirm('是否确认删除 COI 问卷编号为"' + surveyIds + '"的数据项？').then(function () {
    return delCoiSurvey(surveyIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

/** 打开新增处置记录弹窗 */
function handleConflictAdd() {
  conflictForm.value = {
    batchId: undefined,
    assignId: undefined,
    expertId: undefined,
    majorId: undefined,
    matchSource: undefined,
    matchType: undefined,
    conflictEntName: undefined,
    // ★ 2026-10-08：原为 0（配合 el-input-number 的默认值）。改下拉后 0 会成为一个
    //   匹配不到 option 的脏值（选择框空白），改 undefined 表示「未选择」。
    matchedEntId: undefined,
    actionTaken: undefined,
    exemptReason: undefined
  }
  conflictOpen.value = true
  proxy.resetForm('conflictRef')
  // ★ 弹窗打开时确保下拉有数据（挂载时已拉过，重进不重复请求）
  if (!assignList.value.length) loadAssignOptions()
  if (!expertList.value.length) loadExpertOptions()
  if (!batchList.value.length) loadBatchOptions()
  if (!majorList.value.length) loadMajorOptions()
  if (!entList.value.length) loadEntOptions()
}

/** 提交处置记录 */
function submitConflictForm() {
  proxy.$refs['conflictRef'].validate(valid => {
    if (!valid) {
      return
    }
    addConflictLog(conflictForm.value).then(() => {
      proxy.$modal.msgSuccess('新增成功')
      conflictOpen.value = false
      getConflictList()
    })
  })
}

getList()
getConflictList()
// ★ 搜索栏 / 新增弹窗的四个 ID 下拉：挂载时一次性拉齐
loadFilterOptions()
</script>

<style lang="scss" scoped>
.coi-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 16px;
  }
}

/* ★ 2026-10-08：搜索行压成一行的关键 —— 默认 inline 表单在超宽时换行，
   这里把 label 宽度与项间距收紧到最小可用，再收窄 no-wrap 断点。
   注意：若后续再加筛选项，需重新核宽度（当前 6 项 + 按钮 ≈ 1160px）。 */
.coi-filter-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;

  :deep(.el-form-item) {
    margin-right: 10px;
    margin-bottom: 0;
    // label 右内边距压到最小（默认 12px，中文标签很吃宽度）
    .el-form-item__label {
      padding-right: 6px;
    }
  }

  // 四项搜索框与「命中/回避」之间留一点视觉分组
  :deep(.el-form-item:nth-child(5)) {
    margin-left: 4px;
  }

  // 按钮组推最右，避免与筛选项挤在一起
  .coi-filter-actions {
    margin-left: auto;
    margin-right: 0;
  }
}

/*
  「四项强制申报」整组居中（标签 + 单选一起居中）
  ★ 两件事必须同时做，缺一则居中失效（与 views/review/coi.vue 同款，那边已验证）：
    1) `.el-form-item__content { flex: 0 0 auto }` —— EP 默认给 content 设 `flex: 1`，
       会撑满剩余宽度 ⇒ 「标签+控件」这一组恒占满整行，居中无从谈起；
    2) `.el-form-item { justify-content: center }` —— 把收缩后的一组推到行中间。
  行结构（label-position=right）：.el-form-item(flex) = [label-wrap][content]
  只作用于这四项：上面的两列（评审任务 / 主动申报回避）与下面的命中明细表都不动。
*/
.coi-question {
  :deep(.el-form-item) {
    justify-content: center;
    margin-bottom: 14px;
  }

  :deep(.el-form-item__content) {
    flex: 0 0 auto;
  }
}
</style>
