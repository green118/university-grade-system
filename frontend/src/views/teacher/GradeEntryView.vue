<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import ScoreDistribution from '../../components/ScoreDistribution.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'
import {
  auditActionLabels,
  categoryLabels,
  examStatusLabels,
  formatCredits,
  formatDateTime,
  formatNumber,
  formatScore,
  scoreTone,
} from '../../utils/format'

const route = useRoute()
const offeringId = computed(() => route.params.id)

const offering = ref(null)
const logs = ref([])
const rows = ref([])
const loading = ref(true)
const error = ref('')
const keyword = ref('')
const savingAll = ref(false)

function toInput(value) {
  if (value === null || value === undefined || value === '') return ''
  return String(Number(value))
}

function makeEdit(source) {
  return {
    usual: toInput(source.usualScore),
    midterm: toInput(source.midtermScore),
    final: toInput(source.finalScore),
    examStatus: source.examStatus || 'NORMAL',
  }
}

function mapRow(source) {
  return {
    id: source.id,
    studentNo: source.studentNo,
    studentName: source.studentName,
    className: source.className,
    usualScore: source.usualScore,
    midtermScore: source.midtermScore,
    finalScore: source.finalScore,
    totalScore: source.totalScore,
    gradePoint: source.gradePoint,
    letterGrade: source.letterGrade,
    examStatus: source.examStatus,
    status: source.status,
    updatedAt: source.updatedAt,
    edit: makeEdit(source),
    dirty: false,
    saving: false,
  }
}

function applyServerRow(row, source) {
  row.usualScore = source.usualScore
  row.midtermScore = source.midtermScore
  row.finalScore = source.finalScore
  row.totalScore = source.totalScore
  row.gradePoint = source.gradePoint
  row.letterGrade = source.letterGrade
  row.examStatus = source.examStatus
  row.status = source.status
  row.updatedAt = source.updatedAt
  row.edit = makeEdit(source)
  row.dirty = false
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [detailData, gradeData] = await Promise.all([
      http.get(`/teacher/offerings/${offeringId.value}`),
      http.get(`/teacher/offerings/${offeringId.value}/grades`),
    ])
    offering.value = detailData.offering
    logs.value = detailData.logs || []
    rows.value = (gradeData || []).map(mapRow)
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function canEdit(row) {
  return Boolean(offering.value) && offering.value.submittedCount === 0 && row.status === 'DRAFT'
}

function scoreInputsDisabled(row) {
  return !canEdit(row) || row.saving || row.edit.examStatus !== 'NORMAL'
}

function onExamChange(row) {
  row.dirty = true
  if (row.edit.examStatus !== 'NORMAL') {
    row.edit.usual = ''
    row.edit.midterm = ''
    row.edit.final = ''
  }
}

function onScoreInput(row) {
  row.dirty = true
}

function parseScore(raw) {
  if (raw === '' || raw === null || raw === undefined) return null
  const value = Number(raw)
  return Number.isFinite(value) ? value : null
}

function validateRow(row) {
  if (row.edit.examStatus !== 'NORMAL') return ''
  for (const [key, label] of [['usual', '平时成绩'], ['midterm', '期中成绩'], ['final', '期末成绩']]) {
    const raw = row.edit[key]
    if (raw === '' || raw === null || raw === undefined) continue
    const value = Number(raw)
    if (!Number.isFinite(value) || value < 0 || value > 100) return `${label}必须在 0–100 分之间`
    if (Math.abs(value * 10 - Math.round(value * 10)) > 1e-6) return `${label}最多保留 1 位小数`
  }
  return ''
}

const visibleRows = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return rows.value
  return rows.value.filter((row) => `${row.studentName}${row.studentNo}`.toLowerCase().includes(q))
})

const hasDirty = computed(() => rows.value.some((row) => row.dirty && canEdit(row)))
const busy = computed(() => savingAll.value || rows.value.some((row) => row.saving))

async function persistRow(row) {
  const validationError = validateRow(row)
  if (validationError) {
    notify.error(`${row.studentName}：${validationError}`)
    return false
  }
  row.saving = true
  try {
    const updated = await http.put(`/teacher/offerings/${offeringId.value}/grades/${row.id}`, {
      usualScore: parseScore(row.edit.usual),
      midtermScore: parseScore(row.edit.midterm),
      finalScore: parseScore(row.edit.final),
      examStatus: row.edit.examStatus,
    })
    applyServerRow(row, updated)
    return true
  } catch (err) {
    notify.error(`${row.studentName}：${err.message}`)
    return false
  } finally {
    row.saving = false
  }
}

async function saveRow(row) {
  if (!canEdit(row) || row.saving) return
  const ok = await persistRow(row)
  if (ok) notify.success(`${row.studentName} 的成绩已保存为草稿`)
}

async function saveAll() {
  const targets = rows.value.filter((row) => row.dirty && canEdit(row))
  if (!targets.length) {
    notify.info('没有需要保存的修改')
    return
  }
  savingAll.value = true
  let saved = 0
  for (const row of targets) {
    // eslint-disable-next-line no-await-in-loop
    const ok = await persistRow(row)
    if (ok) saved += 1
    else break
  }
  savingAll.value = false
  if (saved > 0) notify.success(`已保存 ${saved} 条草稿成绩`)
  if (saved < targets.length) notify.warning('部分成绩尚未保存，请检查提示后重试')
}

const confirmDialog = reactive({ open: false, loading: false })
const draftCount = computed(() => rows.value.filter((row) => row.status === 'DRAFT').length)

function askSubmit() {
  if (!offering.value) return
  if (busy.value) return
  if (hasDirty.value) {
    notify.warning('还有未保存的修改，请先保存后再提交审核')
    return
  }
  if (offering.value.submittedCount > 0) {
    notify.info('已有成绩正在等待教务审核，请耐心等待')
    return
  }
  if (draftCount.value === 0) {
    notify.info('当前没有可提交的草稿成绩')
    return
  }
  confirmDialog.open = true
  confirmDialog.loading = false
}

function closeConfirm() {
  if (confirmDialog.loading) return
  confirmDialog.open = false
}

async function submitGrades() {
  confirmDialog.loading = true
  try {
    await http.post(`/teacher/offerings/${offeringId.value}/submit`)
    notify.success(offering.value?.state === 'REOPENED'
      ? '更正成绩已重新提交，等待教务审核'
      : '成绩已提交教务审核，审核期间暂不能修改')
    confirmDialog.open = false
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

const summary = computed(() => {
  const numericRows = rows.value.filter((row) => row.totalScore !== null && row.totalScore !== undefined)
  const totals = numericRows.map((row) => Number(row.totalScore))
  const count = totals.length
  const average = count ? totals.reduce((sum, value) => sum + value, 0) / count : null
  const highest = count ? Math.max(...totals) : null
  const lowest = count ? Math.min(...totals) : null
  const passed = totals.filter((value) => value >= 60).length
  const passRate = count ? (passed / count) * 100 : null
  const buckets = [
    { label: '优秀', range: '90–100', count: 0, percent: 0 },
    { label: '良好', range: '80–89.9', count: 0, percent: 0 },
    { label: '中等', range: '70–79.9', count: 0, percent: 0 },
    { label: '及格', range: '60–69.9', count: 0, percent: 0 },
    { label: '不及格', range: '<60', count: 0, percent: 0 },
  ]
  for (const value of totals) {
    const index = value >= 90 ? 0 : value >= 80 ? 1 : value >= 70 ? 2 : value >= 60 ? 3 : 4
    buckets[index].count += 1
  }
  for (const bucket of buckets) bucket.percent = count ? (bucket.count / count) * 100 : 0
  return { count, totalStudents: rows.value.length, average, highest, lowest, passRate, buckets }
})

const activeStep = computed(() => {
  if (!offering.value) return 0
  if (offering.value.state === 'SUBMITTED') return 1
  if (offering.value.state === 'PUBLISHED') return 2
  return 0
})

const stepOneLabel = computed(() => (offering.value?.state === 'REOPENED' ? '更正录入' : '教师录入'))

const flowSteps = computed(() => [
  { title: stepOneLabel.value, caption: offering.value?.state === 'REOPENED' ? '复查退回，等待更正' : '录入、保存并核对成绩' },
  { title: '教务审核', caption: '核验成绩构成与总评' },
  { title: '成绩发布', caption: '发布后学生可查询成绩' },
])

onMounted(load)
</script>

<template>
  <div v-if="loading" class="loading-block"><span class="spinner"></span>正在加载教学班与成绩…</div>

  <div v-else-if="error" class="card card-pad">
    <EmptyState icon="alert" title="成绩页面加载失败" :text="error">
      <RouterLink class="btn btn-ghost" to="/teacher/offerings"><AppIcon name="arrow-left" :size="16" />返回教学班</RouterLink>
      <button class="btn btn-primary" type="button" @click="load">重新加载</button>
    </EmptyState>
  </div>

  <div v-else-if="offering" class="stack">
    <div class="entry-head">
      <RouterLink class="btn btn-subtle back-link" to="/teacher/offerings"><AppIcon name="arrow-left" :size="17" />返回我的教学班</RouterLink>
      <div class="row wrap">
        <span class="muted small">最后更新：{{ formatDateTime(offering.updatedAt) }}</span>
        <button class="btn btn-ghost btn-sm" type="button" :disabled="busy || loading" @click="load">
          <AppIcon name="refresh" :size="15" />刷新
        </button>
      </div>
    </div>

    <section class="card entry-hero">
      <div class="entry-hero-main">
        <div class="entry-title-row">
          <span class="course-code">{{ offering.courseCode }}</span>
          <span class="badge badge-muted">{{ categoryLabels[offering.category] || offering.category }}</span>
          <StatusBadge type="offering" :value="offering.state" />
        </div>
        <h2>{{ offering.courseName }}</h2>
        <p class="entry-meta">
          <span><AppIcon name="calendar" :size="14" />{{ offering.termName }}</span>
          <span><AppIcon name="users" :size="14" />{{ offering.className }} · {{ offering.majorName }}</span>
          <span><AppIcon name="clock" :size="14" />{{ offering.scheduleInfo }}</span>
          <span><AppIcon name="building" :size="14" />{{ offering.classroom }}</span>
        </p>
      </div>
      <div class="weights">
        <div class="weight-chip"><span>平时</span><strong>{{ offering.usualWeight }}%</strong></div>
        <div class="weight-chip"><span>期中</span><strong>{{ offering.midtermWeight }}%</strong></div>
        <div class="weight-chip"><span>期末</span><strong>{{ offering.finalWeight }}%</strong></div>
      </div>
      <div class="flow-bar">
        <div v-for="(step, index) in flowSteps" :key="step.title" class="flow-step" :class="{ active: activeStep === index, done: activeStep > index }">
          <span class="flow-dot"><AppIcon v-if="activeStep > index" name="check" :size="12" /><template v-else>{{ index + 1 }}</template></span>
          <div><strong>{{ step.title }}</strong><small>{{ step.caption }}</small></div>
        </div>
      </div>
    </section>

    <div v-if="offering.reviewRemark && offering.state === 'DRAFT'" class="alert alert-danger">
      <AppIcon name="alert" :size="17" />
      <div><strong>教务审核退回：</strong>{{ offering.reviewRemark }}<span class="remark-time">退回时间：{{ formatDateTime(offering.reviewedAt) }}</span></div>
    </div>
    <div v-else-if="offering.state === 'REOPENED'" class="alert alert-warning">
      <AppIcon name="undo" :size="17" />
      <span>该教学班有 {{ offering.draftCount }} 条成绩因学生复查受理被退回更正，其余 {{ offering.publishedCount }} 条仍为已发布状态。修改草稿成绩后点击“提交更正成绩”，经教务审核发布后生效。</span>
    </div>
    <div v-else-if="offering.state === 'SUBMITTED'" class="alert alert-info">
      <AppIcon name="clock" :size="17" />
      <span>成绩已于 {{ formatDateTime(offering.updatedAt) }} 提交，共 {{ offering.submittedCount }} 条，正在等待教务处审核。审核期间成绩只读，无法修改。</span>
    </div>
    <div v-else-if="offering.state === 'PUBLISHED'" class="alert">
      <AppIcon name="check" :size="17" />
      <span>成绩已于 {{ formatDateTime(offering.reviewedAt) }} 审核发布，学生可在成绩查询中查看。如需更正，须由学生申请复查并经教务处受理后退回。</span>
    </div>

    <section class="card card-pad summary-card">
      <div class="summary-top">
        <div>
          <h3 class="card-title"><AppIcon name="chart" :size="18" />成绩概览</h3>
          <p class="card-subtitle">{{ offering.className }} · 共 {{ summary.totalStudents }} 人，已有 {{ summary.count }} 条可统计的总评成绩</p>
        </div>
        <div class="summary-metrics">
          <div><span>平均分</span><strong>{{ formatNumber(summary.average, 1) }}</strong></div>
          <div><span>最高分</span><strong>{{ formatScore(summary.highest) }}</strong></div>
          <div><span>最低分</span><strong>{{ formatScore(summary.lowest) }}</strong></div>
          <div><span>及格率</span><strong>{{ summary.passRate === null ? '—' : `${formatNumber(summary.passRate, 1)}%` }}</strong></div>
        </div>
      </div>
      <div class="summary-body">
        <ScoreDistribution v-if="summary.count" :buckets="summary.buckets" />
        <p v-else class="muted small">保存成绩后，这里会自动生成当前教学班的分数段分布预览。</p>
      </div>
    </section>

    <section class="card">
      <div class="grade-toolbar">
        <div>
          <h3 class="card-title"><AppIcon name="file-text" :size="18" />成绩明细</h3>
          <p class="card-subtitle">总评 = 平时×{{ offering.usualWeight }}% + 期中×{{ offering.midtermWeight }}% + 期末×{{ offering.finalWeight }}%，四舍五入保留 1 位小数</p>
        </div>
        <div class="grade-toolbar-actions">
          <span class="search-box grade-search">
            <AppIcon name="search" :size="15" />
            <input v-model="keyword" class="input input-sm" type="search" placeholder="筛选学号或姓名" />
          </span>
          <button class="btn btn-ghost btn-sm" type="button" :disabled="!hasDirty || busy" @click="saveAll">
            <span v-if="savingAll" class="spinner"></span>
            <AppIcon v-else name="save" :size="15" />保存全部修改
          </button>
          <button
            v-if="['DRAFT', 'REOPENED'].includes(offering.state)"
            class="btn btn-primary btn-sm"
            type="button"
            :disabled="busy"
            @click="askSubmit"
          >
            <AppIcon name="send" :size="15" />{{ offering.state === 'REOPENED' ? '提交更正成绩' : '提交审核' }}
          </button>
        </div>
      </div>

      <div v-if="visibleRows.length" class="table-wrap grade-table-wrap">
        <table class="data-table grade-table">
          <thead>
            <tr>
              <th>学生</th>
              <th class="score-col">平时成绩 <small>{{ offering.usualWeight }}%</small></th>
              <th class="score-col">期中成绩 <small>{{ offering.midtermWeight }}%</small></th>
              <th class="score-col">期末成绩 <small>{{ offering.finalWeight }}%</small></th>
              <th class="num">总评</th>
              <th class="num">绩点</th>
              <th>等级</th>
              <th>考务状态</th>
              <th>成绩状态</th>
              <th class="num">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in visibleRows" :key="row.id" :class="{ 'row-dirty': row.dirty, 'row-readonly': !canEdit(row) }">
              <td class="nowrap">
                <div class="student-cell">
                  <span class="student-avatar">{{ row.studentName.slice(0, 1) }}</span>
                  <div><span class="cell-main">{{ row.studentName }}</span><span class="cell-sub mono">{{ row.studentNo }}</span></div>
                </div>
              </td>
              <td>
                <input
                  v-model="row.edit.usual"
                  class="input input-sm score-input"
                  type="number"
                  min="0"
                  max="100"
                  step="0.1"
                  inputmode="decimal"
                  :disabled="scoreInputsDisabled(row)"
                  :placeholder="row.edit.examStatus === 'NORMAL' ? '—' : '免填'"
                  :aria-label="`${row.studentName} 平时成绩`"
                  @input="onScoreInput(row)"
                />
              </td>
              <td>
                <input
                  v-model="row.edit.midterm"
                  class="input input-sm score-input"
                  type="number"
                  min="0"
                  max="100"
                  step="0.1"
                  inputmode="decimal"
                  :disabled="scoreInputsDisabled(row)"
                  :placeholder="row.edit.examStatus === 'NORMAL' ? '—' : '免填'"
                  :aria-label="`${row.studentName} 期中成绩`"
                  @input="onScoreInput(row)"
                />
              </td>
              <td>
                <input
                  v-model="row.edit.final"
                  class="input input-sm score-input"
                  type="number"
                  min="0"
                  max="100"
                  step="0.1"
                  inputmode="decimal"
                  :disabled="scoreInputsDisabled(row)"
                  :placeholder="row.edit.examStatus === 'NORMAL' ? '—' : '免填'"
                  :aria-label="`${row.studentName} 期末成绩`"
                  @input="onScoreInput(row)"
                />
              </td>
              <td class="num"><span class="total-score" :class="scoreTone(row.totalScore)">{{ formatScore(row.totalScore) }}</span></td>
              <td class="num">{{ row.gradePoint === null || row.gradePoint === undefined ? '—' : formatNumber(row.gradePoint, 1) }}</td>
              <td>
                <span v-if="row.letterGrade" class="letter-badge" :class="`letter-${row.letterGrade}`">{{ row.letterGrade }}</span>
                <span v-else class="muted">—</span>
              </td>
              <td>
                <select
                  v-model="row.edit.examStatus"
                  class="select input-sm exam-select"
                  :disabled="!canEdit(row) || row.saving"
                  :aria-label="`${row.studentName} 考务状态`"
                  @change="onExamChange(row)"
                >
                  <option v-for="(label, value) in examStatusLabels" :key="value" :value="value">{{ label }}</option>
                </select>
              </td>
              <td>
                <StatusBadge type="grade" :value="row.status" />
                <span v-if="row.dirty" class="cell-sub dirty-hint">有未保存修改</span>
              </td>
              <td>
                <div class="row-actions">
                  <button
                    v-if="canEdit(row)"
                    class="btn btn-sm"
                    :class="row.dirty ? 'btn-primary' : 'btn-ghost'"
                    type="button"
                    :disabled="!row.dirty || row.saving || savingAll"
                    @click="saveRow(row)"
                  >
                    <span v-if="row.saving" class="spinner spinner-light"></span>
                    <AppIcon v-else name="save" :size="14" />{{ row.saving ? '保存中' : '保存' }}
                  </button>
                  <span v-else class="lock-note"><AppIcon name="lock" :size="13" />只读</span>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <EmptyState v-else-if="!rows.length" icon="users" title="教学班暂无学生名单" text="该授课班级可能没有在籍学生，请联系教务管理员核对班级与学生档案。" />
      <EmptyState v-else icon="search" title="没有匹配的学生" text="调整学号或姓名筛选关键词后重试。" />

      <div v-if="rows.length" class="grade-footnote">
        <span><AppIcon name="info" :size="14" />正常考务的学生需三项成绩齐全才可提交审核；缓考可暂缺成绩，缺考与违纪无需录入分数。</span>
        <span>共 {{ rows.length }} 名学生</span>
      </div>
    </section>

    <section class="card card-pad">
      <div class="card-header">
        <div>
          <h3 class="card-title"><AppIcon name="clock" :size="18" />流转记录</h3>
          <p class="card-subtitle">新建、提交、审核、发布与复查处理都会留下记录</p>
        </div>
        <span class="muted small">共 {{ logs.length }} 条</span>
      </div>
      <div v-if="logs.length" class="timeline entry-timeline">
        <div v-for="log in logs" :key="log.id" class="timeline-item">
          <span class="timeline-dot" :class="{ 'dot-accent': ['PUBLISH', 'CREATE'].includes(log.action), 'dot-danger': ['REJECT', 'APPEAL_REJECT'].includes(log.action) }"></span>
          <div class="timeline-body">
            <div class="timeline-head">
              <strong>{{ auditActionLabels[log.action] || log.action }} · {{ log.operatorName }}</strong>
              <span class="timeline-time">{{ formatDateTime(log.createdAt) }}</span>
            </div>
            <p>{{ log.detail }}</p>
          </div>
        </div>
      </div>
      <p v-else class="muted small">暂无流转记录。</p>
    </section>
  </div>

  <ConfirmDialog
    :open="confirmDialog.open"
    :title="offering?.state === 'REOPENED' ? '提交更正成绩' : '提交成绩审核'"
    :message="`确认提交「${offering?.courseName || ''} · ${offering?.className || ''}」的 ${draftCount} 条${offering?.state === 'REOPENED' ? '更正' : '草稿'}成绩吗？提交后成绩将被锁定，教务审核期间无法修改。`"
    :confirm-text="offering?.state === 'REOPENED' ? '提交更正成绩' : '提交审核'"
    :loading="confirmDialog.loading"
    @cancel="closeConfirm"
    @confirm="submitGrades"
  >
    <template #icon><AppIcon name="send" :size="19" /></template>
    <div class="submit-recap">
      <span><AppIcon name="check" :size="14" />待提交 {{ draftCount }} 条</span>
      <span><AppIcon name="lock" :size="14" />提交后锁定，等待教务处理</span>
    </div>
  </ConfirmDialog>
</template>

<style scoped>
.entry-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: -4px;
}

.back-link {
  margin-left: -8px;
  color: var(--ink-700);
  font-weight: 600;
}

.entry-hero {
  padding: 23px 25px 19px;
  background:
    radial-gradient(440px 220px at 98% 0%, rgba(193, 118, 70, 0.12), transparent 65%),
    var(--surface);
}

.entry-hero-main .entry-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.course-code {
  display: inline-block;
  padding: 2px 8px;
  color: var(--ink-500);
  font-family: var(--font-mono);
  font-size: 11px;
  background: var(--green-soft);
  border-radius: 6px;
}

.entry-hero h2 {
  margin-top: 8px;
  color: var(--ink);
  font-size: clamp(22px, 2.4vw, 28px);
  font-weight: 750;
  letter-spacing: 0.01em;
  line-height: 1.35;
}

.entry-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  margin-top: 8px;
  color: var(--muted);
  font-size: 12px;
}

.entry-meta span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.weights {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 17px;
}

.weight-chip {
  display: flex;
  align-items: baseline;
  gap: 7px;
  padding: 6px 11px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 9px;
}

.weight-chip span {
  color: var(--muted);
  font-size: 10.5px;
}

.weight-chip strong {
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 13px;
  font-weight: 650;
}

.flow-bar {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0;
  margin-top: 20px;
  padding-top: 17px;
  border-top: 1px dashed var(--line);
}

.flow-step {
  position: relative;
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding-right: 12px;
  color: var(--muted-2);
}

.flow-step:not(:last-child)::after {
  position: absolute;
  top: 12px;
  right: 12px;
  left: 40px;
  height: 1px;
  content: "";
  background: var(--line);
}

.flow-dot {
  position: relative;
  z-index: 1;
  display: grid;
  flex: 0 0 auto;
  width: 24px;
  height: 24px;
  place-items: center;
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 600;
  background: var(--surface);
  border: 1px solid var(--line-strong);
  border-radius: 50%;
}

.flow-step strong {
  display: block;
  color: var(--muted);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.9;
}

.flow-step small {
  display: block;
  margin-top: 1px;
  font-size: 10px;
}

.flow-step.active .flow-dot {
  color: #fffaf0;
  background: var(--ink);
  border-color: var(--ink);
  box-shadow: 0 0 0 4px rgba(21, 58, 50, 0.09);
}

.flow-step.active strong {
  color: var(--ink);
  font-weight: 650;
}

.flow-step.active small {
  color: var(--accent-strong);
}

.flow-step.done .flow-dot {
  color: var(--green);
  background: var(--green-soft);
  border-color: #b6d8c8;
}

.flow-step.done::after {
  background: #c7dfd2;
}

.flow-step.done strong {
  color: var(--ink-700);
}

.remark-time {
  margin-left: 8px;
  color: var(--muted);
  font-size: 11px;
  white-space: nowrap;
}

.summary-card .card-header {
  padding: 0;
}

.summary-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}

.summary-metrics {
  display: flex;
  gap: 0;
  overflow: hidden;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.summary-metrics > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 88px;
  padding: 8px 14px;
  border-right: 1px solid var(--line);
}

.summary-metrics > div:last-child {
  border-right: 0;
}

.summary-metrics span {
  color: var(--muted);
  font-size: 10px;
}

.summary-metrics strong {
  color: var(--ink);
  font-size: 18px;
  font-weight: 700;
  line-height: 1.35;
  font-variant-numeric: tabular-nums;
}

.summary-body {
  margin-top: 19px;
  padding-top: 16px;
  border-top: 1px dashed var(--line);
}

.grade-toolbar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 20px 24px 16px;
}

.grade-toolbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.grade-search {
  min-width: 185px;
}

.grade-table-wrap {
  border: 0;
  border-top: 1px solid var(--line);
  border-radius: 0;
  box-shadow: none;
}

.grade-table {
  min-width: 1080px;
}

.grade-table th {
  padding: 10px 12px;
  font-size: 10px;
}

.grade-table th small {
  display: block;
  margin-top: 1px;
  color: var(--muted-2);
  font-size: 9px;
  font-weight: 400;
}

.grade-table td {
  padding: 10px 12px;
}

.grade-table th.score-col {
  min-width: 100px;
}

.student-cell {
  display: flex;
  align-items: center;
  gap: 9px;
}

.student-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 31px;
  height: 31px;
  place-items: center;
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 13px;
  font-weight: 650;
  background: var(--green-soft);
  border-radius: 9px;
}

.score-input {
  width: 82px;
  padding: 7px 8px;
  text-align: center;
  font-variant-numeric: tabular-nums;
  border-radius: 8px;
}

.score-input:disabled {
  color: var(--ink-700);
  background: #f5f1e9;
  border-color: transparent;
  opacity: 1;
  -webkit-text-fill-color: var(--ink-700);
}

.exam-select {
  width: 90px;
  padding-left: 8px;
  padding-right: 24px;
  font-size: 11.5px;
  background-position: right 6px center;
  border-radius: 8px;
}

.total-score {
  display: inline-block;
  min-width: 42px;
  font-size: 15px;
  font-weight: 700;
}

.row-dirty {
  background: #fffaf2 !important;
}

.row-dirty td:first-child {
  box-shadow: inset 3px 0 0 var(--accent);
}

.dirty-hint {
  color: var(--accent-strong);
  font-size: 10px;
}

.lock-note {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--muted-2);
  font-size: 11px;
  white-space: nowrap;
}

.grade-footnote {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 12px 24px 15px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.65;
  border-top: 1px solid var(--line);
}

.grade-footnote span:first-child {
  display: inline-flex;
  align-items: flex-start;
  gap: 6px;
  max-width: 760px;
}

.grade-footnote .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
}

.entry-timeline {
  margin-top: 17px;
}

.submit-recap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 12px;
  padding-top: 11px;
  color: var(--muted);
  font-size: 11px;
  border-top: 1px dashed var(--line);
}

.submit-recap span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.submit-recap .app-icon {
  color: var(--ink-500);
}

@media (max-width: 700px) {
  .entry-hero {
    padding: 19px 16px 17px;
  }

  .flow-step small {
    display: none;
  }

  .flow-step strong {
    font-size: 11px;
  }

  .flow-step:not(:last-child)::after {
    left: 34px;
  }

  .summary-metrics {
    width: 100%;
  }

  .summary-metrics > div {
    flex: 1;
    min-width: 0;
    padding: 8px 10px;
  }

  .summary-metrics strong {
    font-size: 16px;
  }

  .grade-toolbar {
    padding: 17px 16px 13px;
  }

  .grade-toolbar-actions {
    width: 100%;
  }

  .grade-search {
    flex: 1;
    min-width: 0;
  }

  .remark-time {
    display: block;
    margin: 4px 0 0;
  }
}
</style>
