<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { formatCredits, formatDateTime } from '../../utils/format'

const offerings = ref([])
const terms = ref([])
const termId = ref('')
const loading = ref(true)
const error = ref('')

const summary = computed(() => {
  const result = { total: offerings.value.length, editable: 0, submitted: 0, published: 0 }
  for (const item of offerings.value) {
    if (['DRAFT', 'REOPENED'].includes(item.state)) result.editable += 1
    else if (item.state === 'SUBMITTED') result.submitted += 1
    else if (item.state === 'PUBLISHED') result.published += 1
  }
  return result
})

async function loadTerms() {
  try {
    terms.value = await http.get('/common/terms')
  } catch (err) {
    // 学期选项失败不影响教学班列表；下方筛选器保持“全部学期”
  }
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    offerings.value = await http.get('/teacher/offerings', { termId: termId.value || undefined })
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function actionLabel(state) {
  return { DRAFT: '录入成绩', REOPENED: '更正成绩', SUBMITTED: '查看审核进度', PUBLISHED: '查看已发布成绩', EMPTY: '查看学生名单' }[state] || '进入'
}

function actionClass(state) {
  return ['DRAFT', 'REOPENED'].includes(state) ? 'btn-primary' : 'btn-ghost'
}

onMounted(async () => {
  await Promise.all([loadTerms(), load()])
})
</script>

<template>
  <div class="stack">
    <div class="teacher-summary">
      <div class="summary-item"><span>教学班总数</span><strong>{{ summary.total }}</strong></div>
      <div class="summary-item"><span>待录入 / 更正</span><strong class="amber">{{ summary.editable }}</strong></div>
      <div class="summary-item"><span>审核中</span><strong class="blue">{{ summary.submitted }}</strong></div>
      <div class="summary-item"><span>已发布</span><strong class="green">{{ summary.published }}</strong></div>
    </div>

    <div class="toolbar">
      <div class="row wrap">
        <span class="field-label"><AppIcon name="calendar" :size="15" />教学学期</span>
        <select v-model="termId" class="select input-sm term-select" aria-label="选择学期" @change="load">
          <option value="">全部学期</option>
          <option v-for="term in terms" :key="term.id" :value="term.id">{{ term.name }}{{ term.current ? '（当前学期）' : '' }}</option>
        </select>
        <span class="muted small">共 {{ summary.total }} 个教学班</span>
      </div>
      <button class="btn btn-ghost" type="button" :disabled="loading" @click="load"><AppIcon name="refresh" :size="16" />刷新</button>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载教学班…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="教学班列表加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!offerings.length" class="card card-pad">
      <EmptyState icon="book-open" title="该学期暂无教学任务" text="切换至其他学期查看历史教学班，或将筛选恢复为“全部学期”。">
        <button v-if="termId" class="btn btn-ghost" type="button" @click="termId = ''; load()">查看全部学期</button>
      </EmptyState>
    </div>

    <div v-else class="offering-grid">
      <article v-for="row in offerings" :key="row.id" class="offering-card" :class="{ reopened: row.state === 'REOPENED', submitted: row.state === 'SUBMITTED' }">
        <div class="offering-top">
          <span class="course-code">{{ row.courseCode }}</span>
          <StatusBadge type="offering" :value="row.state" />
        </div>
        <h3>{{ row.courseName }}</h3>
        <p class="offering-term"><AppIcon name="calendar" :size="13" />{{ row.termName }}</p>

        <div class="offering-info">
          <div><span>授课班级</span><strong>{{ row.className }}</strong></div>
          <div><span>专业</span><strong>{{ row.majorName }}</strong></div>
          <div><span>学分</span><strong>{{ formatCredits(row.credits) }} 学分</strong></div>
          <div><span>成绩构成</span><strong>{{ row.usualWeight }} / {{ row.midtermWeight }} / {{ row.finalWeight }}</strong></div>
        </div>

        <div class="offering-meta">
          <span><AppIcon name="clock" :size="13" />{{ row.scheduleInfo }}</span>
          <span><AppIcon name="building" :size="13" />{{ row.classroom }}</span>
        </div>

        <div v-if="row.state === 'DRAFT' && row.reviewRemark" class="offering-remark">
          <AppIcon name="alert" :size="14" />
          <span>审核退回：{{ row.reviewRemark }}</span>
        </div>
        <div v-else-if="row.state === 'REOPENED'" class="offering-remark remark-info">
          <AppIcon name="undo" :size="14" />
          <span>有 {{ row.draftCount }} 条成绩因复查受理退回，请核实更正后重新提交。</span>
        </div>
        <div v-else-if="row.state === 'SUBMITTED'" class="offering-remark remark-info">
          <AppIcon name="clock" :size="14" />
          <span>已于 {{ formatDateTime(row.updatedAt) }} 提交，等待教务处审核发布。</span>
        </div>

        <div class="offering-foot">
          <div class="roster">
            <strong>{{ row.totalStudents }}</strong> 名学生
            <small>已发布 {{ row.publishedCount }} · 草稿 {{ row.draftCount }} · 待审 {{ row.submittedCount }}</small>
          </div>
          <RouterLink class="btn btn-sm" :class="actionClass(row.state)" :to="`/teacher/offerings/${row.id}`">
            {{ actionLabel(row.state) }}<AppIcon name="arrow-right" :size="14" />
          </RouterLink>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.teacher-summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.summary-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 16px 21px;
  border-right: 1px solid var(--line);
}

.summary-item:last-child {
  border-right: 0;
}

.summary-item span {
  color: var(--muted);
  font-size: 12px;
}

.summary-item strong {
  color: var(--ink);
  font-size: 25px;
  font-weight: 750;
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.summary-item strong.amber {
  color: var(--amber);
}

.summary-item strong.blue {
  color: var(--blue);
}

.summary-item strong.green {
  color: var(--green);
}

.term-select {
  min-width: 225px;
}

.offering-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.offering-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 20px 21px 17px;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.offering-card::before {
  position: absolute;
  inset: 0 0 auto;
  height: 3px;
  content: "";
  background: var(--line);
}

.offering-card.submitted::before {
  background: var(--blue);
}

.offering-card.reopened::before {
  background: var(--accent);
}

.offering-card:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.offering-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.course-code {
  display: inline-block;
  padding: 2px 8px;
  color: var(--ink-500);
  font-family: var(--font-mono);
  font-size: 10.5px;
  background: var(--green-soft);
  border-radius: 6px;
}

.offering-card h3 {
  margin-top: 11px;
  color: var(--ink);
  font-size: 18px;
  font-weight: 700;
  line-height: 1.4;
}

.offering-term {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 3px;
  color: var(--muted);
  font-size: 11.5px;
}

.offering-info {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 1px;
  margin-top: 15px;
  overflow: hidden;
  background: var(--line);
  border: 1px solid var(--line);
  border-radius: 11px;
}

.offering-info > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 8px 11px;
  background: var(--surface-soft);
}

.offering-info span {
  color: var(--muted-2);
  font-size: 10px;
}

.offering-info strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 12px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.offering-meta {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-top: 12px;
  color: var(--muted);
  font-size: 11px;
}

.offering-meta span {
  display: flex;
  align-items: center;
  gap: 5px;
}

.offering-remark {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 12px;
  padding: 8px 10px;
  color: #883d35;
  font-size: 11px;
  line-height: 1.65;
  background: var(--red-soft);
  border-radius: 9px;
}

.offering-remark .app-icon {
  flex: 0 0 auto;
  margin-top: 1px;
}

.offering-remark.remark-info {
  color: #315c76;
  background: var(--blue-soft);
}

.offering-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: auto;
  padding-top: 16px;
}

.roster {
  color: var(--ink);
  font-size: 12px;
  line-height: 1.4;
}

.roster strong {
  font-size: 17px;
  font-weight: 700;
}

.roster small {
  display: block;
  margin-top: 2px;
  color: var(--muted);
  font-size: 10.5px;
}

@media (max-width: 980px) {
  .offering-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 680px) {
  .teacher-summary {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .summary-item {
    border-bottom: 1px solid var(--line);
  }

  .summary-item:nth-child(2) {
    border-right: 0;
  }

  .summary-item:nth-last-child(-n + 2) {
    border-bottom: 0;
  }

  .term-select {
    flex: 1;
    min-width: 0;
  }
}
</style>
