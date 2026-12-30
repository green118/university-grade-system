<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { authState } from '../../stores/auth'
import { greetingText } from '../../utils/format'

const dashboard = ref(null)
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    dashboard.value = await http.get('/teacher/dashboard')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

const kpis = computed(() => {
  const data = dashboard.value
  if (!data) return []
  return [
    { label: '本学期教学班', value: data.totalOfferings, unit: '个', hint: '当前学期由您承担的教学任务', icon: 'book-open', tone: '' },
    { label: '待录入 / 更正', value: data.editableOfferings, unit: '个', hint: '可编辑草稿成绩或复查退回成绩', icon: 'edit', tone: 'tone-amber' },
    { label: '待教务审核', value: data.submittedOfferings, unit: '个', hint: '已提交，等待教务处核验发布', icon: 'clock', tone: 'tone-blue' },
    { label: '已发布', value: data.publishedOfferings, unit: '个', hint: '学生已可查询本学期成绩', icon: 'check', tone: 'tone-accent' },
  ]
})

function actionLabel(row) {
  if (row.state === 'PUBLISHED') return '查看成绩'
  if (row.state === 'SUBMITTED') return '查看进度'
  if (row.state === 'REOPENED') return '更正成绩'
  if (row.state === 'EMPTY') return '查看名单'
  return '录入成绩'
}

onMounted(load)
</script>

<template>
  <div v-if="loading" class="loading-block"><span class="spinner"></span>正在加载教学任务…</div>
  <div v-else-if="error" class="card card-pad">
    <EmptyState icon="alert" title="教学工作台加载失败" :text="error">
      <button class="btn btn-primary" type="button" @click="load">重新加载</button>
    </EmptyState>
  </div>

  <div v-else-if="dashboard" class="stack">
    <section class="hero rise">
      <div class="hero-row">
        <div>
          <p class="eyebrow">TEACHING DESK · {{ dashboard.currentOfferings?.length ? '本学期进行中' : '当前学期' }}</p>
          <h2 class="hero-title">{{ greetingText() }}，{{ authState.user?.displayName }} 老师。<br />如实记录每一分，<em>是对学生最好的负责。</em></h2>
          <p class="hero-text">
            当前学期您共承担 {{ dashboard.totalOfferings }} 个教学班。
            <template v-if="dashboard.editableOfferings">还有 {{ dashboard.editableOfferings }} 个教学班可以录入或更正成绩，</template>
            <template v-if="dashboard.submittedOfferings">{{ dashboard.submittedOfferings }} 个已提交等待教务审核，</template>
            <template v-if="dashboard.publishedOfferings">{{ dashboard.publishedOfferings }} 个已完成发布。</template>
          </p>
          <div class="hero-actions">
            <RouterLink class="btn hero-btn-primary" to="/teacher/offerings">
              <AppIcon name="book-open" :size="16" />查看我的教学班
            </RouterLink>
            <RouterLink v-if="dashboard.editableOfferings" class="btn hero-btn-ghost" :to="`/teacher/offerings/${dashboard.currentOfferings.find((item) => ['DRAFT', 'REOPENED'].includes(item.state))?.id}`">
              <AppIcon name="edit" :size="16" />继续录入成绩
            </RouterLink>
          </div>
        </div>
        <div class="hero-art" aria-hidden="true">
          <span class="hero-seal">教</span>
          <div>
            <strong>严谨 · 客观 · 可追溯</strong>
            <small>成绩录入与审核工作准则</small>
          </div>
        </div>
      </div>
    </section>

    <div v-if="dashboard.pendingAppeals > 0" class="alert alert-warning">
      <AppIcon name="message" :size="16" />
      <span>您任教的教学班中有 <strong>{{ dashboard.pendingAppeals }}</strong> 条学生成绩复查申请正在等待教务处处理。若申请被受理，对应成绩将退回草稿状态，届时请根据教务意见核实更正后重新提交。</span>
    </div>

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

    <section class="two-col teacher-grid">
      <article class="card">
        <div class="card-header">
          <div>
            <h3 class="card-title"><AppIcon name="book-open" :size="18" />本学期教学任务</h3>
            <p class="card-subtitle">点击右侧按钮进入成绩录入与提交页面</p>
          </div>
          <RouterLink class="card-link" to="/teacher/offerings">全部学期<AppIcon name="chevron-right" :size="14" /></RouterLink>
        </div>

        <div v-if="dashboard.currentOfferings?.length" class="task-list">
          <div v-for="row in dashboard.currentOfferings" :key="row.id" class="task-item">
            <div class="task-date">
              <span>{{ row.courseCode }}</span>
              <strong>{{ row.credits }}<small>学分</small></strong>
            </div>
            <div class="task-main">
              <div class="row wrap">
                <strong class="task-title">{{ row.courseName }}</strong>
                <StatusBadge type="offering" :value="row.state" />
              </div>
              <p>{{ row.className }} · {{ row.majorName }}</p>
              <div class="task-meta">
                <span><AppIcon name="clock" :size="13" />{{ row.scheduleInfo }}</span>
                <span><AppIcon name="building" :size="13" />{{ row.classroom }}</span>
              </div>
            </div>
            <div class="task-side">
              <div class="task-counts">
                <span>共 <strong>{{ row.totalStudents }}</strong> 人</span>
                <small>已发布 {{ row.publishedCount }} · 草稿 {{ row.draftCount }} · 待审 {{ row.submittedCount }}</small>
              </div>
              <RouterLink class="btn btn-sm" :class="['DRAFT', 'REOPENED', 'EMPTY'].includes(row.state) ? 'btn-primary' : 'btn-ghost'" :to="`/teacher/offerings/${row.id}`">
                {{ actionLabel(row) }}<AppIcon name="arrow-right" :size="14" />
              </RouterLink>
            </div>
          </div>
        </div>
        <EmptyState v-else icon="book-open" title="当前学期暂无教学任务" text="如果学期设置发生变化，请切换至“我的教学班”按其他学期查看。">
          <RouterLink class="btn btn-ghost" to="/teacher/offerings">查看全部教学班</RouterLink>
        </EmptyState>
      </article>

      <div class="stack">
        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="sparkles" :size="18" />成绩流转指引</h3>
              <p class="card-subtitle">三步完成成绩提交，每一步都会记录操作日志</p>
            </div>
          </div>
          <ol class="flow-steps">
            <li>
              <span class="flow-num">01</span>
              <div><strong>逐条录入并保存</strong><p>选择考务状态，录入平时、期中、期末成绩；系统按教学班权重自动计算总评与绩点。</p></div>
            </li>
            <li>
              <span class="flow-num">02</span>
              <div><strong>核对后提交审核</strong><p>所有正常考务学生的三项成绩齐全后才可提交。提交后成绩锁定，等待教务处处理。</p></div>
            </li>
            <li>
              <span class="flow-num">03</span>
              <div><strong>关注退回与发布</strong><p>教务处发布后学生即可查询；若被退回或复查退回，修改后重新提交即可。</p></div>
            </li>
          </ol>
        </article>

        <article class="card card-pad">
          <div class="card-header">
            <div>
              <h3 class="card-title"><AppIcon name="info" :size="18" />计算与考务说明</h3>
            </div>
          </div>
          <ul class="rule-list">
            <li><span>总评</span>平时 × 权重 + 期中 × 权重 + 期末 × 权重，四舍五入保留 1 位小数。</li>
            <li><span>绩点</span>总评 ≥ 60 时按“总评 ÷ 10 − 5”计算（5.0 制），低于 60 记 0。</li>
            <li><span>缓考</span>可暂不录入分数并提交，成绩单显示“缓考”，不计入均分与及格率。</li>
            <li><span>缺考 / 违纪</span>需选择对应考务状态，总评与绩点记 0，等级记 F。</li>
          </ul>
        </article>
      </div>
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

.hero-art {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 15px 11px 11px;
  color: rgba(249, 245, 235, 0.85);
  background: rgba(255, 251, 242, 0.08);
  border: 1px solid rgba(255, 236, 215, 0.16);
  border-radius: 15px;
  backdrop-filter: blur(8px);
}

.hero-seal {
  display: grid;
  width: 40px;
  height: 40px;
  place-items: center;
  color: #173a31;
  font-family: var(--font-display);
  font-size: 21px;
  font-weight: 700;
  background: #efc29f;
  border-radius: 11px;
}

.hero-art strong {
  display: block;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.06em;
  white-space: nowrap;
}

.hero-art small {
  display: block;
  margin-top: 2px;
  color: rgba(249, 245, 235, 0.47);
  font-size: 10px;
  white-space: nowrap;
}

.teacher-grid {
  grid-template-columns: minmax(0, 1.65fr) minmax(0, 1fr);
}

.task-list {
  display: flex;
  flex-direction: column;
  margin-top: 12px;
}

.task-item {
  display: flex;
  align-items: center;
  gap: 15px;
  padding: 16px 24px;
  border-top: 1px solid #f0ebe1;
  transition: background 0.15s ease;
}

.task-item:hover {
  background: #fbf8f1;
}

.task-date {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  width: 58px;
  padding: 8px 4px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 11px;
}

.task-date span {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 8.5px;
  letter-spacing: -0.03em;
}

.task-date strong {
  color: var(--ink);
  font-size: 19px;
  font-weight: 700;
  line-height: 1.25;
}

.task-date small {
  margin-left: 1px;
  color: var(--muted-2);
  font-size: 8px;
  font-weight: 400;
}

.task-main {
  flex: 1;
  min-width: 0;
}

.task-title {
  color: var(--ink);
  font-size: 14.5px;
  font-weight: 650;
}

.task-main p {
  margin-top: 2px;
  color: var(--muted);
  font-size: 11.5px;
}

.task-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
  margin-top: 6px;
  color: var(--muted);
  font-size: 11px;
}

.task-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.task-side {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: flex-end;
  gap: 9px;
}

.task-counts {
  text-align: right;
}

.task-counts span {
  display: block;
  color: var(--muted);
  font-size: 11px;
}

.task-counts strong {
  color: var(--ink);
  font-size: 14px;
  font-weight: 700;
}

.task-counts small {
  display: block;
  margin-top: 1px;
  color: var(--muted-2);
  font-size: 10px;
  white-space: nowrap;
}

.flow-steps {
  display: flex;
  flex-direction: column;
  gap: 17px;
  margin-top: 18px;
}

.flow-steps li {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.flow-num {
  flex: 0 0 auto;
  padding-top: 2px;
  color: var(--accent-strong);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 650;
}

.flow-steps strong {
  display: block;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
}

.flow-steps p {
  margin-top: 3px;
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.75;
}

.rule-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 15px;
}

.rule-list li {
  color: var(--muted);
  font-size: 11.5px;
  line-height: 1.75;
}

.rule-list span {
  display: inline-block;
  margin-right: 5px;
  padding: 0 6px;
  color: var(--ink);
  font-size: 10.5px;
  font-weight: 600;
  background: var(--surface-tint);
  border-radius: 5px;
}

@media (max-width: 1080px) {
  .teacher-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 700px) {
  .task-item {
    align-items: flex-start;
    flex-wrap: wrap;
    padding: 14px 16px;
  }

  .task-side {
    flex: 1 1 100%;
    flex-direction: row;
    align-items: center;
    justify-content: space-between;
    padding-left: 73px;
  }

  .task-counts {
    text-align: left;
  }

  .hero-art {
    display: none;
  }
}

@media (max-width: 480px) {
  .task-side {
    padding-left: 0;
  }
}
</style>
