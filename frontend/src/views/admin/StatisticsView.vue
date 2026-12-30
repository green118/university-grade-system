<script setup>
import { computed, onMounted, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import ScoreDistribution from '../../components/ScoreDistribution.vue'
import { http } from '../../api/http'
import { formatNumber, formatPercent } from '../../utils/format'

const terms = ref([])
const selectedTermId = ref('')
const stats = ref(null)
const loading = ref(true)
const error = ref('')

const selectedTerm = computed(() => terms.value.find((term) => term.id === Number(selectedTermId.value)))

async function loadStatistics() {
  loading.value = true
  error.value = ''
  try {
    stats.value = await http.get('/admin/statistics', { termId: selectedTermId.value || undefined })
  } catch (err) {
    error.value = err.message
    stats.value = null
  } finally {
    loading.value = false
  }
}

function onTermChange() {
  loadStatistics()
}

async function loadInitial() {
  loading.value = true
  error.value = ''
  try {
    terms.value = await http.get('/common/terms')
    if (!terms.value.length) {
      stats.value = null
      loading.value = false
      return
    }
    const preferred = terms.value.find((term) => term.current) || terms.value[0]
    selectedTermId.value = preferred.id
    await loadStatistics()
  } catch (err) {
    error.value = err.message
    loading.value = false
  }
}

onMounted(loadInitial)
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="row wrap">
        <span class="field-label"><AppIcon name="calendar" :size="15" />分析学期</span>
        <select v-model="selectedTermId" class="select input-sm term-select" aria-label="选择分析学期" :disabled="loading || !terms.length" @change="onTermChange">
          <option v-for="term in terms" :key="term.id" :value="term.id">
            {{ term.name }}{{ term.current ? '（当前学期）' : '' }}
          </option>
        </select>
        <span v-if="selectedTerm?.current" class="badge badge-green"><span class="badge-dot"></span>当前学期</span>
      </div>
      <button class="btn btn-ghost" type="button" :disabled="loading || !terms.length" @click="loadStatistics">
        <AppIcon name="refresh" :size="16" />刷新数据
      </button>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在计算学业质量指标…</div>

    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="统计数据加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="terms.length ? loadStatistics() : loadInitial()">重新加载</button>
      </EmptyState>
    </div>

    <div v-else-if="!terms.length" class="card card-pad">
      <EmptyState icon="calendar" title="系统中还没有学期" text="请先前往“学期管理”创建学期与教学班，待成绩发布后即可查看统计。">
        <RouterLink class="btn btn-primary" to="/admin/terms">前往学期管理</RouterLink>
      </EmptyState>
    </div>

    <template v-else-if="stats">
      <section class="report-head">
        <div class="report-title">
          <p class="eyebrow">ACADEMIC QUALITY REPORT</p>
          <h2>{{ stats.termName }}</h2>
          <p>
            已发布 <strong>{{ stats.publishedCount }}</strong> 条成绩，其中 <strong>{{ stats.gradedCount }}</strong> 条为有效数值成绩。
            <span v-if="stats.publishedCount > stats.gradedCount">（{{ stats.publishedCount - stats.gradedCount }} 条缓考记录不计入均分与及格率）</span>
          </p>
        </div>
        <div class="report-metrics">
          <div><span>平均分</span><strong>{{ formatNumber(stats.average, 2) }}</strong><small>有效成绩算术平均</small></div>
          <div><span>及格率</span><strong>{{ formatPercent(stats.passRate) }}</strong><small>总评 ≥ 60 分</small></div>
          <div><span>优秀率</span><strong>{{ formatPercent(stats.excellentRate) }}</strong><small>总评 ≥ 90 分</small></div>
        </div>
      </section>

      <section class="two-col">
        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="chart" :size="18" />总评成绩分布</h3>
              <p class="card-subtitle">按总评等级统计人数与占比，直观识别课程学习成效</p>
            </div>
          </div>
          <ScoreDistribution v-if="stats.distribution?.length" :buckets="stats.distribution" />
          <p class="chart-note"><AppIcon name="info" :size="13" />及格率与优秀率仅以有效数值成绩为分母；缓考不计入，缺考与违纪按 0 分计入。</p>
        </article>

        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="building" :size="18" />专业表现对比</h3>
              <p class="card-subtitle">各专业已发布成绩的平均分与及格率</p>
            </div>
          </div>
          <div v-if="stats.majorStats?.length" class="major-stats">
            <div v-for="major in stats.majorStats" :key="major.majorId" class="major-stat">
              <div class="major-stat-head">
                <strong>{{ major.majorName }}</strong>
                <span><b>{{ formatNumber(major.average, 1) }}</b> 分</span>
              </div>
              <div class="progress">
                <div class="progress-bar" :style="{ width: `${Math.min(100, Number(major.passRate) || 0)}%` }"></div>
              </div>
              <div class="major-stat-foot">
                <span>及格率 <strong>{{ formatNumber(major.passRate, 1) }}%</strong></span>
                <span>优秀率 <strong>{{ formatNumber(major.excellentRate, 1) }}%</strong></span>
                <span>{{ major.gradedCount }} 条有效成绩</span>
              </div>
            </div>
          </div>
          <EmptyState v-else icon="building" title="暂无专业统计数据" text="该学期还没有已发布的成绩。" />
        </article>
      </section>

      <article class="card">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="book-open" :size="18" />课程教学质量明细</h3>
            <p class="card-subtitle">共 {{ stats.courseStats.length }} 个教学班，按平均分由高到低排列</p>
          </div>
          <span class="badge badge-muted"><span class="badge-dot"></span>仅已发布成绩</span>
        </div>
        <div v-if="stats.courseStats?.length" class="table-wrap course-table-wrap">
          <table class="data-table course-stats-table">
            <thead>
              <tr>
                <th style="width: 54px">排名</th>
                <th>课程 / 教学班</th>
                <th>任课教师</th>
                <th class="num">有效人数</th>
                <th class="num">平均分</th>
                <th>及格率</th>
                <th>教学效果参考</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(course, index) in stats.courseStats" :key="course.offeringId">
                <td><span class="rank-index" :class="{ top: index < 3 && course.gradedCount > 0 }">{{ String(index + 1).padStart(2, '0') }}</span></td>
                <td>
                  <span class="cell-main">{{ course.courseName }}</span>
                  <span class="cell-sub">{{ course.courseCode }} · {{ course.className }}</span>
                </td>
                <td class="nowrap">{{ course.teacherName }}</td>
                <td class="num">{{ course.gradedCount }}</td>
                <td class="num"><strong class="avg-value">{{ formatNumber(course.average, 2) }}</strong></td>
                <td>
                  <div class="pass-cell">
                    <div class="progress"><div class="progress-bar" :style="{ width: `${Math.min(100, Number(course.passRate) || 0)}%` }"></div></div>
                    <span>{{ formatNumber(course.passRate, 1) }}%</span>
                  </div>
                </td>
                <td>
                  <span v-if="course.gradedCount === 0" class="badge badge-muted"><span class="badge-dot"></span>暂无有效成绩</span>
                  <span v-else-if="course.average >= 85" class="badge badge-green"><span class="badge-dot"></span>表现突出</span>
                  <span v-else-if="course.average >= 75" class="badge badge-blue"><span class="badge-dot"></span>总体良好</span>
                  <span v-else-if="course.average >= 60" class="badge badge-amber"><span class="badge-dot"></span>有待提升</span>
                  <span v-else class="badge badge-red"><span class="badge-dot"></span>需要重点关注</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <EmptyState v-else icon="book-open" title="该学期暂无已发布成绩" text="教师提交成绩并经教务审核发布后，课程明细会自动出现在这里。" />
      </article>
    </template>
  </div>
</template>

<style scoped>
.term-select {
  min-width: 230px;
}

.report-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
  padding: 25px 28px;
  background:
    radial-gradient(420px 220px at 96% 0%, rgba(193, 118, 70, 0.14), transparent 65%),
    var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.report-title {
  min-width: 0;
}

.report-title h2 {
  color: var(--ink);
  font-size: clamp(21px, 2.2vw, 27px);
  font-weight: 750;
  letter-spacing: 0.01em;
}

.report-title > p:last-child {
  margin-top: 6px;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.7;
}

.report-title > p:last-child strong {
  color: var(--ink);
  font-weight: 650;
}

.report-metrics {
  display: flex;
  flex: 0 0 auto;
  gap: 0;
  overflow: hidden;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 14px;
}

.report-metrics > div {
  display: flex;
  flex-direction: column;
  min-width: 122px;
  padding: 12px 17px;
  border-right: 1px solid var(--line);
}

.report-metrics > div:last-child {
  border-right: 0;
}

.report-metrics span {
  color: var(--muted);
  font-size: 10.5px;
}

.report-metrics strong {
  color: var(--ink);
  font-size: 25px;
  font-weight: 750;
  line-height: 1.35;
  font-variant-numeric: tabular-nums;
}

.report-metrics small {
  color: var(--muted-2);
  font-size: 9.5px;
  white-space: nowrap;
}

.chart-note {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  margin-top: 20px;
  padding-top: 13px;
  color: var(--muted-2);
  font-size: 10.5px;
  line-height: 1.65;
  border-top: 1px dashed var(--line);
}

.chart-note .app-icon {
  margin-top: 1px;
}

.major-stats {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin-top: 18px;
}

.major-stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.major-stat-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}

.major-stat-head strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.major-stat-head span {
  flex: 0 0 auto;
  color: var(--muted);
  font-size: 11px;
}

.major-stat-head b {
  color: var(--ink);
  font-size: 15px;
  font-weight: 700;
}

.major-stat-foot {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
  color: var(--muted);
  font-size: 10.5px;
}

.major-stat-foot strong {
  color: var(--ink-700);
  font-weight: 650;
}

.course-table-wrap {
  margin-top: 17px;
  border: 0;
  border-top: 1px solid var(--line);
  border-radius: 0;
  box-shadow: none;
}

.course-stats-table {
  min-width: 890px;
}

.rank-index {
  color: var(--muted-2);
  font-family: var(--font-mono);
  font-size: 12px;
  font-weight: 600;
}

.rank-index.top {
  color: var(--accent-strong);
}

.avg-value {
  color: var(--ink);
  font-size: 14px;
  font-weight: 700;
}

.pass-cell {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 130px;
}

.pass-cell .progress {
  flex: 1;
  min-width: 64px;
}

.pass-cell span {
  flex: 0 0 auto;
  width: 46px;
  color: var(--muted);
  font-size: 11px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 1180px) {
  .report-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 18px;
  }

  .report-metrics {
    width: 100%;
  }

  .report-metrics > div {
    flex: 1;
    min-width: 0;
    padding: 10px 13px;
  }
}

@media (max-width: 500px) {
  .report-head {
    padding: 19px 17px;
  }

  .report-metrics {
    flex-direction: column;
    width: 100%;
  }

  .report-metrics > div {
    flex-direction: row;
    align-items: baseline;
    gap: 8px;
    border-right: 0;
    border-bottom: 1px solid var(--line);
  }

  .report-metrics > div:last-child {
    border-bottom: 0;
  }

  .report-metrics strong {
    font-size: 19px;
  }

  .report-metrics small {
    margin-left: auto;
  }
}
</style>
