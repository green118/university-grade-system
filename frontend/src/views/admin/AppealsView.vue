<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import EmptyState from '../../components/EmptyState.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'
import { formatDateTime, formatScore, scoreTone } from '../../utils/format'

const appeals = ref([])
const loading = ref(true)
const loadError = ref('')
const activeStatus = ref('')

const statusTabs = [
  { value: '', label: '全部申请' },
  { value: 'PENDING', label: '待处理' },
  { value: 'ACCEPTED', label: '已受理' },
  { value: 'REJECTED', label: '已驳回' },
]

const counts = computed(() => {
  const result = { '': appeals.value.length, PENDING: 0, ACCEPTED: 0, REJECTED: 0 }
  for (const item of appeals.value) result[item.status] = (result[item.status] || 0) + 1
  return result
})

const visibleAppeals = computed(() => (
  activeStatus.value ? appeals.value.filter((item) => item.status === activeStatus.value) : appeals.value
))

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    appeals.value = await http.get('/admin/appeals')
  } catch (err) {
    loadError.value = err.message
  } finally {
    loading.value = false
  }
}

const modal = reactive({ open: false, appeal: null })
const handleForm = reactive({ decision: 'ACCEPT', reply: '' })
const handleError = ref('')
const submitting = ref(false)

function openAppeal(row) {
  modal.appeal = row
  modal.open = true
  handleForm.decision = 'ACCEPT'
  handleForm.reply = ''
  handleError.value = ''
}

function closeModal() {
  if (submitting.value) return
  modal.open = false
}

const decisionHints = {
  ACCEPT: '受理后，该条成绩将退回任课教师更正。教师重新提交、教务处发布后，学生才能看到更正后的成绩。',
  REJECT: '驳回后维持原成绩，学生可查看处理意见。请说明核对依据与结论。',
}

async function submitHandle() {
  handleError.value = ''
  if (!handleForm.reply.trim()) {
    handleError.value = '请填写处理意见，向学生说明复查结论'
    return
  }
  submitting.value = true
  try {
    await http.post(`/admin/appeals/${modal.appeal.id}/handle`, {
      decision: handleForm.decision,
      reply: handleForm.reply.trim(),
    })
    notify.success(handleForm.decision === 'ACCEPT'
      ? '复查已受理，成绩已退回任课教师更正'
      : '复查已驳回，原成绩保持不变')
    modal.open = false
    await load()
  } catch (err) {
    handleError.value = err.message
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="filter-pills">
        <button
          v-for="tab in statusTabs"
          :key="tab.value"
          class="chip"
          :class="{ active: activeStatus === tab.value }"
          type="button"
          @click="activeStatus = tab.value"
        >
          {{ tab.label }}
          <span class="chip-count">{{ counts[tab.value] || 0 }}</span>
        </button>
      </div>
      <button class="btn btn-ghost" type="button" :disabled="loading" @click="load">
        <AppIcon name="refresh" :size="16" />刷新列表
      </button>
    </div>

    <div class="alert alert-info">
      <AppIcon name="shield" :size="16" />
      <span>
        复查处理原则：<strong>先核对、再结论、留痕迹。</strong>
        受理申请会将对应成绩退回任课教师更正；驳回则维持原成绩。两种结论都会记录处理人、时间与意见，并同步给学生。
      </span>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载复查申请…</div>

    <div v-else-if="loadError" class="card card-pad">
      <EmptyState icon="alert" title="复查申请加载失败" :text="loadError">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>

    <div v-else-if="!visibleAppeals.length" class="card card-pad">
      <EmptyState icon="message" title="没有符合条件的复查申请" text="切换状态筛选，或等待学生从成绩查询页面提交复查申请。">
        <button v-if="activeStatus" class="btn btn-ghost" type="button" @click="activeStatus = ''">查看全部申请</button>
      </EmptyState>
    </div>

    <div v-else class="table-wrap">
      <table class="data-table appeals-table">
        <thead>
          <tr>
            <th>申请学生</th>
            <th>课程与学期</th>
            <th class="num">原总评</th>
            <th>申请理由</th>
            <th>申请时间</th>
            <th>状态</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in visibleAppeals" :key="row.id" :class="{ 'pending-row': row.status === 'PENDING' }">
            <td class="nowrap">
              <span class="cell-main">{{ row.studentName }}</span>
              <span class="cell-sub">{{ row.studentNo }} · {{ row.className }}</span>
            </td>
            <td>
              <span class="cell-main">{{ row.courseName }}</span>
              <span class="cell-sub">{{ row.courseCode }} · {{ row.termName }}</span>
            </td>
            <td class="num"><span class="score" :class="scoreTone(row.totalScore)">{{ formatScore(row.totalScore) }}</span></td>
            <td class="wrap-cell reason-cell">{{ row.reason }}</td>
            <td class="nowrap muted">{{ formatDateTime(row.createdAt) }}</td>
            <td><StatusBadge type="appeal" :value="row.status" /></td>
            <td>
              <div class="row-actions">
                <button class="btn btn-sm" :class="row.status === 'PENDING' ? 'btn-primary' : 'btn-ghost'" type="button" @click="openAppeal(row)">
                  {{ row.status === 'PENDING' ? '处理申请' : '查看详情' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.appeal?.status === 'PENDING' ? '处理成绩复查申请' : '成绩复查申请详情'"
    :subtitle="modal.appeal ? `申请编号 #${String(modal.appeal.id).padStart(4, '0')} · ${formatDateTime(modal.appeal.createdAt)} 提交` : ''"
    size="md"
    @close="closeModal"
  >
    <div v-if="modal.appeal" class="stack">
      <div class="appeal-recap">
        <div class="recap-main">
          <span class="eyebrow">复查课程</span>
          <strong>{{ modal.appeal.courseName }}</strong>
          <p>{{ modal.appeal.courseCode }} · {{ modal.appeal.termName }}</p>
        </div>
        <div class="recap-score">
          <span>原总评</span>
          <strong :class="scoreTone(modal.appeal.totalScore)">{{ formatScore(modal.appeal.totalScore) }}</strong>
          <StatusBadge type="appeal" :value="modal.appeal.status" />
        </div>
      </div>

      <div class="info-grid">
        <div><span>申请学生</span><strong>{{ modal.appeal.studentName }}</strong><small>{{ modal.appeal.studentNo }} · {{ modal.appeal.className }}</small></div>
        <div><span>申请时间</span><strong>{{ formatDateTime(modal.appeal.createdAt) }}</strong><small>学生端提交</small></div>
      </div>

      <div class="reason-box">
        <span class="reason-label"><AppIcon name="message" :size="15" />学生申请理由</span>
        <p>{{ modal.appeal.reason }}</p>
      </div>

      <template v-if="modal.appeal.status === 'PENDING'">
        <form class="stack-sm" @submit.prevent="submitHandle">
          <p class="field-label">处理结论 <i class="required">*</i></p>
          <div class="decision-grid">
            <button
              class="decision-card"
              :class="{ active: handleForm.decision === 'ACCEPT' }"
              type="button"
              :disabled="submitting"
              @click="handleForm.decision = 'ACCEPT'"
            >
              <span class="decision-radio"></span>
              <span>
                <strong><AppIcon name="undo" :size="15" />受理并退回更正</strong>
                <small>成绩回到任课教师草稿箱，重新提交后需再次发布</small>
              </span>
            </button>
            <button
              class="decision-card"
              :class="{ active: handleForm.decision === 'REJECT' }"
              type="button"
              :disabled="submitting"
              @click="handleForm.decision = 'REJECT'"
            >
              <span class="decision-radio"></span>
              <span>
                <strong><AppIcon name="check" :size="15" />驳回并维持原成绩</strong>
                <small>原成绩继续有效，学生将收到驳回理由</small>
              </span>
            </button>
          </div>
          <div class="alert" :class="handleForm.decision === 'ACCEPT' ? 'alert-warning' : 'alert-info'">
            <AppIcon name="info" :size="15" />
            <span>{{ decisionHints[handleForm.decision] }}</span>
          </div>
          <label class="field">
            <span class="field-label">处理意见 <i class="required">*</i></span>
            <textarea
              v-model="handleForm.reply"
              class="textarea"
              maxlength="500"
              :disabled="submitting"
              placeholder="请写明核对过程与结论，例如：经复核，期末卷面漏登 6 分，退回任课教师更正并重新提交。"
            ></textarea>
            <span class="field-hint">{{ handleForm.reply.length }} / 500</span>
          </label>
          <div v-if="handleError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ handleError }}</span></div>
        </form>
      </template>

      <template v-else>
        <div class="handled-box" :class="modal.appeal.status === 'ACCEPTED' ? 'handled-accept' : 'handled-reject'">
          <span class="reason-label"><AppIcon :name="modal.appeal.status === 'ACCEPTED' ? 'check' : 'x'" :size="15" />教务处理意见</span>
          <p>{{ modal.appeal.reply || '未填写处理意见' }}</p>
          <div class="handled-meta">
            <span>处理人：{{ modal.appeal.handledByName || '教务处' }}</span>
            <span>处理时间：{{ formatDateTime(modal.appeal.handledAt) }}</span>
          </div>
        </div>
        <div v-if="modal.appeal.status === 'ACCEPTED'" class="alert alert-warning">
          <AppIcon :name="modal.appeal.gradeStatus === 'PUBLISHED' ? 'check' : 'clock'" :size="16" />
          <span v-if="modal.appeal.gradeStatus === 'PUBLISHED'">该申请已处理完毕：更正后的成绩已由教务处重新发布，学生端会展示更新后的成绩，并保留本次复查记录。</span>
          <span v-else-if="modal.appeal.gradeStatus === 'SUBMITTED'">任课教师已提交更正成绩，目前等待教务处审核发布；发布后学生端将展示更新后的成绩。</span>
          <span v-else>本申请已受理并退回更正。任课教师修改并重新提交、教务处审核发布后，学生端将展示更正后的成绩。</span>
        </div>
      </template>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="submitting" @click="closeModal">
        {{ modal.appeal?.status === 'PENDING' ? '取消' : '关闭' }}
      </button>
      <button
        v-if="modal.appeal?.status === 'PENDING'"
        class="btn"
        :class="handleForm.decision === 'ACCEPT' ? 'btn-primary' : 'btn-danger'"
        type="button"
        :disabled="submitting"
        @click="submitHandle"
      >
        <span v-if="submitting" class="spinner spinner-light"></span>
        <AppIcon v-else :name="handleForm.decision === 'ACCEPT' ? 'undo' : 'check'" :size="16" />
        {{ submitting ? '正在提交…' : (handleForm.decision === 'ACCEPT' ? '确认受理' : '确认驳回') }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.appeals-table {
  min-width: 1040px;
}

.appeals-table .reason-cell {
  min-width: 250px;
  max-width: 340px;
  color: var(--text);
  line-height: 1.65;
}

.pending-row {
  background: rgba(248, 236, 217, 0.22);
}

.appeal-recap {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 16px 18px;
  background: linear-gradient(120deg, #f6f0e5, #fbf8f1);
  border: 1px solid var(--line);
  border-radius: 15px;
}

.recap-main strong {
  display: block;
  color: var(--ink);
  font-size: 18px;
  font-weight: 700;
  line-height: 1.4;
}

.recap-main p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 11.5px;
}

.recap-score {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  line-height: 1.35;
}

.recap-score > span:first-child {
  color: var(--muted);
  font-size: 10px;
}

.recap-score > strong {
  font-size: 27px;
  font-weight: 750;
  line-height: 1.1;
}

.recap-score .badge {
  margin-top: 4px;
}

.info-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.info-grid > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 10px 12px;
  background: var(--surface-soft);
  border: 1px solid #efe9de;
  border-radius: 11px;
}

.info-grid span {
  color: var(--muted);
  font-size: 10px;
}

.info-grid strong {
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 600;
}

.info-grid small {
  color: var(--muted);
  font-size: 10.5px;
}

.reason-box,
.handled-box {
  padding: 13px 15px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.reason-label {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--ink);
  font-size: 11.5px;
  font-weight: 650;
}

.reason-box p,
.handled-box p {
  margin-top: 6px;
  color: var(--text);
  font-size: 12.5px;
  line-height: 1.8;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.handled-accept {
  background: #f3f9f5;
  border-color: #d5e8dd;
}

.handled-reject {
  background: #fdf5f3;
  border-color: #efd8d3;
}

.handled-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 5px 18px;
  margin-top: 10px;
  padding-top: 9px;
  color: var(--muted);
  font-size: 11px;
  border-top: 1px dashed var(--line);
}

.decision-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.decision-card {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  padding: 11px 12px;
  text-align: left;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
  transition: all 0.16s ease;
}

.decision-card:hover:not(:disabled) {
  border-color: #c7bca9;
  background: #fff;
}

.decision-card.active {
  background: #fffaf3;
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(193, 118, 70, 0.1);
}

.decision-radio {
  position: relative;
  flex: 0 0 auto;
  width: 15px;
  height: 15px;
  margin-top: 2px;
  border: 1.5px solid var(--line-strong);
  border-radius: 50%;
  transition: all 0.16s ease;
}

.decision-card.active .decision-radio {
  border-color: var(--accent);
}

.decision-card.active .decision-radio::after {
  position: absolute;
  inset: 3px;
  content: "";
  background: var(--accent);
  border-radius: 50%;
}

.decision-card > span:last-child {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.decision-card strong {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
  line-height: 1.45;
}

.decision-card small {
  color: var(--muted);
  font-size: 10.5px;
  line-height: 1.6;
}

@media (max-width: 600px) {
  .decision-grid,
  .info-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .appeal-recap {
    align-items: flex-start;
  }

  .recap-score > strong {
    font-size: 23px;
  }
}
</style>
