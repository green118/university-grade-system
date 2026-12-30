<script setup>
import { onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'

const teachers = ref([])
const colleges = ref([])
const loading = ref(true)
const error = ref('')
const filters = reactive({ keyword: '', collegeId: '' })
const titles = ['教授', '副教授', '讲师', '助教']

async function load() {
  loading.value = true
  error.value = ''
  try {
    teachers.value = await http.get('/admin/teachers', {
      keyword: filters.keyword.trim() || undefined,
      collegeId: filters.collegeId || undefined,
    })
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadColleges() {
  try {
    colleges.value = await http.get('/admin/colleges')
  } catch (err) {
    notify.error(`学院选项加载失败：${err.message}`)
  }
}

function reset() {
  filters.keyword = ''
  filters.collegeId = ''
  load()
}

const modal = reactive({ open: false, mode: 'create', id: null })
const form = reactive({ teacherNo: '', name: '', gender: '男', title: '讲师', collegeId: '', phone: '', email: '' })
const formError = ref('')
const saving = ref(false)

function openCreate() {
  Object.assign(form, {
    teacherNo: '',
    name: '',
    gender: '男',
    title: '讲师',
    collegeId: filters.collegeId || colleges.value[0]?.id || '',
    phone: '',
    email: '',
  })
  modal.mode = 'create'
  modal.id = null
  formError.value = ''
  modal.open = true
}

function openEdit(row) {
  Object.assign(form, {
    teacherNo: row.teacherNo,
    name: row.name,
    gender: row.gender,
    title: row.title,
    collegeId: row.collegeId,
    phone: row.phone || '',
    email: row.email || '',
  })
  modal.mode = 'edit'
  modal.id = row.id
  formError.value = ''
  modal.open = true
}

function closeModal() {
  if (saving.value) return
  modal.open = false
}

async function save() {
  formError.value = ''
  if (!/^[A-Za-z0-9]{4,20}$/.test(form.teacherNo.trim())) {
    formError.value = '工号应为 4-20 位字母或数字'
    return
  }
  if (!form.name.trim()) {
    formError.value = '请填写教师姓名'
    return
  }
  if (!form.collegeId) {
    formError.value = '请选择所属学院'
    return
  }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
    formError.value = '邮箱格式不正确'
    return
  }
  saving.value = true
  try {
    const payload = {
      teacherNo: form.teacherNo.trim(),
      name: form.name.trim(),
      gender: form.gender,
      title: form.title.trim(),
      collegeId: Number(form.collegeId),
      phone: form.phone.trim() || null,
      email: form.email.trim() || null,
    }
    if (modal.mode === 'create') {
      await http.post('/admin/teachers', payload)
      notify.success('教师档案已创建')
    } else {
      await http.put(`/admin/teachers/${modal.id}`, payload)
      notify.success('教师档案已更新')
    }
    modal.open = false
    await load()
  } catch (err) {
    formError.value = err.message
  } finally {
    saving.value = false
  }
}

const confirmDialog = reactive({ open: false, row: null, loading: false })

function askDelete(row) {
  confirmDialog.row = row
  confirmDialog.open = true
  confirmDialog.loading = false
}

function closeConfirm() {
  if (confirmDialog.loading) return
  confirmDialog.open = false
}

async function remove() {
  if (!confirmDialog.row) return
  confirmDialog.loading = true
  try {
    await http.delete(`/admin/teachers/${confirmDialog.row.id}`)
    notify.success('教师档案已删除')
    confirmDialog.open = false
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

onMounted(async () => {
  await Promise.all([loadColleges(), load()])
})
</script>

<template>
  <div class="stack">
    <form class="toolbar" @submit.prevent="load">
      <div class="toolbar-group">
        <span class="search-box">
          <AppIcon name="search" :size="16" />
          <input v-model="filters.keyword" class="input input-sm" type="search" placeholder="搜索工号或姓名" />
        </span>
        <select v-model="filters.collegeId" class="select input-sm college-filter" aria-label="按学院筛选" @change="load">
          <option value="">全部学院</option>
          <option v-for="college in colleges" :key="college.id" :value="college.id">{{ college.name }}</option>
        </select>
        <button class="btn btn-ghost btn-sm" type="submit"><AppIcon name="search" :size="15" />查询</button>
        <button v-if="filters.keyword || filters.collegeId" class="btn btn-subtle btn-sm" type="button" @click="reset">重置</button>
      </div>
      <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="17" />新建教师</button>
    </form>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载教师档案…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="教师档案加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!teachers.length" class="card card-pad">
      <EmptyState icon="user-check" title="没有符合条件的教师" text="调整搜索关键词或学院筛选，或新建教师档案。">
        <button class="btn btn-ghost" type="button" @click="reset">重置筛选</button>
      </EmptyState>
    </div>
    <div v-else class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>教师</th>
            <th>工号</th>
            <th>所属学院</th>
            <th>职称</th>
            <th>联系方式</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in teachers" :key="row.id">
            <td class="nowrap">
              <div class="teacher-cell">
                <span class="teacher-avatar">{{ row.name.slice(0, 1) }}</span>
                <div><span class="cell-main">{{ row.name }}</span><span class="cell-sub">{{ row.gender }} · 编号 #{{ row.id }}</span></div>
              </div>
            </td>
            <td><span class="mono teacher-no">{{ row.teacherNo }}</span></td>
            <td>{{ row.collegeName }}</td>
            <td><span class="badge" :class="row.title === '教授' ? 'badge-green' : row.title === '副教授' ? 'badge-blue' : 'badge-muted'"><span class="badge-dot"></span>{{ row.title }}</span></td>
            <td>
              <span class="contact-line">{{ row.phone || '—' }}</span>
              <span class="cell-sub">{{ row.email || '未填写邮箱' }}</span>
            </td>
            <td>
              <div class="row-actions">
                <button class="btn btn-subtle btn-sm" type="button" @click="openEdit(row)"><AppIcon name="edit" :size="15" />编辑</button>
                <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除教师" aria-label="删除教师" @click="askDelete(row)"><AppIcon name="trash" :size="16" /></button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.mode === 'create' ? '新建教师档案' : '编辑教师档案'"
    subtitle="教师档案是排课、成绩录入和登录账号绑定的依据"
    @close="closeModal"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">工号 <i class="required">*</i></span>
          <input v-model="form.teacherNo" class="input" maxlength="20" placeholder="例如：T1014" :disabled="saving" />
          <span class="field-hint">4-20 位字母或数字</span>
        </label>
        <label class="field">
          <span class="field-label">姓名 <i class="required">*</i></span>
          <input v-model="form.name" class="input" maxlength="40" placeholder="请输入教师姓名" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">性别 <i class="required">*</i></span>
          <select v-model="form.gender" class="select" :disabled="saving"><option value="男">男</option><option value="女">女</option></select>
        </label>
        <label class="field">
          <span class="field-label">职称 <i class="required">*</i></span>
          <select v-model="form.title" class="select" :disabled="saving"><option v-for="item in titles" :key="item" :value="item">{{ item }}</option></select>
        </label>
        <label class="field span-2">
          <span class="field-label">所属学院 <i class="required">*</i></span>
          <select v-model="form.collegeId" class="select" :disabled="saving">
            <option value="" disabled>请选择学院</option>
            <option v-for="college in colleges" :key="college.id" :value="college.id">{{ college.name }}</option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">手机号</span>
          <input v-model="form.phone" class="input" maxlength="20" placeholder="选填" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">邮箱</span>
          <input v-model="form.email" class="input" type="email" maxlength="80" placeholder="选填，例如：t1014@campus.edu.cn" :disabled="saving" />
        </label>
      </div>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeModal">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="save">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />{{ saving ? '正在保存…' : '保存档案' }}
      </button>
    </template>
  </BaseModal>

  <ConfirmDialog
    :open="confirmDialog.open"
    title="删除教师档案"
    :message="`确定删除「${confirmDialog.row?.name || ''}」（${confirmDialog.row?.teacherNo || ''}）的教师档案吗？仍有教学班或关联登录账号的教师不允许删除。`"
    confirm-text="确认删除"
    danger
    :loading="confirmDialog.loading"
    @cancel="closeConfirm"
    @confirm="remove"
  >
    <template #icon><AppIcon name="trash" :size="19" /></template>
  </ConfirmDialog>
</template>

<style scoped>
.college-filter {
  min-width: 180px;
}

.teacher-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  place-items: center;
  color: var(--ink);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 650;
  background: var(--green-soft);
  border-radius: 10px;
}

.teacher-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.teacher-no {
  color: var(--ink-700);
  font-size: 12px;
}

.contact-line {
  display: block;
  color: var(--text);
  font-size: 12px;
  white-space: nowrap;
}

.danger-hover:hover {
  color: var(--red) !important;
  background: var(--red-soft) !important;
}
</style>
