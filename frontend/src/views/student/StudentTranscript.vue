<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import AppIcon from '../../components/AppIcon.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import {
  categoryLabels,
  examStatusLabels,
  formatCredits,
  formatDate,
  formatNumber,
  formatScore,
  scoreTone,
} from '../../utils/format'

const transcript = ref(null)
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    transcript.value = await http.get('/student/transcript')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function printTranscript() {
  window.print()
}

function remarkOf(grade) {
  if (grade.examStatus !== 'NORMAL') return examStatusLabels[grade.examStatus] || grade.examStatus
  return grade.letterGrade === 'F' ? '不及格' : ''
}

function printDate() {
  const now = new Date()
  return `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日`
}

onMounted(load)
</script>

<template>
  <div class="transcript-page stack">
    <div class="toolbar no-print">
      <div class="row wrap">
        <RouterLink class="btn btn-subtle back-link" to="/student/grades"><AppIcon name="arrow-left" :size="16" />返回成绩查询</RouterLink>
        <span class="muted small">成绩单汇总所有学期已发布成绩，可使用浏览器打印或另存为 PDF。</span>
      </div>
      <button class="btn btn-primary" type="button" :disabled="loading || !transcript?.terms?.length" @click="printTranscript">
        <AppIcon name="print" :size="16" />打印 / 另存为 PDF
      </button>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在生成成绩单…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="成绩单加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!transcript?.terms?.length" class="card card-pad">
      <EmptyState icon="file-text" title="暂无可生成的成绩单" text="目前还没有已发布的课程成绩。成绩发布后，系统会自动按学期汇总生成成绩单。">
        <RouterLink class="btn btn-ghost" to="/student/grades">查看成绩查询</RouterLink>
      </EmptyState>
    </div>

    <article v-else class="transcript-paper">
      <header class="paper-head">
        <div class="university-block">
          <span class="university-mark">澄</span>
          <div>
            <p class="university-en">CHENGJIANG UNIVERSITY · ACADEMIC AFFAIRS</p>
            <h1>澄江大学</h1>
          </div>
        </div>
        <div class="paper-title">
          <h2>学生成绩单</h2>
          <p>ACADEMIC TRANSCRIPT</p>
          <span class="demo-flag">教学演示 · 非正式成绩证明</span>
        </div>
      </header>

      <hr class="paper-rule" />

      <section class="student-info">
        <div><span>姓名</span><strong>{{ transcript.profile.name }}</strong></div>
        <div><span>学号</span><strong class="mono">{{ transcript.profile.studentNo }}</strong></div>
        <div><span>性别</span><strong>{{ transcript.profile.gender }}</strong></div>
        <div><span>入学年份</span><strong>{{ transcript.profile.enrollmentYear }} 年</strong></div>
        <div><span>学院</span><strong>{{ transcript.profile.collegeName }}</strong></div>
        <div><span>专业</span><strong>{{ transcript.profile.majorName }}</strong></div>
        <div><span>行政班级</span><strong>{{ transcript.profile.className }}</strong></div>
        <div><span>打印日期</span><strong>{{ printDate() }}</strong></div>
      </section>

      <section class="overall-strip">
        <div><span>加权绩点（5.0 制）</span><strong>{{ formatNumber(transcript.gpa, 2) }}</strong></div>
        <div><span>已修读学分</span><strong>{{ formatCredits(transcript.totalCredits) }}</strong></div>
        <div><span>已获得学分</span><strong>{{ formatCredits(transcript.earnedCredits) }}</strong></div>
        <div><span>通过课程数</span><strong>{{ transcript.passedCourses }}</strong></div>
      </section>

      <section v-for="term in transcript.terms" :key="term.termId" class="term-block">
        <div class="term-head">
          <div>
            <h3>{{ term.termName }}</h3>
            <p>{{ formatDate(term.startDate) }} — {{ formatDate(term.endDate) }}</p>
          </div>
          <div class="term-stats">
            <span>学期绩点 <strong>{{ formatNumber(term.termGpa, 2) }}</strong></span>
            <span>平均分 <strong>{{ formatNumber(term.termAverage, 2) }}</strong></span>
            <span>获学分 <strong>{{ formatCredits(term.termEarnedCredits) }}</strong></span>
          </div>
        </div>

        <table class="paper-table">
          <thead>
            <tr>
              <th style="width: 13%">课程代码</th>
              <th>课程名称</th>
              <th style="width: 12%">课程类别</th>
              <th style="width: 8%" class="num">学分</th>
              <th style="width: 9%" class="num">总评</th>
              <th style="width: 8%" class="num">绩点</th>
              <th style="width: 7%" class="center">等级</th>
              <th style="width: 11%">备注</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="grade in term.grades" :key="grade.gradeId">
              <td class="mono">{{ grade.courseCode }}</td>
              <td class="course-name">{{ grade.courseName }}</td>
              <td>{{ categoryLabels[grade.category] || grade.category }}</td>
              <td class="num">{{ formatCredits(grade.credits) }}</td>
              <td class="num"><span class="score" :class="scoreTone(grade.totalScore)">{{ formatScore(grade.totalScore) }}</span></td>
              <td class="num">{{ grade.gradePoint === null || grade.gradePoint === undefined ? '—' : formatNumber(grade.gradePoint, 1) }}</td>
              <td class="center">{{ grade.letterGrade || '—' }}</td>
              <td>{{ remarkOf(grade) || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section class="paper-notes">
        <h4>说明</h4>
        <ol>
          <li>成绩采用百分制，总评成绩保留 1 位小数；课程总评由平时、期中、期末成绩按教学班设定权重计算。</li>
          <li>绩点采用 5.0 制：总评成绩不低于 60 分时，绩点 = 总评 ÷ 10 − 5；低于 60 分绩点为 0。加权绩点按课程学分加权计算。</li>
          <li>缓考课程待成绩录入发布后更新；缺考、违纪按 0 分计入，等级记为 F。课程学分以培养方案和教务系统记录为准。</li>
          <li>本成绩单由“知行教务 · 大学成绩管理系统”自动生成，数据为教学演示模拟数据，不构成正式学籍或成绩证明。</li>
        </ol>
      </section>

      <footer class="paper-sign">
        <div><span>教务处经办人</span><i></i></div>
        <div><span>教务处盖章</span><i></i></div>
        <div><span>打印日期</span><strong>{{ printDate() }}</strong></div>
      </footer>
    </article>
  </div>
</template>

<style scoped>
.back-link {
  margin-left: -8px;
  color: var(--ink-700);
  font-weight: 600;
}

.transcript-paper {
  width: 100%;
  max-width: 1040px;
  margin: 0 auto;
  padding: 40px 45px 34px;
  background: #fffdf9;
  border: 1px solid var(--line);
  border-radius: 6px;
  box-shadow: 0 20px 50px rgba(27, 46, 39, 0.09), inset 0 0 0 5px #fffdf9, inset 0 0 0 6px #e7dfd0;
  color: #22302b;
}

.paper-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 22px;
}

.university-block {
  display: flex;
  align-items: center;
  gap: 13px;
}

.university-mark {
  display: grid;
  width: 47px;
  height: 47px;
  place-items: center;
  color: #f9f2e4;
  font-family: var(--font-display);
  font-size: 26px;
  font-weight: 700;
  background: var(--ink);
  border-radius: 50%;
  box-shadow: inset 0 0 0 3px var(--ink), inset 0 0 0 4px rgba(240, 208, 175, 0.65);
}

.university-en {
  margin-bottom: 2px;
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 8px;
  letter-spacing: 0.12em;
}

.university-block h1 {
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 29px;
  font-weight: 700;
  letter-spacing: 0.16em;
  line-height: 1.2;
}

.paper-title {
  flex: 0 0 auto;
  text-align: right;
}

.paper-title h2 {
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 23px;
  font-weight: 700;
  letter-spacing: 0.18em;
  line-height: 1.3;
}

.paper-title p {
  margin-top: 3px;
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 9px;
  letter-spacing: 0.22em;
}

.demo-flag {
  display: inline-block;
  margin-top: 9px;
  padding: 2px 8px;
  color: var(--accent-strong);
  font-size: 10px;
  letter-spacing: 0.05em;
  border: 1px solid #dfc3ae;
  border-radius: 4px;
}

.paper-rule {
  height: 2px;
  margin: 22px 0 0;
  background: var(--ink);
  border: 0;
}

.student-info {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 13px 20px;
  padding: 19px 0 17px;
}

.student-info > div {
  display: flex;
  align-items: baseline;
  gap: 9px;
  min-width: 0;
  padding-bottom: 6px;
  border-bottom: 1px solid #e8e0d2;
}

.student-info span {
  flex: 0 0 auto;
  color: var(--muted);
  font-size: 10.5px;
}

.student-info strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 12px;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.overall-strip {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0;
  margin-bottom: 24px;
  overflow: hidden;
  background: #f7f3eb;
  border: 1px solid #e6ded0;
  border-radius: 3px;
}

.overall-strip > div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 15px;
  border-right: 1px solid #e6ded0;
}

.overall-strip > div:last-child {
  border-right: 0;
}

.overall-strip span {
  color: var(--muted);
  font-size: 10px;
}

.overall-strip strong {
  color: var(--ink);
  font-family: var(--font-mono);
  font-size: 20px;
  font-weight: 650;
  line-height: 1.3;
}

.term-block {
  margin-top: 22px;
  break-inside: avoid;
}

.term-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 7px;
}

.term-head h3 {
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 16px;
  font-weight: 700;
  letter-spacing: 0.03em;
  line-height: 1.4;
}

.term-head p {
  margin-top: 1px;
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 10px;
}

.term-stats {
  display: flex;
  flex-wrap: wrap;
  gap: 5px 15px;
  color: var(--muted);
  font-size: 10.5px;
}

.term-stats strong {
  color: var(--ink);
  font-family: var(--font-mono);
  font-weight: 650;
}

.paper-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 11.5px;
}

.paper-table th {
  padding: 8px 9px;
  color: var(--ink);
  font-size: 10px;
  font-weight: 650;
  letter-spacing: 0.03em;
  text-align: left;
  white-space: nowrap;
  background: var(--ink);
  color: #fbf6eb;
  border: 1px solid var(--ink);
}

.paper-table td {
  padding: 9px 9px;
  color: #2c3933;
  border: 1px solid #e3dbce;
  vertical-align: middle;
}

.paper-table tbody tr:nth-child(even) td {
  background: #fbf8f2;
}

.paper-table .num {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.paper-table .center {
  text-align: center;
}

.paper-table .course-name {
  color: var(--ink);
  font-weight: 600;
}

.paper-table .mono {
  font-family: var(--font-mono);
  font-size: 10.5px;
}

.paper-table .score {
  font-weight: 700;
}

.paper-notes {
  margin-top: 28px;
  padding: 14px 17px;
  background: #faf7f1;
  border: 1px solid #e8e0d2;
  border-radius: 3px;
}

.paper-notes h4 {
  margin-bottom: 6px;
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 12.5px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.paper-notes ol {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-left: 17px;
  color: var(--muted);
  font-size: 10.5px;
  line-height: 1.75;
  list-style: decimal;
}

.paper-sign {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 24px;
  margin-top: 27px;
  color: var(--muted);
  font-size: 10.5px;
}

.paper-sign > div {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.paper-sign span {
  flex: 0 0 auto;
}

.paper-sign i {
  display: block;
  flex: 1;
  height: 20px;
  border-bottom: 1px solid #bfb5a5;
}

.paper-sign strong {
  color: var(--ink);
  font-size: 11px;
  font-weight: 500;
}

@media (max-width: 900px) {
  .transcript-paper {
    padding: 28px 24px 25px;
    overflow-x: auto;
  }

  .paper-head {
    flex-direction: column;
    gap: 15px;
  }

  .paper-title {
    text-align: left;
  }

  .student-info {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .term-block {
    min-width: 660px;
  }

  .paper-notes,
  .paper-sign {
    min-width: 0;
  }
}

@media (max-width: 520px) {
  .transcript-paper {
    padding: 21px 16px 21px;
  }

  .university-block h1 {
    font-size: 24px;
  }

  .university-en {
    letter-spacing: 0.04em;
  }

  .seed-mark {
    display: none;
  }

  .student-info {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }

  .overall-strip {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .overall-strip > div:nth-child(2) {
    border-right: 0;
  }

  .overall-strip > div:nth-child(-n + 2) {
    border-bottom: 1px solid #e6ded0;
  }

  .paper-sign {
    grid-template-columns: minmax(0, 1fr);
    gap: 13px;
  }
}

@media print {
  .transcript-page {
    display: block;
  }

  .transcript-paper {
    max-width: none;
    margin: 0;
    padding: 10mm 10mm 8mm;
    border: 0;
    border-radius: 0;
    box-shadow: none;
    break-inside: auto;
  }

  .term-block {
    break-inside: avoid;
    min-width: 0;
  }

  .paper-table tbody tr:nth-child(even) td {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }

  .paper-table th {
    -webkit-print-color-adjust: exact;
    print-color-adjust: exact;
  }
}
</style>
