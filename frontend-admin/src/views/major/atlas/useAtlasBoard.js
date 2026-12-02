/**
 * 图谱填报的公共状态与操作（产业图 / 岗位图 两个页面各调用一次）
 *
 * 两个页面的差异只有「列定义 / 首列形态 / 示例数据 / 文案」，
 * 其余（册子定位、读写、行的增删、条目增删）完全一致，
 * 所以抽到这里，避免两份页面脚本各写一遍、日后改一处漏一处。
 *
 * ★★ 数据是**按册子（submissionId）× 图（industry|post）**存的：
 *   后端 `fill_chart_sheet` 唯一键就是 `(submission_id, sheet_type)`。
 *   所以页面第一件事不是「画表」，而是**定位到哪一份册子** ——
 *   见 `resolveSubmission()`：URL 上的 submissionId → URL 上的 majorId 推最近一份 →
 *   我能在填的批次（`myBatches`）。全都拿不到就进空态，绝不凭空建册子
 *   （建册子有准入双闸在前端，不归本页管）。
 *
 * ★★ 读接口按权限分两条（后端有意拆的）：
 *   `sztb:chartSheet:edit` → `GET /{submissionId}/{type}`（填报端，list 权限）
 *   只有 query 权限的角色（学院管理员 / 校领导 / 教务处 / 评审专家）→ `GET /view/...`
 *   用错接口会 403，而不是「查不到数据」，所以这里必须按权限选，不能靠 try/catch 兜。
 *
 * ★ 保存是**整表覆盖** + 乐观锁：`version` 回传打开时拿到的值，
 *   被别人改过（或别处保存过）会失败；失败后转为只读，等用户点「重新加载」。
 *
 * ★★ 本页**没有自动保存**（2026-11-02 起）：只有点「保存」才会写服务器。
 *   原因：边填边存会让骨架空行先落库，后端按 `row_count` 判「已填过」，
 *   于是一行没填也显示完成；用户也失去「改坏了先不存」的撤销余地。
 *   现在改动只标 `dirty`（页头显示「有改动」），离开页面前会提示未保存。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { checkPermi } from '@/utils/permission'
import { getChartSheet, saveChartSheet, viewChartSheet } from '@/api/sztb/fill/chartSheet'
import { getSubmission, listSubmission, myBatches } from '@/api/sztb/fill/submission'
import {
  colsOf,
  emptyRow,
  headsOf,
  makeItem,
  nextFreeStage,
  normalizeRow,
  padPostStages,
  postStageFull,
  seedRows
} from './atlasSchema'
import { columnsOf, dropLegacyDraft, fromPayload, payloadHasContent, readLegacyDraft, toPayload } from './atlasPayload'

/** 只有这两个状态可编辑；submit 之后一律只读（与后端 editableError 同一口径） */
const EDITABLE_STATUS = ['draft', 'rejected']

/** 册子状态中文（字典 eval_submission_status 的 fallback，服务端有 statusLabel 时优先用它） */
const STATUS_LABEL = {
  draft: '草稿',
  submitted: '已提交',
  college_audit: '学院审核中',
  rejected: '已驳回',
  locked: '已锁定',
  snapshot: '已快照'
}

/** 后端单表上限 2MB（字符）；本地先拦一次，免得填了半天才被拒 */
const PAYLOAD_MAX_CHARS = 2000000

function timeText(value) {
  if (!value) return ''
  const d = value instanceof Date ? value : new Date(String(value).replace(/-/g, '/'))
  if (Number.isNaN(d.getTime())) return ''
  const p = (n) => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

export function useAtlasBoard(type) {
  const isIndustry = type === 'industry'
  const cols = colsOf(type)
  const heads = headsOf(type)

  const route = useRoute()
  const router = useRouter()

  /** 当前账号对该表的操作档位：edit（可保存）/ view（只读）/ none（无权限） */
  const mode = computed(() => {
    if (checkPermi(['sztb:chartSheet:edit'])) return 'edit'
    if (checkPermi(['sztb:chartSheet:query'])) return 'view'
    return 'none'
  })

  const loading = ref(true)
  const loadError = ref('')
  /** 定位不到册子：整页换成空态引导，不画空表 */
  const noContext = ref(false)
  /** 首屏渲染完成前不记「有改动」，避免初始化本身被判成待保存 */
  const ready = ref(false)
  /** 程序化赋值 rows 期间挂起 watcher（否则一载入就判成「有改动」并回写） */
  let muting = false

  const submissionId = ref(null)
  const submission = ref(null)
  const submissions = ref([])

  const version = ref(0)
  const conflict = ref(false)
  const rows = ref([])
  const saveState = ref('idle') // idle | dirty | saving | saved | error | conflict
  const savedAt = ref('')

  /* ============================ 展示用派生值 ============================ */

  const currentOption = computed(
    () => submissions.value.find((s) => Number(s.submissionId) === Number(submissionId.value)) || null
  )

  const majorName = computed(
    () => submission.value?.majorName || currentOption.value?.majorName || ''
  )

  const batchName = computed(
    () => submission.value?.batchName || currentOption.value?.batchName || ''
  )

  const status = computed(() => submission.value?.status || currentOption.value?.status || '')

  const statusLabel = computed(
    () => submission.value?.statusLabel || currentOption.value?.statusLabel || STATUS_LABEL[status.value] || ''
  )

  /** 可编辑 = 有保存权限 + 册子处于可写状态（拿不到册子状态时按可写处理，交给保存接口兜底） */
  const editable = computed(() => {
    if (mode.value !== 'edit') return false
    if (conflict.value) return false
    if (!status.value) return true
    return EDITABLE_STATUS.includes(status.value)
  })

  const readonlyReason = computed(() => {
    if (mode.value === 'none') return '当前账号没有这张表的查看权限，请联系管理员分配「产业图表格查看」'
    if (mode.value === 'view') return '当前账号为只读查看（学院管理员 / 校领导 / 教务处 / 专家），不能修改'
    if (status.value && !EDITABLE_STATUS.includes(status.value)) {
      return `册子状态为「${statusLabel.value || status.value}」，内容已锁定；要修改请先由学院退回或教务处解锁`
    }
    if (conflict.value) return '内容已被他人修改，请点「重新加载」获取最新内容后再编辑'
    return ''
  })

  const saveStateText = computed(() => {
    switch (saveState.value) {
      case 'dirty':
        return '有改动，未保存'
      case 'saving':
        return '保存中…'
      case 'saved':
        return savedAt.value ? `已保存 ${savedAt.value}` : '已保存'
      case 'conflict':
        return '保存被拒绝：内容已被他人修改'
      case 'error':
        return '保存失败，请检查网络后重试'
      default:
        return '尚未保存'
    }
  })

  /* ============================ 册子定位 ============================ */

  function pickLabel(s) {
    const name = s.batchName || (s.batchId ? `批次 #${s.batchId}` : `册子 #${s.submissionId}`)
    const year = s.yearName ? ` · ${s.yearName}` : ''
    const st = s.statusLabel || STATUS_LABEL[s.status] || ''
    return st ? `${name}${year}（${st}）` : `${name}${year}`
  }

  /** 候选册子：优先册子台账（按角色行级收窄），拿不到再退「我能在填的批次」 */
  async function fetchSubmissionOptions(majorId) {
    const list = []
    if (checkPermi(['sztb:submission:list'])) {
      try {
        const res = await listSubmission({
          majorId: majorId || undefined,
          pageNum: 1,
          pageSize: 50
        })
        ;(res.rows || []).forEach((r) => list.push(r))
      } catch (e) {
        /* 无权限 / 网络问题：静默降级，下面还有 myBatches */
      }
    }
    if (!list.length) {
      try {
        const res = await myBatches()
        ;(res.data || []).forEach((b) => {
          if (!b.submissionId) return
          list.push({
            submissionId: b.submissionId,
            batchId: b.batchId,
            batchName: b.batchName,
            status: b.submissionStatus,
            statusLabel: b.submissionStatusLabel
          })
        })
      } catch (e) {
        /* 非专业负责人角色没有这个接口，正常现象 */
      }
    }
    // 新的排前面：同一专业多批次时，默认落在最近一次
    return list.sort((a, b) => Number(b.submissionId) - Number(a.submissionId))
  }

  /**
   * 定位要操作的册子
   *
   * 顺序：URL 的 submissionId → URL 的 majorId（取该专业最近一份）→ 候选列表第一条。
   * 都没有则 `noContext=true`，由页面给引导，**不自动建册子**。
   */
  async function resolveSubmission() {
    const qid = Number(route.query.submissionId)
    const majorId = Number(route.query.majorId)

    submissions.value = await fetchSubmissionOptions(Number.isFinite(majorId) ? majorId : null)

    if (Number.isFinite(qid) && qid > 0) {
      submissionId.value = qid
    } else if (submissions.value.length) {
      submissionId.value = submissions.value[0].submissionId
    } else {
      submissionId.value = null
    }
    return Boolean(submissionId.value)
  }

  /** 册子头（专业名 / 批次 / 状态）。校领导没有 `sztb:submission:query`，失败就静默降级 */
  async function loadSubmission() {
    if (!submissionId.value) return
    try {
      const res = await getSubmission(submissionId.value)
      submission.value = res?.data || null
    } catch (e) {
      submission.value = null
    }
  }

  /* ============================ 读写 ============================ */

  /**
   * 程序化替换整表内容（载入 / 清空）
   *
   * watcher 被 `muting` 挂起，所以这类「不是用户手输」的改动要自己标脏：
   * 用户点了「清空」，页头就得显示「有改动，未保存」，
   * 否则他以为已经生效了，一刷新又变回去。
   */
  async function setRows(list, { markDirty = false } = {}) {
    muting = true
    rows.value = list
    await nextTick()
    muting = false
    if (markDirty && editable.value) saveState.value = 'dirty'
  }

  /** 拉这张表；没有数据时按「旧草稿 → 空骨架」的顺序兜 */
  async function loadSheet() {
    if (!submissionId.value) return
    const request = mode.value === 'edit' ? getChartSheet : viewChartSheet
    const res = await request(submissionId.value, type)
    const vo = res?.data || {}
    version.value = Number(vo.version || 0)

    const parsed = fromPayload(vo.payloadJson, type)
    if (parsed && parsed.length) {
      // 岗位图的空行不落库，读回可能只剩填过的那一段 —— 补齐上/中/下游骨架再渲染
      await setRows(isIndustry ? parsed : padPostStages(parsed))
      savedAt.value = timeText(vo.updateTime)
      saveState.value = 'saved'
      return
    }

    // 服务端有记录但一行有效内容都没有（用户把内容清空过）：
    // 骨架照画，但保存状态按服务端时间显示，别让页头退回「尚未保存」
    if (Number(vo.version || 0) > 0) {
      await setRows(seedRows(type))
      savedAt.value = timeText(vo.updateTime)
      saveState.value = 'saved'
      return
    }

    // 后端这张表还是空的：把上午存本机的旧草稿顶上来（有的话），标记待保存
    const legacy = mode.value === 'edit' ? readLegacyDraft(type) : null
    if (legacy && legacy.length) {
      const normalized = legacy.map((r) => normalizeRow(r, type))
      // 旧草稿可能是半截的，岗位图同样补齐三段骨架，别让页面上少一段
      await setRows(isIndustry ? normalized : padPostStages(normalized))
      ElMessage.info('检测到本机旧草稿，已载入，点「保存」后写入服务器')
      saveState.value = 'dirty'
      return
    }

    await setRows(seedRows(type))
    saveState.value = 'idle'
  }

  /* ============================ 增删 ============================ */

  /**
   * 还能不能加行
   *
   * 产业图不限（一条产业链一行，本来就该几十行）；
   * 岗位图**只有上游 / 中游 / 下游三个链段，每段一行**，占满就不再加。
   */
  const canAddRow = computed(() => (isIndustry ? true : !postStageFull(rows.value)))

  function addRow() {
    if (!editable.value) return
    if (!isIndustry) {
      const stage = nextFreeStage(rows.value)
      if (!stage) {
        ElMessage.warning('岗位图只有上游 / 中游 / 下游三个链段，每段一行，已不能再新增')
        return
      }
      // 新行直接落到空着的链段上，省得用户新增后忘了选 / 选成重复段
      rows.value.push({ ...emptyRow('post'), stage })
    } else {
      rows.value.push(emptyRow(type))
    }
    // 新增后滚到底部，长表格里不加这句会「点了没反应」
    nextTick(() => {
      const el = document.querySelector('.atlas-scroll')
      if (el) el.scrollTop = el.scrollHeight
    })
  }

  async function removeRow(index) {
    if (!editable.value) return
    // 岗位图的三个链段行是固定骨架：删掉一行就等于把某一段清空，页面上也不给删除入口，
    // 这里再兜一道，防止哪天有人把入口加回来
    if (!isIndustry) {
      ElMessage.warning('链段固定三个（上游 / 中游 / 下游），不能删除本行')
      return
    }
    if (rows.value.length <= 1) {
      ElMessage.warning('至少保留一行')
      return
    }
    try {
      await ElMessageBox.confirm(`确定删除第 ${index + 1} 行？该行已填内容会一起删除。`, '删除行', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消'
      })
    } catch (e) {
      return
    }
    rows.value.splice(index, 1)
  }

  /** 防御：老数据里某列缺失时按空数组渲染，避免 v-for 报错白屏 */
  function itemsOf(row, key) {
    if (!Array.isArray(row[key])) row[key] = []
    return row[key]
  }

  function addItem(row, key) {
    if (!editable.value) return
    if (!Array.isArray(row[key])) row[key] = []
    row[key].push(makeItem())
  }

  function removeItem(row, key, index) {
    if (!editable.value) return
    const list = itemsOf(row, key)
    list.splice(index, 1)
    // 删空后补一个空条目，否则整格只剩「新增」按钮，视觉上像坏了
    if (!list.length) list.push(makeItem())
  }

  /* ============================ 保存 ============================ */

  /**
   * 整表保存 —— 只有用户点「保存」才会走到这里，
   * 没有任何定时 / 失焦 / 离开页面兜底触发（2026-11-02 起去掉自动保存）
   */
  async function saveNow() {
    if (!submissionId.value) return false
    if (!editable.value) {
      ElMessage.warning(readonlyReason.value || '当前不可编辑')
      return false
    }

    let payloadJson = ''
    let payload = null
    try {
      payload = toPayload(type, rows.value)
      payloadJson = JSON.stringify(payload)
    } catch (e) {
      saveState.value = 'error'
      ElMessage.error('内容序列化失败，请刷新后重试')
      return false
    }
    if (payloadJson.length > PAYLOAD_MAX_CHARS) {
      saveState.value = 'error'
      ElMessage.error('内容超过 2MB，后端无法保存，请删减后再试')
      return false
    }
    // 空表 + 服务端还没有记录：不发请求。发出去只会落一条 row_count=0 的空壳，
    // 白白推进一次版本号，还会让「已保存 hh:mm:ss」看起来像已经填过了
    if (!payloadHasContent(payload) && Number(version.value || 0) === 0) {
      saveState.value = 'idle'
      ElMessage.info('表格还是空的，先填写内容再保存')
      return false
    }

    saveState.value = 'saving'
    try {
      const res = await saveChartSheet({
        submissionId: submissionId.value,
        sheetType: type,
        payloadJson,
        version: version.value
      })
      const vo = res?.data || {}
      version.value = Number(vo.version ?? version.value)
      savedAt.value = timeText(vo.updateTime)
      saveState.value = 'saved'
      // 已落库，清空前的快照就不能再撤了（撤了会和服务端不一致）
      clearUndo()
      // 旧草稿已经进后端，清掉，避免下次载入又被顶上来
      dropLegacyDraft(type)
      ElMessage.success('已保存到服务器')
      return true
    } catch (e) {
      const msg = e?.message || '保存失败'
      const isConflict = msg.includes('已被他人修改') || msg.includes('缺少版本号') || msg.includes('尚无数据')
      if (isConflict) {
        conflict.value = true
        saveState.value = 'conflict'
        ElMessageBox.alert(
          `${msg}。为避免覆盖别人的改动，页面已转为只读，请重新加载后再编辑。`,
          '内容已过期',
          { type: 'warning', confirmButtonText: '重新加载' }
        )
          .then(() => reload())
          .catch(() => {})
      } else {
        saveState.value = 'error'
        ElMessage.error(msg)
      }
      return false
    }
  }

  /**
   * 重新拉一次（冲突后强制刷新用）
   *
   * 没有自动保存以后，「重新加载」= 丢弃未保存的改动，所以默认先问一句；
   * 冲突弹窗 / 切换册子这两条路径已经各自确认过，传 `{ force: true }` 跳过。
   */
  async function reload(opts = {}) {
    const force = Boolean(opts && opts.force)
    if (!force && saveState.value === 'dirty' && editable.value) {
      try {
        await ElMessageBox.confirm('重新加载会丢弃当前未保存的改动，确定继续？', '未保存的改动', {
          type: 'warning',
          confirmButtonText: '重新加载',
          cancelButtonText: '取消'
        })
      } catch (e) {
        return
      }
    }
    conflict.value = false
    loading.value = true
    try {
      await loadSubmission()
      await loadSheet()
    } catch (e) {
      loadError.value = e?.message || '加载失败'
    } finally {
      loading.value = false
      await nextTick()
      ready.value = true
    }
  }

  /** 切换册子（同一页面内换批次，不重挂组件） */
  async function switchSubmission(id) {
    if (!id || Number(id) === Number(submissionId.value)) return
    if (saveState.value === 'dirty' && editable.value) {
      try {
        await ElMessageBox.confirm('当前内容还没保存，切换册子会丢失改动，确定继续？', '切换册子', {
          type: 'warning',
          confirmButtonText: '切换',
          cancelButtonText: '取消'
        })
      } catch (e) {
        return
      }
    }
    submissionId.value = Number(id)
    // 地址栏跟着走，刷新 / 复制链接不会丢上下文
    router.replace({ query: { ...route.query, submissionId: Number(id) } })
    await reload({ force: true })
  }

  watch(
    rows,
    () => {
      if (!ready.value || muting) return
      if (!editable.value) return
      // 只标脏，不落库：保存交给用户点按钮
      saveState.value = 'dirty'
    },
    { deep: true }
  )

  /* ============================ 清空 ============================ */

  /** 清空前的快照（可撤销）。null = 当前没有可撤销的清空 */
  const undoRows = ref(null)
  let undoRowsTimer = 0
  /** 清空后 15 秒内可撤销；超时或再次保存后自动失效 */
  const UNDO_MS = 15000
  const canUndoClear = computed(() => Array.isArray(undoRows.value) && editable.value)

  function clearUndo() {
    if (undoRowsTimer) {
      clearTimeout(undoRowsTimer)
      undoRowsTimer = 0
    }
    undoRows.value = null
  }

  /**
   * 清空本页内容
   *
   * ★ 2026-11-11 甲方测试记录第 2 条：「保存与清除容易误点击，建议清除时增加二次确认」。
   *   除了确认框本身，再补三道防误触：
   *   ① 确认框**不自动聚焦确认键**（`autofocus:false`）：用户猛敲回车不会顺手确认；
   *   ② 点遮罩不关闭、ESC 视作取消（`closeOnClickModal:false` + `distinguishCancelAndClose`）；
   *   ③ 清空后 15 秒内可「撤销清空」，把误点的代价降到一次点击。
   *   按钮位置/样式上，「清空」从与「保存」并排的同款小按钮改成浅色描边危险按钮，
   *   并与保存拉开 20px（见两张填报页的 foot-actions）。
   */
  async function clearAll() {
    if (!editable.value) {
      ElMessage.warning(readonlyReason.value || '当前不可编辑')
      return
    }
    try {
      await ElMessageBox.confirm('确定清空本页全部内容？', '清空', {
        type: 'warning',
        confirmButtonText: '清空',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger',
        autofocus: false,
        closeOnClickModal: false,
        distinguishCancelAndClose: true
      })
    } catch (e) {
      return
    }
    // 留下清空前的快照，供「撤销清空」使用（深拷贝：撤销后原对象不能再被表格引用）
    try {
      undoRows.value = JSON.parse(JSON.stringify(rows.value))
    } catch (e) {
      undoRows.value = null
    }
    if (undoRowsTimer) clearTimeout(undoRowsTimer)
    undoRowsTimer = setTimeout(() => {
      undoRows.value = null
      undoRowsTimer = 0
    }, UNDO_MS)

    await setRows(seedRows(type), { markDirty: true })
    savedAt.value = ''
    ElMessage.warning('已清空本页内容，点「保存」后才会生效果')
  }

  /** 撤销上一步清空（误点救回） */
  async function undoClear() {
    if (!Array.isArray(undoRows.value)) return
    const restore = undoRows.value
    clearUndo()
    await setRows(restore, { markDirty: true })
    ElMessage.success('已恢复清空前的内容')
  }

  /* ============================ 生命周期 ============================ */

  onMounted(async () => {
    try {
      const ok = await resolveSubmission()
      if (!ok) {
        noContext.value = true
        return
      }
      await Promise.all([loadSubmission(), loadSheet()])
    } catch (e) {
      loadError.value = e?.message || '加载失败'
    } finally {
      loading.value = false
      await nextTick()
      ready.value = true
    }
  })

  /* 没有自动保存了，离开前必须提醒一次，否则关标签页就白填了 */
  function hasUnsaved() {
    return saveState.value === 'dirty' && editable.value
  }

  function onBeforeUnload(e) {
    if (!hasUnsaved()) return
    e.preventDefault()
    e.returnValue = ''
    return ''
  }

  onMounted(() => window.addEventListener('beforeunload', onBeforeUnload))

  onBeforeUnmount(() => {
    window.removeEventListener('beforeunload', onBeforeUnload)
    if (undoRowsTimer) clearTimeout(undoRowsTimer)
  })

  /* 站内跳走（点侧边菜单）也拦一下：路由守卫里给个取消机会 */
  let leaveConfirmedAt = 0
  onBeforeRouteLeave(async () => {
    if (!hasUnsaved()) return true
    // ★ 2026-11-11：同一次跳转如果被**重定向**（例如「专业画像」无参 → 守卫里改写到 /profile/4），
    //   vue-router 会把整条导航链重跑一遍，本守卫就会被二次调用、再弹一次确认框。
    //   用户刚点过「离开」，3 秒内不再重复问。
    if (Date.now() - leaveConfirmedAt < 3000) return true
    try {
      await ElMessageBox.confirm('当前内容还没有保存，离开将丢失改动。确定离开？', '未保存的改动', {
        type: 'warning',
        confirmButtonText: '离开',
        cancelButtonText: '留下继续编辑',
        autofocus: false,
        closeOnClickModal: false
      })
      leaveConfirmedAt = Date.now()
      return true
    } catch (e) {
      return false
    }
  })

  return {
    type,
    cols,
    heads,
    columns: columnsOf(type),
    loading,
    loadError,
    noContext,
    mode,
    editable,
    readonlyReason,
    conflict,
    submissionId,
    submission,
    submissions,
    majorName,
    batchName,
    statusLabel,
    pickLabel,
    rows,
    version,
    canAddRow,
    saveState,
    saveStateText,
    addRow,
    removeRow,
    itemsOf,
    addItem,
    removeItem,
    clearAll,
    canUndoClear,
    undoClear,
    saveNow,
    reload,
    switchSubmission
  }
}
