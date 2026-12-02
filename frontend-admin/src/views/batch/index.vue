
<template>
  <div class="app-container">
    <!-- 页头 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">批次管理</h2>
      </div>
      <p class="mju-head-sub">学年 {{ yearStore.yearLabel }} · 共 {{ total }} 个批次</p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="批次接口未返回数据"
    />

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <el-form-item label="批次号">
        <el-input
          v-model="query.batchCode"
          placeholder="请输入批次号"
          clearable
          style="width: 170px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="批次名称">
        <el-input
          v-model="query.batchName"
          placeholder="请输入批次名称"
          clearable
          style="width: 200px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="类型">
        <el-select v-model="query.batchType" placeholder="全部" clearable style="width: 130px">
          <el-option
            v-for="d in eval_batch_type"
            :key="d.value"
            :label="d.label"
            :value="d.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="阶段">
        <el-select v-model="query.stage" placeholder="全部" clearable style="width: 150px">
          <el-option
            v-for="d in eval_batch_stage"
            :key="d.value"
            :label="d.label"
            :value="d.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 列表 -->
    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Tickets /></el-icon></span>
        <span class="card-title">批次列表</span>
        <div class="card-head-extra">
          <span class="toolbar-note">批次不可删除，只能推进到归档</span>
        </div>
      </div>

      <!-- 操作条：新建仅对具备 sztb:batch:add 的角色（教务处）显示，
           校领导等只读角色连按钮带表单一起隐藏（后端同样 403 兜底）。
           ★ 2026-10-08：判据 = 权限串 + 非只读角色（双保险，见 script 里 isReadOnly 注释）。
           只读角色额外给一行说明，避免「按钮不见了 = 功能坏了」的误判。 -->
      <div class="toolbar">
        <el-button
          v-if="!isReadOnly"
          v-hasPermi="['sztb:batch:add']"
          type="primary"
          @click="openCreate"
        >+ 新建批次</el-button>
        <el-button plain @click="load">刷新</el-button>
        <el-badge
          v-if="canApproveStage"
          :value="todoCount"
          :hidden="!todoCount"
          :max="99"
          class="todo-badge"
        >
          <el-button type="warning" plain @click="openTodo">审批待办</el-button>
        </el-badge>
        <span v-if="isReadOnly" class="toolbar-note toolbar-readonly">
          {{ isLeader ? '监督视角：校领导不参与批次维护，新增 / 修改 / 阶段迁移请在教务处账号下操作；只处理「审批待办」里的二级审批'
            : '监督视角（只读）：本角色不参与批次维护，新增 / 修改 / 阶段迁移请在教务处账号下操作' }}
        </span>
      </div>

    <el-table
      v-loading="loading"
      :data="rows"
      border
      stripe
      style="width: 100%"
      :row-class-name="() => 'batch-row'"
    >
      <el-table-column label="序号" type="index" :index="seqIndex(query)" align="center" width="70" />
      <el-table-column label="批次号" width="150" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.batchCode || '—' }}</template>
      </el-table-column>
      <el-table-column label="批次名称" min-width="220" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.batchName || '—' }}</template>
      </el-table-column>
      <el-table-column label="类型" width="110" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_batch_type" :value="row.batchType" />
        </template>
      </el-table-column>
      <el-table-column label="当前阶段" width="120" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_batch_stage" :value="row.stage" />
        </template>
      </el-table-column>
      <el-table-column label="阶段进度" min-width="260">
        <template #default="{ row }">
          <state-stepper :stages="BATCH_STAGES" :current="row.stage" />
        </template>
      </el-table-column>
      <el-table-column label="填报截止" width="120">
        <template #default="{ row }">{{ formatDateTime(row.fillDeadline) }}</template>
      </el-table-column>
      <el-table-column label="快照定格日" width="120">
        <template #default="{ row }">{{ formatDate(row.snapshotDate) }}</template>
      </el-table-column>
      <el-table-column label="快照版本" width="120">
        <template #default="{ row }">{{ row.snapshotVersion || '—' }}</template>
      </el-table-column>
      <el-table-column label="每专业评委数" width="110" align="center">
        <template #default="{ row }">{{ row.expertQuota ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openProgress(row)">评审进度</el-button>
          <el-button link type="primary" size="small" @click="openStageLog(row)">迁移留痕</el-button>
          <!-- 修改：仅对具备 sztb:batch:edit 的角色（教务处）显示，校领导只读不可见 -->
          <el-button
            v-if="!isReadOnly"
            v-hasPermi="['sztb:batch:edit']"
            link
            type="primary"
            size="small"
            @click="openEdit(row)"
          >修改</el-button>
          <!-- 参评专业范围：只在筹备阶段出现（范围只能在筹备期调整，后端同样会拒非筹备期写入），
               入口只对具备 sztb:batchMajor:add 的角色（教务处）显示 -->
          <el-button
            v-if="!isReadOnly && row.stage === 'prepare'"
            v-hasPermi="['sztb:batchMajor:add']"
            link
            type="primary"
            size="small"
            @click="openScope(row)"
          >
            参评专业范围
          </el-button>
          <!-- 推进阶段：已到末阶段「归档」时直接隐藏（归档是终点，不能再顺向推进）。
               canAdvanceStage() 的判断口径 = stageIndex < 末位下标，非归档即 true。
               ★ 并入库门禁：仅对具备 sztb:batch:stage 的角色（教务处）显示，校领导只读不可见。 -->
          <el-button
            v-if="!isReadOnly && canAdvanceStage(row.stage)"
            v-hasPermi="['sztb:batch:stage']"
            link
            type="warning"
            size="small"
            @click="openStageChange(row)"
          >
            推进阶段
          </el-button>
          <el-button
            v-if="!isReadOnly && canAssignExperts(row)"
            v-hasPermi="['sztb:assign:add']"
            link
            type="primary"
            size="small"
            @click="openAssign(row)"
          >
            分配专家
          </el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无批次数据" />
      </template>
    </el-table>

    <pagination
      v-show="total > 0"
      v-model:page="query.pageNum"
      v-model:limit="query.pageSize"
      :total="total"
      @pagination="load"
    />
    </div>

    <!-- 新建 / 修改批次 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="620px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="120px">
        <el-form-item label="批次号" prop="batchCode">
          <el-input
            v-model="form.batchCode"
            placeholder="如 B-2026-2027"
            :disabled="isEdit"
            @blur="checkBatchCode"
          />
          <div v-if="codeHint" class="code-hint">{{ codeHint }}</div>
        </el-form-item>
        <el-form-item label="批次名称" prop="batchName">
          <el-input v-model="form.batchName" placeholder="如 2026-2027 学年·年度评审批次" />
        </el-form-item>
        <el-form-item label="学年" prop="yearId">
          <el-select v-model="form.yearId" placeholder="请选择学年" style="width: 100%" :disabled="isEdit">
            <el-option
              v-for="y in yearOptions"
              :key="y.yearId"
              :label="`${y.yearName || y.yearCode}${y.isCurrent === '1' ? '（当前）' : ''}`"
              :value="y.yearId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="批次类型" prop="batchType">
          <el-select v-model="form.batchType" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_batch_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="填报截止">
          <el-date-picker
            v-model="form.fillDeadline"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="选填"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="快照定格日">
          <el-date-picker
            v-model="form.snapshotDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选填（惯例 11-30）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="每专业评委数">
          <el-input-number v-model="form.expertQuota" :min="1" :max="15" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 阶段迁移 -->
    <el-dialog v-model="stageVisible" title="批次阶段迁移" width="560px" append-to-body>
      <el-form label-width="130px">
        <el-form-item label="批次">
          <span class="stage-batch">{{ stageTarget?.batchName || stageTarget?.batchCode }}</span>
        </el-form-item>
        <el-form-item label="当前阶段">
          <dict-tag :options="eval_batch_stage" :value="stageTarget?.stage" />
        </el-form-item>
        <el-form-item label="目标阶段" required>
          <el-select v-model="stageForm.toStage" placeholder="请选择目标阶段" style="width: 100%">
            <el-option
              v-for="d in stageOptions"
              :key="d.value"
              :label="d.label"
              :value="d.value"
            />
          </el-select>
        </el-form-item>
        <!-- 逆向时后端强制要求二级审批人 + 理由（审批流制，2026-10-09） -->
        <template v-if="isBackward">
          <el-form-item label="二级审批人" required>
            <el-select
              v-model="stageForm.secondApproveBy"
              placeholder="请选择二级审批人"
              filterable
              clearable
              :loading="userOptionsLoading"
              style="width: 100%"
            >
              <!-- ★ 只列教务处 / 校领导，且右侧标出角色（2026-10-31 甲方要求）。
                   不用 `:label` 拼「姓名（角色）」：那会让选中后输入框里也带上角色，
                   而下拉项的展示本来就该「姓名 + 标签」两段式。搜索仍按 label 匹配姓名。 -->
              <el-option v-for="opt in approverOptions" :key="opt.value" :label="opt.label" :value="opt.value">
                <span class="approver-opt">
                  <span class="approver-name">{{ opt.label }}</span>
                  <el-tag size="small" :type="roleTagType(opt.roleKey)" effect="plain">
                    {{ opt.roleName || opt.roleKey }}
                  </el-tag>
                </span>
              </el-option>
              <template #empty>
                <div class="approver-empty">暂无教务处 / 校领导的账号可选</div>
              </template>
            </el-select>
          </el-form-item>
          <el-form-item label="迁移理由" required>
            <el-input
              v-model="stageForm.reason"
              type="textarea"
              :rows="3"
              placeholder="如：填报数据大面积缺失，回退补充"
            />
          </el-form-item>
        </template>

        <!-- 选中目标阶段即探一次前置条件，就地告知，避免点完「确定迁移」才被拦 -->
        <div v-if="needPrecheck" class="precheck-inline">
          <el-alert
            v-if="precheckChecking"
            type="info"
            :closable="false"
            show-icon
            title="正在校验前置条件…"
          />
          <el-alert
            v-else-if="precheckFallback"
            :type="precheckFallbackCritical ? 'error' : 'info'"
            :closable="false"
            show-icon
            :title="
              precheckToStage === 'reviewing'
                ? '前置校验不可用（接口无权限或网络异常）—— 无法确认提报册是否已全部定格快照，请先到「快照与审定 → 快照管理」核对。'
                : precheckToStage === 'verdict'
                  ? '前置校验不可用（接口无权限或网络异常）—— 无法确认快照与规则分是否完成，请先到「快照与审定」页面核对。'
                  : precheckToStage === 'list_lock'
                    ? '前置校验不可用（接口无权限或网络异常）—— 无法确认三张清单是否已生成并锁定，请先到「清单管理 → 清单输出」核对。'
                    : '前置校验不可用（接口无权限或网络异常），推进时不再拦截。'
            "
          />
          <template v-else-if="precheck">
            <el-alert
              v-if="precheckBlocked"
              type="error"
              :closable="false"
              show-icon
              :title="precheckInlineTitle"
              :description="scopeEmptyHint"
            />
            <el-alert
              v-else-if="precheckWarnCount"
              type="warning"
              :closable="false"
              show-icon
              :title="precheckInlineTitle"
            />
            <el-alert
              v-else
              type="success"
              :closable="false"
              show-icon
              :title="precheckInlineTitle"
            />
          </template>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="stageVisible = false">取消</el-button>
        <!-- 逆向 = 提交申请（不即时生效）；顺向 = 确定迁移（即时生效） -->
        <el-button type="primary" :loading="staging || precheckChecking" @click="submitStage">
          {{ isBackward ? '提交申请' : '确定迁移' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- ★ 2026-10-09 新增：审批待办（逆向迁移审批流的「审批」入口）
         数据来自 GET /sztb/batch/batch/stage/apply/todo —— 服务端按
         approve_user_id == 当前登录用户 收窄，故这里只会出现「指定我来审」的单子。 -->
    <el-dialog v-model="todoVisible" title="审批待办（逆向迁移申请）" width="920px" append-to-body>
      <el-table v-loading="todoLoading" :data="todoRows" border stripe max-height="420">
        <!-- 待办表一次全量下发、前端不分页 ⇒ 序号直接用行下标 +1 -->
        <el-table-column label="序号" type="index" :index="seqIndex()" align="center" width="70" />
        <el-table-column label="批次号" width="140" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.batchCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="学年" width="130" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.yearName || '—' }}</template>
        </el-table-column>
        <el-table-column label="原阶段" width="110" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_batch_stage" :value="row.fromStage" />
          </template>
        </el-table-column>
        <el-table-column label="目标阶段" width="110" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_batch_stage" :value="row.toStage" />
          </template>
        </el-table-column>
        <el-table-column label="迁移理由" min-width="180" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.reason || '—' }}</template>
        </el-table-column>
        <el-table-column label="申请人" width="100" align="center">
          <template #default="{ row }">{{ row.applyUserName || '—' }}</template>
        </el-table-column>
        <el-table-column label="申请时间" width="165">
          <template #default="{ row }">{{ formatDateTime(row.applyTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" size="small" @click="approveApply(row)">通过</el-button>
            <el-button link type="danger" size="small" @click="openReject(row)">驳回</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无待审批的逆向迁移申请" />
        </template>
      </el-table>
    </el-dialog>

    <!-- 驳回逆向迁移申请：理由必填（后端 approveRemark 驳回时必填，缺失会被拒） -->
    <el-dialog v-model="rejectVisible" title="驳回逆向迁移申请" width="520px" append-to-body>
      <el-form label-width="90px">
        <el-form-item label="批次">
          <span class="stage-batch">{{ rejectTarget?.batchCode || '—' }}</span>
        </el-form-item>
        <el-form-item label="迁移方向">
          <dict-tag :options="eval_batch_stage" :value="rejectTarget?.fromStage" />
          <span class="reject-arrow">→</span>
          <dict-tag :options="eval_batch_stage" :value="rejectTarget?.toStage" />
        </el-form-item>
        <el-form-item label="驳回理由" required>
          <el-input
            v-model="rejectRemark"
            type="textarea"
            :rows="3"
            placeholder="必填，将记入审批留痕（approve_remark）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="auditing" @click="submitReject">确定驳回</el-button>
      </template>
    </el-dialog>

    <!-- 阶段推进前置校验（按目标阶段要求不同）
         · 填报期 filling：必须先圈定「参评专业范围」，否则没人可填、后续也无从建册
         · 评审期 reviewing：评审对象是「提报册」而不是「专业」，没册子就挂不上评审分配单；
           且册子必须已全部**定格快照** —— 这一条是**后端硬守卫**（snapshot → reviewing，
           见 EvalBatchServiceImpl#changeStage 的「快照守卫」段），前端必须同等阻断，
           否则用户点「仍要推进」后照样被后端拒（原来只有前端这层漏了，2026-10-05 补齐）
         · 审定期 verdict：册子必须已冻结快照并算过规则分（否则推进过去只会是一页空数据）
         · 清单锁定期 list_lock：三张清单必须已生成且已全部锁定（该阶段的动作就是锁定清单） -->
    <el-dialog v-model="precheckVisible" :title="precheckTitle" width="760px" append-to-body>
      <!-- 汇总行：每段挂自己的 with* 开关，避免在不适用的阶段报出无关指标。
           「已算规则分」只在审定档出现（withRuleScore 为真时 withSnapshot 必为真，
            故并列写两个 template，渲染结果与嵌套等价且少一层缩进）。 -->
      <p class="precheck-summary">
        本批次参评专业 <b>{{ precheck?.scopeCount || 0 }}</b> 个<template
          v-if="precheck?.withSubmissions"
        >，已生成提报册 <b>{{ precheck?.subCount || 0 }}</b> 个</template
        ><template v-if="precheck?.withSnapshot"
        >，已冻结快照 <b>{{ precheck?.snapshotCount || 0 }}</b> 份</template
        ><template v-if="precheck?.withRuleScore"
        >、已算规则分 <b>{{ precheck?.ruleCount || 0 }}</b> 份</template
        ><template v-if="precheck?.withLists"
        >，三张清单 <b>{{ precheck?.listCount || 0 }}</b> 张（已锁定
        <b>{{ precheck?.lockedListCount || 0 }}</b> 张）</template
        >。
      </p>

      <el-alert
        v-if="precheck?.scopeCount === 0"
        type="error"
        :closable="false"
        show-icon
        style="margin-bottom: 14px"
      >
        {{ scopeEmptyHint }}
      </el-alert>

      <template v-if="precheck?.missing?.length">
        <el-table :data="precheck.missing" border stripe size="small" max-height="200">
          <el-table-column label="未建册专业" min-width="200" prop="majorName" />
          <el-table-column label="专业ID" width="90" align="center" prop="majorId" />
          <el-table-column label="所属学院" width="150">
            <template #default="{ row }">
              {{ row.collegeName || `学院 #${row.collegeId}` }}
            </template>
          </el-table-column>
        </el-table>
      </template>

      <template v-if="precheck?.notReady?.length">
        <el-table :data="precheck.notReady" border stripe size="small" max-height="200">
          <el-table-column label="册子专业" min-width="200" prop="majorName" />
          <el-table-column label="册子状态" width="130" align="center">
            <template #default="{ row }">
              <dict-tag :options="eval_submission_status" :value="row.status" />
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 评审期 / 审定共用：前置「冻结快照」未完成的册子
           · 评审期这一档与**后端硬守卫同源**（snapshot → reviewing），文案要点明「后端会拒」，
             否则用户会以为只是建议性提示，点「仍要推进」后照样吃一个后端错误；
           · 审定档是在讲「为什么没有快照就没有审定」——成因不同，文案必须分开。 -->
      <template v-if="precheck?.noSnapshot?.length">
        <el-table :data="precheck.noSnapshot" border stripe size="small" max-height="200">
          <el-table-column label="册子专业" min-width="200" prop="majorName" />
          <!-- <el-table-column label="提报册ID" width="100" align="center" prop="submissionId" /> -->
          <el-table-column label="册子状态" width="130" align="center">
            <template #default="{ row }">
              <dict-tag :options="eval_submission_status" :value="row.status" />
            </template>
          </el-table-column>
        </el-table>
      </template>

      <template v-if="precheck?.noRuleScore?.length">
        <el-table :data="precheck.noRuleScore" border stripe size="small" max-height="200">
          <el-table-column label="册子专业" min-width="200" prop="majorName" />
          <!-- <el-table-column label="提报册ID" width="100" align="center" prop="submissionId" /> -->
          <el-table-column label="快照" width="100" align="center">
            <template #default="{ row }">
              <span v-if="row.hasSnapshot" class="prep-ok">已冻结</span>
              <span v-else class="prep-miss">未冻结</span>
            </template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 清单锁定/归档专属：三张清单未生成 / 未全部锁定（全部培育观察时 0 张属合法，见下） -->
      <template v-if="precheck?.withLists">
        <el-alert
          v-if="precheck.allIncubating"
          type="info"
          :closable="false"
          show-icon
          style="margin: 12px 0 10px"
        >
          本批次审定结论<strong>全部为培育观察</strong>（{{ precheck.verdictCount }} 条，无重点强化/
          转型升级/交叉融合/结构调整），培育观察不进三张清单 —— <strong>无清单属正常状态</strong>，
          可直接推进；后续此类专业的处置留痕走「决策单」。
        </el-alert>
        <el-alert
          v-else-if="!precheck.listCount"
          type="error"
          :closable="false"
          show-icon
          style="margin: 12px 0 10px"
        >
          本批次<strong>尚未生成三张清单</strong> 
        </el-alert>
        <template v-if="precheck.unlockedLists?.length">
          <el-alert type="error" :closable="false" show-icon style="margin: 12px 0 10px">
            {{ precheck.unlockedLists.length }} 张清单尚未<strong>锁定</strong>（共
            {{ precheck.listCount }} 张）
          </el-alert>
          <el-table :data="precheck.unlockedLists" border stripe size="small" max-height="200">
            <el-table-column label="清单类型" min-width="140" align="center">
              <template #default="{ row }">
                <dict-tag :options="eval_list_type" :value="row.listType" />
              </template>
            </el-table-column>
            <el-table-column label="状态" width="140" align="center">
              <template #default="{ row }">
                <dict-tag :options="eval_list_status" :value="row.listStatus" />
              </template>
            </el-table-column>
            <el-table-column label="条目数" width="90" align="center" prop="itemCount" />
            <el-table-column label="版本号" width="120" align="center" prop="listVersion" />
          </el-table>
        </template>
      </template>

      <el-alert
        v-if="precheckFallback"
        :type="precheckFallbackCritical ? 'error' : 'info'"
        :closable="false"
        show-icon
      >
        <template v-if="precheckToStage === 'reviewing'">
          前置校验不可用（接口无权限或网络异常）—— 评审期要求参评册子已全部定格快照，
          这部分<strong>无法确认</strong>。
          请先到「快照与审定 → 快照管理」核对后再推进。
        </template>
        <template v-else-if="precheckToStage === 'verdict'">
          前置校验不可用（接口无权限或网络异常）—— 审定期要求册子先完成冻结快照与规则分计算，
          这部分<strong>无法确认</strong>。请在「快照与审定」页面核对后再推进。
        </template>
        <template v-else-if="precheckToStage === 'list_lock'">
          前置校验不可用（接口无权限或网络异常）—— 清单锁定期要求三张清单已生成且全部锁定，
          这部分<strong>无法确认</strong>。请在「清单管理 → 清单输出」页面核对后再推进。
        </template>
        <template v-else>前置校验不可用（接口无权限或网络异常），已跳过校验直接放行。</template>
      </el-alert>

      <template #footer>
        <el-button @click="precheckVisible = false">{{ precheckCancelText }}</el-button>
        <el-button
          v-if="precheckToStage === 'filling' && !precheckFallback"
          v-hasPermi="['sztb:batchMajor:add']"
          type="primary"
          plain
          @click="gotoScopeFromPrecheck"
        >
          去圈定参评专业范围
        </el-button>
        <!-- 评审期 / 审定期前置未完成 → 直达补录页面（入口由 roleMenu「快照与审定」分组提供，这里同源同径）
             ★ 2026-10-08 路径订正：真机 /getRouters 实测快照链路的父菜单是 `/snapshotList`
               （「快照与规则分」）⇒ `/snapshotList/snapshot`、`/snapshotList/verdict`。
               ⚠ 原来的 `/review/snapshot/*` 是臆造路径（`/review` 下只有 reviewProgress），点了必 404。
             「去冻结快照」评审期也要给：那一档的快照缺失同样是阻断项，且后端会硬拦。
             「去计算规则分」仍只在审定档出现（评审期不查规则分，第二个 v-if 自然为假）。 -->
        <template v-if="!precheckFallback">
          <el-button
            v-if="snapshotPrepRelevant && precheck?.noSnapshot?.length"
            type="primary"
            plain
            @click="gotoPrepPage('/snapshotList/snapshot')"
          >
            去冻结快照
          </el-button>
          <el-button
            v-if="precheck?.noRuleScore?.length"
            type="primary"
            plain
            @click="gotoPrepPage('/snapshotList/verdict')"
          >
            去计算规则分
          </el-button>
        </template>
        <!-- 清单锁定期前置未完成 → 直达清单输出页（入口由 roleMenu「清单管理」分组提供，这里同源同径）
             ★ 2026-10-08 路径订正：实测「清单输出」= `/output/lists/manage`（父菜单 path 由
               `review/output` 改为 `output`）；原 `/review/output/lists` 已不存在，点了必 404。 -->
        <el-button
          v-if="precheckToStage === 'list_lock' && !precheckFallback"
          type="primary"
          plain
          @click="gotoPrepPage('/output/lists/manage')"
        >
          去生成 / 锁定清单
        </el-button>
        <el-button
          :type="precheckBlocked ? 'danger' : 'primary'"
          :plain="precheckBlocked"
          :loading="staging"
          @click="doStageChange"
        >
          {{ precheckBlocked ? '仍要推进（跳过校验）' : '继续推进' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 阶段迁移留痕 -->
    <el-dialog v-model="logVisible" title="阶段迁移留痕" width="860px" append-to-body>
      <el-table v-loading="logLoading" :data="logRows" border stripe max-height="420">
        <el-table-column label="序号" type="index" :index="seqIndex(logQuery)" align="center" width="70" />
        <el-table-column label="原阶段" width="120" align="center">
          <template #default="{ row }">
            <dict-tag v-if="row.fromStage" :options="eval_batch_stage" :value="row.fromStage" />
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="新阶段" width="120" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_batch_stage" :value="row.toStage" />
          </template>
        </el-table-column>
        <el-table-column label="方向" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.forwardFlag === '1' ? 'success' : 'danger'" effect="plain">
              {{ row.forwardFlag === '1' ? '顺向' : '逆向' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="二级审批人" width="110" align="center">
          <template #default="{ row }">{{ userLabel(row.secondApproveBy) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="90" align="center">
          <template #default="{ row }">{{ userLabel(row.operatorUserId) }}</template>
        </el-table-column>
        <el-table-column label="操作时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.operateTime) }}</template>
        </el-table-column>
        <el-table-column label="理由" min-width="200" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.reason || '—' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无迁移记录" />
        </template>
      </el-table>
      <pagination
        v-show="logTotal > 0"
        v-model:page="logQuery.pageNum"
        v-model:limit="logQuery.pageSize"
        :total="logTotal"
        @pagination="loadStageLog"
      />
    </el-dialog>

    <!-- 分配评审专家（推进到评审期后唤起，或行内「分配专家」进入） -->
    <expert-assign-dialog
      v-model:visible="assignVisible"
      :batch-id="assignTarget?.batchId"
      :batch-name="assignTarget?.batchName || assignTarget?.batchCode"
      :expert-quota="assignTarget?.expertQuota"
      @assigned="load"
    />

    <!-- 选择参评专业范围（筹备期专属；也可从「推进到填报期」的拦截弹窗直达） -->
    <batch-scope-dialog
      v-model:visible="scopeVisible"
      :batch-id="scopeTarget?.batchId"
      :batch-name="scopeTarget?.batchName || scopeTarget?.batchCode"
      :stage="scopeTarget?.stage"
      @saved="onScopeSaved"
    />
  </div>
</template>

<script setup name="Batch">
import { computed, getCurrentInstance, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Calendar, Document } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import StateStepper from '@/components/Mju/StateStepper.vue'
import ExpertAssignDialog from '@/components/Mju/ExpertAssignDialog.vue'
import BatchScopeDialog from '@/components/Mju/BatchScopeDialog.vue'
import { useSztbDict } from '@/utils/sztbDict'
import {
  BATCH_STAGES,
  canAdvanceStage,
  formatDate,
  formatDateTime,
  stageIndex
} from '@/utils/mju'
import {
  listBatch,
  getBatch,
  addBatch,
  updateBatch,
  changeBatchStage,
  applyReverseStage,
  listStageApplyTodo,
  auditStageApply,
  listBatchStageLog
} from '@/api/sztb/batch/batch'
import { listBatchMajor } from '@/api/sztb/batch/batchMajor'
import { listSubmission } from '@/api/sztb/fill/submission'
import { listRuleScore } from '@/api/sztb/snapshot/verdict'
import { listOutThreeList } from '@/api/sztb/output/outThreeList'
import { listVerdict } from '@/api/sztb/snapshot/verdict'
import { listCollege } from '@/api/sztb/org/college'
import { listMajor } from '@/api/sztb/org/major'
import { loadUserOptions as fetchUserOptions } from '@/utils/optionSources'
import { isReadOnlyRole, resolveMenuRole } from '@/utils/roleMenu'
import { checkPermi } from '@/utils/permission'
import useYearStore from '@/store/modules/year'
import useUserStore from '@/store/modules/user'

const router = useRouter()
const yearStore = useYearStore()
const userStore = useUserStore()
const { proxy } = getCurrentInstance()

/**
 * 是否只读（监督）角色 —— 目前只有校领导。
 *
 * ★ 2026-10-08：本页写操作的**第一道闸门是权限串**（`v-hasPermi`，与后端
 *   `EvalBatchController#@PreAuthorize` 一一对应），本计算属性是**第二道（角色）**：
 *   需求原文是「校领导只能查看驾驶舱 / 审定结果 / 清单，监督 SLA」——是**角色级**约束，
 *   不能只依赖权限表（万一某次授权把 `sztb:batch:edit` 也给了 100 校领导，
 *   权限串判据就会失效）。两道一起用：即使权限表被改坏，按钮也不会冒出来。
 *   详见 `utils/roleMenu.js#isReadOnlyRole`。
 */
const isReadOnly = computed(() => isReadOnlyRole(userStore.roles))
/** 校领导（监督视角）：只读，但持有「二级审批」权限，审批待办对他开放 */
const isLeader = computed(() => resolveMenuRole(userStore.roles || []) === 'leader')

const dicts = useSztbDict(
  'eval_batch_type',
  'eval_batch_stage',
  'eval_submission_status',
  // 前置校验弹窗里展示「未锁定的清单」要用到（清单锁定期）
  'eval_list_type',
  'eval_list_status'
)
const eval_batch_type = dicts.eval_batch_type
const eval_batch_stage = dicts.eval_batch_stage
const eval_submission_status = dicts.eval_submission_status
const eval_list_type = dicts.eval_list_type
const eval_list_status = dicts.eval_list_status

/* 二级审批人下拉：原为裸用户ID 数字上下选，现改下拉（数据源 user-role/bindings） */
const userOptions = ref([])
const userOptionsLoading = ref(false)
fetchUserOptions().then(list => {
  userOptions.value = list
}).finally(() => { userOptionsLoading.value = false })

/**
 * 二级审批人候选：**只留教务处 / 校领导**，并剔除申请人（当前登录用户）本人。
 *
 * ★ 2026-10-31（甲方反馈）：下拉原来把系统内所有人都列出来（专业负责人、评审专家、
 *   学院管理员…），可「二级审批」是管理处室的复核动作 —— 业务上有权审的只有教务处与
 *   校领导。列出无权限的人不会立刻报错，但会让提交人以为选谁都能过，选完才发现对方
 *   待办里根本没有这一条（`listStageApplyTodo` 只按 approve_user_id 收窄）。
 *   实测 `sys_role`：校领导 = `school_leader`、教务处 = `academic`，其余一律不进候选。
 *
 * ★ 2026-10-11：二级审批 = 换人复核，不能由提交申请的同一个账号再点通过。
 *   后端待办虽只按 `approve_user_id == 登录用户` 收窄（见 api/sztb/batch/batch.js），
 *   但 `applyReverseStage` 的服务端校验只有「存在 / 未软删 / 未停用」，**不拦指定自己**
 *   —— 不在这里堵，单账号就能「自己提交 → 自己审批」，二级审批退化成一审。
 *
 * ⚠ 过滤动作**只在本页做**，不动 `utils/optionSources#loadUserOptions`：
 *   那是 `loadOnce` 缓存的通用人员名单，`utils/bizObjectLabel` 还要靠它把 userId
 *   翻成姓名（含当前用户自己的 ID），在通用层剔除会连带把留痕里的姓名显示搞丢。
 *
 * ⚠ 已知限制：`loadUserOptions` 按 `userId` 去重、只保留**首个**角色绑定，所以「兼岗」
 *   账号（比如某人同时是学院管理员 + 教务处）若首个绑定不是这两个角色就会被漏掉。
 *   当前库里每个账号都只挂一个角色（已核），无需处理；将来出现兼岗要改的是
 *   `optionSources.loadUserOptions`（把 roles 聚成数组），不是在这里加判断。
 */
const APPROVER_ROLE_IDS = ['leader', 'academic']

const approverOptions = computed(() =>
  userOptions.value
    .filter((o) => APPROVER_ROLE_IDS.includes(resolveMenuRole([o.roleKey])))
    .filter((o) => String(o.value) !== String(userStore.id))
)

/** 角色标签配色：与 admin/users 的 roleTagType 同口径（leader=primary 蓝、academic=success 绿） */
function roleTagType(roleKey) {
  const map = { leader: 'primary', academic: 'success' }
  return map[resolveMenuRole([roleKey])] || 'info'
}

/** 名单已加载、但按角色收窄 + 排除本人后一个候选都不剩 */
const approverEmpty = computed(
  () => !userOptionsLoading.value && userOptions.value.length > 0 && approverOptions.value.length === 0
)

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  batchCode: '',
  batchName: '',
  batchType: '',
  stage: '',
  pageNum: 1,
  pageSize: 10
})

/** 学年下拉：直接用学年 store（后端 /sztb/batch/schoolYear/option 全量下发），
 *  本页不再自己拉 listSchoolYear；新建批次时也用于 yearId → 学年名 */
const yearOptions = computed(() => yearStore.options)

/** 学年下拉项文案：学年名（如「2026-2027 学年」）+ 当前标记 */
function yearOptionLabel(y) {
  return `${y.yearName || y.yearCode}${y.isCurrent ? '（当前）' : ''}`
}

/** 批次列表（A 线 TableDataInfo 平铺信封：取 res.rows / res.total）
 *
 * ★ 学年过滤不用手写：listBatch 标了 yearScope，请求拦截器自动带上顶部切换器选中的学年。
 *   要放开成本页全部学年，可在 query 上传 `yearId: null`。 */
async function load() {
  loading.value = true
  try {
    const res = await listBatch(query)
    rows.value = res.rows || []
    total.value = res.total || 0
    degraded.value = false
  } catch (e) {
    rows.value = []
    total.value = 0
    degraded.value = true
  } finally {
    loading.value = false
  }
}

function handleQuery() {
  query.pageNum = 1
  load()
}

function resetQuery() {
  query.batchCode = ''
  query.batchName = ''
  query.batchType = ''
  query.stage = ''
  handleQuery()
}

/* ---------- 新建 / 修改 ---------- */

const formVisible = ref(false)
const formTitle = ref('新建批次')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref()
/** 批次号失焦预检的提示（仅新建态使用）：已存在时提前告知「保存会转为修改」 */
const codeHint = ref('')
const defaultForm = () => ({
  batchId: null,
  batchCode: '',
  batchName: '',
  yearId: null,
  batchType: 'annual',
  fillDeadline: '',
  snapshotDate: '',
  expertQuota: 3,
  remark: ''
})
const form = reactive(defaultForm())

const formRules = {
  batchCode: [{ required: true, message: '请输入批次号', trigger: 'blur' }],
  batchName: [{ required: true, message: '请输入批次名称', trigger: 'blur' }],
  yearId: [{ required: true, message: '请选择学年', trigger: 'change' }],
  batchType: [{ required: true, message: '请选择批次类型', trigger: 'change' }]
}

function openCreate() {
  Object.assign(form, defaultForm())
  isEdit.value = false
  formTitle.value = '新建批次'
  codeHint.value = ''
  // 默认选中当前学年（= 顶部切换器选中的学年）
  if (yearStore.yearId) form.yearId = yearStore.yearId
  formVisible.value = true
  yearStore.ensureLoaded()
}

async function openEdit(row) {
  Object.assign(form, defaultForm())
  isEdit.value = true
  formTitle.value = '修改批次'
  try {
    const res = await getBatch(row.batchId)
    Object.assign(form, res.data || row)
  } catch (e) {
    Object.assign(form, row)
  }
  formVisible.value = true
}

async function submitForm() {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateBatch(form)
      proxy.$modal.msgSuccess('修改成功')
    } else {
      // 批次号已存在时不要再甩一个报错页把人踢回空白表单（2026-11 测试问题清单第 4 条）：
      // 先预检一次，命中就问「是否直接修改该批次」，确认后原地切编辑态，已填内容不丢。
      const exists = await findBatchByCode(form.batchCode)
      if (exists) {
        await switchToExistingBatch(exists)
        return
      }
      await addBatch(form)
      proxy.$modal.msgSuccess('批次已创建（筹备阶段）')
    }
    formVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

/**
 * 按批次号精确查已存在的批次（新增前预检）
 *
 * 用列表接口按 batchCode 查后**再做一次精确比对**：list 的 batchCode 是模糊匹配，
 * 不比对的话「B-2026」会把「B-2026-2027」误判成已存在。
 */
async function findBatchByCode(code) {
  const target = String(code || '').trim()
  if (!target) return null
  // ⚠️ 必须显式传 yearId: null（= 全部学年，拦截器不注入当前学年）。
  // 后端 countByCode 是**全局唯一**（EvalBatchServiceImpl:208「uk_batch_code，唯一键不区分任何标志」），
  // 而 listBatch 声明了 yearScope:true，默认会按顶部切换器过滤 —— 跨学年同名批次（如切换器在
  // 2026-2027 时新建 2025-2026 学年已存在的 B-2025-2026）会预检漏判，提交仍被后端打回
  // 「批次号已存在」（2026-11-17 E2E 实测复现）。
  const res = await listBatch({ batchCode: target, pageNum: 1, pageSize: 50, yearId: null }).catch(() => null)
  // listBatch 走 A 线 TableDataInfo 平铺信封（数据在 `res.rows`），不是 B 线的 `res.data.rows`。
  // 之前只取 `res.data.rows` → 预检永远为空 → 提交仍走 addBatch → 又甩回「批次号已存在」报错页
  // （2026-11-17 实测复现）。这里两种信封都兜一层，接口换风格也不会静默失效。
  const rows = res?.rows || res?.data?.rows || []
  return rows.find((r) => String(r.batchCode || '').trim() === target) || null
}

/** 批次号已存在 → 询问是否改为修改该批次；确认后载入原批次并切编辑态 */
async function switchToExistingBatch(exists) {
  const label = exists.batchName ? `「${exists.batchCode}」${exists.batchName}` : `「${exists.batchCode}」`
  try {
    await proxy.$modal.confirm(
      `批次号 ${label} 已存在，不能重复新建。\n是否改为直接修改这个批次？确认后将载入原批次内容。`
    )
  } catch (e) {
    // 用户选择留在新建表单自己改批次号
    return
  }
  const detail = await getBatch(exists.batchId).catch(() => null)
  Object.assign(form, detail?.data || exists)
  isEdit.value = true
  formTitle.value = '修改批次'
  codeHint.value = ''
  proxy.$modal.msgSuccess('已切换为修改该批次，改完点「确定」保存')
}

/** 批次号失焦预检：先提示，避免填完一大张表才被拦 */
async function checkBatchCode() {
  if (isEdit.value) return
  const target = String(form.batchCode || '').trim()
  if (!target) {
    codeHint.value = ''
    return
  }
  const exists = await findBatchByCode(target)
  codeHint.value = exists
    ? `该批次号已存在（${exists.batchName || exists.batchCode}），点「确定」将转为修改这个批次`
    : ''
}

/* ---------- 阶段迁移 ---------- */

const stageVisible = ref(false)
const staging = ref(false)
const stageTarget = ref(null)
const stageForm = reactive({ toStage: '', secondApproveBy: undefined, reason: '' })

/* 阶段推进前置校验（方案 B：不改后端，前端先拦一道）
   · 填报期 filling  → 必须先圈定「参评专业范围」，否则没人可填、后续也无从建册
   · 评审期 reviewing → 参评专业必须有提报册，且册子已**全部定格快照**
     ★ 这一档不是「建议性」拦截：后端 changeStage 在 snapshot → reviewing 这一步有
       **硬守卫**（EvalBatchServiceImpl#changeStage 的「快照守卫」段），拦下时会点名
       未定格的专业并拒绝迁移。前端口径必须与它逐字对齐，否则会出现
       「弹窗说可以推进 → 点确认后后端报错」的割裂体验。
       （册子「未锁定」在这里只是告警不阻断，与后端一致：后端只查 snapshot_id）
   · 审定期 verdict（第五阶段）→ 册子必须已**冻结快照**且已**计算规则分**
     （verdict 阶段的输入就是快照：先冻结→算规则分→生成审定；缺任一步，
      推进过去也只会得到一页空数据，batchId=6 就是这么空着的）
   · 清单锁定 list_lock（第六阶段）与归档 archived（第七阶段）→ 三张清单必须**已生成**且**已全部锁定**，
     例外：审定结论**全部为培育观察**时 0 张清单合法、放行（培育观察不进任何清单，
     后端清单守卫 EvalBatchServiceImpl#validateListGate 同口径）。
     （阶段名的动作就是「锁定清单」；2026-10-10 起后端 changeStage 在这两道门口有**硬守卫**，
      前端口径必须与它逐字对齐。此前后端进 list_lock 只写一个 locked_at 时间戳、零业务校验，
      「阶段显示已到清单锁定」≠「清单真锁了」——实测 batchId=6 就是这样：stage=list_lock、
      locked_at 有值，但三张清单 0 条。） */
const precheckVisible = ref(false)
const precheckChecking = ref(false)
const precheckFallback = ref(false)
/** 本次校验针对的目标阶段（弹窗文案据此分支，即使没拿到数据也要准确） */
const precheckToStage = ref('')
/** { toStage, withSubmissions, withSnapshot, withRuleScore, withLists, totalRows, scopeCount,
 *    subCount, snapshotCount, ruleCount, listCount, lockedListCount,
 *    missing: [...], notReady: [...], noSnapshot: [...], noRuleScore: [...],
 *    lists: [...], unlockedLists: [...] } | null */
const precheck = ref(null)
/** 并发保护：快速来回切换目标阶段时，只认最后一次请求的结果 */
let precheckSeq = 0
/** 册子「已就绪」状态：locked 是 B 线取数的前提，snapshot 为冻结后的终态 */
const READY_SUB_STATUS = ['locked', 'snapshot']
/** 清单「已锁定」状态（dict: eval_list_status）——只有这一种算锁定完成 */
const LOCKED_LIST_STATUS = 'locked'

/**
 * B 线信封（R<PageResult<T>>）取行 —— `res.data.rows`。
 * ★ 与 A 线的 `res.rows` 不同：本文件里 `listBatchMajor` / `listSubmission` 走 A 线，
 *   `listRuleScore` / `listOutThreeList` 走 B 线，同一函数里两种信封混用，别抄错。
 * ★ 冻结快照**不走接口**：判据直接取 `SubmissionVo.snapshotId`（见 loadPrecheck 的说明），
 *   所以本文件已不再 import `listSnapshot`。
 * ★ 这两个接口都走 `startPage()`：**pageNum/pageSize 缺一即不分页、返全部行且不报错**，
 *   所以这里显式传参，避免"看起来是对的"却在数据量大时只拿到一页。
 */
const bRows = (res) => (res && res.data && Array.isArray(res.data.rows) ? res.data.rows : [])

/* ---------- 分配评审专家 ---------- */
const assignVisible = ref(false)
const assignTarget = ref(null)

/* ---------- 参评专业范围（筹备期专属入口） ----------
   ★ 范围只能在筹备期调整（后端校验），所以按钮只在 prepare 阶段出现；
     行内入口与「推进到填报期被拦」时的直达入口共用同一个弹窗。 */
const scopeVisible = ref(false)
const scopeTarget = ref(null)

function openScope(row) {
  scopeTarget.value = row
  scopeVisible.value = true
}

/** 范围变更后：刷新批次列表；阶段对话框正开着且在看前置校验时，顺带重跑结论 */
function onScopeSaved() {
  load()
  if (stageVisible.value && needPrecheck.value) refreshPrecheck()
}

/** 「推进到填报期」被拦时的直达入口：关掉拦截弹窗，就当前批次打开范围弹窗 */
function gotoScopeFromPrecheck() {
  precheckVisible.value = false
  scopeTarget.value = stageTarget.value
  scopeVisible.value = true
}

/** 「审定期前置未完成」被拦时的直达入口：关掉拦截弹窗并跳到对应补录页面 */
function gotoPrepPage(path) {
  precheckVisible.value = false
  router.push(path)
}

/** 目标阶段候选：排除当前阶段（顺向逐级、逆向需审批，方向由后端判定） */
const stageOptions = computed(() =>
  eval_batch_stage.value.filter((d) => d.value !== stageTarget.value?.stage)
)

/** 是否逆向：目标阶段序位 < 当前阶段序位 */
const isBackward = computed(() => {
  if (!stageTarget.value || !stageForm.toStage) return false
  return stageIndex(stageForm.toStage) < stageIndex(stageTarget.value.stage)
})

/* ---------- 阶段推进前置校验 ---------- */

/** 顺向推进到「填报期」：必须先有参评专业范围 */
const isPushToFilling = computed(() => !isBackward.value && stageForm.toStage === 'filling')

/** 顺向推进到「评审期」：评审对象是册子，没册子挂不上分配单 */
const isPushToReviewing = computed(
  () => !isBackward.value && stageForm.toStage === 'reviewing'
)

/** 顺向推进到「审定期」（第五阶段）：输入是快照，必须先冻结快照并算规则分 */
const isPushToVerdict = computed(() => !isBackward.value && stageForm.toStage === 'verdict')

/** 顺向推进到「清单锁定」（第六阶段）：动作就是锁定清单，必须先生成且已全部锁定 */
const isPushToListLock = computed(() => !isBackward.value && stageForm.toStage === 'list_lock')

/** 需要跑前置校验的目标阶段（逆向回退不校验） */
const needPrecheck = computed(
  () =>
    isPushToFilling.value ||
    isPushToReviewing.value ||
    isPushToVerdict.value ||
    isPushToListLock.value
)

/**
 * 目标阶段中文名（文案统一从这里取，免得各分支各写一遍）
 * ★ 文案以字典 eval_batch_stage 的 dict_label 为准（2026-10-03 对齐）：
 *   审定（不是「审定期」）、清单锁定（不是「清单锁定期」）。
 */
const TARGET_STAGE_LABEL = {
  filling: '填报期',
  reviewing: '评审期',
  verdict: '审定',
  list_lock: '清单锁定'
}
const precheckTargetLabel = computed(
  () => TARGET_STAGE_LABEL[precheckToStage.value] || '目标阶段'
)

/** 阻断级问题：
 *   · 没有参评专业范围（任一阶段都阻断）
 *   · 有参评专业没建册（评审期 / 审定期，没册子就没有评审对象）
 *   · 册子没冻结快照（评审期 / 审定）：
 *     评审期这一档对应后端硬守卫，前端必须同等阻断，否则点了确认照样被后端拒；
 *     审定这一档是「生成审定的输入」，缺了推过去只有空数据。
 *   · 审定期专属：没算规则分
 *   · 清单锁定期专属：三张清单一张都没生成，或还有清单没锁定 */
const precheckBlocked = computed(() => {
  const p = precheck.value
  if (!p) return false
  return (
    p.scopeCount === 0 ||
    p.missing.length > 0 ||
    (p.noSnapshot?.length || 0) > 0 ||
    (p.noRuleScore?.length || 0) > 0 ||
    (p.withLists && p.listCount === 0 && !p.allIncubating) ||
    (p.unlockedLists?.length || 0) > 0
  )
})

/** 警告级：有册子但尚未锁定（不阻断，只提示） */
const precheckWarnCount = computed(() => precheck.value?.notReady?.length || 0)

const precheckTitle = computed(() => {
  if (precheckToStage.value === 'filling') return '推进到填报期前，请先圈定参评专业范围'
  // 评审期：后端在 snapshot → reviewing 有硬守卫，标题必须点到「定格快照」，
  // 否则会出现「提示说册子齐备 → 点确认被后端拦」的错位（2026-10-05 订正）
  if (precheckToStage.value === 'reviewing')
    return '推进到评审期前，请先确认提报册已齐备并全部定格快照'
  if (precheckToStage.value === 'verdict')
    return '推进到审定期前，请先完成冻结快照与规则分计算'
  if (precheckToStage.value === 'list_lock')
    return '推进到清单锁定期前，请先完成三张清单的生成与锁定'
  return '请先确认本批次的前置条件是否满足'
})

/** 关闭按钮文案：填报期场景已另有「去圈定参评专业范围」动作按钮，这里只做关闭 */
const precheckCancelText = computed(() =>
  precheckToStage.value === 'filling' ? '关闭' : '取消，先去补前置'
)

/**
 * 「冻结快照」是否为当前目标阶段的前置项 —— 决定弹窗里给不给「去冻结快照」直达入口。
 * 评审期（后端硬守卫）与审定（生成审定的输入）都要快照；填报期 / 清单锁定不涉及。
 */
const snapshotPrepRelevant = computed(
  () => precheckToStage.value === 'reviewing' || precheckToStage.value === 'verdict'
)

/**
 * 「校验接口不可用」时是否必须显式告警（而非静默放行）。
 *
 * 评审期 / 审定期 / 清单锁定期：前置数据（快照 / 快照·规则分 / 三张清单）**本身就是阶段
 * 的完成标志**，且后端在这三跳上都有硬守卫——查不到就无法判断阶段是否真的做完了，
 * 静默放行等于让用户点了「确定迁移」再吃一个后端错误。
 * 填报期则只是「建议性」拦截（后端无对应守卫），接口挂了放行即可。
 *
 * ★ reviewing 是 2026-10-05 从「建议性」升格进来的：补上评审期快照档后，
 *   它同样依赖接口数据才能下结论，不能静默放行。
 */
const precheckFallbackCritical = computed(() =>
  ['reviewing', 'verdict', 'list_lock'].includes(precheckToStage.value)
)

/** 阶段对话框里的即时结论（一行标题） */
const precheckInlineTitle = computed(() => {
  const target = precheckTargetLabel.value
  if (precheckBlocked.value) {
    // ★ 参评范围为空是**任一阶段**的头号阻断，必须先于阶段分支判定：否则会落到某个
    //   阶段分支里，报出「缺快照 0 份」这类自相矛盾的结论（范围为空时册子列表本就是空的，
    //   各阶段专属计数必然全为 0）。filling 档的正常结论也正是这一句。
    if (!precheck.value?.scopeCount) {
      return `本批次还没有参评专业，不能推进到${target}`
    }
    // 评审期 / 审定：两档的阻断源是同一组集合（缺提报册 / 未定格快照 / 未算规则分），
    // 只是填充范围不同——评审期不查规则分，missRule 恒 0，自然不出现在标题里。
    // 按「缺什么报什么」拼，避免出现「缺册子 1 份、缺快照 0 份」这种一半是噪声的标题。
    if (precheckToStage.value === 'reviewing' || precheckToStage.value === 'verdict') {
      const missSub = precheck.value?.missing?.length || 0
      const missSnap = precheck.value?.noSnapshot?.length || 0
      const missRule = precheck.value?.noRuleScore?.length || 0
      const parts = []
      if (missSub) parts.push(`缺提报册 ${missSub} 份`)
      if (missSnap) parts.push(`未定格快照 ${missSnap} 份`)
      if (missRule) parts.push(`未算规则分 ${missRule} 份`)
      return `${parts.join('、')}，不能推进到${target}`
    }
    if (precheckToStage.value === 'list_lock' || precheckToStage.value === 'archived') {
      const p = precheck.value
      // 全部培育观察 → 0 张清单不算阻断（合法放行），不因它出阻断标题
      if (!p?.listCount && !p?.allIncubating) {
        return `本批次尚未生成三张清单，不能推进到${target}`
      }
      return `还有 ${p.unlockedLists?.length || 0} 张清单未锁定（共 ${p.listCount} 张），不能推进到${target}`
    }
    // 兜底：理论上不可达（filling 的阻断已被上面的范围判定接住，其余阶段都有专属分支），
    // 留一句通用结论，避免将来新增目标阶段时漏写分支而显示空白标题。
    return `本批次前置条件未满足，暂不建议推进到${target}`
  }
  if (precheckWarnCount.value) {
    return `前置条件基本满足，但有 ${precheckWarnCount.value} 份册子尚未完成学院初审锁定`
  }
  const sub = precheck.value?.withSubmissions
    ? `，提报册 ${precheck.value?.subCount || 0} 份`
    : ''
  const lists = precheck.value?.withLists
    ? precheck.value?.allIncubating
      ? '，审定结论全部为培育观察（无三张清单，属正常）'
      : `，三张清单 ${precheck.value?.listCount || 0} 张已全部锁定`
    : ''
  return `前置条件已满足：参评专业 ${precheck.value?.scopeCount || 0} 个${sub}${lists}`
})

/**
 * 范围为空时的成因提示：一行都没维护 vs 维护了但没勾「参评」
 *
 * ★ 只解释「参评专业范围为空」这一个成因 —— 调用点（阶段对话框内联结论的 description）
 *   在任何阻断下都会渲染，所以范围非空时必须返回空串，否则会把
 *   「没有任何一行标记为参评」这种**不实结论**贴到「快照未冻结 / 清单未锁定」
 *   这类完全无关的阻断上。实测踩过：清单锁定期弹窗汇总写着「参评专业 1 个」，
 *   描述位却写着「没有任何一行标记为参评」，自相矛盾。
 */
const scopeEmptyHint = computed(() => {
  const p = precheck.value
  if (p && p.scopeCount > 0) return ''
  const target = precheckTargetLabel.value
  if (p && p.totalRows === 0) {
    return `请先在本批次维护参评专业范围。`
  }
  if (p && p.totalRows > 0) {
    return `请在参评专业范围里勾选本批次实际参评的专业后再推进。`
  }
  return `本批次尚无参评专业，请先维护本批次的参评专业范围。`
})


async function loadPrecheck(batchId, toStage) {
  const withSubmissions = toStage === 'reviewing' || toStage === 'verdict'
  /** 冻结快照：评审期（后端在 snapshot → reviewing 有硬守卫）与审定（生成审定的输入）都要 */
  const withSnapshot = toStage === 'reviewing' || toStage === 'verdict'
  /** 规则分：仅审定要（评审期不要求，后端也不拦） */
  const withRuleScore = toStage === 'verdict'
  /** 清单锁定/归档都要查「三张清单」是否已生成、是否已全部锁定
      （2026-10-10 起后端 changeStage 在这两道门口有硬守卫 validateListGate，前端口径必须一致；
       推进到 archived 原先不查清单，属于「前端放行 → 后端硬拦」的口径错位，本次补齐） */
  const withLists = toStage === 'list_lock' || toStage === 'archived'

  // ★ 必须显式传 `yearId: null`：`listBatchMajor` 声明了 `yearScope: true`，
  //   不传会被拦截器注入顶部学年切换器的学年。批次属于某个学年（如 2025-2026，year_id=3002），
  //   而顶部切换器常停在另一个学年（如 2026-2027，year_id=1）→ 后端 `batch_id=? AND year_id=?`
  //   查出 0 行 → 明明已维护参评专业却报「本批次还没有参评专业」，把好数据拦在填报期门口。
  //   批次内子表查询只按 batchId 收窄才对（同 BatchScopeDialog / my-major 的口径）。
  const scopeRes = await listBatchMajor({
    batchId,
    yearId: null,
    pageNum: 1,
    pageSize: 999
  })
  const allRows = scopeRes.rows || []
  const scopeRows = allRows.filter((r) => r.inScopeFlag === '1')
  /** 参评专业 id 集合：快照档按它收窄范围，与后端守卫 SQL 的 `in_scope_flag='1'` 对齐 */
  const scopeMajorIds = new Set(scopeRows.map((m) => m.majorId))

  const result = {
    toStage,
    withSubmissions,
    withSnapshot,
    withRuleScore,
    withLists,
    totalRows: allRows.length,
    scopeCount: scopeRows.length,
    subCount: 0,
    missing: [],
    notReady: [],
    noSnapshot: [],
    noRuleScore: [],
    snapshotCount: 0,
    ruleCount: 0,
    listCount: 0,
    lockedListCount: 0,
    lists: [],
    unlockedLists: [],
    /** 审定完成结论数 / 其中可归类（非培育观察）数 / 是否全部培育观察（0 张清单的合法放行依据） */
    verdictCount: 0,
    classifiableCount: 0,
    allIncubating: false
  }

  // ---- 清单锁定期专属：三张清单 ----
  // ★ 必须放在 `withSubmissions` 早返回**之前**：本场景 withSubmissions = false，
  //   否则会被那句 `return result` 直接跳过，清单数据根本不会查。
  // ★ 显式传 `yearId: null`：`listOutThreeList` 标了 yearScope，会注入顶部学年；
  //   而 batchId 才是本查询的真实主键（学年对它冗余）——不关掉会被学年切换器整批滤掉
  //   → 清单明明已生成却报「尚未生成」。这是本仓「批次内子表查询」的通例。
  if (withLists) {
    // 审定结论统计：区分「0 张清单」的两种成因 ——
    //   ① 有可归类结论但没生成（漏操作，阻断）；② 全部培育观察（合法，放行）。
    //   与后端清单守卫 validateListGate 的放行分支同口径（2026-10-10）。
    //   ★ 接口失败（如权限 403）降级为「拿不到结论」：allIncubating=false 走保守阻断，
    //     不让本次统计把整个 precheck 打挂（与 majorName 取档案的降级策略一致）。
    const verdictRes = await listVerdict({ batchId, pageNum: 1, pageSize: 999, yearId: null }).catch(() => null)
    const verdicts = verdictRes?.rows || (verdictRes?.data && verdictRes.data.rows) || []
    result.verdictCount = verdicts.length
    result.classifiableCount = verdicts.filter(
      (v) => v.finalCategory && v.finalCategory !== 'incubating'
    ).length
    result.allIncubating = verdicts.length > 0 && result.classifiableCount === 0

    const listRes = await listOutThreeList({
      batchId,
      pageNum: 1,
      pageSize: 999,
      yearId: null
    })
    const lists = bRows(listRes)
    result.lists = [...lists].sort((a, b) =>
      String(a.listType).localeCompare(String(b.listType))
    )
    result.listCount = lists.length
    result.lockedListCount = lists.filter((l) => l.listStatus === LOCKED_LIST_STATUS).length
    result.unlockedLists = result.lists.filter((l) => l.listStatus !== LOCKED_LIST_STATUS)
  }

  if (!withSubmissions) return result

  const subRes = await listSubmission({ batchId, pageNum: 1, pageSize: 999 })
  const subs = subRes.rows || []
  const subMajorIds = new Set(subs.map((s) => s.majorId))

  const missing = scopeRows
    .filter((m) => !subMajorIds.has(m.majorId))
    .map((m) => ({
      majorId: m.majorId,
      collegeId: m.collegeId,
      majorName: '',
      collegeName: ''
    }))

  const notReady = subs
    .filter((s) => !READY_SUB_STATUS.includes(s.status))
    .map((s) => ({
      submissionId: s.submissionId,
      majorId: s.majorId,
      majorName: s.majorName || `专业 #${s.majorId}`,
      status: s.status
    }))

  if (missing.length) {
    const [majorMap, collegeMap] = await Promise.all([
      listMajor({ pageNum: 1, pageSize: 999 })
        .then((r) => new Map((r.rows || []).map((m) => [m.majorId, m])))
        .catch(() => new Map()),
      listCollege({ pageNum: 1, pageSize: 999 })
        .then((r) => new Map((r.rows || []).map((c) => [c.collegeId, c.collegeName])))
        .catch(() => new Map())
    ])
    missing.forEach((m) => {
      const major = majorMap.get(m.majorId)
      const collegeId = major?.collegeId ?? m.collegeId
      m.majorName = major?.majorName || `专业 #${m.majorId}`
      m.collegeId = collegeId
      m.collegeName = collegeMap.get(collegeId) || ''
    })
  }

  result.subCount = subs.length
  result.missing = missing
  result.notReady = notReady

  if (!withSnapshot) return result

  // ---- 评审期 / 审定：冻结快照 ----
  // ★ 判据与后端**快照守卫逐字对齐**：`eval_submission.snapshot_id` 为空即「未定格」
  //   （EvalBatchMapper.xml#selectUnfrozenMajorNames 写的就是 `and s.snapshot_id is null`）。
  //   不再查 `eval_snapshot` 表的原因：后端拦的就是这一列，查表会在「有快照记录但没回填
  //   snapshot_id」时两端结论相反 —— 前端放行、后端硬拦（用户白点一次确认），或者前端
  //   误报、后端根本不拦（用户白跑一趟）。直接读 `SubmissionVo.snapshotId` 还省一次请求。
  // ★ 范围收窄到**参评专业**：后端 SQL 是 `join eval_batch_major ... and bm.in_scope_flag='1'`，
  //   不在参评范围内的册子后端根本不看。实测反例 batchId=2：它没有任何参评范围行、却有一份
  //   rejected 册子（snapshot_id 为空），按「全批次册子」判会误报「1 份尚未冻结快照」，
  //   而后端推进时并不会拦 —— 前端报的与后端拦的不是同一件事，这正是本次要修的口径错位。
  // ★ 已知边界：后端 SQL 还 join 了 org_major（专业档案不存在则不进集合），前端拿不到该表，
  //   这类脏数据上会「前端提示、后端放行」。属提示性多报，可接受。
  const nameOf = (s) => s.majorName || `专业 #${s.majorId}`

  result.snapshotCount = subs.filter((s) => s.snapshotId).length
  result.noSnapshot = subs
    .filter((s) => scopeMajorIds.has(s.majorId) && !s.snapshotId)
    .map((s) => ({
      submissionId: s.submissionId,
      majorId: s.majorId,
      majorName: nameOf(s),
      status: s.status
    }))

  if (!withRuleScore) return result

  // ---- 审定专属：规则分 ----
  // ★ 规则分留痕按 submissionId 归属（`eval_rule_score.submission_id`），判据是
  //   「这个册子有没有记录」，不是「这个批次有没有记录」——只判条数会在
  //   「8 个册子只有 5 个算了分」时误放行。
  // ★ 接口支持 `batchId` 过滤（已实测），不要全量拉回来前端过滤，否则跨学年大库会很慢。
  const ruleRes = await listRuleScore({ batchId, pageNum: 1, pageSize: 999 })
  const ruleSubIds = new Set(bRows(ruleRes).map((s) => s.submissionId))

  result.ruleCount = ruleSubIds.size
  result.noRuleScore = subs
    .filter((s) => !ruleSubIds.has(s.submissionId))
    .map((s) => ({
      submissionId: s.submissionId,
      majorId: s.majorId,
      majorName: nameOf(s),
      status: s.status,
      // 快照都还没冻结的册子，规则分必然也没有 —— 列表里区分一下，免得用户以为两件事要各修一次
      hasSnapshot: !!s.snapshotId
    }))
  return result
}

/** 按当前选中的目标阶段跑一次前置校验（阶段对话框、提交时共用同一份结论） */
async function refreshPrecheck() {
  const toStage = stageForm.toStage
  const seq = ++precheckSeq
  precheckToStage.value = toStage
  precheck.value = null
  precheckFallback.value = false

  if (!needPrecheck.value || !stageTarget.value?.batchId) return

  precheckChecking.value = true
  try {
    const data = await loadPrecheck(stageTarget.value.batchId, toStage)
    if (seq !== precheckSeq) return
    precheck.value = data
  } catch (e) {
    if (seq !== precheckSeq) return
    // 校验接口不可用（权限/网络）→ 不阻断主流程，放行并如实标注
    precheck.value = null
    precheckFallback.value = true
  } finally {
    if (seq === precheckSeq) precheckChecking.value = false
  }
}

// 选中目标阶段就探一次，把结论就地显示，避免点完「确定迁移」才被拦
watch(() => stageForm.toStage, refreshPrecheck)

/** 「分配专家」只在评审期开放（2026-09-29 收紧）：批次一进审定期，评审动作已结束，不再提供补派/重派入口 */
const canAssignExperts = (row) => row && row.stage === 'reviewing'

function openAssign(row) {
  assignTarget.value = row
  assignVisible.value = true
}

function openStageChange(row) {
  stageTarget.value = row
  stageForm.toStage = ''
  stageForm.secondApproveBy = undefined
  stageForm.reason = ''
  // 每次重开都清掉上一次的校验结论（并让在途请求作废），避免用了别的批次的陈旧结果
  precheckSeq++
  precheck.value = null
  precheckFallback.value = false
  precheckToStage.value = ''
  precheckVisible.value = false
  stageVisible.value = true
}

async function submitStage() {
  if (!stageForm.toStage) {
    proxy.$modal.msgWarning('请选择目标阶段')
    return
  }
  if (isBackward.value && (!stageForm.secondApproveBy || !stageForm.reason)) {
    proxy.$modal.msgWarning('逆向迁移必须填写二级审批人与迁移理由')
    return
  }
  // 二级审批须换人：下拉已剔除本人，这里再拦一次兜底（防旧值回显 / 手工改 DOM 绕过）
  if (isBackward.value && String(stageForm.secondApproveBy) === String(userStore.id)) {
    proxy.$modal.msgWarning('二级审批人不能是申请人本人，请改选其他账号')
    return
  }

  // 顺向推进到填报期/评审期/审定期/清单锁定期：先跑前置校验，缺前置就拦下来
  if (needPrecheck.value) {
    // 选中阶段时已经探过就直接用；没探过、或上次降级失败，则补一次
    if (precheck.value?.toStage !== stageForm.toStage || precheckFallback.value) {
      await refreshPrecheck()
    }
    // ★ 判据**直接复用 precheckBlocked**，别再在这里抄一份：
    //   此处原先另写了一套，还多算了 `notReady > 0`（册子未完成学院初审锁定）——
    //   而 `precheckBlocked` 把 notReady 归为「警告级、不阻断」。两套口径的结果就是
    //   「对话框里显示『前置条件已满足』，一点『确定迁移』却又弹出拦截窗」的自相矛盾。
    //   统一到 `precheckBlocked` 后，弹窗显示与拦截行为必然一致。
    //   业务上也说得通：后端评审期守卫只看 `snapshot_id`，不看得没得 locked ——
    //   而未锁定的册子必然没有快照（locked 是冻结快照的前置），它会落到 noSnapshot 里被拦。
    if (precheckFallback.value || precheckBlocked.value) {
      precheckVisible.value = true
      return
    }
  }

  doStageChange()
}

/** 真正执行阶段迁移（校验通过、或用户在弹窗里选择「仍要推进」时调用） */
async function doStageChange() {
  staging.value = true
  try {
    // ---- 逆向：提交审批申请（不即时生效）----
    if (isBackward.value) {
      await applyReverseStage(stageTarget.value.batchId, {
        toStage: stageForm.toStage,
        reason: stageForm.reason,
        secondApproveBy: stageForm.secondApproveBy
      })
      proxy.$modal.msgSuccess('已提交，待二级审批人审批')
      stageVisible.value = false
      precheckVisible.value = false
      // 阶段此时**没变**，但列表仍刷一次（同页数据未必新鲜），并更新「审批待办」角标
      load()
      loadTodoCount()
      return
    }

    // ---- 顺向：即时迁移 ----
    const payload = { toStage: stageForm.toStage }
    await changeBatchStage(stageTarget.value.batchId, payload)
    proxy.$modal.msgSuccess('阶段迁移成功')
    stageVisible.value = false
    precheckVisible.value = false
    const pushedToReviewing = stageForm.toStage === 'reviewing'
    load()
    if (pushedToReviewing) {
      assignTarget.value = stageTarget.value
      assignVisible.value = true
    }
  } finally {
    staging.value = false
  }
}

/* ---------- 迁移留痕 ---------- */

const logVisible = ref(false)
const logLoading = ref(false)
const logRows = ref([])
const logTotal = ref(0)
const logQuery = reactive({ batchId: null, pageNum: 1, pageSize: 10 })

async function loadStageLog() {
  logLoading.value = true
  try {
    const res = await listBatchStageLog(logQuery)
    logRows.value = res.rows || []
    logTotal.value = res.total || 0
  } catch (e) {
    logRows.value = []
    logTotal.value = 0
  } finally {
    logLoading.value = false
  }
}

function openStageLog(row) {
  logQuery.batchId = row.batchId
  logQuery.pageNum = 1
  logVisible.value = true
  loadStageLog()
}

/* ---------- 审批待办（逆向迁移审批流的「审批」侧，2026-10-09 新增） ---------- */

/**
 * 能否看到「审批待办」。
 * ★ 2026-11-01：审批侧权限已从 `sztb:batch:stage` 拆出 `sztb:batch:stage:audit`。
 *   原先两用同一个权限串，而它只授给了教务处 —— 导致「二级审批人 = 校领导」时，
 *   校领导这边按钮不出现（他只有 sztb:batch:list/query），审批流跑不通。
 *   现在两种权限都算：教务处（发起 + 审批）、校领导（只审批）。
 *   具体能审哪几条仍由服务端按 approve_user_id 收窄。
 */
const canApproveStage = computed(
  () => checkPermi(['sztb:batch:stage']) || checkPermi(['sztb:batch:stage:audit'])
)

const todoVisible = ref(false)
const todoLoading = ref(false)
const todoRows = ref([])
/** 待办条数：仅用于按钮角标 */
const todoCount = ref(0)
/** 审批请求中（通过 / 驳回共用，防重复提交） */
const auditing = ref(false)
const rejectVisible = ref(false)
const rejectTarget = ref(null)
const rejectRemark = ref('')

/** 阶段码 → 字典中文名（文案取自 dict_label；字典没就位时回落原码） */
function stageLabel(value) {
  const hit = eval_batch_stage.value.find((d) => d.value === value)
  return hit ? hit.label : value || '—'
}

/**
 * 用户ID → 姓名（迁移留痕表专用）
 *
 * 后端 `EvalBatchStageLogVo` 的 `secondApproveBy` / `operatorUserId` 都是**裸用户ID**
 * （不像申请单 VO 那样回填姓名），直接渲染成表格里就是「9」「1」这种看不出是谁的值。
 * 人员下拉（`loadUserOptions`）已在本页加载，命中就显示姓名，未命中回落原 ID ——
 * 至少不比原来差，且不会因个别用户不在绑定名单里而显示空白。
 */
function userLabel(id) {
  if (id === null || id === undefined || id === '') return '—'
  const hit = userOptions.value.find((o) => String(o.value) === String(id))
  return hit ? hit.label : String(id)
}

/** 待办列表：服务端已按 approve_user_id == 当前登录用户 收窄，前端不再过滤 */
async function loadTodo() {
  todoLoading.value = true
  try {
    const res = await listStageApplyTodo()
    todoRows.value = res.rows || []
    todoCount.value = todoRows.value.length
  } catch (e) {
    todoRows.value = []
    todoCount.value = 0
  } finally {
    todoLoading.value = false
  }
}

/**
 * 只刷角标（不进弹窗时用，如提交申请后）。
 * 失败**静默**：无权限 / 网络异常不该在批次页弹红条（与 optionSources 的降级口径一致）。
 */
async function loadTodoCount() {
  if (!canApproveStage.value) return
  try {
    const res = await listStageApplyTodo()
    todoCount.value = (res.rows || []).length
  } catch (e) {
    todoCount.value = 0
  }
}

function openTodo() {
  todoVisible.value = true
  loadTodo()
}

/** 通过：服务端会复核批次阶段仍等于申请时的原阶段，再**立即回退** ⇒ 列表也要刷 */
async function approveApply(row) {
  try {
    await proxy.$modal.confirm(
      `确认通过「${row.batchCode || '#' + row.batchId}」的逆向迁移（${stageLabel(row.fromStage)} → ${stageLabel(row.toStage)}）？通过后批次阶段立即回退。`
    )
  } catch (e) {
    return
  }
  auditing.value = true
  try {
    await auditStageApply(row.applyId, { approved: true })
    proxy.$modal.msgSuccess('已通过，批次阶段已回退')
  } catch (e) {
    // 服务端会拒绝「批次阶段已与申请时不一致」的过期申请，并把它置为已失效。
    // 这里必须就地吞掉异常：request.js 已经弹过错误提示，若继续往外抛会冒到
    // 全局错误处理器，整页被换成「这一页没能渲染出来」，用户连列表都回不去。
  } finally {
    auditing.value = false
    // 不论成功失败都刷新：失效的单子要从待办里消失
    loadTodo()
    load()
  }
}

function openReject(row) {
  rejectTarget.value = row
  rejectRemark.value = ''
  rejectVisible.value = true
}

/** 驳回：理由必填（后端 approveRemark 在驳回档是硬校验），阶段不变 */
async function submitReject() {
  if (!rejectRemark.value) {
    proxy.$modal.msgWarning('请填写驳回理由')
    return
  }
  auditing.value = true
  try {
    await auditStageApply(rejectTarget.value.applyId, {
      approved: false,
      approveRemark: rejectRemark.value
    })
    proxy.$modal.msgSuccess('已驳回，批次阶段不变')
    rejectVisible.value = false
  } catch (e) {
    // 同 approveApply：过期申请会被服务端置失效并返回错误，异常不能外抛
    rejectVisible.value = false
  } finally {
    auditing.value = false
    loadTodo()
  }
}

/* ---------- 跳转 ---------- */

function openProgress(row) {
  // 路由注册为 /batch/review-progress/:id（path 参数），目标页读 route.params.id
  router.push(`/batch/review-progress/${row.batchId}`)
}

// 学年列表先就位，再取批次列表（listBatch 会按顶部切换器的学年自动过滤；
// 切换学年时本页会被 /redirect 重挂，因此这里每次挂载都会重新对齐）
yearStore.ensureLoaded().then(load)
// 「审批待办」角标：无 sztb:batch:stage 权限时内部直接 return，不发请求
loadTodoCount()
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.toolbar-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}

/* 只读（监督）视角说明条：浅黄底 + 橙字，与「灰色副说明」区分开。
   目的：让「按钮消失了」有一个显式解释（无权限/只读角色），
   否则用户会以为是页面坏了（本页此前就是因为按钮出现得不对而被报障）。 */
.toolbar-readonly {
  padding: 3px 10px;
  border-radius: 6px;
  background: #fff7e6;
  color: #b45309;
}

.stage-batch {
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

/* 「审批待办」角标：el-badge 默认贴右上角，在 flex 工具条里需要一点水平间距 */
.todo-badge {
  margin: 0 4px 0 2px;
}

/* 表单项下方的小字说明（原因/口径提示，不与校验错误混淆） */
.form-hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--mju-text-muted, #9ca3af);
}

/* 「无可用二级审批人」告警：候选按角色收窄 + 剔除申请人本人后可能为空 */
.form-hint--warn {
  color: var(--el-color-warning, #e6a23c);
}

/* 二级审批人下拉项：姓名在左、角色标签贴右 —— 甲方要求「对应角色标在这边」 */
.approver-opt {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  width: 100%;
}

.approver-name {
  flex: 1 1 auto;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* el-tag 是子组件，scoped 下自身的属性选择器命中不到它，靠父级 flex: none 固定宽度 */
.approver-opt :deep(.el-tag) {
  flex: none;
}

/* 下拉无候选时的占位（走 el-select 的 #empty 插槽） */
.approver-empty {
  padding: 8px 0;
  font-size: 12px;
  line-height: 1.6;
  text-align: center;
  color: var(--mju-text-muted, #9ca3af);
}

/* 驳回弹窗里的「原阶段 → 目标阶段」箭头 */
.reject-arrow {
  margin: 0 6px;
  color: var(--mju-text-muted, #9ca3af);
}

.precheck-inline {
  margin-top: 4px;
}

.precheck-summary {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--mju-text-primary, #1f2937);

  b {
    padding: 0 2px;
    color: #0a57f0;
  }
}

/* 审定期前置校验：规则分缺失表里的「快照」状态列 */
.prep-ok {
  color: #15803d;
}

.prep-miss {
  color: #b91c1c;
}

/* 批次号已存在的就地提示：跟表单标签对齐，不撑开行高 */
.code-hint {
  flex-basis: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.4;
  color: #b45309;
}
</style>
