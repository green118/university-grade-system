<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '../components/AppIcon.vue'
import { http } from '../api/http'
import { homeForRole, setAuth } from '../stores/auth'
import { notify } from '../stores/toast'

const route = useRoute()
const router = useRouter()

const form = reactive({ username: '', password: '' })
const showPassword = ref(false)
const loading = ref(false)
const loadingDemo = ref('')
const error = ref('')
const expired = ref(route.query.expired === '1')

const demoAccounts = [
  { role: '教务管理员', key: 'admin', username: 'admin', password: 'Admin@123', icon: 'shield', tone: 'tone-amber', desc: '管理教学运行、成绩审核与学业分析' },
  { role: '任课教师', key: 'teacher', username: 't1002', password: 'Teacher@123', icon: 'book-open', tone: 'tone-blue', desc: '录入成绩、提交审核、查看更正通知' },
  { role: '学生', key: 'student', username: '2024010101', password: 'Student@123', icon: 'cap', tone: '', desc: '查询成绩、查看绩点、申请成绩复查' },
]

const features = [
  { icon: 'layers', title: '全流程成绩闭环', text: '从草稿录入、提交审核到正式发布，每一步留痕可追溯。' },
  { icon: 'users', title: '多角色协同', text: '教务、教师、学生各司其职，权限边界清晰。' },
  { icon: 'trend-up', title: '可解释的学业分析', text: '统一计算口径，让绩点、及格率与分布有据可查。' },
]

async function submitLogin(username, password, demoKey = '') {
  error.value = ''
  if (!username.trim() || !password) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  loadingDemo.value = demoKey
  try {
    const result = await http.post('/auth/login', { username: username.trim(), password }, { skipAuthRedirect: true })
    setAuth(result)
    notify.success(`欢迎回来，${result.user.displayName}`)
    const redirect = typeof route.query.redirect === 'string'
      && route.query.redirect.startsWith('/')
      && !route.query.redirect.startsWith('//')
      ? route.query.redirect
      : homeForRole(result.user.role)
    await router.replace(redirect)
  } catch (err) {
    error.value = err.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
    loadingDemo.value = ''
  }
}

function loginWithDemo(account) {
  form.username = account.username
  form.password = account.password
  submitLogin(account.username, account.password, account.key)
}

function onSubmit() {
  submitLogin(form.username, form.password)
}
</script>

<template>
  <div class="login-page">
    <section class="login-showcase">
      <div class="showcase-top">
        <div class="brand">
          <span class="brand-mark">知</span>
          <span class="brand-text">
            <span class="brand-name">知行教务</span>
            <span class="brand-sub">University Grade System</span>
          </span>
        </div>
        <span class="showcase-tag">2026 · 教学演示版</span>
      </div>

      <div class="showcase-main">
        <p class="showcase-kicker">ACADEMIC RECORDS, WITH EVIDENCE</p>
        <h1>让每一份成绩，<br /><em>都有据可查。</em></h1>
        <p class="showcase-lead">
          面向高校教学场景的一体化成绩管理平台。把分散在教师、教研室与教务处之间的成绩工作，
          收拢为一条清晰、严谨、可追溯的业务链路。
        </p>

        <ul class="feature-list">
          <li v-for="feature in features" :key="feature.title">
            <span class="feature-icon"><AppIcon :name="feature.icon" :size="18" /></span>
            <div>
              <strong>{{ feature.title }}</strong>
              <p>{{ feature.text }}</p>
            </div>
          </li>
        </ul>
      </div>

      <div class="grade-preview" aria-hidden="true">
        <div class="grade-preview-head">
          <div>
            <span class="preview-label">成绩记录 · 示例</span>
            <strong>2026 秋 · 数据结构</strong>
          </div>
          <span class="preview-stamp">已发布</span>
        </div>
        <div class="preview-row">
          <span class="preview-no">01</span>
          <div class="preview-name"><strong>平时 / 期中 / 期末</strong><small>20% · 20% · 60%</small></div>
          <span class="preview-score">85.0</span>
          <span class="preview-grade">B</span>
        </div>
        <div class="preview-foot">
          <span><i class="pulse"></i>成绩已发布，可申请复查</span>
          <span>GPA 3.5 / 5.0</span>
        </div>
      </div>

      <div class="showcase-foot">
        <span>4 个学院</span><i></i><span>6 个专业</span><i></i><span>12 个班级</span><i></i><span>72 名学生</span>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-box">
        <div class="login-heading">
          <span class="login-seal"><AppIcon name="cap" :size="23" /></span>
          <p class="login-kicker">WELCOME BACK</p>
          <h2>登录教务平台</h2>
          <p>使用学校分配的账号，进入与您角色对应的工作空间。</p>
        </div>

        <div v-if="expired" class="alert alert-info login-alert">
          <AppIcon name="info" :size="16" />
          <span>登录状态已过期，请重新输入账号密码。</span>
        </div>
        <div v-if="error" class="alert alert-danger login-alert" role="alert">
          <AppIcon name="alert" :size="16" />
          <span>{{ error }}</span>
        </div>

        <form class="login-form" @submit.prevent="onSubmit">
          <label class="field">
            <span class="field-label">账号</span>
            <span class="input-wrap">
              <AppIcon name="user" :size="17" />
              <input
                v-model="form.username"
                class="input login-input"
                type="text"
                name="username"
                autocomplete="username"
                placeholder="管理员 / 工号 / 学号"
                maxlength="30"
                @input="error = ''"
              />
            </span>
          </label>
          <label class="field">
            <span class="field-label">密码</span>
            <span class="input-wrap password-wrap">
              <AppIcon name="lock" :size="17" />
              <input
                v-model="form.password"
                class="input login-input"
                :type="showPassword ? 'text' : 'password'"
                name="password"
                autocomplete="current-password"
                placeholder="请输入登录密码"
                maxlength="64"
                @input="error = ''"
              />
              <button
                class="password-toggle"
                type="button"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <AppIcon :name="showPassword ? 'eye' : 'lock'" :size="17" />
              </button>
            </span>
          </label>

          <button class="btn btn-primary btn-lg btn-block login-submit" type="submit" :disabled="loading">
            <span v-if="loading && !loadingDemo" class="spinner spinner-light"></span>
            {{ loading && !loadingDemo ? '正在验证身份…' : '登 录' }}
            <AppIcon v-if="!loading || loadingDemo" name="arrow-right" :size="17" />
          </button>
        </form>

        <div class="demo-divider"><span>演示账号 · 点击即可进入</span></div>

        <div class="demo-list">
          <button
            v-for="account in demoAccounts"
            :key="account.key"
            class="demo-account"
            type="button"
            :disabled="loading"
            @click="loginWithDemo(account)"
          >
            <span class="demo-icon" :class="account.tone"><AppIcon :name="account.icon" :size="19" /></span>
            <span class="demo-text">
              <strong>{{ account.role }}<small>{{ account.username }} / {{ account.password }}</small></strong>
              <span>{{ account.desc }}</span>
            </span>
            <span class="demo-arrow">
              <span v-if="loadingDemo === account.key" class="spinner"></span>
              <AppIcon v-else name="chevron-right" :size="17" />
            </span>
          </button>
        </div>

        <p class="login-footnote">
          演示数据为教学模拟数据，不对应任何真实学生与成绩。请勿录入个人敏感信息。
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(470px, 0.92fr);
  min-height: 100vh;
  background: var(--paper);
}

.login-showcase {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 30px;
  padding: 38px clamp(32px, 5vw, 76px) 31px;
  overflow: hidden;
  color: #f7f2e7;
  background:
    radial-gradient(680px 460px at 95% 0%, rgba(227, 168, 124, 0.27), transparent 68%),
    radial-gradient(520px 520px at 0% 100%, rgba(65, 130, 108, 0.28), transparent 70%),
    linear-gradient(138deg, #133a31 0%, #0e2f28 50%, #1f5445 100%);
}

.login-showcase::before {
  position: absolute;
  top: 16%;
  right: -160px;
  width: 470px;
  height: 470px;
  content: "";
  border: 1px solid rgba(255, 236, 215, 0.12);
  border-radius: 50%;
  box-shadow: inset 0 0 0 50px rgba(255, 236, 215, 0.025), inset 0 0 0 110px rgba(255, 236, 215, 0.018);
  pointer-events: none;
}

.showcase-top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.showcase-top .brand {
  padding: 0;
}

.showcase-tag {
  padding: 5px 12px;
  color: rgba(247, 242, 231, 0.6);
  font-size: 10.5px;
  letter-spacing: 0.08em;
  border: 1px solid rgba(255, 236, 215, 0.18);
  border-radius: 99px;
}

.showcase-main {
  position: relative;
  z-index: 1;
  max-width: 580px;
  margin: auto 0;
  padding: 10px 0;
}

.showcase-kicker {
  margin-bottom: 20px;
  color: #e8b38c;
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.24em;
}

.showcase-main h1 {
  font-family: var(--font-display);
  font-size: clamp(34px, 4.1vw, 58px);
  font-weight: 700;
  letter-spacing: 0.015em;
  line-height: 1.32;
}

.showcase-main h1 em {
  color: #f0c19d;
  font-style: normal;
}

.showcase-lead {
  max-width: 510px;
  margin-top: 22px;
  color: rgba(247, 242, 231, 0.64);
  font-size: 13.5px;
  line-height: 1.95;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 17px;
  margin-top: 34px;
}

.feature-list li {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.feature-icon {
  display: grid;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  place-items: center;
  color: #efc09b;
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 236, 215, 0.11);
  border-radius: 10px;
}

.feature-list strong {
  display: block;
  color: #fbf6ec;
  font-size: 13px;
  font-weight: 600;
}

.feature-list p {
  margin-top: 2px;
  color: rgba(247, 242, 231, 0.49);
  font-size: 12px;
  line-height: 1.65;
}

.grade-preview {
  position: relative;
  z-index: 1;
  width: min(100%, 430px);
  padding: 17px 19px 14px;
  background: rgba(255, 251, 242, 0.075);
  border: 1px solid rgba(255, 236, 215, 0.14);
  border-radius: 17px;
  box-shadow: 0 18px 40px rgba(0, 0, 0, 0.13);
  backdrop-filter: blur(12px);
  transform: rotate(-1.5deg);
  transition: transform 0.35s ease;
}

.grade-preview:hover {
  transform: rotate(0deg) translateY(-2px);
}

.grade-preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 11px;
  border-bottom: 1px dashed rgba(255, 236, 215, 0.16);
}

.preview-label {
  display: block;
  margin-bottom: 2px;
  color: rgba(247, 242, 231, 0.43);
  font-size: 9.5px;
  letter-spacing: 0.12em;
}

.grade-preview-head strong {
  color: #fff9ee;
  font-family: var(--font-display);
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.03em;
}

.preview-stamp {
  padding: 2px 8px;
  color: #f5cba9;
  font-size: 10px;
  border: 1px solid rgba(245, 203, 169, 0.38);
  border-radius: 5px;
}

.preview-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 0 10px;
}

.preview-no {
  color: rgba(247, 242, 231, 0.31);
  font-family: var(--font-mono);
  font-size: 11px;
}

.preview-name {
  display: flex;
  flex: 1;
  flex-direction: column;
  line-height: 1.45;
}

.preview-name strong {
  color: rgba(255, 250, 240, 0.86);
  font-size: 11.5px;
  font-weight: 500;
}

.preview-name small {
  color: rgba(247, 242, 231, 0.37);
  font-size: 10px;
}

.preview-score {
  color: #fbf5ea;
  font-family: var(--font-mono);
  font-size: 21px;
  font-weight: 600;
}

.preview-grade {
  display: grid;
  width: 30px;
  height: 30px;
  place-items: center;
  color: #153a32;
  font-family: var(--font-mono);
  font-size: 14px;
  font-weight: 700;
  background: #efc19d;
  border-radius: 9px;
}

.preview-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 9px;
  color: rgba(247, 242, 231, 0.46);
  font-size: 10px;
  border-top: 1px dashed rgba(255, 236, 215, 0.16);
}

.preview-foot span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.pulse {
  width: 5px;
  height: 5px;
  background: #8fd0b6;
  border-radius: 50%;
  box-shadow: 0 0 0 3px rgba(143, 208, 182, 0.13);
}

.showcase-foot {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  color: rgba(247, 242, 231, 0.38);
  font-size: 11px;
  letter-spacing: 0.02em;
}

.showcase-foot i {
  width: 3px;
  height: 3px;
  background: rgba(247, 242, 231, 0.26);
  border-radius: 50%;
}

.login-panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36px clamp(24px, 5vw, 72px);
  background:
    radial-gradient(520px 360px at 100% 0%, rgba(193, 118, 70, 0.1), transparent 65%),
    var(--paper);
}

.login-box {
  width: 100%;
  max-width: 430px;
}

.login-heading {
  margin-bottom: 22px;
}

.login-seal {
  display: grid;
  width: 46px;
  height: 46px;
  margin-bottom: 19px;
  place-items: center;
  color: var(--ink);
  background: linear-gradient(145deg, #fffdf8, #ece4d6);
  border: 1px solid var(--line);
  border-radius: 14px;
  box-shadow: var(--shadow-sm);
}

.login-kicker {
  margin-bottom: 6px;
  color: var(--accent-strong);
  font-size: 9.5px;
  font-weight: 700;
  letter-spacing: 0.22em;
}

.login-heading h2 {
  color: var(--ink);
  font-size: clamp(26px, 2.5vw, 32px);
  font-weight: 750;
  letter-spacing: 0.01em;
  line-height: 1.3;
}

.login-heading > p:last-child {
  margin-top: 8px;
  color: var(--muted);
  font-size: 12.5px;
}

.login-alert {
  margin-bottom: 16px;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.login-input {
  height: 46px;
  padding-top: 10px;
  padding-bottom: 10px;
  font-size: 13.5px;
  background: #fffefb;
  border-radius: 12px;
}

.input-wrap > .login-input {
  padding-left: 38px;
}

.password-wrap .login-input {
  padding-right: 42px;
}

.password-toggle {
  position: absolute;
  top: 50%;
  right: 6px;
  display: grid;
  width: 34px;
  height: 34px;
  padding: 0;
  place-items: center;
  color: var(--muted-2);
  background: transparent;
  border: 0;
  border-radius: 9px;
  transform: translateY(-50%);
}

.password-toggle:hover {
  color: var(--ink);
  background: var(--surface-tint);
}

.login-submit {
  height: 47px;
  margin-top: 3px;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.06em;
  border-radius: 12px;
}

.demo-divider {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 25px 0 14px;
  color: var(--muted-2);
  font-size: 10.5px;
  white-space: nowrap;
}

.demo-divider::before,
.demo-divider::after {
  flex: 1;
  height: 1px;
  content: "";
  background: var(--line);
}

.demo-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.demo-account {
  display: flex;
  align-items: center;
  gap: 11px;
  width: 100%;
  padding: 10px 11px;
  text-align: left;
  background: rgba(255, 253, 248, 0.56);
  border: 1px solid var(--line);
  border-radius: 13px;
  transition: transform 0.18s ease, background 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease;
}

.demo-account:hover:not(:disabled) {
  background: var(--surface);
  border-color: #cec3b0;
  box-shadow: var(--shadow-sm);
  transform: translateX(2px);
}

.demo-account:disabled {
  opacity: 0.7;
}

.demo-icon {
  display: grid;
  flex: 0 0 auto;
  width: 37px;
  height: 37px;
  place-items: center;
  color: var(--ink);
  background: var(--green-soft);
  border-radius: 11px;
}

.demo-icon.tone-amber {
  color: var(--accent-strong);
  background: var(--accent-soft);
}

.demo-icon.tone-blue {
  color: var(--blue);
  background: var(--blue-soft);
}

.demo-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.demo-text strong {
  display: flex;
  align-items: baseline;
  gap: 8px;
  flex-wrap: wrap;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
}

.demo-text strong small {
  color: var(--muted);
  font-family: var(--font-mono);
  font-size: 10px;
  font-weight: 400;
  letter-spacing: -0.02em;
}

.demo-text > span {
  overflow: hidden;
  color: var(--muted);
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.demo-arrow {
  display: grid;
  flex: 0 0 auto;
  width: 25px;
  height: 25px;
  place-items: center;
  color: var(--muted-2);
}

.login-footnote {
  margin-top: 18px;
  color: var(--muted-2);
  font-size: 10.5px;
  line-height: 1.7;
  text-align: center;
}

@media (max-width: 1100px) {
  .login-page {
    grid-template-columns: minmax(0, 0.92fr) minmax(440px, 1fr);
  }

  .feature-list {
    gap: 13px;
    margin-top: 26px;
  }

  .grade-preview {
    display: none;
  }
}

@media (max-width: 860px) {
  .login-page {
    display: flex;
    flex-direction: column;
  }

  .login-showcase {
    gap: 20px;
    padding: 23px 24px 25px;
  }

  .login-showcase::before,
  .feature-list,
  .showcase-lead,
  .showcase-foot {
    display: none;
  }

  .showcase-main {
    margin: 6px 0 0;
    padding: 0;
  }

  .showcase-kicker {
    display: none;
  }

  .showcase-main h1 {
    font-size: 27px;
  }

  .login-panel {
    flex: 1;
    align-items: flex-start;
    padding: 27px 22px 36px;
  }

  .login-box {
    max-width: 480px;
    margin: 0 auto;
  }

  .login-seal {
    display: none;
  }
}

@media (max-width: 480px) {
  .showcase-tag {
    display: none;
  }

  .login-showcase {
    padding: 19px 20px 21px;
  }

  .showcase-main h1 {
    font-size: 23px;
  }

  .login-panel {
    padding: 24px 17px 32px;
  }
}
</style>
