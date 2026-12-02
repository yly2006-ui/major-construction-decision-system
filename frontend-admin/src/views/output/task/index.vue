<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">行动任务</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="任务编码" prop="taskCode">
        <el-input v-model="queryParams.taskCode" placeholder="请输入任务编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <!-- 决策单：原为裸 ID 输入框，用户不知道 ID 是多少 → 走 /sztb/output/order/list 拉下拉，
           文案「编号 · 专业 · 学年」，选出来的仍是 orderId，接口口径不变。
           ★ 选项源统一走 utils/optionSources 的 loadOrderOptions()（全局单例缓存）。 -->
      <el-form-item label="决策单" prop="orderId">
        <el-select
          v-model="queryParams.orderId"
          placeholder="请选择决策单"
          clearable
          filterable
          :loading="orderOptionsLoading"
          style="width: 200px"
        >
          <el-option
            v-for="opt in orderOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="专业" prop="majorId">
        <el-select
          v-model="queryParams.majorId"
          placeholder="请选择专业"
          clearable
          filterable
          :loading="majorOptionsLoading"
          style="width: 180px"
        >
          <el-option
            v-for="opt in majorOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="任务类别" prop="taskCategory">
        <el-select v-model="queryParams.taskCategory" placeholder="请选择任务类别" clearable style="width: 150px">
          <el-option v-for="dict in eval_task_category" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <!-- 责任主体：按 2026-10-12 口径只保留「专业 / 学院」两级 ⇒ 与弹窗共用 ownerTypeOptions，
           别直接铺 eval_decision_owner_type（字典里还有 教务处 / 校领导 两项） -->
      <el-form-item label="责任主体" prop="ownerType">
        <el-select v-model="queryParams.ownerType" placeholder="请选择责任主体" clearable style="width: 150px">
          <el-option v-for="dict in ownerTypeOptions" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="任务状态" prop="taskStatus">
        <el-select v-model="queryParams.taskStatus" placeholder="请选择任务状态" clearable style="width: 150px">
          <el-option v-for="dict in eval_task_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><List /></el-icon></span>
        <span class="card-title">任务列表</span>
      </div>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:task:add']">新增任务</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- 本页已全改为「按行操作」（操作列四颗按钮），不需要多选态 ⇒ 去掉复选框列与 selection-change
         ★ :data 用 displayTaskList（派生状态后的行），不是原始的 taskList —— 见 script 里的说明 -->
    <el-table v-loading="loading" :data="displayTaskList">
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="任务编码" align="center" prop="taskCode" width="130" />
      <el-table-column label="任务标题" align="center" prop="title" :show-overflow-tooltip="true" />
      <!-- 决策单列：内容取 orderLabel(orderId)（ID → 可读文案），列名按内容应是「决策单」
           （此前误标为「专业」，与下面的专业列重复，此处纠正） -->
      <el-table-column label="决策单" align="center" width="70" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ orderLabel(scope.row.orderId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="专业" align="center" width="120" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.majorName || majorLabel(scope.row.majorId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="学院" align="center" width="120" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.collegeName || collegeLabel(scope.row.collegeId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="任务类别" align="center" prop="taskCategory" width="100">
        <template #default="scope">
          <dict-tag :options="eval_task_category" :value="scope.row.taskCategory" />
        </template>
      </el-table-column>
      <el-table-column label="责任主体" align="center" prop="ownerType" width="90">
        <template #default="scope">
          <dict-tag :options="eval_decision_owner_type" :value="scope.row.ownerType" />
        </template>
      </el-table-column>
      <el-table-column label="责任人" align="center" width="90">
        <template #default="scope">
          <span>{{ scope.row.ownerName || userLabel(scope.row.ownerUserId) || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="截止时间" align="center" prop="dueAt" width="120">
        <template #default="scope">
          <span v-if="scope.row.dueAt">{{ scope.row.dueAt }}</span>
          <span v-else class="muted">未设置</span>
        </template>
      </el-table-column>
      <el-table-column label="进度" align="center" prop="progress" width="150">
        <template #default="scope">
          <el-progress :percentage="Number(scope.row.progress) || 0" :stroke-width="14" />
        </template>
      </el-table-column>
      <!-- 状态列：★ 不再读库里的 task_status 原样展示，改为实时派生
           （口径单一真源 = utils/taskStatus.js，与弹窗、归档/取消按钮共用一份）。
           这样没人操作也会到点自动变「已逾期」，不必等谁来点一次「确定」才落库。
           判据只有三个：库里的终态（已取消 / 已归档，人工置入，优先）+ 截止时间 + 进度。
           ⚠ 筛选栏的 taskStatus 仍按库中存量过滤，故在表头 tooltip 里如实说明这个差。 -->
      <el-table-column label="状态" align="center" prop="taskStatus" width="100">
        <template #header>
            <span class="th-help">
              状态
            </span>
        </template>
        <template #default="scope">
          <dict-tag :options="eval_task_status" :value="scope.row._derivedStatus" />
        </template>
      </el-table-column>
      <!-- <el-table-column label="佐证附件" align="center" prop="evidenceFileId" width="80" /> -->
      <el-table-column label="完成时间" align="center" prop="finishTime" width="120" />
      <!-- 操作列内五颗按钮都是「对选中这一行做点什么」：填报进度 / 甘特视图 / 复盘 / 归档 / 取消都按行取值，
           不能再靠工具栏的多选态（原来甘特按钮在没勾选时点开是空弹窗，容易误会）。
           ★ 宽度从 200px → 290px → 350px，容纳五颗。
           ★ 「归档」「取消」是两个人工终态入口：派生规则里优先级最高（不会被进度/逾期覆盖）。
             已经是终态（已归档 / 已取消）的行两颗按钮都不显示 —— 避免出现点了也没意义的死按钮。
           ★ 「填报进度」按钮同样按行隐藏（2026-10-13）：已归档 / 已取消 / 已完成的行不再给填报入口
             —— 任务已经收尾或干完了，再报进度没有业务意义，点了只会把已完成的行改回进行中。
             可见性判据 = `canFillProgress()`（始终 fail-closed：拿不到状态就不显示）。
             ⚠ 与「归档 / 取消」一致，业务条件走 `v-if`（真摘节点），权限仍走 `v-hasPermi`（只打标记隐藏）。 -->
      <el-table-column label="操作" align="center" width="250" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button v-if="canFillProgress(scope.row)" link type="warning" icon="Edit" @click="handleProgress(scope.row)" v-hasPermi="['sztb:task:progress']">填报进度</el-button>
          <el-button link type="success" icon="DataLine" @click="handleGantt(scope.row)">甘特视图</el-button>
          <el-button link type="primary" icon="Clock" @click="handleLogs(scope.row)">复盘</el-button>
          <el-button
            v-if="canArchive(scope.row)"
            link
            type="info"
            icon="FolderChecked"
            @click="handleArchive(scope.row)"
            v-hasPermi="['sztb:task:progress']"
          >归档</el-button>
          <el-button
            v-if="canCancel(scope.row)"
            link
            type="danger"
            icon="CircleClose"
            @click="handleCancel(scope.row)"
            v-hasPermi="['sztb:task:progress']"
          >取消</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="新增行动任务" v-model="open" width="660px" append-to-body>
      <el-form ref="taskRef" :model="form" :rules="rules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="任务编码" prop="taskCode">
              <el-input v-model="form.taskCode" placeholder="留空则服务端自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="决策单" prop="orderId">
              <el-select
                v-model="form.orderId"
                placeholder="请选择决策单"
                filterable
                clearable
                :loading="orderOptionsLoading"
                style="width: 100%"
                @change="onFormOrderChange"
              >
                <el-option
                  v-for="opt in orderOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="专业" prop="majorId">
              <el-select
                v-model="form.majorId"
                :placeholder="dialogMajorPlaceholder"
                filterable
                clearable
                :loading="majorOptionsLoading"
                style="width: 100%"
                @change="onFormMajorChange"
              >
                <!-- 候选 = 全量专业 ∩ 已选学院（选学院前给全量，见 dialogMajorOptions） -->
                <el-option
                  v-for="opt in dialogMajorOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学院" prop="collegeId">
              <el-select
                v-model="form.collegeId"
                placeholder="请选择学院"
                filterable
                clearable
                :loading="collegeOptionsLoading"
                style="width: 100%"
                @change="onFormCollegeChange"
              >
                <el-option
                  v-for="opt in collegeOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="任务标题" prop="title">
          <el-input v-model="form.title" placeholder="请输入任务标题" />
        </el-form-item>
        <el-form-item label="任务内容" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="请输入任务内容" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="任务类别" prop="taskCategory">
              <el-select v-model="form.taskCategory" placeholder="请选择任务类别" style="width: 100%">
                <el-option v-for="dict in eval_task_category" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <!-- 责任主体只有「专业 / 学院」两级；切换即换责任人池（专业→专业负责人 / 学院→学院管理员） -->
            <el-form-item label="责任主体" prop="ownerType">
              <el-select
                v-model="form.ownerType"
                placeholder="请选择责任主体"
                style="width: 100%"
                @change="onFormOwnerTypeChange"
              >
                <el-option v-for="dict in ownerTypeOptions" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="责任人" prop="ownerUserId">
              <el-select
                v-model="form.ownerUserId"
                :placeholder="ownerUserPlaceholder"
                filterable
                clearable
                :loading="userOptionsLoading"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in ownerUserOptions"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
              <!-- 池子被收窄到空时给个明确说明，别让人以为下拉坏了 -->
              <div v-if="ownerUserTip" class="form-tip">{{ ownerUserTip }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="截止时间" prop="dueAt">
              <el-date-picker v-model="form.dueAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择截止时间" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="资源来源" prop="resourceSource">
          <!-- ★ 2026-10-29：裸输入框 → 带候选的自动补全（**仍可自由输入**，不是下拉枚举）。
               后端该字段是 varchar(200) 自由文本、无字典无校验，填法完全靠人约定；
               把既有写法沉淀成候选，新填的人照着抄即可，避免同一件事十种说法。 -->
          <el-autocomplete
            v-model="form.resourceSource"
            class="res-source"
            :fetch-suggestions="fetchResourceSuggestions"
            :trigger-on-focus="true"
            :maxlength="200"
            clearable
            placeholder="请选择资源来源，或直接输入"
          />
          <!-- <div class="form-tip">选填。这条任务靠什么资源落地（经费 / 编制 / 场地 / 企业投入），最长 200 字</div> -->
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="填报任务进度" v-model="progressOpen" width="620px" append-to-body>
      <el-form ref="progressRef" :model="progressForm" label-width="110px">
        <el-form-item label="任务编码">
          <el-input v-model="progressForm.taskCode" disabled />
        </el-form-item>
        <el-form-item label="任务标题">
          <el-input v-model="progressForm.title" disabled />
        </el-form-item>
        <el-form-item label="进度">
          <el-slider v-model="progressForm.progress" :min="0" :max="100" show-input />
        </el-form-item>
        <!-- ★ 任务状态：原为手选下拉，现改为「按进度 / 截止时间 / 人工终态自动判定」的只读展示，
             拖进度条时实时跟着变（progressDerivedStatus）。规则单一真源 = utils/taskStatus.js。
             已归档 / 已取消的任务保持终态，不会被这次填报覆盖（人工终态优先）。 -->
        <el-form-item label="任务状态">
          <div class="status-auto">
            <dict-tag :options="eval_task_status" :value="progressDerivedStatus" />
          </div>
        </el-form-item>
        <el-form-item label="佐证附件" prop="evidenceFileId">
          <el-select
            v-model="progressForm.evidenceFileId"
            placeholder="选填：请选择任务佐证附件"
            filterable
            clearable
            :loading="fileOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in fileOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="复盘正文" prop="note">
          <el-input
            v-model="progressForm.note"
            type="textarea"
            :rows="3"
            maxlength="1500"
            show-word-limit
            placeholder="今天干了啥、签了几个企业（选填）。"
          />
          <!-- 正文只以留痕形式追加保存（任务主表没有 note 列），重新打开必然为空；
               要看历史/本轮提交结果，去列表操作列的「复盘」抽屉 -->
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="progressSubmitting" @click="submitProgressForm">提交本轮填报</el-button>
          <el-button @click="progressOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 复盘留痕：只读历史 + 追加一条，历史不可改（后端只追加，没有修改入口） -->
    <el-drawer v-model="logOpen" :title="`任务复盘 · ${logTask.title || logTask.taskCode || ''}`" size="620px" append-to-body>
      <div v-loading="logLoading" class="log-wrap">
        <el-alert
          v-if="!logLoading && !logs.length"
          type="info"
          show-icon
          :closable="false"
          title="暂无留痕"
          description="该任务还没有任何记录。"
        />
        <el-timeline v-else>
          <el-timeline-item
            v-for="item in logs"
            :key="item.id"
            :timestamp="item.operateTime"
            placement="top"
            :type="logItemType(item.action)"
          >
            <div class="log-head">
              <el-tag size="small" :type="logItemType(item.action)" effect="plain">{{ actionLabel(item.action) }}</el-tag>
              <span class="log-role">{{ ownerLabel(item.operatorRole) }}</span>
              <span class="log-user">{{ logUserName(item) }}</span>
              <span v-if="item.progressTo != null" class="log-progress">
                进度 {{ item.progressFrom != null ? item.progressFrom : '—' }} → {{ item.progressTo }}
              </span>
            </div>
            <p v-if="item.content" class="log-content">{{ item.content }}</p>
            <p v-if="item.evidenceFileId != null" class="log-evidence">佐证附件 #{{ item.evidenceFileId }}</p>
          </el-timeline-item>
        </el-timeline>

        <el-divider content-position="left">追加一条复盘</el-divider>
        <el-form ref="logFormRef" :model="logForm" :rules="logRules" label-width="90px">
          <el-form-item label="动作" prop="action">
            <el-select v-model="logForm.action" placeholder="请选择动作" style="width: 100%">
              <el-option v-for="dict in eval_task_action" :key="dict.value" :label="dict.label" :value="dict.value" />
              <!-- 字典未配全时用静态项兜底，避免下拉为空导致无法提交 -->
              <el-option v-for="opt in TASK_ACTION_OPTIONS" :key="'fb-' + opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="正文" prop="content">
            <el-input
              v-model="logForm.content"
              type="textarea"
              :rows="4"
              maxlength="1500"
              show-word-limit
              placeholder="今天干了啥、签了几个企业、进度到哪、佐证在哪"
            />
          </el-form-item>
          <el-form-item label="佐证附件" prop="evidenceFileId">
            <el-select
              v-model="logForm.evidenceFileId"
              placeholder="选填：请选择任务佐证附件"
              filterable
              clearable
              :loading="fileOptionsLoading"
              style="width: 100%"
            >
              <el-option v-for="opt in fileOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
            <div class="form-tip">选填。附件先在「系统支撑 → 附件管理」上传，业务类型选「任务佐证」</div>
          </el-form-item>
        </el-form>
        <div class="log-actions">
          <el-button type="primary" :loading="logSubmitting" @click="submitLog" v-hasPermi="['sztb:task:progress']">追加留痕</el-button>
          <el-button @click="logOpen = false">关 闭</el-button>
        </div>
      </div>
    </el-drawer>

    <!-- 甘特视图：按截止日排的时间条（起点=创建时间、终点=截止时间、填充=进度） -->
    <el-dialog title="任务甘特视图" v-model="ganttOpen" width="900px" append-to-body>
      <!-- 决策单只展示不选：甘特按行进入，决策单已由点击的那一行确定，
           再给个下拉等于让用户做一次无意义的二次选择（改错了反而看的是别人的图）。
           ★ 此处刻意不采纳上游的「下拉 + 加载按钮」写法：上游是工具栏时代的交互，
             本页已改为按行进入，开窗即取数，不需要手动加载。 -->
      <div class="gantt-filter">
        <span class="gantt-order-label">决策单</span>
        <span class="gantt-order-value">{{ ganttOrderText }}</span>
      </div>

      <!-- 时间条几何与样式在 components/Mju/TaskGantt.vue，与 P10 专业视角共用一份 -->
      <task-gantt :rows="ganttAll" :loading="ganttLoading" />

      <template #footer>
        <div class="dialog-footer">
          <el-button @click="ganttOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="DecisionTask">
import {
  listDecisionTask,
  getDecisionTask,
  addDecisionTask,
  updateDecisionTaskProgress,
  listDecisionTaskLogs,
  addDecisionTaskLog,
  getTaskGantt
} from '@/api/sztb/output/decisionTask'
import { useSztbDict } from '@/utils/sztbDict'
import { labelFromDict } from '@/utils/voDictLabel'
import { TASK_ACTION_OPTIONS, actionLabelOf, actionTagTypeOf } from '@/utils/taskLog'
import { TASK_STATUS, deriveTaskStatus, isTaskFinal, toWritableTaskStatus } from '@/utils/taskStatus'
import {
  loadMajorOptions as fetchMajorOptions,
  loadCollegeOptions as fetchCollegeOptions,
  loadUserOptions as fetchUserOptions,
  loadOrderOptions as fetchOrderOptions,
  loadBizFileOptions as fetchBizFileOptions,
  SZTB_FILE_BIZ_TYPES,
  filterUserByRole
} from '@/utils/optionSources'
import TaskGantt from '@/components/Mju/TaskGantt.vue'
// 图标：`icon="XXX"` 字符串写法由 main.js 的 elementIcons 插件全量注册解析（见 components/SvgIcon/svgicon.js），
// 只有模板里当组件用的（<List /> / <QuestionFilled />）才需要显式 import
import { List, QuestionFilled } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const dicts = useSztbDict(
  'eval_task_category',
  'eval_task_status',
  'eval_decision_owner_type',
  'eval_task_action'
)
const { eval_task_category, eval_task_status, eval_decision_owner_type, eval_task_action } = dicts

/** 字典值 → 中文标签：字典接口优先，静态兜底，最后回落原始码 */
function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return ''
  return labelFromDict(dicts[type], value) || ''
}

/** 留痕动作文案与标签色：口径统一在 utils/taskLog.js，别在本页再抄一份 */
function actionLabel(value) {
  return actionLabelOf(value, dictLabel)
}
function logItemType(action) {
  return actionTagTypeOf(action)
}

/**
 * 操作角色（留痕表的 operatorRole）→ 中文。
 * ★ 与「任务责任主体」共用 eval_decision_owner_type：实测留痕里存的是 major / college，
 *   与该字典的 dictValue 完全一致（college=学院、major=专业、office=教务处、leader=校领导）。
 * ★ 甘特组件里另有一份同名单行函数（那是个组件，不共享本页闭包），两处口径必须保持一致。
 */
function ownerLabel(value) {
  return dictLabel('eval_decision_owner_type', value) || value || '—'
}

/**
 * 留痕操作人展示文案。
 *
 * ★ 后端 `GET /sztb/output/task/{taskId}/logs` 已回填 `operatorUserName`
 *   （`DecisionTaskLog.operatorUserName`，非持久化字段，由 IOrgNameService.userNames() 批量补名），
 *   优先用它；老数据或该用户已被删除时后端给 null，此时退到「用户 #id」如实显示ID，不编名字。
 */
function logUserName(item) {
  if (!item) return ''
  if (item.operatorUserName) return item.operatorUserName
  return item.operatorUserId != null ? `用户 #${item.operatorUserId}` : ''
}

const taskList = ref([])
const open = ref(false)
const progressOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)

/* ---------------- 下拉选项数据源 ---------------- *
 * 原表单让用户手填「决策单ID / 专业ID / 学院ID / 用户ID」，不可用；
 * 现统一改为下拉。选项加载全部静默降级（失败即空数组），不弹全局报错。
 */
const majorOptions = ref([])
const majorOptionsLoading = ref(false)
const collegeOptions = ref([])
const collegeOptionsLoading = ref(false)
const userOptions = ref([])
const userOptionsLoading = ref(false)
const orderOptions = ref([])
const orderOptionsLoading = ref(false)
/* 佐证附件下拉（任务佐证；原为裸 fileId 上下选） */
const fileOptions = ref([])
const fileOptionsLoading = ref(false)

/* ---------------- 责任主体 / 责任人 口径 ---------------- *
 * 责任主体只有两级（2026-10-12 用户口径）：
 *   major   专业 → 责任人池 = 专业负责人（role_key = major_leader）
 *   college 学院 → 责任人池 = 学院管理员（role_key = college_admin）
 *
 * ★ 字典 `eval_decision_owner_type` 里仍有 office(教务处) / leader(校领导) —— 保留不动
 *   （后端零改动），只是**不再作为新任务的责任主体选项**。
 *   老数据若真有这两类，表格里的 dict-tag 仍按全量字典正常显示，不受影响。
 * ★ 原实现是「把 5 种角色混在一个池子里、再按表单里的学院收窄」：
 *   下拉内容与责任主体无关（选「专业」也能挑到教务处的人），语义是错的。
 */
const OWNER_TYPE_VALUES = ['major', 'college']
const OWNER_ROLE_BY_TYPE = { major: 'major_leader', college: 'college_admin' }

/** id 比较一律 String 化：下拉 value 可能来自接口 number / 回填字符串，混着比会漏 */
function sameId(a, b) {
  if (a === null || a === undefined || a === '') return false
  if (b === null || b === undefined || b === '') return false
  return String(a) === String(b)
}

/** 责任主体可选项：字典过滤到两级（保持字典自身顺序：学院 → 专业） */
const ownerTypeOptions = computed(() =>
  (eval_decision_owner_type.value || []).filter(d => OWNER_TYPE_VALUES.includes(d.value))
)

/**
 * 弹窗里「专业」的候选 = 全量专业 ∩ 已选学院（未选学院时给全量）。
 * ★ 必须与 `majorOptions` 分开：`majorOptions` 是「专业ID → 名称」字典，
 *   表格列 / 决策单回填都在用它，**不能**被收窄，否则其它学院的专业名会查不到变 `#id`。
 * ★ 不做「收窄后为空就退回全量」的兜底：那等于允许给 A 学院的任务挂 B 学院的专业，
 *   与「专业就是该学院对应的专业」直接冲突。学院下确实没有专业时给空 + 改占位文案。
 */
const dialogMajorOptions = computed(() => {
  if (!form.value.collegeId) return majorOptions.value
  return majorOptions.value.filter(o => sameId(o.collegeId, form.value.collegeId))
})

/** 专业占位文案：被学院收窄到空时如实说明 */
const dialogMajorPlaceholder = computed(() => {
  if (form.value.collegeId && !dialogMajorOptions.value.length) return '该学院下暂无专业'
  return '请选择专业'
})

/**
 * 责任人下拉：责任主体决定角色，再按已选的专业 / 学院收窄一层。
 *   专业  + 已选专业 → 该专业的专业负责人（未选专业 → 全部专业负责人）
 *   学院  + 已选学院 → 该学院的学院管理员（未选学院 → 全部学院管理员）
 * ★ 收窄到空就如实给空（不在页内退回全体）：给 A 学院的任务挂 B 学院的管理员，
 *   是比「下拉为空」更严重的问题。空池由 ownerUserTip 说明原因。
 */
const ownerUserOptions = computed(() => {
  const ownerType = form.value.ownerType
  const roleKey = OWNER_ROLE_BY_TYPE[ownerType]
  if (!roleKey) return []
  const pool = filterUserByRole(userOptions.value, roleKey)
  if (ownerType === 'college') {
    if (!form.value.collegeId) return pool
    return pool.filter(u => sameId(u.collegeId, form.value.collegeId))
  }
  if (!form.value.majorId) return pool
  return pool.filter(u => sameId(u.majorId, form.value.majorId))
})

/** 责任人占位文案：跟着责任主体说清这个池子是谁 */
const ownerUserPlaceholder = computed(() => {
  if (form.value.ownerType === 'major') return '请选择专业负责人'
  if (form.value.ownerType === 'college') return '请选择学院管理员'
  return '请先选择责任主体'
})

/** 池子被收窄到空且确实选了专业/学院时，说明「这个范围下没有对应账号」 */
const ownerUserTip = computed(() => {
  if (ownerUserOptions.value.length) return ''
  if (form.value.ownerType === 'college' && form.value.collegeId) return '该学院下暂无学院管理员账号'
  if (form.value.ownerType === 'major' && form.value.majorId) return '该专业下暂无专业负责人账号'
  return ''
})

/**
 * 「资源来源」候选写法（★ 2026-10-29，纯前端沉淀，后端零改动）
 *
 * 后端 `decision_task.resource_source` 是 **varchar(200) 自由文本**：无字典、无枚举、
 * 除 `@Size(max=200)` 外不做任何校验/判断（见 `DecisionTaskBo`）。
 * 既然靠人约定，就让它**照着既有写法抄** —— 下面 9 条取自库里的真实值
 * （14 条任务中 6 条有值，写法高度收敛为「资源名」）。
 *
 * ⚠ 用 `el-autocomplete` 而不是 `el-select`：企业投入 / 政策支持 / 不新增经费这类情况
 * 无法穷举，锁成下拉会逼人选一个不贴切的；候选只做提示，输入框仍接受任意文本。
 */
const RESOURCE_SOURCE_SUGGESTIONS = [
  '学院专业建设经费',
  '学院教学改革经费',
  '课程重构专项经费',
  '实验室建设经费',
  '学校专项经费',
  '学校专项 + 企业投入',
  '学校人才引进',
  '合作企业投入',
  '教务处统筹，不新增经费'
]

/**
 * el-autocomplete 的本地过滤：输入为空时给全量（点一下就能看到所有写法），
 * 有输入时按「包含」过滤（大小写无关，中文场景够用）。
 * @param {string} query 输入框当前值
 * @param {(items: {value: string}[]) => void} cb Element Plus 的回调，须传 `{ value }` 形态
 */
function fetchResourceSuggestions(query, cb) {
  const kw = String(query || '').trim().toLowerCase()
  const hit = kw ? RESOURCE_SOURCE_SUGGESTIONS.filter(s => s.toLowerCase().includes(kw)) : RESOURCE_SOURCE_SUGGESTIONS
  cb(hit.map(value => ({ value })))
}

/** 加载专业 / 学院 / 人员下拉（进页面预取；失败静默降级为空） */
function initOptionSources() {
  majorOptionsLoading.value = true
  fetchMajorOptions().then(list => { majorOptions.value = list }).finally(() => { majorOptionsLoading.value = false })

  collegeOptionsLoading.value = true
  fetchCollegeOptions().then(list => { collegeOptions.value = list }).finally(() => { collegeOptionsLoading.value = false })

  userOptionsLoading.value = true
  fetchUserOptions().then(list => { userOptions.value = list }).finally(() => { userOptionsLoading.value = false })

  fileOptionsLoading.value = true
  // ★ 按业务类型收窄：只取「任务佐证」= eval_file_biz_type.decision_evidence
  //   （后端常量 SztbFileBizTypes.DECISION_EVIDENCE，字典 dict_code 406）。
  //   此前不传 bizType 拉全量，导致产业图/岗位图等其它业务域的附件也进了下拉。
  fetchBizFileOptions({ bizType: SZTB_FILE_BIZ_TYPES.DECISION_EVIDENCE })
    .then(list => { fileOptions.value = list })
    .finally(() => { fileOptionsLoading.value = false })
}

/** 决策单下拉：共用全局缓存（label 已带「编号 · 专业 · 学年」） */
function loadOrderOptions() {
  orderOptionsLoading.value = true
  fetchOrderOptions().then(list => {
    orderOptions.value = list.map(o => ({
      value: o.value,
      label: `${o.label}（#${o.value}）`,
      raw: o.raw
    }))
  }).finally(() => {
    orderOptionsLoading.value = false
  })
}

function orderLabel(orderId) {
  if (orderId === null || orderId === undefined || orderId === '') return '—'
  const hit = orderOptions.value.find(o => o.value === orderId)
  return hit ? hit.label : `#${orderId}`
}
function majorLabel(majorId) {
  if (majorId === null || majorId === undefined || majorId === '') return '—'
  const hit = majorOptions.value.find(o => o.value === majorId)
  return hit ? hit.label : `#${majorId}`
}
function collegeLabel(collegeId) {
  if (collegeId === null || collegeId === undefined || collegeId === '') return '—'
  const hit = collegeOptions.value.find(o => o.value === collegeId)
  return hit ? hit.label : `#${collegeId}`
}
function userLabel(userId) {
  if (userId === null || userId === undefined || userId === '') return ''
  const hit = userOptions.value.find(o => o.value === userId)
  return hit ? hit.label : `用户 #${userId}`
}

/* ---------------- 任务状态：自动判定（单一真源 utils/taskStatus.js） ---------------- *
 * 原状态是弹窗手选的，后端也不按进度推导 ⇒ 到期的任务不会自己变「逾期」，
 * 得等谁点一次「确定」落库才更新。现在改为：
 *   · 读（列表）实时派生 —— 每分钟刷一次「当前时间」，到点自动变「已逾期」，不用等人操作；
 *   · 写（弹窗）提交时把同一份规则算出的状态一并回传，落库值与展示值不会打架。
 * 判据只有三个：库里的 task_status（识别「已取消」「已归档」两个人工终态）+ 截止时间 + 进度。
 * ★★ 「已归档」不再由批次推导（原先靠 orderId → batchId → eval_batch.stage='archived'，
 *    会把整个批次的任务都标成已归档）—— 现改为操作列「归档」按钮逐条人工置入，故批次选项源已移除。
 */

/** 每分钟刷新一次「当前时间」：让「到点自动变逾期」不必依赖用户手动刷新页面 */
const nowTick = ref(Date.now())
let nowTimer = null
onMounted(() => {
  nowTimer = setInterval(() => { nowTick.value = Date.now() }, 60 * 1000)
})
onBeforeUnmount(() => {
  if (nowTimer) {
    clearInterval(nowTimer)
    nowTimer = null
  }
})

/** 单行派生状态 */
function taskStatusOf(row) {
  return deriveTaskStatus({
    progress: row.progress,
    dueAt: row.dueAt,
    dbStatus: row.taskStatus,
    now: nowTick.value
  })
}

/** 列表渲染用的行（多带一个派生状态 `_derivedStatus`；原行对象不动，避免污染接口数据） */
const displayTaskList = computed(() =>
  taskList.value.map(row => ({ ...row, _derivedStatus: taskStatusOf(row) }))
)

/** 该行是否已处于人工终态（已归档 / 已取消） */
function isFinalRow(row) {
  const status = row._derivedStatus || taskStatusOf(row)
  return isTaskFinal(status)
}

/**
 * 「归档」「取消」按钮可见性：两个都是置入人工终态的动作，
 * 已经终态的行两颗都不给点（点了也只是把终态换成另一个终态，没有业务意义），避免死按钮。
 */
function canArchive(row) {
  return !isFinalRow(row)
}
function canCancel(row) {
  return !isFinalRow(row)
}

/**
 * 「填报进度」按钮可见性（2026-10-13 用户口径）：
 *   已归档 / 已取消 / **已完成** 的行都不再显示填报入口。
 *
 * ★ 为什么把两个人工终态一起算进来：终态行的进度不该再被改写 —— 后端 updateProgress
 *   的条件更新以「原进度 + 原状态」做幂等，对已归档的行重报进度要么失败、要么把
 *   已归档的任务又改回「进行中」，给入口只会让用户点了报错。用户原话只点了
 *   「已归档 / 已完成」，已取消同属终态，一并收口。
 * ★ 判的是**派生状态**（`_derivedStatus`）：与状态列、`canArchive` / `canCancel`
 *   共用 `utils/taskStatus.js` 这一份真源，不各写各的。
 * ★ `row` 取不到时 fail-closed（不显示），宁可少一颗按钮也不要给出会报错的入口。
 */
function canFillProgress(row) {
  if (!row) return false
  const status = row._derivedStatus || taskStatusOf(row)
  return !isTaskFinal(status) && status !== TASK_STATUS.DONE
}

/**
 * 归档任务：人工置为「已归档」（终态）。
 * ★ 原「已归档」是跟着批次走的派生值（批次 stage=archived ⇒ 该批次所有任务都显示已归档），
 *   2026-10-12 按用户口径改为任务级人工动作 —— 批次归档不再影响任务状态。
 * ★ 终态在派生规则里优先级最高（见 utils/taskStatus.js），归档后不会被后续填报进度覆盖。
 * ★ 只传 taskStatus、不传 progress —— 后端条件更新以「原进度 + 原状态」做幂等，照常生效。
 */
function handleArchive(row) {
  const taskId = row && row.taskId
  if (!taskId) {
    proxy.$modal.msgWarning('未取到任务，请刷新后重试')
    return
  }
  proxy.$modal.confirm('归档后该任务状态将置为「已归档」。是否继续？')
    .then(() => updateDecisionTaskProgress(taskId, { taskStatus: TASK_STATUS.CLOSED }))
    .then(() => {
      proxy.$modal.msgSuccess('任务已归档')
      getList()
    })
    .catch(() => {})
}

/**
 * 取消任务：人工置为「已取消」。
 * ★ 派生规则里 cancelled 优先级最高（见 utils/taskStatus.js），所以取消后不会被后续填报进度覆盖。
 * ★ 只传 taskStatus、不传 progress —— 后端条件更新以「原进度 + 原状态」做幂等，照常生效。
 */
function handleCancel(row) {
  const taskId = row && row.taskId
  if (!taskId) {
    proxy.$modal.msgWarning('未取到任务，请刷新后重试')
    return
  }
  proxy.$modal.confirm('取消后该任务状态将置为「已取消」。是否继续？')
    .then(() => updateDecisionTaskProgress(taskId, { taskStatus: TASK_STATUS.CANCELLED }))
    .then(() => {
      proxy.$modal.msgSuccess('任务已取消')
      getList()
    })
    .catch(() => {})
}

/** 池子变了就清掉已选责任人 —— 留着会变成「A 学院的任务挂着 B 学院的人」这种脏值 */
function pruneOwnerUser() {
  const uid = form.value.ownerUserId
  if (uid === null || uid === undefined || uid === '') return
  if (!ownerUserOptions.value.some(u => sameId(u.value, uid))) {
    form.value.ownerUserId = undefined
  }
}

/**
 * 选定专业 → 自动带出所属学院（专业与学院强绑定，别让用户再选一次）。
 * ★ 这里是程序化赋值，**不会**触发「学院」下拉自己的 @change，
 *   所以不会反过来把刚选好的专业清掉。
 */
function onFormMajorChange(majorId) {
  const hit = majorOptions.value.find(o => o.value === majorId)
  if (hit && hit.collegeId) form.value.collegeId = hit.collegeId
  pruneOwnerUser()
}

/**
 * 选定学院 → 「专业」候选收窄到该学院；原选专业若已不在新范围内必须清掉。
 * ★ 顺序有意义：先处理专业（它会改变责任人池的收窄条件），再剪责任人。
 */
function onFormCollegeChange() {
  const mid = form.value.majorId
  if (mid != null && mid !== '' && !dialogMajorOptions.value.some(o => sameId(o.value, mid))) {
    form.value.majorId = undefined
  }
  pruneOwnerUser()
}

/**
 * 切换责任主体 → 责任人池整体换成另一批人（专业负责人 ↔ 学院管理员），
 * 必须清空已选责任人：否则会留下「专业任务却挂着学院管理员」的跨类脏值。
 */
function onFormOwnerTypeChange() {
  form.value.ownerUserId = undefined
}
/** 选定决策单 → 带出专业 / 学院 / 学年（决策单上冗余了这些，任务继承即可） */
function onFormOrderChange(orderId) {
  const hit = orderOptions.value.find(o => o.value === orderId)
  if (!hit || !hit.raw) return
  const o = hit.raw
  if (o.majorId) form.value.majorId = o.majorId
  if (o.collegeId) form.value.collegeId = o.collegeId
}

/** 复盘留痕 */
const logOpen = ref(false)
const logLoading = ref(false)
const logSubmitting = ref(false)
const logs = ref([])
const logTask = ref({})
const logFormRef = ref()
const logForm = ref({ action: 'review', content: undefined, evidenceFileId: undefined })
const logRules = {
  action: [{ required: true, message: '留痕动作不能为空', trigger: 'change' }]
}

/** 甘特视图 */
const ganttOpen = ref(false)
const ganttLoading = ref(false)
const ganttOrderId = ref(undefined)
const ganttAll = ref([])

/**
 * 任务佐证附件下拉（「填报进度」弹窗 + 复盘抽屉「追加一条复盘」共用 fileOptions）
 *
 * ★ 选项源统一走 `utils/optionSources#loadBizFileOptions`（全局单例缓存），
 *   由上面的 `initOptionSources()` 预取，页内不再自行维护一份列表。
 *
 * ★ 业务类型语义是 `eval_file_biz_type` 里的 **`decision_evidence`（任务佐证）**——
 *   注意别与 `ability_evidence`（能力表佐证）混淆。取数已按此值收窄
 *   （`SZTB_FILE_BIZ_TYPES.DECISION_EVIDENCE`，与后端 `SztbFileBizTypes` 对齐），
 *   下拉里不会再混进产业图/岗位图等其它业务域的附件。
 *
 * ★ 数据走 `/sztb/file/list`，权限 `sztb:file:list` —— **college_admin 没有这个权限**
 *   （实测 403）。optionSources 内部已做静默降级：失败返空数组、不弹全局报错，
 *   用户仍可改进度/写复盘，只是选不了附件。
 *
 * ★ 已有条目不在下拉里也照常显示：`el-select` 的 value 在选项里找不到时只显示裸 ID，
 *   这是可接受的降级（附件已被删/逻辑删除时就会这样），不做额外兜底拼文案。
 */

/**
 * 甘特弹窗顶部展示的决策单文案（只读，不可改）
 *
 * 甘特按「点击的那一行」进入，决策单在那一刻已经确定 —— 这里只负责把它说清楚。
 * 二级回落：选项表命中 → 用统一文案；未命中（附件/决策单被删等）→ 退到裸 ID。
 * **不臆造名称**：查不到就老实显示 #id。
 * ★ 选项源与其它三处下拉同源（orderOptions，来自 utils/optionSources）。
 */
const ganttOrderText = computed(() => {
  const id = ganttOrderId.value
  if (id == null) return '—'
  return orderLabel(id)
})

const data = reactive({
  form: {},
  progressForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    taskCode: undefined,
    orderId: undefined,
    majorId: undefined,
    taskCategory: undefined,
    ownerType: undefined,
    taskStatus: undefined
  },
  rules: {
    title: [{ required: true, message: '任务标题不能为空', trigger: 'blur' }],
    taskCategory: [{ required: true, message: '任务类别不能为空', trigger: 'change' }],
    ownerType: [{ required: true, message: '责任主体不能为空', trigger: 'change' }],
    // 后端 upsert 时硬校验截止时间，前端先拦一道，省得提交完才被拒
    dueAt: [{ required: true, message: '截止时间不能为空（任务必须有明确时间节点）', trigger: 'change' }]
  }
})

const { queryParams, form, progressForm, rules } = toRefs(data)

/** 查询行动任务列表 */
function getList() {
  loading.value = true
  listDecisionTask(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    taskList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    taskList.value = []
    total.value = 0
    loading.value = false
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
    taskId: undefined,
    taskCode: undefined,
    orderId: undefined,
    majorId: undefined,
    collegeId: undefined,
    title: undefined,
    content: undefined,
    taskCategory: undefined,
    ownerType: 'major',
    ownerUserId: undefined,
    resourceSource: undefined,
    dueAt: undefined
  }
  proxy.resetForm('taskRef')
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

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
}

/** 提交新增任务 */
function submitForm() {
  proxy.$refs['taskRef'].validate(valid => {
    if (!valid) {
      return
    }
    addDecisionTask(form.value).then(() => {
      proxy.$modal.msgSuccess('新增成功')
      open.value = false
      getList()
    })
  })
}

/**
 * 弹窗里派生状态所需的原始判据（不进表单，只服务于自动判定）
 * - dueAt     → 判「已逾期」
 * - dbStatus  → 识别「已取消 / 已归档」这两个人工终态（不许被这次填报覆盖）
 *   （原还带 orderId 用于查批次阶段判「已归档」，2026-10-12 改为任务级人工归档后已移除）
 */
const progressTaskMeta = ref({ dueAt: undefined, dbStatus: undefined })

/**
 * 提交中标记：只为防连点（同一轮重复发请求），提交成功即解锁。
 * 注：「提交一遍之后接着提交」的连提口径已于 2026-10-13 撤销（改为提交即关窗），
 * 本标记与关窗行为不冲突 —— 关窗前先解锁，且 handleProgress 每次进入也会重置。
 */
const progressSubmitting = ref(false)

/* ---------------- 「填报任务进度」弹窗：提交即关窗 ---------------- *
 * 用户口径（2026-10-13，最新）：「提交之后要关闭弹窗」。
 * ★ 这条**撤销**了 2026-10-12 的「提交后不关窗、接着填下一轮」——
 *   连续的重复填报在后端本来就通（每次 PUT 条件更新主表 + 追加一条 decision_task_log，
 *   实测同一任务连发三次均 200「更新成功」），要填下一轮重新点「填报进度」进弹窗即可，
 *   不必靠弹窗常驻来实现。
 * ⛔ 2026-10-13 用户口径：弹窗里的「已提交记录」区**已删除**（用户有别的入口看历史，
 *   列表操作列的「复盘」抽屉仍然是全量留痕的唯一入口）——别再往这个弹窗里加历史列表。
 */

/** 弹窗里展示的状态：随进度条实时重算（拖到 100 立刻变「已完成」） */
const progressDerivedStatus = computed(() => deriveTaskStatus({
  progress: progressForm.value.progress,
  dueAt: progressTaskMeta.value.dueAt,
  dbStatus: progressTaskMeta.value.dbStatus,
  now: nowTick.value
}))

/**
 * 打开填报进度弹窗（操作列按钮进入，row 即当前行）
 *
 * 复选框列已去掉 ⇒ 不再有多选态可回落，row 缺失就明确拒绝，别发出 taskId=undefined 的请求。
 * ★ 状态字段不再回填进表单（已改为自动判定，见 progressDerivedStatus）；
 *   但 dueAt / 原状态要留底做判据 —— 详情接口没给全时回落到列表行上的同名字段。
 * ★ 每次进入都重置提交态：同一个弹窗会被反复打开，不清就会串上一次的残留。
 * ★ 两条「重进即重置」的填报口径：
 *   ① 佐证附件**不回填**（上次选的 #87 不继承）—— 附件语义是「本轮新传的佐证」；
 *      不选就不传该字段，后端 `<if test='evidenceFileId != null'>` 跳过 ⇒ 库里旧附件不会被清掉。
 *   ② 进度**回填库里当前值**，且这个值双向可拖（2026-10-13 用户更正，撤销了 10-12 的「只可加不可减」）。
 */
function handleProgress(row) {
  const taskId = row && row.taskId
  if (!taskId) {
    proxy.$modal.msgWarning('未取到任务，请刷新后重试')
    return
  }
  progressSubmitting.value = false
  getDecisionTask(taskId).then(response => {
    const data = response.data || {}
    progressForm.value = {
      taskId: data.taskId,
      taskCode: data.taskCode,
      title: data.title,
      progress: Number(data.progress) || 0,
      // 不预填：每轮填报的佐证由用户重新选（后端收到 null 会保留库里原值，不会误删）
      evidenceFileId: undefined,
      note: undefined
    }
    progressTaskMeta.value = {
      dueAt: data.dueAt || row.dueAt,
      dbStatus: data.taskStatus
    }
    progressOpen.value = true
  })
}

/**
 * 提交本轮填报（note 只进留痕，后端不写任务主表；taskStatus 由前端按规则算好回传）
 *
 * ★ 2026-10-13 恢复「提交即关窗」：提交成功后 `progressOpen.value = false` 关闭弹窗
 *   （撤销 10-12 的「不关窗连提」口径）。再次进入由 handleProgress 重新拉详情并重置表单，
 *   佐证不继承、进度取库里的最新值 ⇒ 这里不再需要手工清 note / evidenceFileId 等连提残留。
 * ★ 关窗前同步 progressTaskMeta.dbStatus：库里状态已被这次提交改写，保持内存判据与库一致。
 */
function submitProgressForm() {
  if (progressSubmitting.value) {
    return
  }
  // 只做 0~100 的合法范围兜底（后端也就校验到这里）；**不做单调性夹取** —— 进度允许改小
  // （2026-10-13 用户更正：之前报的数错了就往回拉，别逼着用户只能往上加）。
  const progress = Math.min(100, Math.max(0, Number(progressForm.value.progress) || 0))
  progressForm.value.progress = progress
  const payload = {
    progress: progress,
    evidenceFileId: progressForm.value.evidenceFileId,
    note: progressForm.value.note || undefined
  }
  // 「已归档 / 已取消」是人工终态：此时只改进度/佐证，不回写状态，免得把用户点过的终态冲掉。
  // 其余情况把派生状态一并传过去，让库里的值与页面展示保持一致。
  // ★ 回传前必须过 toWritableTaskStatus()：派生值里的 `overdue` 是只读派生值
  //   （库里没这一列，后端从不写、也不按列等值筛它），直接回传等于让「过没过截止日」
  //   这个时间事实去覆盖库里的人工状态，且驾驶舱只认 in_progress 算「进行中」，
  //   写了 overdue 这些行会从统计里凭空消失。归一后 overdue → in_progress。
  if (!isTaskFinal(progressTaskMeta.value.dbStatus)) {
    payload.taskStatus = toWritableTaskStatus(progressDerivedStatus.value)
  }
  progressSubmitting.value = true
  updateDecisionTaskProgress(progressForm.value.taskId, payload).then(() => {
    proxy.$modal.msgSuccess('本轮填报已提交')
    // 库里状态已被这次提交改写：同步内存判据，保持与库一致
    if (payload.taskStatus) {
      progressTaskMeta.value.dbStatus = payload.taskStatus
    }
    // ★ 提交即关窗（2026-10-13 用户口径）：不再手工清 note / evidenceFileId ——
    //   下次点「填报进度」由 handleProgress 重新拉详情重置表单（佐证不继承、进度取库中最新值）。
    progressOpen.value = false
    progressSubmitting.value = false
    getList()
  }).catch(() => {
    progressSubmitting.value = false
  })
}

/* ---------------- 复盘留痕 ---------------- */

/** 打开某任务的复盘抽屉（历史 + 追加） */
function handleLogs(row) {
  logTask.value = row || {}
  logForm.value = { action: 'review', content: undefined, evidenceFileId: undefined }
  logs.value = []
  logOpen.value = true
  loadLogs(row.taskId)
}

/** 拉取留痕（后端按操作时间倒序返回数组，无分页信封） */
function loadLogs(taskId) {
  logLoading.value = true
  listDecisionTaskLogs(taskId).then(response => {
    logs.value = response.data || []
    logLoading.value = false
  }).catch(() => {
    logs.value = []
    logLoading.value = false
  })
}

/** 追加一条留痕（只追加，成功后重拉列表） */
function submitLog() {
  logFormRef.value.validate(valid => {
    if (!valid) {
      return
    }
    logSubmitting.value = true
    const payload = {
      action: logForm.value.action,
      content: logForm.value.content || undefined,
      evidenceFileId: logForm.value.evidenceFileId || undefined
    }
    addDecisionTaskLog(logTask.value.taskId, payload).then(() => {
      proxy.$modal.msgSuccess('留痕已记录')
      logForm.value = { action: logForm.value.action, content: undefined, evidenceFileId: undefined }
      logSubmitting.value = false
      loadLogs(logTask.value.taskId)
    }).catch(() => {
      logSubmitting.value = false
    })
  })
}

/* ---------------- 甘特视图 ---------------- */

/**
 * 打开甘特弹窗（操作列按钮进入，row = 当前行）
 *
 * ★ 决策单必须来自**传入的这一行**：甘特是按决策单聚合的，
 *   原来挂在工具栏时取 `taskList.find(选中行)`，没勾选就落成空弹窗。
 *   现在按行进入 ⇒ 决策单在点按钮那一刻就定了，弹窗顶部只读展示、不再让人二次选择。
 *   复选框列已去掉 ⇒ 不再回落多选态；row 缺失时退到搜索栏选中的决策单，最后才认空。
 */
function handleGantt(row) {
  const picked = (row && row.orderId) ? row : null
  ganttOrderId.value = (picked && picked.orderId) || queryParams.value.orderId || undefined
  ganttAll.value = []
  ganttOpen.value = true
  // 没有「加载」按钮了 ⇒ 打开即取数（原按钮是给下拉换决策单后手动刷用的）
  loadGantt()
}

/** 加载甘特数据（按决策单，不分页） */
function loadGantt() {
  if (!ganttOrderId.value) {
    // 按行进入时不会走到这：行上必有 orderId。真走到了说明调用点没传行，提示但不静默
    proxy.$modal.msgWarning('未取到决策单，无法加载甘特视图')
    return
  }
  ganttLoading.value = true
  getTaskGantt(ganttOrderId.value).then(response => {
    ganttAll.value = response.data || []
    ganttLoading.value = false
  }).catch(() => {
    ganttAll.value = []
    ganttLoading.value = false
  })
}

// 决策单/佐证附件选项要在页面加载时就绪（搜索栏与两个弹窗都要用，接口可能 403 无权限，
// 提前拉好让降级只发生一次）。选项源统一走 utils/optionSources 的全局单例缓存。
getList()
initOptionSources()
loadOrderOptions()
</script>

<style lang="scss" scoped>
.form-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 「资源来源」候选框：el-autocomplete 的根节点是 inline-block，
   不撑满会缩成内容宽度、与上面的输入框对不齐（宽度要加在根节点上，不是内层 el-input） */
.res-source {
  width: 100%;
}

/* 表头「状态 ⓘ」：提示这是自动判定值，鼠标悬停看规则 */
.th-help {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  cursor: help;
}

/* 弹窗里的自动判定状态行：tag + 灰色说明 */
.status-auto {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-auto-note {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.muted {
  color: var(--el-text-color-secondary);
}

/* ---------- 复盘留痕抽屉 ---------- */
.log-wrap {
  min-height: 200px;
}

.log-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.log-role {
  font-weight: 500;
}

.log-progress {
  color: var(--el-color-primary);
}

.log-content {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.log-evidence {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.log-actions {
  margin-top: 8px;
}

/* ---------- 甘特视图 ---------- */
/* 决策单只读展示行：跟原来的 inline 表单对齐观感，但没有可交互控件 */
.gantt-filter {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  font-size: 13px;
}

.gantt-order-label {
  color: var(--el-text-color-regular);
  flex: none;
}

.gantt-order-value {
  color: var(--el-text-color-primary);
  font-weight: 500;
  word-break: break-all;
}
</style>
