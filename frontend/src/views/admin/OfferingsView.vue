<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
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

const offerings = ref([])
const terms = ref([])
const classes = ref([])
const courses = ref([])
const teachers = ref([])
const loading = ref(true)
const loadError = ref('')

const filters = reactive({ termId: '', keyword: '' })
const activeState = ref(typeof route.query.state === 'string' ? route.query.state : '')
const savedState = ref(activeState.value)

const stateTabs = [
  { value: '', label: '全部' },
  { value: 'SUBMITTED', label: '待审核' },
  { value: 'DRAFT', label: '待录入' },
  { value: 'REOPENED', label: '更正中' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'EMPTY', label: '无名单' },
]

const stateCounts = computed(() => {
  const counts = { '': offerings.value.length }
  for (const item of offerings.value) counts[item.state] = (counts[item.state] || 0) + 1
  return counts
})

const visibleOfferings = computed(() => (
  activeState.value ? offerings.value.filter((item) => item.state === activeState.value) : offerings.value
))

const sortedTerms = computed(() => [...terms.value].sort((a, b) => Number(b.current) - Number(a.current)))

function readQueryState() {
  const incoming = typeof route.query.state === 'string' ? route.query.state : ''
  activeState.value = incoming
}

watch(() => route.query.state, readQueryState)

async function loadOfferings() {
  loading.value = true
  loadError.value = ''
  try {
    offerings.value = await http.get('/admin/offerings', {
      termId: filters.termId || undefined,
      keyword: filters.keyword.trim() || undefined,
    })
    savedState.value = activeState.value
  } catch (err) {
    loadError.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadOptions() {
  try {
    const [termData, classData, courseData, teacherData] = await Promise.all([
      http.get('/common/terms'),
      http.get('/admin/classes'),
      http.get('/admin/courses'),
      http.get('/admin/teachers'),
    ])
    terms.value = termData || []
    classes.value = classData || []
    courses.value = courseData || []
    teachers.value = teacherData || []
  } catch (err) {
    notify.error(`基础选项加载失败：${err.message}`)
  }
}

function resetFilters() {
  filters.termId = ''
  filters.keyword = ''
  activeState.value = ''
  loadOfferings()
}

// ------------------------------------------------------------------ 新建 / 编辑教学班
const formModal = reactive({ open: false, mode: 'create', id: null })
const form = reactive({
  termId: '',
  courseId: '',
  teacherId: '',
  classGroupId: '',
  classroom: '',
  scheduleInfo: '',
  usualWeight: 20,
  midtermWeight: 20,
  finalWeight: 60,
})
const formError = ref('')
const saving = ref(false)
const weightTotal = computed(() => Number(form.usualWeight || 0) + Number(form.midtermWeight || 0) + Number(form.finalWeight || 0))

function openCreate() {
  const current = terms.value.find((term) => term.current) || terms.value[0]
  Object.assign(form, {
    termId: current ? current.id : '',
    courseId: '',
    teacherId: '',
    classGroupId: '',
    classroom: '',
    scheduleInfo: '',
    usualWeight: 20,
    midtermWeight: 20,
    finalWeight: 60,
  })
  formError.value = ''
  formModal.mode = 'create'
  formModal.id = null
  formModal.open = true
}

function openEdit(row) {
  Object.assign(form, {
    termId: row.termId,
    courseId: row.courseId,
    teacherId: row.teacherId,
    classGroupId: row.classGroupId,
    classroom: row.classroom,
    scheduleInfo: row.scheduleInfo,
    usualWeight: row.usualWeight,
    midtermWeight: row.midtermWeight,
    finalWeight: row.finalWeight,
  })
  formError.value = ''
  formModal.mode = 'edit'
  formModal.id = row.id
  formModal.open = true
}

function closeForm() {
  if (saving.value) return
  formModal.open = false
}

async function saveOffering() {
  formError.value = ''
  if (!form.termId || !form.courseId || !form.teacherId || !form.classGroupId) {
    formError.value = '请完整选择学期、课程、任课教师和授课班级'
    return
  }
  if (!form.classroom.trim() || !form.scheduleInfo.trim()) {
    formError.value = '请填写上课教室与上课安排'
    return
  }
  if (weightTotal.value !== 100) {
    formError.value = '平时、期中、期末成绩权重之和必须等于 100%'
    return
  }
  saving.value = true
  try {
    const payload = {
      termId: Number(form.termId),
      courseId: Number(form.courseId),
      teacherId: Number(form.teacherId),
      classGroupId: Number(form.classGroupId),
      classroom: form.classroom.trim(),
      scheduleInfo: form.scheduleInfo.trim(),
      usualWeight: Number(form.usualWeight),
      midtermWeight: Number(form.midtermWeight),
      finalWeight: Number(form.finalWeight),
    }
    if (formModal.mode === 'create') {
      await http.post('/admin/offerings', payload)
      notify.success('教学班已创建，并已为授课班级在籍学生初始化成绩记录')
    } else {
      await http.put(`/admin/offerings/${formModal.id}`, payload)
      notify.success('教学班安排已更新')
    }
    formModal.open = false
    await loadOfferings()
  } catch (err) {
    formError.value = err.message
  } finally {
    saving.value = false
  }
}

// ------------------------------------------------------------------ 教学班详情与审核
const detail = reactive({ open: false, id: null, offering: null, logs: [], grades: [], loading: false, error: '' })
const rejectOpen = ref(false)
const rejectRemark = ref('')
const rejectError = ref('')
const publishing = ref(false)

async function reloadDetail() {
  if (detail.id == null) return
  detail.loading = true
  detail.error = ''
  try {
    const [detailData, gradeData] = await Promise.all([
      http.get(`/admin/offerings/${detail.id}`),
      http.get(`/admin/offerings/${detail.id}/grades`),
    ])
    detail.offering = detailData.offering
    detail.logs = detailData.logs || []
    detail.grades = gradeData || []
    if (detail.offering.state !== 'SUBMITTED') rejectOpen.value = false
  } catch (err) {
    detail.error = err.message
  } finally {
    detail.loading = false
  }
}

async function openDetail(row) {
  detail.open = true
  detail.id = row.id
  detail.offering = null
  detail.logs = []
  detail.grades = []
  rejectOpen.value = false
  rejectRemark.value = ''
  rejectError.value = ''
  await reloadDetail()
}

function closeDetail() {
  if (publishing.value) return
  detail.open = false
}

function askPublish(row) {
  confirmDialog.type = 'publish'
  confirmDialog.open = true
  confirmDialog.title = '审核通过并发布成绩'
  confirmDialog.message = `确认发布「${row.courseName} · ${row.className}」待审核的 ${row.submittedCount} 条成绩吗？发布后学生即可查询，成绩如需修改须经复查流程。`
  confirmDialog.danger = false
  confirmDialog.confirmText = '确认发布'
  confirmDialog.offering = row
  confirmDialog.loading = false
}

function beginReject() {
  rejectOpen.value = true
  rejectRemark.value = ''
  rejectError.value = ''
}

async function submitReject() {
  rejectError.value = ''
  if (!rejectRemark.value.trim()) {
    rejectError.value = '请填写退回原因，便于任课教师修改'
    return
  }
  publishing.value = true
  try {
    await http.post(`/admin/offerings/${detail.id}/reject`, { remark: rejectRemark.value.trim() })
    notify.success('成绩已退回任课教师，教师可修改后重新提交')
    rejectOpen.value = false
    await Promise.all([reloadDetail(), loadOfferings()])
  } catch (err) {
    rejectError.value = err.message
  } finally {
    publishing.value = false
  }
}

// ------------------------------------------------------------------ 删除与确认
const confirmDialog = reactive({
  open: false,
  type: '',
  title: '',
  message: '',
  confirmText: '确认',
  danger: false,
  offering: null,
  loading: false,
})

function askDelete(row) {
  confirmDialog.type = 'delete'
  confirmDialog.open = true
  confirmDialog.title = '删除教学班'
  confirmDialog.message = `确定删除「${row.courseName} · ${row.className}」吗？该教学班下尚未提交的 ${row.draftCount} 条草稿成绩及操作记录将一并删除，且无法恢复。`
  confirmDialog.danger = true
  confirmDialog.confirmText = '删除教学班'
  confirmDialog.offering = row
  confirmDialog.loading = false
}

function closeConfirm() {
  if (confirmDialog.loading) return
  confirmDialog.open = false
}

async function runConfirm() {
  const row = confirmDialog.offering
  if (!row) return
  confirmDialog.loading = true
  try {
    if (confirmDialog.type === 'publish') {
      await http.post(`/admin/offerings/${row.id}/publish`)
      notify.success('成绩已发布，学生现在可以查询')
      if (detail.open && detail.id === row.id) await reloadDetail()
    } else if (confirmDialog.type === 'delete') {
      await http.delete(`/admin/offerings/${row.id}`)
      notify.success('教学班已删除')
      if (detail.open && detail.id === row.id) detail.open = false
    }
    confirmDialog.open = false
    await loadOfferings()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

onMounted(async () => {
  await Promise.all([loadOptions(), loadOfferings()])
})
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="filter-pills" aria-label="按成绩状态筛选">
        <button
          v-for="tab in stateTabs"
          :key="tab.value"
          class="chip"
          :class="{ active: activeState === tab.value }"
          type="button"
          @click="activeState = tab.value"
        >
          {{ tab.label }}
          <span class="chip-count">{{ stateCounts[tab.value] || 0 }}</span>
        </button>
      </div>
      <div class="toolbar-group">
        <form class="row wrap" @submit.prevent="loadOfferings">
          <select v-model="filters.termId" class="select input-sm" aria-label="按学期筛选" @change="loadOfferings">
            <option value="">全部学期</option>
            <option v-for="term in sortedTerms" :key="term.id" :value="term.id">
              {{ term.name }}{{ term.current ? '（当前）' : '' }}
            </option>
          </select>
          <span class="search-box">
            <AppIcon name="search" :size="16" />
            <input v-model="filters.keyword" class="input input-sm" type="search" placeholder="课程、教师或班级" />
          </span>
          <button class="btn btn-ghost btn-sm" type="submit"><AppIcon name="search" :size="15" />查询</button>
          <button v-if="filters.termId || filters.keyword || activeState" class="btn btn-subtle btn-sm" type="button" @click="resetFilters">重置</button>
        </form>
        <button class="btn btn-primary" type="button" @click="openCreate">
          <AppIcon name="plus" :size="17" />新建教学班
        </button>
      </div>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载教学班…</div>

    <div v-else-if="loadError" class="card card-pad">
      <EmptyState icon="alert" title="教学班列表加载失败" :text="loadError">
        <button class="btn btn-primary" type="button" @click="loadOfferings">重新加载</button>
      </EmptyState>
    </div>

    <div v-else-if="!visibleOfferings.length" class="card card-pad">
      <EmptyState
        icon="book-open"
        title="没有符合条件的教学班"
        :text="offerings.length ? '当前筛选状态下没有教学班，试试切换状态或重置筛选。' : '还没有教学班，点击右上角“新建教学班”开始排课。'"
      >
        <button v-if="offerings.length" class="btn btn-ghost" type="button" @click="activeState = ''">查看全部状态</button>
        <button v-else class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="16" />新建教学班</button>
      </EmptyState>
    </div>

    <div v-else class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>课程与教学班</th>
            <th>学期</th>
            <th>任课教师</th>
            <th>成绩构成</th>
            <th>成绩进度</th>
            <th>状态</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in visibleOfferings" :key="row.id">
            <td class="wrap-cell">
              <span class="course-code">{{ row.courseCode }}</span>
              <span class="cell-main">{{ row.courseName }}</span>
              <span class="cell-sub">{{ row.className }} · {{ row.majorName }}</span>
            </td>
            <td class="nowrap">{{ row.termName }}</td>
            <td class="nowrap">{{ row.teacherName }}</td>
            <td class="nowrap">
              <span class="weight-text">平时 {{ row.usualWeight }}% · 期中 {{ row.midtermWeight }}% · 期末 {{ row.finalWeight }}%</span>
              <span class="cell-sub">{{ row.classroom }} · {{ row.scheduleInfo }}</span>
            </td>
            <td class="nowrap">
              <strong class="roster-count">{{ row.totalStudents }}</strong> <span class="muted small">人</span>
              <span class="cell-sub">已发布 {{ row.publishedCount }} · 草稿 {{ row.draftCount }} · 待审 {{ row.submittedCount }}</span>
            </td>
            <td>
              <StatusBadge type="offering" :value="row.state" />
              <span v-if="row.reviewRemark && row.state === 'DRAFT'" class="cell-sub reject-hint">已退回，待修改</span>
            </td>
            <td>
              <div class="row-actions">
                <button class="btn btn-ghost btn-sm" type="button" @click="openDetail(row)">
                  <AppIcon name="eye" :size="15" />{{ row.state === 'SUBMITTED' ? '审核' : '查看' }}
                </button>
                <button
                  v-if="['DRAFT', 'EMPTY', 'REOPENED'].includes(row.state)"
                  class="btn btn-subtle btn-icon"
                  type="button"
                  title="编辑教学班"
                  aria-label="编辑教学班"
                  @click="openEdit(row)"
                >
                  <AppIcon name="edit" :size="16" />
                </button>
                <button
                  v-if="['DRAFT', 'EMPTY'].includes(row.state)"
                  class="btn btn-subtle btn-icon danger-hover"
                  type="button"
                  title="删除教学班"
                  aria-label="删除教学班"
                  @click="askDelete(row)"
                >
                  <AppIcon name="trash" :size="16" />
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <!-- 新建 / 编辑教学班 -->
  <BaseModal
    :open="formModal.open"
    :title="formModal.mode === 'create' ? '新建教学班' : '编辑教学班'"
    :subtitle="formModal.mode === 'create' ? '创建后自动为授课班级的在籍学生初始化成绩记录' : '已有审核或发布成绩时，不能修改学期、课程、教师、班级或权重'"
    size="lg"
    @close="closeForm"
  >
    <form class="stack" @submit.prevent="saveOffering">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">学期 <i class="required">*</i></span>
          <select v-model="form.termId" class="select" :disabled="saving">
            <option value="" disabled>请选择学期</option>
            <option v-for="term in sortedTerms" :key="term.id" :value="term.id">{{ term.name }}{{ term.current ? '（当前学期）' : '' }}</option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">课程 <i class="required">*</i></span>
          <select v-model="form.courseId" class="select" :disabled="saving">
            <option value="" disabled>请选择课程</option>
            <option v-for="course in courses" :key="course.id" :value="course.id">
              {{ course.code }} · {{ course.name }}（{{ formatCredits(course.credits) }} 学分）
            </option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">任课教师 <i class="required">*</i></span>
          <select v-model="form.teacherId" class="select" :disabled="saving">
            <option value="" disabled>请选择教师</option>
            <option v-for="teacher in teachers" :key="teacher.id" :value="teacher.id">
              {{ teacher.name }} · {{ teacher.title }}（{{ teacher.collegeName }}）
            </option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">授课班级 <i class="required">*</i></span>
          <select v-model="form.classGroupId" class="select" :disabled="saving">
            <option value="" disabled>请选择行政班</option>
            <option v-for="item in classes" :key="item.id" :value="item.id">
              {{ item.name }} · {{ item.majorName }}（{{ item.studentCount }} 人）
            </option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">上课教室 <i class="required">*</i></span>
          <input v-model="form.classroom" class="input" maxlength="60" placeholder="例如：博学楼A302" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">上课安排 <i class="required">*</i></span>
          <input v-model="form.scheduleInfo" class="input" maxlength="100" placeholder="例如：周一 1-2节, 周三 3-4节" :disabled="saving" />
        </label>
      </div>

      <div class="weight-panel">
        <div class="weight-head">
          <div>
            <strong>成绩构成权重</strong>
            <p>总评 = 平时 × 权重 + 期中 × 权重 + 期末 × 权重，三项之和必须为 100%</p>
          </div>
          <span class="weight-total" :class="{ bad: weightTotal !== 100 }">合计 {{ weightTotal }}%</span>
        </div>
        <div class="form-grid cols-3">
          <label class="field">
            <span class="field-label">平时成绩权重（%）</span>
            <input v-model.number="form.usualWeight" class="input" type="number" min="0" max="100" step="1" :disabled="saving" />
          </label>
          <label class="field">
            <span class="field-label">期中成绩权重（%）</span>
            <input v-model.number="form.midtermWeight" class="input" type="number" min="0" max="100" step="1" :disabled="saving" />
          </label>
          <label class="field">
            <span class="field-label">期末成绩权重（%）</span>
            <input v-model.number="form.finalWeight" class="input" type="number" min="0" max="100" step="1" :disabled="saving" />
          </label>
        </div>
      </div>

      <div class="alert alert-info">
        <AppIcon name="info" :size="16" />
        <span>
          成绩记录随教学班自动建立。{{ formModal.mode === 'create' ? '授课班级中状态为“在籍”的学生会全部进入名单。' : '若更换授课班级且尚无成绩，系统会按新班级重建草稿名单。' }}
        </span>
      </div>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeForm">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="saveOffering">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />
        {{ saving ? '正在保存…' : (formModal.mode === 'create' ? '创建教学班' : '保存修改') }}
      </button>
    </template>
  </BaseModal>

  <!-- 教学班详情与审核 -->
  <BaseModal :open="detail.open" :title="detail.offering ? `${detail.offering.courseName} · ${detail.offering.className}` : '教学班详情'" subtitle="查看成绩明细、审核流转记录并进行发布或退回" size="xl" @close="closeDetail">
    <div v-if="detail.loading && !detail.offering" class="loading-block"><span class="spinner"></span>正在加载教学班明细…</div>
    <EmptyState v-else-if="detail.error" icon="alert" title="明细加载失败" :text="detail.error">
      <button class="btn btn-primary" type="button" @click="reloadDetail">重新加载</button>
    </EmptyState>
    <div v-else-if="detail.offering" class="stack">
      <div class="detail-summary">
        <div>
          <span class="eyebrow">{{ detail.offering.termName }}</span>
          <div class="row wrap">
            <strong>{{ detail.offering.courseCode }} · {{ detail.offering.courseName }}</strong>
            <span class="badge badge-muted">{{ categoryLabels[detail.offering.category] || detail.offering.category }}</span>
            <StatusBadge type="offering" :value="detail.offering.state" />
          </div>
          <p class="muted small mt-8">
            {{ detail.offering.teacherName }} 老师 · {{ detail.offering.className }}（{{ detail.offering.majorName }}）·
            {{ detail.offering.classroom }} · {{ detail.offering.scheduleInfo }}
          </p>
        </div>
        <div class="detail-stat">
          <span>学生人数</span><strong>{{ detail.offering.totalStudents }}</strong>
        </div>
      </div>

      <div class="detail-meta">
        <div><span>课程学分</span><strong>{{ formatCredits(detail.offering.credits) }}</strong></div>
        <div><span>平时权重</span><strong>{{ detail.offering.usualWeight }}%</strong></div>
        <div><span>期中权重</span><strong>{{ detail.offering.midtermWeight }}%</strong></div>
        <div><span>期末权重</span><strong>{{ detail.offering.finalWeight }}%</strong></div>
        <div><span>草稿</span><strong>{{ detail.offering.draftCount }}</strong></div>
        <div><span>待审核</span><strong>{{ detail.offering.submittedCount }}</strong></div>
        <div><span>已发布</span><strong>{{ detail.offering.publishedCount }}</strong></div>
      </div>

      <div v-if="detail.offering.reviewRemark && detail.offering.state === 'DRAFT'" class="alert alert-warning">
        <AppIcon name="alert" :size="16" />
        <div><strong>该教学班曾被审核退回：</strong>{{ detail.offering.reviewRemark }}<span class="muted small">（{{ formatDateTime(detail.offering.reviewedAt) }}）</span></div>
      </div>
      <div v-if="detail.offering.state === 'REOPENED'" class="alert alert-warning">
        <AppIcon name="undo" :size="16" />
        <span>该教学班有 1 条成绩因复查受理已退回任课教师更正，其余 {{ detail.offering.publishedCount }} 条成绩保持已发布状态。</span>
      </div>
      <div v-if="detail.offering.state === 'SUBMITTED'" class="alert alert-info">
        <AppIcon name="clock" :size="16" />
        <span>任课教师已提交 {{ detail.offering.submittedCount }} 条成绩，等待教务审核。请核验成绩构成与总评后发布，或填写原因退回修改。</span>
      </div>

      <div>
        <div class="row between detail-section-head">
          <h4>成绩明细</h4>
          <span class="muted small">总评保留 1 位小数 · 绩点采用 5.0 制</span>
        </div>
        <div class="table-wrap review-wrap">
          <table class="data-table compact review-table">
            <thead>
              <tr>
                <th>学号 / 姓名</th>
                <th class="num">平时</th>
                <th class="num">期中</th>
                <th class="num">期末</th>
                <th class="num">总评</th>
                <th class="num">绩点</th>
                <th>等级</th>
                <th>考务</th>
                <th>状态</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="grade in detail.grades" :key="grade.id">
                <td class="nowrap"><span class="cell-main">{{ grade.studentName }}</span><span class="cell-sub">{{ grade.studentNo }}</span></td>
                <td class="num">{{ formatScore(grade.usualScore) }}</td>
                <td class="num">{{ formatScore(grade.midtermScore) }}</td>
                <td class="num">{{ formatScore(grade.finalScore) }}</td>
                <td class="num"><span class="score" :class="scoreTone(grade.totalScore)">{{ formatScore(grade.totalScore) }}</span></td>
                <td class="num">{{ grade.gradePoint === null ? '—' : formatNumber(grade.gradePoint, 1) }}</td>
                <td><span v-if="grade.letterGrade" class="letter-badge" :class="`letter-${grade.letterGrade}`">{{ grade.letterGrade }}</span><span v-else class="muted">—</span></td>
                <td><StatusBadge type="exam" :value="grade.examStatus" /></td>
                <td><StatusBadge type="grade" :value="grade.status" /></td>
              </tr>
              <tr v-if="!detail.grades.length">
                <td colspan="9" class="muted">该教学班暂无学生成绩记录。</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <form v-if="rejectOpen" class="reject-panel" @submit.prevent="submitReject">
        <div class="row between">
          <strong><AppIcon name="undo" :size="16" />退回任课教师修改</strong>
          <button class="btn btn-subtle btn-sm" type="button" :disabled="publishing" @click="rejectOpen = false">收起</button>
        </div>
        <p class="muted small">退回后该教学班所有待审核成绩将回到“草稿”状态，任课教师可修改后重新提交。</p>
        <textarea v-model="rejectRemark" class="textarea" maxlength="250" placeholder="请填写退回原因，例如：成绩分布异常，请核对期末卷面得分。" :disabled="publishing"></textarea>
        <div v-if="rejectError" class="field-error">{{ rejectError }}</div>
        <div class="row end">
          <button class="btn btn-ghost btn-sm" type="button" :disabled="publishing" @click="rejectOpen = false">取消</button>
          <button class="btn btn-danger btn-sm" type="submit" :disabled="publishing">
            <span v-if="publishing" class="spinner spinner-light"></span>确认退回
          </button>
        </div>
      </form>

      <div>
        <div class="row between detail-section-head">
          <h4>流转记录</h4>
          <span class="muted small">共 {{ detail.logs.length }} 条</span>
        </div>
        <div v-if="detail.logs.length" class="timeline">
          <div v-for="log in detail.logs" :key="log.id" class="timeline-item">
            <span class="timeline-dot" :class="{ 'dot-accent': log.action === 'PUBLISH' || log.action === 'CREATE', 'dot-danger': log.action === 'REJECT' || log.action === 'APPEAL_REJECT' }"></span>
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
      </div>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="publishing" @click="closeDetail">关闭</button>
      <template v-if="detail.offering && detail.offering.state === 'SUBMITTED'">
        <button class="btn btn-ghost reject-btn" type="button" :disabled="publishing" @click="beginReject">
          <AppIcon name="undo" :size="16" />退回修改
        </button>
        <button class="btn btn-primary" type="button" :disabled="publishing" @click="askPublish(detail.offering)">
          <AppIcon name="send" :size="16" />审核通过并发布
        </button>
      </template>
    </template>
  </BaseModal>

  <ConfirmDialog
    :open="confirmDialog.open"
    :title="confirmDialog.title"
    :message="confirmDialog.message"
    :confirm-text="confirmDialog.confirmText"
    :danger="confirmDialog.danger"
    :loading="confirmDialog.loading"
    @cancel="closeConfirm"
    @confirm="runConfirm"
  >
    <template #icon><AppIcon :name="confirmDialog.danger ? 'trash' : 'send'" :size="19" /></template>
    <div v-if="confirmDialog.type === 'publish' && confirmDialog.offering" class="publish-recap">
      <span><AppIcon name="check" :size="14" />待发布 {{ confirmDialog.offering.submittedCount }} 条</span>
      <span><AppIcon name="lock" :size="14" />发布后修改需经复查受理</span>
    </div>
  </ConfirmDialog>
</template>

<style scoped>
.course-code {
  display: inline-block;
  margin-right: 6px;
  padding: 1px 6px;
  color: var(--ink-500);
  font-family: var(--font-mono);
  font-size: 10px;
  background: var(--green-soft);
  border-radius: 5px;
}

.weight-text {
  color: var(--text);
  font-size: 12px;
}

.roster-count {
  color: var(--ink);
  font-size: 16px;
  font-weight: 700;
}

.reject-hint {
  color: var(--red);
}

.danger-hover:hover {
  color: var(--red) !important;
  background: var(--red-soft) !important;
}

.weight-panel {
  padding: 16px 17px 17px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.weight-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 13px;
}

.weight-head strong {
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
}

.weight-head p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 11px;
}

.weight-total {
  flex: 0 0 auto;
  padding: 3px 10px;
  color: var(--green);
  font-size: 11.5px;
  font-weight: 650;
  background: var(--green-soft);
  border-radius: 99px;
}

.weight-total.bad {
  color: var(--red);
  background: var(--red-soft);
}

.detail-summary {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 20px;
  padding: 16px 18px;
  background: linear-gradient(120deg, #f7f1e6, #fbf8f1);
  border: 1px solid var(--line);
  border-radius: 15px;
}

.detail-summary .row {
  gap: 8px;
}

.detail-summary strong {
  color: var(--ink);
  font-size: 17px;
  font-weight: 700;
}

.detail-stat {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  padding: 7px 15px;
  background: rgba(255, 253, 248, 0.75);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.detail-stat span {
  color: var(--muted);
  font-size: 10px;
}

.detail-stat strong {
  color: var(--ink);
  font-size: 23px;
  line-height: 1.25;
}

.detail-meta {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 1px;
  overflow: hidden;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.detail-meta > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 9px 11px;
  background: var(--surface-soft);
}

.detail-meta span {
  color: var(--muted);
  font-size: 10px;
}

.detail-meta strong {
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
  font-variant-numeric: tabular-nums;
}

.detail-section-head {
  margin-bottom: 9px;
}

.detail-section-head h4 {
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
}

.review-wrap {
  border: 1px solid var(--line);
  border-radius: 13px;
  box-shadow: none;
}

.review-table {
  min-width: 800px;
}

.review-table th {
  padding: 9px 11px;
  font-size: 10px;
}

.review-table td {
  padding: 10px 11px;
  font-size: 12px;
}

.reject-panel {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding: 15px 16px;
  background: #fdf6ee;
  border: 1px solid #ecd8c3;
  border-radius: 14px;
}

.reject-panel strong {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--ink);
  font-size: 12.5px;
}

.reject-panel .textarea {
  min-height: 76px;
}

.field-error {
  color: var(--red);
  font-size: 12px;
}

.reject-btn {
  color: var(--accent-strong);
  border-color: #dfc3ae;
}

.publish-recap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-top: 12px;
  padding-top: 11px;
  color: var(--muted);
  font-size: 11px;
  border-top: 1px dashed var(--line);
}

.publish-recap span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.publish-recap .app-icon {
  color: var(--ink-500);
}

@media (max-width: 760px) {
  .detail-meta {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .detail-summary {
    flex-direction: column;
    gap: 12px;
  }

  .detail-stat {
    flex-direction: row;
    gap: 7px;
    align-items: baseline;
  }

  .detail-stat strong {
    font-size: 18px;
  }
}
</style>
