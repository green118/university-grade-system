<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { authState, setAuth } from '../../stores/auth'
import { notify } from '../../stores/toast'
import { formatDateTime, roleLabels } from '../../utils/format'

const users = ref([])
const teachers = ref([])
const students = ref([])
const loading = ref(true)
const error = ref('')
const filters = reactive({ role: '', keyword: '' })

const roleTabs = [
  { value: '', label: '全部账号' },
  { value: 'ADMIN', label: '教务管理员' },
  { value: 'TEACHER', label: '教师' },
  { value: 'STUDENT', label: '学生' },
]

const roleCounts = computed(() => {
  const counts = { '': users.value.length, ADMIN: 0, TEACHER: 0, STUDENT: 0 }
  for (const item of users.value) counts[item.role] = (counts[item.role] || 0) + 1
  return counts
})

const visibleUsers = computed(() => {
  const query = filters.keyword.trim().toLowerCase()
  return users.value.filter((item) => {
    if (filters.role && item.role !== filters.role) return false
    if (!query) return true
    return `${item.username} ${item.displayName} ${item.linkedName || ''}`.toLowerCase().includes(query)
  })
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    users.value = await http.get('/admin/users')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadRefs() {
  try {
    const [teacherData, studentData] = await Promise.all([
      http.get('/admin/teachers'),
      http.get('/admin/students', { page: 1, size: 100 }),
    ])
    teachers.value = teacherData || []
    students.value = studentData.content || []
  } catch (err) {
    notify.error(`档案选项加载失败：${err.message}`)
  }
}

function switchRole(role) {
  filters.role = role
}

function reset() {
  filters.role = ''
  filters.keyword = ''
}

function refOptions(role) {
  if (role === 'TEACHER') return teachers.value.map((item) => ({ value: item.id, label: `${item.name} · ${item.teacherNo}（${item.collegeName}）` }))
  if (role === 'STUDENT') return students.value.map((item) => ({ value: item.id, label: `${item.name} · ${item.studentNo}（${item.className}）` }))
  return []
}

const modal = reactive({ open: false, mode: 'create', id: null })
const form = reactive({ username: '', displayName: '', role: 'STUDENT', refId: '', enabled: true, password: '' })
const formError = ref('')
const saving = ref(false)
const editingSelf = computed(() => modal.mode === 'edit' && modal.id === authState.user?.id)
const currentRefOptions = computed(() => refOptions(form.role))

function openCreate() {
  Object.assign(form, {
    username: '',
    displayName: '',
    role: filters.role && filters.role !== 'ADMIN' ? filters.role : 'STUDENT',
    refId: '',
    enabled: true,
    password: '',
  })
  form.refId = refOptions(form.role)[0]?.value || ''
  modal.mode = 'create'
  modal.id = null
  formError.value = ''
  modal.open = true
}

function openEdit(row) {
  Object.assign(form, {
    username: row.username,
    displayName: row.displayName,
    role: row.role,
    refId: row.refId || '',
    enabled: row.enabled,
    password: '',
  })
  modal.mode = 'edit'
  modal.id = row.id
  formError.value = ''
  modal.open = true
}

function onRoleChange() {
  if (editingSelf.value) return
  const options = refOptions(form.role)
  if (!options.some((item) => item.value === form.refId)) {
    form.refId = options[0]?.value || ''
  }
}

function closeModal() {
  if (saving.value) return
  modal.open = false
}

async function save() {
  formError.value = ''
  if (modal.mode === 'create' && !/^[A-Za-z0-9_]{3,30}$/.test(form.username.trim())) {
    formError.value = '用户名应为 3-30 位字母、数字或下划线'
    return
  }
  if (!form.displayName.trim()) {
    formError.value = '请填写显示名称'
    return
  }
  if (form.role !== 'ADMIN' && !form.refId) {
    formError.value = form.role === 'TEACHER' ? '请选择要绑定的教师档案' : '请选择要绑定的学生档案'
    return
  }
  const passwordPattern = /^(?=.*[A-Za-z])(?=.*\d).{6,64}$/
  if (modal.mode === 'create') {
    if (!passwordPattern.test(form.password)) {
      formError.value = '初始密码需为 6-64 位，且同时包含字母和数字'
      return
    }
  } else if (form.password && !passwordPattern.test(form.password)) {
    formError.value = '新密码需为 6-64 位，且同时包含字母和数字'
    return
  }
  saving.value = true
  try {
    const base = {
      displayName: form.displayName.trim(),
      role: form.role,
      refId: form.role === 'ADMIN' ? null : Number(form.refId),
    }
    let result
    if (modal.mode === 'create') {
      result = await http.post('/admin/users', {
        ...base,
        username: form.username.trim(),
        password: form.password,
      })
      notify.success(`账号「${result.username}」已创建并启用`)
    } else {
      result = await http.put(`/admin/users/${modal.id}`, {
        ...base,
        enabled: Boolean(form.enabled),
        password: form.password ? form.password : null,
      })
      if (modal.id === authState.user?.id) {
        setAuth({ token: authState.token, user: { ...authState.user, displayName: result.displayName } })
      }
      notify.success(form.password ? '账号信息与密码已更新' : '账号信息已更新')
    }
    modal.open = false
    await load()
  } catch (err) {
    formError.value = err.message
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadRefs(), load()])
})
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="filter-pills">
        <button
          v-for="tab in roleTabs"
          :key="tab.value"
          class="chip"
          :class="{ active: filters.role === tab.value }"
          type="button"
          @click="switchRole(tab.value)"
        >
          {{ tab.label }}<span class="chip-count">{{ roleCounts[tab.value] || 0 }}</span>
        </button>
      </div>
      <div class="toolbar-group">
        <form class="row wrap" @submit.prevent="load">
          <span class="search-box">
            <AppIcon name="search" :size="16" />
            <input v-model="filters.keyword" class="input input-sm" type="search" placeholder="用户名、显示名称或档案姓名" />
          </span>
          <button class="btn btn-ghost btn-sm" type="submit"><AppIcon name="search" :size="15" />查询</button>
          <button v-if="filters.role || filters.keyword" class="btn btn-subtle btn-sm" type="button" @click="reset">重置</button>
        </form>
        <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="17" />新建账号</button>
      </div>
    </div>

    <div class="alert alert-info">
      <AppIcon name="shield" :size="16" />
      <span>
        账号用于身份认证，角色决定可访问的功能边界：<strong>教务管理员</strong>管理全局业务，<strong>教师</strong>只能管理本人教学班，
        <strong>学生</strong>只能查看本人成绩与复查申请。每个教师或学生档案只能绑定一个账号。
      </span>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载账号列表…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="账号列表加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!visibleUsers.length" class="card card-pad">
      <EmptyState icon="shield" title="没有符合条件的账号" text="调整角色或搜索关键词，或新建一个登录账号。">
        <button v-if="filters.role || filters.keyword" class="btn btn-ghost" type="button" @click="reset">重置筛选</button>
        <button v-else class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="16" />新建账号</button>
      </EmptyState>
    </div>

    <div v-else class="table-wrap">
      <table class="data-table users-table">
        <thead>
          <tr>
            <th>账号</th>
            <th>用户名</th>
            <th>角色</th>
            <th>绑定档案</th>
            <th>状态</th>
            <th>创建时间</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in visibleUsers" :key="row.id">
            <td class="nowrap">
              <div class="user-cell">
                <span class="account-avatar" :class="`role-${row.role.toLowerCase()}`">{{ row.displayName.slice(0, 1) }}</span>
                <div>
                  <span class="cell-main">{{ row.displayName }}</span>
                  <span class="cell-sub">{{ row.id === authState.user?.id ? '当前登录账号' : `账号编号 #${row.id}` }}</span>
                </div>
              </div>
            </td>
            <td><span class="mono username-text">{{ row.username }}</span></td>
            <td>
              <span class="badge" :class="row.role === 'ADMIN' ? 'badge-amber' : row.role === 'TEACHER' ? 'badge-blue' : 'badge-green'">
                <span class="badge-dot"></span>{{ roleLabels[row.role] || row.role }}
              </span>
            </td>
            <td>
              <template v-if="row.role === 'ADMIN'"><span class="muted">教务处 · 全局管理</span></template>
              <template v-else>
                <span class="cell-main">{{ row.linkedName || '档案缺失' }}</span>
                <span class="cell-sub">{{ row.role === 'TEACHER' ? '教师档案' : '学生档案' }} #{{ row.refId || '—' }}</span>
              </template>
            </td>
            <td>
              <span v-if="row.enabled" class="badge badge-green"><span class="badge-dot"></span>已启用</span>
              <span v-else class="badge badge-red"><span class="badge-dot"></span>已停用</span>
            </td>
            <td class="nowrap muted">{{ formatDateTime(row.createdAt) }}</td>
            <td>
              <div class="row-actions">
                <button class="btn btn-subtle btn-sm" type="button" @click="openEdit(row)"><AppIcon name="edit" :size="15" />编辑</button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.mode === 'create' ? '新建登录账号' : `编辑账号 · ${form.username}`"
    :subtitle="modal.mode === 'create' ? '为新用户分配角色并绑定教师或学生档案' : '可修改显示名称、角色绑定、启用状态，或重置密码'"
    @close="closeModal"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">用户名 <i class="required">*</i></span>
          <input v-model="form.username" class="input" maxlength="30" autocomplete="off" placeholder="3-30 位字母、数字或下划线" :disabled="saving || modal.mode === 'edit'" />
          <span class="field-hint">{{ modal.mode === 'edit' ? '用户名创建后不可修改' : '登录时使用，建议使用工号或学号' }}</span>
        </label>
        <label class="field">
          <span class="field-label">显示名称 <i class="required">*</i></span>
          <input v-model="form.displayName" class="input" maxlength="40" placeholder="在界面中展示的名称" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">角色 <i class="required">*</i></span>
          <select v-model="form.role" class="select" :disabled="saving || editingSelf" @change="onRoleChange">
            <option value="ADMIN">教务管理员</option>
            <option value="TEACHER">教师</option>
            <option value="STUDENT">学生</option>
          </select>
          <span v-if="editingSelf" class="field-hint">不能修改当前登录账号的角色</span>
        </label>
        <label class="field">
          <span class="field-label">绑定档案 <i v-if="form.role !== 'ADMIN'" class="required">*</i></span>
          <select v-if="form.role !== 'ADMIN'" v-model="form.refId" class="select" :disabled="saving || editingSelf">
            <option value="" disabled>请选择{{ form.role === 'TEACHER' ? '教师' : '学生' }}档案</option>
            <option v-for="option in currentRefOptions" :key="option.value" :value="option.value">{{ option.label }}</option>
          </select>
          <input v-else class="input" value="教务处 · 全局管理（无需绑定档案）" disabled />
          <span v-if="form.role === 'STUDENT' && students.length >= 100" class="field-hint">档案下拉最多加载前 100 名学生；演示数据共 72 人，全部可选。</span>
        </label>
        <label class="field span-2">
          <span class="field-label">{{ modal.mode === 'create' ? '初始密码' : '重置密码' }} <i v-if="modal.mode === 'create'" class="required">*</i></span>
          <input
            v-model="form.password"
            class="input"
            type="password"
            maxlength="64"
            autocomplete="new-password"
            :placeholder="modal.mode === 'create' ? '6-64 位，需同时包含字母和数字' : '留空表示不修改密码'"
            :disabled="saving"
          />
          <span class="field-hint">密码使用 PBKDF2-HMAC-SHA256 加盐存储。{{ modal.mode === 'edit' ? '重置密码后，该账号现有登录令牌在过期前仍可能有效，建议同时通知用户重新登录。' : '请通过安全方式告知用户，并提醒首次登录后修改。' }}</span>
        </label>
      </div>
      <label v-if="modal.mode === 'edit'" class="enable-row" :class="{ disabled: editingSelf }">
        <span>
          <strong>账号启用状态</strong>
          <small>{{ editingSelf ? '当前登录的管理员账号不能停用自身' : '停用后该账号无法登录，已有令牌也会在下次请求时被拒绝' }}</small>
        </span>
        <button
          class="switch"
          :class="{ on: form.enabled }"
          type="button"
          role="switch"
          :aria-checked="form.enabled"
          :disabled="saving || editingSelf"
          @click="form.enabled = !form.enabled"
        >
          <span></span>
        </button>
      </label>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeModal">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="save">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />{{ saving ? '正在保存…' : (modal.mode === 'create' ? '创建账号' : '保存修改') }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.users-table {
  min-width: 920px;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.account-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 35px;
  height: 35px;
  place-items: center;
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 650;
  background: var(--green-soft);
  border-radius: 10px;
}

.account-avatar.role-admin {
  color: var(--accent-strong);
  background: var(--accent-soft);
}

.account-avatar.role-teacher {
  color: var(--blue);
  background: var(--blue-soft);
}

.username-text {
  color: var(--ink-700);
  font-size: 12px;
}

.enable-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 14px;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
}

.enable-row.disabled {
  opacity: 0.7;
}

.enable-row strong {
  display: block;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
}

.enable-row small {
  display: block;
  margin-top: 2px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.6;
}

.switch {
  position: relative;
  flex: 0 0 auto;
  width: 40px;
  height: 23px;
  padding: 0;
  background: #d9d2c5;
  border: 0;
  border-radius: 99px;
  transition: background 0.18s ease;
}

.switch span {
  position: absolute;
  top: 3px;
  left: 3px;
  width: 17px;
  height: 17px;
  background: #fff;
  border-radius: 50%;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.18);
  transition: transform 0.18s ease;
}

.switch.on {
  background: var(--ink-500);
}

.switch.on span {
  transform: translateX(17px);
}
</style>
