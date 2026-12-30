<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import StatusBadge from '../../components/StatusBadge.vue'
import { http } from '../../api/http'
import { formatDateTime, formatScore, scoreTone } from '../../utils/format'

const appeals = ref([])
const loading = ref(true)
const error = ref('')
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
  error.value = ''
  try {
    appeals.value = await http.get('/student/appeals')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

const statusIntro = {
  PENDING: { icon: 'clock', title: '已提交，等待教务处处理', note: '教务处会核对申请理由与评分记录。处理期间该成绩暂不能重复申请复查，请耐心等待。' },
  ACCEPTED: { icon: 'undo', title: '已受理，成绩退回任课教师更正', note: '任课教师核实并修改成绩后，需要重新提交教务处审核发布。发布完成后，新的成绩会显示在成绩查询中。' },
  REJECTED: { icon: 'info', title: '已驳回，维持原成绩', note: '请仔细阅读教务处理意见。若仍有新的具体疑问，可在成绩查询页查看成绩详情后补充理由再次申请。' },
}

function introFor(item) {
  if (item.status === 'PENDING' || item.status === 'REJECTED') return statusIntro[item.status]
  if (item.gradeStatus === 'PUBLISHED') {
    return {
      icon: 'check',
      title: '已受理并更正，成绩已重新发布',
      note: '更正后的成绩已经发布，可在成绩查询中查看更新后的结果。如仍有新的具体疑问，可补充理由再次申请复查。',
    }
  }
  if (item.gradeStatus === 'SUBMITTED') {
    return {
      icon: 'clock',
      title: '已受理，教师已提交更正成绩',
      note: '更正成绩正在等待教务处审核发布，发布完成后新的成绩会显示在成绩查询中。',
    }
  }
  return statusIntro.ACCEPTED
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
          {{ tab.label }}<span class="chip-count">{{ counts[tab.value] || 0 }}</span>
        </button>
      </div>
      <button class="btn btn-ghost" type="button" :disabled="loading" @click="load">
        <AppIcon name="refresh" :size="16" />刷新进度
      </button>
    </div>

    <div class="appeal-guide">
      <div class="guide-step"><span>1</span><div><strong>提交申请</strong><small>在成绩详情中具体说明疑问</small></div></div>
      <AppIcon name="chevron-right" :size="15" class="guide-arrow" />
      <div class="guide-step"><span>2</span><div><strong>教务复核</strong><small>核对评分记录并决定是否受理</small></div></div>
      <AppIcon name="chevron-right" :size="15" class="guide-arrow" />
      <div class="guide-step"><span>3</span><div><strong>更正或维持</strong><small>受理后教师更正，再审核发布</small></div></div>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载复查申请…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="复查申请加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!visibleAppeals.length" class="card card-pad">
      <EmptyState
        icon="message"
        :title="appeals.length ? '该状态下没有复查申请' : '还没有提交过复查申请'"
        :text="appeals.length ? '切换上方状态，查看其他复查申请。' : '如果对某门已发布课程的成绩有疑问，可以前往成绩查询，打开课程详情后提交复查申请。'"
      >
        <button v-if="appeals.length" class="btn btn-ghost" type="button" @click="activeStatus = ''">查看全部申请</button>
        <RouterLink v-else class="btn btn-primary" to="/student/grades"><AppIcon name="award" :size="16" />前往成绩查询</RouterLink>
      </EmptyState>
    </div>

    <div v-else class="appeal-list">
      <article v-for="item in visibleAppeals" :key="item.id" class="appeal-card" :class="`appeal-${item.status.toLowerCase()}`">
        <header class="appeal-card-head">
          <div class="appeal-course">
            <span class="appeal-icon"><AppIcon name="book-open" :size="19" /></span>
            <div>
              <h3>{{ item.courseName }}</h3>
              <p>{{ item.courseCode }} · {{ item.termName }}</p>
            </div>
          </div>
          <div class="appeal-status">
            <StatusBadge type="appeal" :value="item.status" />
            <span class="appeal-time">申请于 {{ formatDateTime(item.createdAt) }}</span>
          </div>
        </header>

        <div class="appeal-score-row">
          <div class="orig-score">
            <span>申请时总评</span>
            <strong class="score" :class="scoreTone(item.totalScore)">{{ formatScore(item.totalScore) }}</strong>
          </div>
          <div class="appeal-reason">
            <span class="reason-title"><AppIcon name="message" :size="14" />我的申请理由</span>
            <p>{{ item.reason }}</p>
          </div>
        </div>

        <div v-if="item.status === 'PENDING'" class="status-box status-pending">
          <AppIcon :name="statusIntro.PENDING.icon" :size="17" />
          <div><strong>{{ statusIntro.PENDING.title }}</strong><p>{{ statusIntro.PENDING.note }}</p></div>
        </div>
        <div v-else class="status-box" :class="item.status === 'ACCEPTED' ? 'status-accepted' : 'status-rejected'">
          <AppIcon :name="introFor(item).icon" :size="17" />
          <div>
            <strong>{{ introFor(item).title }}</strong>
            <p class="reply-text">教务意见：{{ item.reply || '未填写处理意见' }}</p>
            <p>{{ introFor(item).note }}</p>
            <div class="handled-meta">
              <span>处理人：{{ item.handledByName || '教务处' }}</span>
              <span>处理时间：{{ formatDateTime(item.handledAt) }}</span>
            </div>
          </div>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.appeal-guide {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 20px;
  background: rgba(255, 253, 248, 0.6);
  border: 1px solid var(--line);
  border-radius: 15px;
}

.guide-step {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.guide-step > span {
  display: grid;
  flex: 0 0 auto;
  width: 26px;
  height: 26px;
  place-items: center;
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: 650;
  background: var(--surface);
  border: 1px solid var(--line-strong);
  border-radius: 8px;
}

.guide-step strong {
  display: block;
  color: var(--ink);
  font-size: 12px;
  font-weight: 650;
  line-height: 1.45;
}

.guide-step small {
  display: block;
  color: var(--muted);
  font-size: 10.5px;
  line-height: 1.5;
}

.guide-arrow {
  flex: 0 0 auto;
  color: var(--muted-2);
}

.appeal-list {
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.appeal-card {
  position: relative;
  padding: 19px 22px 18px;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-sm);
}

.appeal-card::before {
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  content: "";
  background: var(--line-strong);
}

.appeal-card.appeal-pending::before {
  background: var(--amber);
}

.appeal-card.appeal-accepted::before {
  background: var(--green);
}

.appeal-card.appeal-rejected::before {
  background: var(--red);
}

.appeal-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  flex-wrap: wrap;
}

.appeal-course {
  display: flex;
  align-items: center;
  gap: 11px;
  min-width: 0;
}

.appeal-icon {
  display: grid;
  flex: 0 0 auto;
  width: 38px;
  height: 38px;
  place-items: center;
  color: var(--ink-500);
  background: var(--green-soft);
  border-radius: 11px;
}

.appeal-course h3 {
  color: var(--ink);
  font-size: 15.5px;
  font-weight: 700;
  line-height: 1.4;
}

.appeal-course p {
  margin-top: 1px;
  color: var(--muted);
  font-size: 11px;
}

.appeal-status {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}

.appeal-time {
  color: var(--muted-2);
  font-size: 10px;
  white-space: nowrap;
}

.appeal-score-row {
  display: flex;
  align-items: stretch;
  gap: 14px;
  margin-top: 15px;
}

.orig-score {
  display: flex;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-width: 83px;
  padding: 9px 12px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 11px;
  line-height: 1.3;
}

.orig-score span {
  color: var(--muted);
  font-size: 9.5px;
  white-space: nowrap;
}

.orig-score strong {
  font-size: 23px;
  font-weight: 750;
}

.appeal-reason {
  flex: 1;
  min-width: 0;
  padding: 10px 13px;
  background: var(--surface-soft);
  border: 1px solid #efe9de;
  border-radius: 11px;
}

.reason-title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--muted);
  font-size: 10.5px;
  font-weight: 550;
}

.appeal-reason p {
  margin-top: 3px;
  color: var(--text);
  font-size: 12.5px;
  line-height: 1.75;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.status-box {
  display: flex;
  align-items: flex-start;
  gap: 9px;
  margin-top: 12px;
  padding: 11px 13px;
  border: 1px solid transparent;
  border-radius: 11px;
}

.status-box > .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
}

.status-box strong {
  display: block;
  font-size: 12px;
  font-weight: 650;
  line-height: 1.6;
}

.status-box p {
  margin-top: 2px;
  font-size: 11.5px;
  line-height: 1.7;
}

.status-pending {
  color: #75511d;
  background: #fbf3e5;
  border-color: #eddfc8;
}

.status-accepted {
  color: #255d4c;
  background: #f0f8f4;
  border-color: #d0e5d9;
}

.status-rejected {
  color: #863a33;
  background: #fcf4f2;
  border-color: #eed9d4;
}

.reply-text {
  padding: 7px 10px;
  color: var(--ink) !important;
  font-weight: 550;
  background: rgba(255, 255, 255, 0.55);
  border-radius: 7px;
}

.handled-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  margin-top: 8px;
  font-size: 10.5px;
  opacity: 0.78;
}

@media (max-width: 760px) {
  .appeal-guide {
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
    padding: 13px 15px;
  }

  .guide-arrow {
    display: none;
  }

  .appeal-card {
    padding: 16px 15px 15px;
  }

  .appeal-score-row {
    flex-direction: column;
    gap: 9px;
  }

  .orig-score {
    flex-direction: row;
    justify-content: flex-start;
    gap: 8px;
    min-width: 0;
  }

  .orig-score strong {
    font-size: 19px;
  }

  .appeal-status {
    align-items: flex-start;
    flex-direction: row;
    flex-wrap: wrap;
    align-items: center;
  }
}
</style>
