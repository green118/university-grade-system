<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import EmptyState from '../../components/EmptyState.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'
import {
  appealStatusLabels,
  categoryLabels,
  categoryTone,
  examStatusLabels,
  formatCredits,
  formatDateTime,
  formatNumber,
  formatScore,
  scoreTone,
} from '../../utils/format'

const terms = ref([])
const termId = ref('')
const grades = ref([])
const appeals = ref([])
const loading = ref(true)
const error = ref('')

const summary = computed(() => {
  const rows = grades.value
  const numeric = rows.filter((row) => row.totalScore !== null && row.totalScore !== undefined)
  const average = numeric.length
    ? numeric.reduce((sum, row) => sum + Number(row.totalScore), 0) / numeric.length
    : null
  const gpRows = rows.filter((row) => row.gradePoint !== null && row.gradePoint !== undefined)
  const credits = gpRows.reduce((sum, row) => sum + Number(row.credits), 0)
  const weighted = gpRows.reduce((sum, row) => sum + Number(row.gradePoint) * Number(row.credits), 0)
  const earned = rows.filter((row) => row.totalScore !== null && Number(row.totalScore) >= 60)
    .reduce((sum, row) => sum + Number(row.credits), 0)
  return {
    count: rows.length,
    average,
    gpa: credits > 0 ? weighted / credits : null,
    earned,
  }
})

async function loadGrades() {
  loading.value = true
  error.value = ''
  try {
    const [gradeData, appealData] = await Promise.all([
      http.get('/student/grades', { termId: termId.value || undefined }),
      http.get('/student/appeals'),
    ])
    grades.value = gradeData || []
    appeals.value = appealData || []
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadTerms() {
  try {
    terms.value = await http.get('/common/terms')
  } catch (err) {
    // 学期筛选为可选，加载失败不阻断成绩展示
  }
}

const modal = reactive({ open: false, grade: null })
const appealForm = reactive({ reason: '' })
const appealError = ref('')
const submitting = ref(false)

function appealsOfGrade(gradeId) {
  return appeals.value.filter((item) => item.gradeId === gradeId)
}

function activeAppealOf(gradeId) {
  return appealsOfGrade(gradeId).find((item) => item.status === 'PENDING') || null
}

function latestAppealOf(gradeId) {
  return appealsOfGrade(gradeId)[0] || null
}

const modalAppeal = computed(() => {
  if (!modal.grade) return null
  return activeAppealOf(modal.grade.gradeId) || latestAppealOf(modal.grade.gradeId)
})
const modalHasActiveAppeal = computed(() => Boolean(modal.grade && activeAppealOf(modal.grade.gradeId)))

const previousAppealTitle = computed(() => {
  const appeal = modalAppeal.value
  if (!appeal) return ''
  if (appeal.status === 'REJECTED') return '上次申请已驳回 · 维持原成绩'
  if (appeal.status === 'ACCEPTED') {
    if (appeal.gradeStatus === 'PUBLISHED') return '上次复查已受理并更正 · 成绩已重新发布'
    if (appeal.gradeStatus === 'SUBMITTED') return '上次复查已受理 · 教师已提交更正，待教务审核'
    return '上次复查已受理 · 等待教师更正后重新发布'
  }
  return ''
})

function openGrade(row) {
  modal.grade = row
  modal.open = true
  appealForm.reason = ''
  appealError.value = ''
}

function closeModal() {
  if (submitting.value) return
  modal.open = false
}

async function submitAppeal() {
  appealError.value = ''
  if (!modal.grade) return
  if (appealForm.reason.trim().length < 5) {
    appealError.value = '请至少用 5 个字说明申请复查的具体理由'
    return
  }
  submitting.value = true
  try {
    const created = await http.post('/student/appeals', {
      gradeId: modal.grade.gradeId,
      reason: appealForm.reason.trim(),
    })
    appeals.value = [created, ...appeals.value]
    appealForm.reason = ''
    notify.success('复查申请已提交，请耐心等待教务处理')
  } catch (err) {
    appealError.value = err.message
  } finally {
    submitting.value = false
  }
}

function componentText(score, weight) {
  if (score === null || score === undefined) return '—'
  return `${formatScore(score)} × ${weight}% = ${(Number(score) * Number(weight) / 100).toFixed(1)}`
}

onMounted(async () => {
  await Promise.all([loadTerms(), loadGrades()])
})
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="row wrap">
        <span class="field-label"><AppIcon name="calendar" :size="15" />查询学期</span>
        <select v-model="termId" class="select input-sm term-select" aria-label="选择查询学期" @change="loadGrades">
          <option value="">全部学期</option>
          <option v-for="term in terms" :key="term.id" :value="term.id">{{ term.name }}{{ term.current ? '（当前学期）' : '' }}</option>
        </select>
        <span class="muted small">仅展示教务处已正式发布的成绩</span>
      </div>
      <button class="btn btn-ghost" type="button" :disabled="loading" @click="loadGrades"><AppIcon name="refresh" :size="16" />刷新</button>
    </div>

    <div v-if="!loading && !error && grades.length" class="grade-summary">
      <div><span>已发布课程</span><strong>{{ summary.count }}<small> 门</small></strong></div>
      <div><span>加权平均分</span><strong>{{ formatNumber(summary.average, 1) }}<small> 分</small></strong></div>
      <div><span>加权绩点</span><strong>{{ formatNumber(summary.gpa, 2) }}<small> / 5.0</small></strong></div>
      <div><span>已获学分</span><strong>{{ formatCredits(summary.earned) }}<small> 学分</small></strong></div>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载成绩…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="成绩加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="loadGrades">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!grades.length" class="card card-pad">
      <EmptyState icon="award" title="该学期暂无已发布成绩" text="成绩由任课教师录入、教务处审核发布后才会出现在这里。可以切换至其他学期查看历史成绩。">
        <button v-if="termId" class="btn btn-ghost" type="button" @click="termId = ''; loadGrades()">查看全部学期</button>
      </EmptyState>
    </div>

    <div v-else class="table-wrap">
      <table class="data-table grade-list-table">
        <thead>
          <tr>
            <th>课程</th>
            <th>学期</th>
            <th>任课教师</th>
            <th class="num">学分</th>
            <th class="num">平时</th>
            <th class="num">期中</th>
            <th class="num">期末</th>
            <th class="num">总评</th>
            <th class="num">绩点</th>
            <th>等级</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in grades" :key="row.gradeId">
            <td class="wrap-cell">
              <div class="row wrap course-title-row">
                <span class="cell-main">{{ row.courseName }}</span>
                <span class="badge" :class="`badge-${categoryTone[row.category] || 'muted'}`">{{ categoryLabels[row.category] || row.category }}</span>
              </div>
              <span class="cell-sub">{{ row.courseCode }}</span>
            </td>
            <td class="nowrap small muted">{{ row.termName }}</td>
            <td class="nowrap">{{ row.teacherName }}</td>
            <td class="num">{{ formatCredits(row.credits) }}</td>
            <td class="num">{{ formatScore(row.usualScore) }}</td>
            <td class="num">{{ formatScore(row.midtermScore) }}</td>
            <td class="num">{{ formatScore(row.finalScore) }}</td>
            <td class="num"><span class="score total" :class="scoreTone(row.totalScore)">{{ formatScore(row.totalScore) }}</span></td>
            <td class="num">{{ row.gradePoint === null || row.gradePoint === undefined ? '—' : formatNumber(row.gradePoint, 1) }}</td>
            <td>
              <span v-if="row.letterGrade" class="letter-badge" :class="`letter-${row.letterGrade}`">{{ row.letterGrade }}</span>
              <span v-else class="muted">—</span>
            </td>
            <td>
              <div class="row-actions">
                <button class="btn btn-ghost btn-sm" type="button" @click="openGrade(row)">
                  <AppIcon name="eye" :size="15" />详情{{ activeAppealOf(row.gradeId) ? ' · 复查中' : '' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <p class="list-note">
      <AppIcon name="info" :size="14" />
      对某门课程的成绩有疑问？点击对应行的“详情”，查看成绩构成后可在弹窗内提交复查申请。缓考课程待成绩录入发布后再申请。
    </p>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.grade ? `${modal.grade.courseName} · 成绩详情` : '成绩详情'"
    :subtitle="modal.grade ? `${modal.grade.courseCode} · ${modal.grade.termName} · ${modal.grade.teacherName} 老师` : ''"
    size="md"
    @close="closeModal"
  >
    <div v-if="modal.grade" class="stack">
      <div class="grade-hero" :class="`grade-${modal.grade.letterGrade || 'N'}`">
        <div class="grade-hero-main">
          <span class="hero-label">课程总评</span>
          <strong :class="scoreTone(modal.grade.totalScore)">{{ formatScore(modal.grade.totalScore) }}</strong>
          <small>
            {{ modal.grade.examStatus !== 'NORMAL' ? `${examStatusLabels[modal.grade.examStatus]} · ` : '' }}绩点 {{ modal.grade.gradePoint === null || modal.grade.gradePoint === undefined ? '—' : formatNumber(modal.grade.gradePoint, 1) }}
          </small>
        </div>
        <div class="grade-hero-letter">
          <span v-if="modal.grade.letterGrade">{{ modal.grade.letterGrade }}</span>
          <small>{{ modal.grade.letterGrade ? '等级' : '暂无等级' }}</small>
        </div>
      </div>

      <div v-if="modal.grade.examStatus !== 'NORMAL'" class="alert alert-warning">
        <AppIcon name="info" :size="16" />
        <span v-if="modal.grade.examStatus === 'DEFERRED'">该课程为缓考，总评、绩点与等级暂未生成，将在补考成绩录入发布后更新。</span>
        <span v-else>{{ examStatusLabels[modal.grade.examStatus] }}按 0 分计入总评，绩点为 0，等级为 F。</span>
      </div>

      <div class="breakdown">
        <div class="breakdown-head">
          <strong>成绩构成</strong>
          <span class="muted small">总评保留 1 位小数</span>
        </div>
        <div class="breakdown-row">
          <span>平时成绩 <small>权重 {{ modal.grade.usualWeight }}%</small></span>
          <strong>{{ componentText(modal.grade.usualScore, modal.grade.usualWeight) }}</strong>
        </div>
        <div class="breakdown-row">
          <span>期中成绩 <small>权重 {{ modal.grade.midtermWeight }}%</small></span>
          <strong>{{ componentText(modal.grade.midtermScore, modal.grade.midtermWeight) }}</strong>
        </div>
        <div class="breakdown-row">
          <span>期末成绩 <small>权重 {{ modal.grade.finalWeight }}%</small></span>
          <strong>{{ componentText(modal.grade.finalScore, modal.grade.finalWeight) }}</strong>
        </div>
      </div>

      <div class="meta-grid">
        <div><span>课程学分</span><strong>{{ formatCredits(modal.grade.credits) }} 学分</strong></div>
        <div><span>课程类别</span><strong>{{ categoryLabels[modal.grade.category] || modal.grade.category }}</strong></div>
        <div><span>成绩状态</span><strong>{{ modal.grade.status === 'PUBLISHED' ? '已发布' : modal.grade.status }}</strong></div>
        <div><span>发布日期</span><strong>{{ formatDateTime(modal.grade.publishedAt) }}</strong></div>
      </div>

      <section class="appeal-section">
        <div class="row between appeal-head">
          <h4><AppIcon name="message" :size="16" />成绩复查</h4>
          <StatusBadge v-if="modalAppeal" type="appeal" :value="modalAppeal.status" />
        </div>

        <div v-if="modalAppeal && modalHasActiveAppeal" class="appeal-result" :class="modalAppeal.status === 'ACCEPTED' ? 'result-accepted' : 'result-pending'">
          <div class="result-head">
            <strong>{{ modalAppeal.status === 'PENDING' ? '复查申请已提交，等待教务处处理' : '复查已受理，等待任课教师更正' }}</strong>
            <small>{{ formatDateTime(modalAppeal.createdAt) }} 申请</small>
          </div>
          <p class="result-reason">申请理由：{{ modalAppeal.reason }}</p>
          <p v-if="modalAppeal.reply" class="result-reply">教务意见：{{ modalAppeal.reply }}</p>
          <p v-if="modalAppeal.status === 'ACCEPTED'" class="result-note">
            该成绩已退回任课教师更正。教师重新提交、教务处审核发布后，这里将展示更新后的成绩。同一成绩不能重复提交申请。
          </p>
        </div>

        <template v-else>
          <div
            v-if="modalAppeal && ['REJECTED', 'ACCEPTED'].includes(modalAppeal.status)"
            class="appeal-result appeal-history"
            :class="modalAppeal.status === 'REJECTED' ? 'result-rejected' : 'result-accepted'"
          >
            <div class="result-head">
              <strong>{{ previousAppealTitle }}</strong>
              <small>{{ formatDateTime(modalAppeal.handledAt) }}</small>
            </div>
            <p class="result-reason">申请理由：{{ modalAppeal.reason }}</p>
            <p class="result-reply">教务意见：{{ modalAppeal.reply }}</p>
            <p v-if="modalAppeal.status === 'ACCEPTED' && modalAppeal.gradeStatus === 'PUBLISHED'" class="result-note">
              更正后的成绩已经在本页生效，以上为本次复查的历史记录。
            </p>
          </div>
          <form class="appeal-form" @submit.prevent="submitAppeal">
            <label class="field">
              <span class="field-label">{{ modalAppeal ? '补充理由，再次申请复查' : '申请复查理由' }} <i class="required">*</i></span>
              <textarea
                v-model="appealForm.reason"
                class="textarea"
                maxlength="500"
                :disabled="submitting"
                placeholder="请具体说明需要复核的题目、分数或环节，例如：期末计算题第 3 题得分与预估差距较大，申请复核卷面得分。"
              ></textarea>
              <span class="field-hint">{{ appealForm.reason.length }} / 500 · 请客观、具体地描述疑问，便于教务与任课教师核查。</span>
            </label>
            <div v-if="appealError" class="alert alert-danger"><AppIcon name="alert" :size="15" /><span>{{ appealError }}</span></div>
            <div class="row between appeal-submit-row">
              <span class="muted tiny">提交后可在“复查申请”中跟踪处理进度</span>
              <button class="btn btn-primary btn-sm" type="submit" :disabled="submitting">
                <span v-if="submitting" class="spinner spinner-light"></span>
                <AppIcon v-else name="send" :size="15" />{{ submitting ? '正在提交…' : '提交复查申请' }}
              </button>
            </div>
          </form>
        </template>
      </section>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="submitting" @click="closeModal">关闭</button>
    </template>
  </BaseModal>
</template>

<style scoped>
.term-select {
  min-width: 225px;
}

.grade-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.grade-summary > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 14px 20px;
  border-right: 1px solid var(--line);
}

.grade-summary > div:last-child {
  border-right: 0;
}

.grade-summary span {
  color: var(--muted);
  font-size: 11px;
}

.grade-summary strong {
  color: var(--ink);
  font-size: 24px;
  font-weight: 750;
  line-height: 1.35;
  font-variant-numeric: tabular-nums;
}

.grade-summary small {
  color: var(--muted);
  font-size: 11px;
  font-weight: 500;
}

.grade-list-table {
  min-width: 1080px;
}

.grade-list-table td {
  padding-top: 12px;
  padding-bottom: 12px;
  font-size: 12.5px;
}

.grade-list-table th {
  padding-top: 11px;
  padding-bottom: 11px;
  font-size: 10.5px;
}

.grade-list-table .total {
  font-size: 15px;
}

.course-title-row {
  gap: 6px;
}

.list-note {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.7;
}

.list-note .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
  color: var(--ink-500);
}

.grade-hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 17px 19px;
  background: linear-gradient(120deg, #f4eee3, #faf7f1);
  border: 1px solid var(--line);
  border-radius: 15px;
}

.grade-hero-main {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.hero-label {
  color: var(--muted);
  font-size: 10.5px;
}

.grade-hero-main strong {
  margin-top: 2px;
  font-size: 38px;
  font-weight: 750;
  letter-spacing: -0.02em;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}

.grade-hero-main small {
  margin-top: 4px;
  color: var(--muted);
  font-size: 11px;
}

.grade-hero-letter {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 58px;
  height: 58px;
  background: #fffdf8;
  border: 1px solid var(--line);
  border-radius: 15px;
}

.grade-hero-letter span {
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 25px;
  font-weight: 700;
  line-height: 1.1;
}

.grade-hero-letter small {
  margin-top: 2px;
  color: var(--muted);
  font-size: 9px;
}

.breakdown {
  padding: 13px 15px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.breakdown-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 5px;
}

.breakdown-head strong {
  color: var(--ink);
  font-size: 12px;
  font-weight: 650;
}

.breakdown-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 7px 0;
  border-bottom: 1px dashed #ebe4d7;
  font-size: 12px;
}

.breakdown-row:last-child {
  border-bottom: 0;
  padding-bottom: 1px;
}

.breakdown-row span {
  color: var(--muted);
}

.breakdown-row small {
  margin-left: 4px;
  color: var(--muted-2);
  font-size: 10.5px;
}

.breakdown-row strong {
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 11.5px;
  font-weight: 600;
  text-align: right;
}

.meta-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  overflow: hidden;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 11px;
}

.meta-grid > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 8px 10px;
  background: var(--surface-soft);
}

.meta-grid span {
  color: var(--muted);
  font-size: 9.5px;
}

.meta-grid strong {
  color: var(--ink);
  font-size: 11px;
  font-weight: 600;
}

.appeal-section {
  padding-top: 3px;
  border-top: 1px solid var(--line);
}

.appeal-head {
  margin: 12px 0 10px;
}

.appeal-head h4 {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
}

.appeal-result {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 14px;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.result-pending {
  background: #fbf6ec;
  border-color: #eadcc7;
}

.result-accepted {
  background: #f2f9f5;
  border-color: #cfe4d8;
}

.result-rejected {
  background: #fdf6f4;
  border-color: #ecd8d3;
}

.appeal-history {
  margin-bottom: 12px;
}

.result-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}

.result-head strong {
  color: var(--ink);
  font-size: 12px;
  font-weight: 650;
}

.result-head small {
  color: var(--muted);
  font-size: 10px;
  white-space: nowrap;
}

.result-reason,
.result-reply,
.result-note {
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.7;
  overflow-wrap: anywhere;
}

.result-note {
  color: var(--green);
}

.appeal-form {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.appeal-form .textarea {
  min-height: 88px;
}

.appeal-submit-row {
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

@media (max-width: 700px) {
  .grade-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .grade-summary > div:nth-child(2) {
    border-right: 0;
  }

  .grade-summary > div:nth-child(-n + 2) {
    border-bottom: 1px solid var(--line);
  }

  .meta-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .term-select {
    flex: 1;
    min-width: 0;
  }
}
</style>
