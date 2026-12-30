<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import ScoreDistribution from '../../components/ScoreDistribution.vue'
import { http } from '../../api/http'
import { authState } from '../../stores/auth'
import { formatNumber, formatPercent, greetingText } from '../../utils/format'

const dashboard = ref(null)
const loading = ref(true)
const error = ref('')

const kpis = computed(() => {
  const data = dashboard.value
  if (!data) return []
  return [
    { label: '学生总数', value: data.students, unit: '人', hint: `分布在 ${data.classes} 个行政班`, icon: 'users', tone: '' },
    { label: '教师总数', value: data.teachers, unit: '人', hint: `共同承担 ${data.offerings} 个教学班`, icon: 'user-check', tone: 'tone-blue' },
    { label: '课程总数', value: data.courses, unit: '门', hint: '覆盖通识、专业必修与选修', icon: 'book', tone: 'tone-amber' },
    { label: '已发布成绩', value: data.publishedGrades, unit: '条', hint: `另有 ${data.pendingReviews} 个教学班待审核`, icon: 'award', tone: 'tone-accent' },
  ]
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    dashboard.value = await http.get('/admin/dashboard')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-if="loading" class="loading-block"><span class="spinner"></span>正在汇总教学运行数据…</div>

  <div v-else-if="error" class="card card-pad">
    <EmptyState icon="alert" title="工作台数据加载失败" :text="error">
      <button class="btn btn-primary" type="button" @click="load">重新加载</button>
    </EmptyState>
  </div>

  <div v-else-if="dashboard" class="stack">
    <section class="hero rise">
      <div class="hero-row">
        <div>
          <p class="eyebrow">ACADEMIC OPERATIONS · {{ dashboard.currentTermName || '尚未设置当前学期' }}</p>
          <h2 class="hero-title">{{ greetingText() }}，{{ authState.user?.displayName }}。<br />教学运行<em>平稳有序</em>，待办一目了然。</h2>
          <p class="hero-text">
            系统共维护 {{ dashboard.offerings }} 个教学班，累计发布 {{ dashboard.publishedGrades }} 条成绩，当前学期为 {{ dashboard.currentTermName || '未设置' }}。
            请优先处理待审核教学班与成绩复查申请，确保成绩及时、准确送达学生。
          </p>
          <div class="hero-actions">
            <RouterLink class="btn hero-btn-primary" :to="{ path: '/admin/offerings', query: { state: 'SUBMITTED' } }">
              <AppIcon name="book-open" :size="16" />审核待办
              <span v-if="dashboard.pendingReviews" class="hero-count">{{ dashboard.pendingReviews }}</span>
            </RouterLink>
            <RouterLink class="btn hero-btn-ghost" to="/admin/statistics">
              <AppIcon name="chart" :size="16" />查看质量分析
            </RouterLink>
          </div>
        </div>
        <div class="hero-stats">
          <div class="hero-stat">
            <strong>{{ dashboard.pendingReviews }}</strong>
            <span>待审核教学班</span>
          </div>
          <div class="hero-stat">
            <strong>{{ dashboard.pendingAppeals }}</strong>
            <span>待处理复查</span>
          </div>
          <div class="hero-stat">
            <strong>{{ formatNumber(dashboard.passRate, 1) }}%</strong>
            <span>本学期及格率</span>
          </div>
        </div>
      </div>
    </section>

    <section class="kpi-grid">
      <article v-for="item in kpis" :key="item.label" class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-label">{{ item.label }}</span>
          <span class="kpi-icon" :class="item.tone"><AppIcon :name="item.icon" :size="18" /></span>
        </div>
        <div class="kpi-value">{{ item.value }}<small>{{ item.unit }}</small></div>
        <p class="kpi-hint">{{ item.hint }}</p>
      </article>
    </section>

    <section class="two-col">
      <article class="card card-pad">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="chart" :size="18" />本学期成绩分布</h3>
            <p class="card-subtitle">{{ dashboard.currentTermName || '当前学期' }}已发布成绩 · 按总评等级统计</p>
          </div>
          <RouterLink class="card-link" to="/admin/statistics">完整分析<AppIcon name="chevron-right" :size="14" /></RouterLink>
        </div>

        <div class="mini-stats">
          <div><span>平均分</span><strong>{{ formatNumber(dashboard.average, 2) }}</strong></div>
          <div><span>及格率</span><strong>{{ formatPercent(dashboard.passRate) }}</strong></div>
          <div><span>优秀率</span><strong>{{ formatPercent(dashboard.excellentRate) }}</strong></div>
        </div>

        <ScoreDistribution v-if="dashboard.distribution?.length" :buckets="dashboard.distribution" />
        <EmptyState v-else title="尚无已发布成绩" text="当前学期发布成绩后，这里将生成成绩分布。" />

        <p class="chart-footnote">
          <AppIcon name="info" :size="13" />统计口径：仅纳入已发布成绩；缓考不计入均分与及格率，缺考与违纪按 0 分计入。
        </p>
      </article>

      <div class="stack">
        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="clock" :size="18" />审核与复查待办</h3>
              <p class="card-subtitle">需要教务管理员处理的业务事项</p>
            </div>
          </div>
          <div class="todo-list">
            <RouterLink class="todo-item" :to="{ path: '/admin/offerings', query: { state: 'SUBMITTED' } }">
              <span class="todo-icon todo-blue"><AppIcon name="book-open" :size="19" /></span>
              <span class="todo-body">
                <strong>成绩提交待审核</strong>
                <small>教师已提交，等待核验与发布</small>
              </span>
              <span class="todo-count" :class="{ zero: !dashboard.pendingReviews }">{{ dashboard.pendingReviews }}</span>
              <AppIcon name="chevron-right" :size="16" class="todo-arrow" />
            </RouterLink>
            <RouterLink class="todo-item" to="/admin/appeals">
              <span class="todo-icon todo-amber"><AppIcon name="message" :size="19" /></span>
              <span class="todo-body">
                <strong>成绩复查待处理</strong>
                <small>受理更正或驳回并说明理由</small>
              </span>
              <span class="todo-count" :class="{ zero: !dashboard.pendingAppeals }">{{ dashboard.pendingAppeals }}</span>
              <AppIcon name="chevron-right" :size="16" class="todo-arrow" />
            </RouterLink>
          </div>
          <div class="todo-note">
            <AppIcon name="shield" :size="15" />
            <span>受理复查会将对应成绩退回任课教师更正，原成绩暂不对学生展示为最终结果。</span>
          </div>
        </article>

        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="sparkles" :size="18" />快捷入口</h3>
            </div>
          </div>
          <div class="quick-links">
            <RouterLink to="/admin/organization"><AppIcon name="building" :size="16" />院系与班级</RouterLink>
            <RouterLink to="/admin/students"><AppIcon name="users" :size="16" />学生档案</RouterLink>
            <RouterLink to="/admin/courses"><AppIcon name="book" :size="16" />课程库</RouterLink>
            <RouterLink to="/admin/users"><AppIcon name="shield" :size="16" />账号与权限</RouterLink>
          </div>
        </article>
      </div>
    </section>

    <section class="two-col">
      <article class="card card-pad">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="trend-up" :size="18" />本学期优势课程</h3>
            <p class="card-subtitle">按已发布成绩的平均分由高到低排列，仅展示有有效成绩的课程</p>
          </div>
          <RouterLink class="card-link" to="/admin/statistics">全部课程<AppIcon name="chevron-right" :size="14" /></RouterLink>
        </div>
        <div v-if="dashboard.topCourses?.length" class="rank-list">
          <div v-for="(course, index) in dashboard.topCourses" :key="course.offeringId" class="rank-item">
            <span class="rank-no" :class="{ top: index < 3 }">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="rank-main">
              <strong>{{ course.courseName }}</strong>
              <small>{{ course.teacherName }} · {{ course.className }} · {{ course.gradedCount }} 人</small>
            </div>
            <div class="rank-metric">
              <strong>{{ formatNumber(course.average, 1) }}</strong>
              <small>平均分</small>
            </div>
            <div class="rank-metric rank-pass">
              <strong>{{ formatNumber(course.passRate, 1) }}%</strong>
              <small>及格率</small>
            </div>
          </div>
        </div>
        <EmptyState v-else icon="book-open" title="暂时没有可排行的课程" text="当前学期发布成绩后，这里会展示表现最好的课程。" />
      </article>

      <article class="card card-pad">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="building" :size="18" />专业学业表现</h3>
            <p class="card-subtitle">按专业汇总本学期已发布的有效成绩</p>
          </div>
        </div>
        <div v-if="dashboard.majorStats?.length" class="major-list">
          <div v-for="major in dashboard.majorStats" :key="major.majorId" class="major-row">
            <div class="major-head">
              <strong>{{ major.majorName }}</strong>
              <span><b>{{ formatNumber(major.average, 1) }}</b> 分 · 及格率 {{ formatNumber(major.passRate, 1) }}%</span>
            </div>
            <div class="progress">
              <div class="progress-bar" :style="{ width: `${Math.min(100, Number(major.passRate) || 0)}%` }"></div>
            </div>
            <small>有效成绩 {{ major.gradedCount }} 条 · 优秀率 {{ formatNumber(major.excellentRate, 1) }}%</small>
          </div>
        </div>
        <EmptyState v-else icon="building" title="暂无专业统计" text="当前学期发布成绩后自动汇总。" />
      </article>
    </section>
  </div>
</template>

<style scoped>
.hero-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-top: 22px;
}

.hero-btn-primary {
  color: #143b33;
  font-weight: 650;
  background: #f5d3b8;
  box-shadow: 0 8px 22px rgba(0, 0, 0, 0.14);
}

.hero-btn-primary:hover {
  background: #ffe0c8;
}

.hero-btn-ghost {
  color: #f9f5eb;
  background: rgba(255, 255, 255, 0.06);
  border-color: rgba(255, 255, 255, 0.2);
}

.hero-btn-ghost:hover {
  background: rgba(255, 255, 255, 0.12);
}

.hero-count {
  display: inline-grid;
  min-width: 20px;
  height: 20px;
  padding: 0 5px;
  place-items: center;
  color: #fff8ef;
  font-size: 10.5px;
  background: rgba(20, 59, 51, 0.86);
  border-radius: 99px;
}

.mini-stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin: 10px 0 22px;
}

.mini-stats > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
  padding: 11px 13px;
  background: var(--surface-soft);
  border: 1px solid #efe9de;
  border-radius: 12px;
}

.mini-stats span {
  color: var(--muted);
  font-size: 10.5px;
}

.mini-stats strong {
  color: var(--ink);
  font-size: 19px;
  font-weight: 700;
  line-height: 1.35;
  font-variant-numeric: tabular-nums;
}

.chart-footnote {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 20px;
  padding-top: 13px;
  color: var(--muted-2);
  font-size: 10.5px;
  line-height: 1.6;
  border-top: 1px dashed var(--line);
}

.chart-footnote .app-icon {
  margin-top: 1px;
}

.todo-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 14px;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 11px;
  background: var(--surface-soft);
  border: 1px solid transparent;
  border-radius: 13px;
  transition: all 0.18s ease;
}

.todo-item:hover {
  background: #fff;
  border-color: var(--line);
  box-shadow: var(--shadow-sm);
  transform: translateX(2px);
}

.todo-icon {
  display: grid;
  flex: 0 0 auto;
  width: 37px;
  height: 37px;
  place-items: center;
  border-radius: 11px;
}

.todo-blue {
  color: var(--blue);
  background: var(--blue-soft);
}

.todo-amber {
  color: var(--amber);
  background: var(--amber-soft);
}

.todo-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  line-height: 1.45;
}

.todo-body strong {
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
}

.todo-body small {
  overflow: hidden;
  color: var(--muted);
  font-size: 10.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.todo-count {
  display: inline-grid;
  min-width: 31px;
  height: 31px;
  padding: 0 7px;
  place-items: center;
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 14px;
  font-weight: 650;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 10px;
}

.todo-count.zero {
  color: var(--muted-2);
}

.todo-arrow {
  color: var(--muted-2);
}

.todo-note {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin-top: 15px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.65;
}

.todo-note .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
  color: var(--ink-500);
}

.quick-links {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin-top: 14px;
}

.quick-links a {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 11px;
  color: var(--ink);
  font-size: 12px;
  font-weight: 500;
  background: var(--surface-soft);
  border: 1px solid transparent;
  border-radius: 10px;
  transition: all 0.16s ease;
}

.quick-links a:hover {
  background: #fff;
  border-color: var(--line);
  box-shadow: var(--shadow-sm);
}

.quick-links .app-icon {
  color: var(--ink-500);
}

.rank-list {
  display: flex;
  flex-direction: column;
  margin-top: 9px;
}

.rank-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 2px;
  border-bottom: 1px solid #f0ebe1;
}

.rank-item:last-child {
  border-bottom: 0;
  padding-bottom: 2px;
}

.rank-no {
  flex: 0 0 auto;
  width: 29px;
  color: var(--muted-2);
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 600;
}

.rank-no.top {
  color: var(--accent-strong);
}

.rank-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  line-height: 1.45;
}

.rank-main strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 13px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-main small {
  overflow: hidden;
  color: var(--muted);
  font-size: 10.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-metric {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: flex-end;
  min-width: 58px;
  line-height: 1.3;
}

.rank-metric strong {
  color: var(--ink);
  font-size: 16px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.rank-metric small {
  color: var(--muted-2);
  font-size: 9.5px;
}

.rank-pass strong {
  color: var(--green);
  font-size: 13px;
}

.major-list {
  display: flex;
  flex-direction: column;
  gap: 17px;
  margin-top: 17px;
}

.major-row {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.major-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}

.major-head strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.major-head span {
  flex: 0 0 auto;
  color: var(--muted);
  font-size: 11px;
  white-space: nowrap;
}

.major-head b {
  color: var(--ink);
  font-size: 13px;
  font-weight: 650;
}

.major-row small {
  color: var(--muted-2);
  font-size: 10.5px;
}

@media (max-width: 560px) {
  .rank-pass {
    display: none;
  }

  .mini-stats {
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 7px;
  }

  .mini-stats > div {
    padding: 9px;
  }

  .mini-stats strong {
    font-size: 16px;
  }

  .major-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 2px;
  }
}
</style>
