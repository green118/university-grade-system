<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { authState } from '../../stores/auth'
import {
  categoryLabels,
  formatCredits,
  formatNumber,
  formatScore,
  greetingText,
  scoreTone,
} from '../../utils/format'

const dashboard = ref(null)
const loading = ref(true)
const error = ref('')

const ringRadius = 48
const ringCircumference = 2 * Math.PI * ringRadius

const ringOffset = computed(() => {
  const gpa = Number(dashboard.value?.gpa) || 0
  const ratio = Math.max(0, Math.min(1, gpa / 5))
  return ringCircumference * (1 - ratio)
})

const kpis = computed(() => {
  const data = dashboard.value
  if (!data) return []
  return [
    { label: '已获学分', value: formatCredits(data.earnedCredits), unit: '学分', hint: `已修读 ${formatCredits(data.totalCredits)} 学分课程`, icon: 'award', tone: '' },
    { label: '加权平均分', value: formatNumber(data.averageScore, 1), unit: '分', hint: '基于全部已发布且可计分的课程', icon: 'trend-up', tone: 'tone-blue' },
    { label: '已发布课程', value: data.publishedCourseCount, unit: '门', hint: '包含已发布但暂未计分的缓考课程', icon: 'book-open', tone: 'tone-amber' },
    { label: '待处理复查', value: data.pendingAppeals, unit: '条', hint: data.pendingAppeals ? '请留意教务处理进度' : '当前没有待处理的复查申请', icon: 'message', tone: 'tone-accent' },
  ]
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    dashboard.value = await http.get('/student/dashboard')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div v-if="loading" class="loading-block"><span class="spinner"></span>正在加载学业数据…</div>
  <div v-else-if="error" class="card card-pad">
    <EmptyState icon="alert" title="学业概览加载失败" :text="error">
      <button class="btn btn-primary" type="button" @click="load">重新加载</button>
    </EmptyState>
  </div>

  <div v-else-if="dashboard" class="stack">
    <section class="hero rise">
      <div class="hero-row student-hero-row">
        <div class="student-hero-text">
          <p class="eyebrow">STUDENT ACADEMIC RECORD · {{ dashboard.currentTermName || '学业档案' }}</p>
          <h2 class="hero-title">{{ greetingText() }}，{{ dashboard.profile.name }} 同学。<br />认真走过的每一步，都<em>算数。</em></h2>
          <p class="hero-text">
            {{ dashboard.profile.collegeName }} · {{ dashboard.profile.majorName }} · {{ dashboard.profile.className }} · 学号 {{ dashboard.profile.studentNo }}
          </p>
          <div class="hero-actions">
            <RouterLink class="btn hero-btn-primary" to="/student/grades"><AppIcon name="award" :size="16" />查看全部成绩</RouterLink>
            <RouterLink class="btn hero-btn-ghost" to="/student/transcript"><AppIcon name="file-text" :size="16" />查看成绩单</RouterLink>
          </div>
        </div>
        <div class="gpa-badge">
          <svg viewBox="0 0 120 120" width="124" height="124" aria-hidden="true">
            <circle cx="60" cy="60" :r="ringRadius" class="ring-track" />
            <circle
              cx="60"
              cy="60"
              :r="ringRadius"
              class="ring-value"
              :stroke-dasharray="ringCircumference"
              :stroke-dashoffset="ringOffset"
              transform="rotate(-90 60 60)"
            />
          </svg>
          <div class="gpa-center">
            <strong>{{ formatNumber(dashboard.gpa, 2) }}</strong>
            <span>加权绩点</span>
            <small>5.0 制</small>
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

    <section class="two-col student-grid">
      <article class="card">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="award" :size="18" />最近发布的成绩</h3>
            <p class="card-subtitle">仅展示已由教务处正式发布的课程成绩</p>
          </div>
          <RouterLink class="card-link" to="/student/grades">全部成绩<AppIcon name="chevron-right" :size="14" /></RouterLink>
        </div>

        <div v-if="dashboard.recentGrades?.length" class="recent-list">
          <div v-for="grade in dashboard.recentGrades" :key="grade.gradeId" class="recent-item">
            <div class="recent-letter">
              <span v-if="grade.letterGrade" class="letter-badge" :class="`letter-${grade.letterGrade}`">{{ grade.letterGrade }}</span>
              <span v-else class="letter-empty">—</span>
            </div>
            <div class="recent-main">
              <div class="row wrap">
                <strong>{{ grade.courseName }}</strong>
                <span class="badge badge-muted">{{ categoryLabels[grade.category] || grade.category }}</span>
              </div>
              <p>{{ grade.courseCode }} · {{ grade.termName }} · {{ grade.teacherName }} 老师</p>
            </div>
            <div class="recent-meta">
              <strong class="score" :class="scoreTone(grade.totalScore)">{{ formatScore(grade.totalScore) }}</strong>
              <small>{{ formatCredits(grade.credits) }} 学分</small>
            </div>
          </div>
        </div>
        <EmptyState v-else icon="award" title="还没有已发布的成绩" text="任课教师提交成绩并经教务审核发布后，会第一时间显示在这里。" />
      </article>

      <div class="stack">
        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="chart" :size="18" />如何理解我的绩点</h3>
            </div>
          </div>
          <div class="gpa-guide">
            <div class="guide-row"><span>成绩 ≥ 90</span><strong>优秀 · 绩点 4.0–5.0</strong></div>
            <div class="guide-row"><span>80–89.9</span><strong>良好 · 绩点 3.0–3.9</strong></div>
            <div class="guide-row"><span>70–79.9</span><strong>中等 · 绩点 2.0–2.9</strong></div>
            <div class="guide-row"><span>60–69.9</span><strong>及格 · 绩点 1.0–1.9</strong></div>
            <div class="guide-row fail"><span>低于 60</span><strong>不及格 · 绩点 0</strong></div>
          </div>
          <p class="guide-note">加权绩点 = Σ（课程绩点 × 课程学分）÷ Σ（计分课程学分）。缓考课程成绩暂为空，不参与绩点计算；缺考按 0 分计。</p>
        </article>

        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="message" :size="18" />对成绩有疑问？</h3>
              <p class="card-subtitle">成绩复查是学生的正当权利，请客观、具体地说明理由</p>
            </div>
          </div>
          <div class="help-actions">
            <RouterLink class="help-link" to="/student/appeals">
              <span class="help-icon"><AppIcon name="message" :size="18" /></span>
              <span><strong>查看复查申请</strong><small>跟踪处理进度与教务意见</small></span>
              <AppIcon name="chevron-right" :size="16" />
            </RouterLink>
            <RouterLink class="help-link" to="/student/grades">
              <span class="help-icon help-accent"><AppIcon name="edit" :size="18" /></span>
              <span><strong>申请成绩复查</strong><small>在成绩查询页选择已发布课程提交</small></span>
              <AppIcon name="chevron-right" :size="16" />
            </RouterLink>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.student-hero-row {
  align-items: center;
}

.student-hero-text {
  flex: 1;
  min-width: 0;
}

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

.gpa-badge {
  position: relative;
  flex: 0 0 auto;
  width: 124px;
  height: 124px;
  margin-right: 8px;
}

.gpa-badge svg {
  display: block;
}

.ring-track {
  fill: rgba(255, 251, 242, 0.06);
  stroke: rgba(255, 251, 242, 0.14);
  stroke-width: 8;
}

.ring-value {
  fill: none;
  stroke: #efc09b;
  stroke-width: 8;
  stroke-linecap: round;
  transition: stroke-dashoffset 0.8s cubic-bezier(0.22, 1, 0.36, 1);
}

.gpa-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  line-height: 1.25;
}

.gpa-center strong {
  color: #fffaf0;
  font-family: var(--font-mono);
  font-size: 25px;
  font-weight: 700;
  letter-spacing: -0.03em;
}

.gpa-center span {
  color: rgba(249, 245, 235, 0.68);
  font-size: 10.5px;
}

.gpa-center small {
  margin-top: 2px;
  color: rgba(249, 245, 235, 0.4);
  font-size: 9px;
  letter-spacing: 0.08em;
}

.student-grid {
  grid-template-columns: minmax(0, 1.45fr) minmax(0, 1fr);
}

.recent-list {
  display: flex;
  flex-direction: column;
  margin-top: 12px;
}

.recent-item {
  display: flex;
  align-items: center;
  gap: 13px;
  padding: 14px 24px;
  border-top: 1px solid #f0ebe1;
  transition: background 0.15s ease;
}

.recent-item:hover {
  background: #fbf8f1;
}

.recent-letter {
  flex: 0 0 auto;
}

.recent-letter .letter-badge {
  width: 33px;
  height: 33px;
  font-size: 13px;
  border-radius: 10px;
}

.letter-empty {
  display: grid;
  width: 33px;
  height: 33px;
  place-items: center;
  color: var(--muted-2);
  background: var(--surface-tint);
  border-radius: 10px;
}

.recent-main {
  flex: 1;
  min-width: 0;
}

.recent-main strong {
  color: var(--ink);
  font-size: 13.5px;
  font-weight: 650;
}

.recent-main p {
  margin-top: 2px;
  overflow: hidden;
  color: var(--muted);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-meta {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: flex-end;
  line-height: 1.4;
}

.recent-meta strong {
  font-size: 19px;
  font-weight: 700;
}

.recent-meta small {
  color: var(--muted);
  font-size: 10.5px;
}

.gpa-guide {
  display: flex;
  flex-direction: column;
  gap: 0;
  margin-top: 15px;
}

.guide-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  font-size: 11.5px;
  border-bottom: 1px dashed #ece6da;
}

.guide-row:last-child {
  border-bottom: 0;
}

.guide-row span {
  color: var(--muted);
  white-space: nowrap;
}

.guide-row strong {
  color: var(--ink-700);
  font-size: 11.5px;
  font-weight: 600;
  text-align: right;
}

.guide-row.fail strong {
  color: var(--red);
}

.guide-note {
  margin-top: 11px;
  padding-top: 11px;
  color: var(--muted-2);
  font-size: 10.5px;
  line-height: 1.7;
  border-top: 1px solid var(--line);
}

.help-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 14px;
}

.help-link {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  background: var(--surface-soft);
  border: 1px solid transparent;
  border-radius: 12px;
  transition: all 0.16s ease;
}

.help-link:hover {
  background: #fff;
  border-color: var(--line);
  box-shadow: var(--shadow-sm);
}

.help-icon {
  display: grid;
  flex: 0 0 auto;
  width: 35px;
  height: 35px;
  place-items: center;
  color: var(--blue);
  background: var(--blue-soft);
  border-radius: 10px;
}

.help-icon.help-accent {
  color: var(--accent-strong);
  background: var(--accent-soft);
}

.help-link > span:nth-child(2) {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  line-height: 1.45;
}

.help-link strong {
  color: var(--ink);
  font-size: 12px;
  font-weight: 650;
}

.help-link small {
  overflow: hidden;
  color: var(--muted);
  font-size: 10.5px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.help-link > .app-icon:last-child {
  color: var(--muted-2);
}

@media (max-width: 1080px) {
  .student-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 560px) {
  .gpa-badge {
    margin-right: 0;
    transform: scale(0.9);
    transform-origin: left top;
  }

  .recent-item {
    padding: 13px 16px;
    gap: 10px;
  }
}
</style>
