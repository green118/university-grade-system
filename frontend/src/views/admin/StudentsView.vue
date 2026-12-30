<script setup>
import { onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import PaginationBar from '../../components/PaginationBar.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'

const students = ref([])
const total = ref(0)
const classes = ref([])
const loading = ref(true)
const error = ref('')
const filters = reactive({ keyword: '', classId: '', page: 1, size: 9 })

const statusLabels = { ACTIVE: '在籍', SUSPENDED: '休学', GRADUATED: '已毕业' }

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await http.get('/admin/students', {
      keyword: filters.keyword.trim() || undefined,
      classId: filters.classId || undefined,
      page: filters.page,
      size: filters.size,
    })
    students.value = data.content || []
    total.value = data.total || 0
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

async function loadClasses() {
  try {
    classes.value = await http.get('/admin/classes')
  } catch (err) {
    notify.error(`班级选项加载失败：${err.message}`)
  }
}

function search() {
  filters.page = 1
  load()
}

function reset() {
  filters.keyword = ''
  filters.classId = ''
  filters.page = 1
  load()
}

function changePage(page) {
  filters.page = page
  load()
}

const modal = reactive({ open: false, mode: 'create', id: null })
const form = reactive({
  studentNo: '',
  name: '',
  gender: '男',
  classId: '',
  enrollmentYear: new Date().getFullYear(),
  phone: '',
  email: '',
})
const formError = ref('')
const saving = ref(false)

function openCreate() {
  Object.assign(form, {
    studentNo: '',
    name: '',
    gender: '男',
    classId: filters.classId || classes.value[0]?.id || '',
    enrollmentYear: new Date().getFullYear(),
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
    studentNo: row.studentNo,
    name: row.name,
    gender: row.gender,
    classId: row.classId,
    enrollmentYear: row.enrollmentYear,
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
  if (!/^\d{8,12}$/.test(form.studentNo.trim())) {
    formError.value = '学号应为 8-12 位数字'
    return
  }
  if (!form.name.trim()) {
    formError.value = '请填写学生姓名'
    return
  }
  if (!form.classId) {
    formError.value = '请选择所属班级'
    return
  }
  if (form.email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email.trim())) {
    formError.value = '邮箱格式不正确'
    return
  }
  saving.value = true
  try {
    const payload = {
      studentNo: form.studentNo.trim(),
      name: form.name.trim(),
      gender: form.gender,
      classId: Number(form.classId),
      enrollmentYear: Number(form.enrollmentYear),
      phone: form.phone.trim() || null,
      email: form.email.trim() || null,
    }
    if (modal.mode === 'create') {
      await http.post('/admin/students', payload)
      notify.success('学生档案已创建')
    } else {
      await http.put(`/admin/students/${modal.id}`, payload)
      notify.success('学生档案已更新')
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
    await http.delete(`/admin/students/${confirmDialog.row.id}`)
    notify.success('学生档案已删除')
    confirmDialog.open = false
    if (students.value.length === 1 && filters.page > 1) filters.page -= 1
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

onMounted(async () => {
  await Promise.all([loadClasses(), load()])
})
</script>

<template>
  <div class="stack">
    <form class="toolbar" @submit.prevent="search">
      <div class="toolbar-group">
        <span class="search-box">
          <AppIcon name="search" :size="16" />
          <input v-model="filters.keyword" class="input input-sm" type="search" placeholder="搜索学号或姓名" />
        </span>
        <select v-model="filters.classId" class="select input-sm class-filter" aria-label="按班级筛选">
          <option value="">全部班级</option>
          <option v-for="item in classes" :key="item.id" :value="item.id">{{ item.name }} · {{ item.majorName }}</option>
        </select>
        <button class="btn btn-ghost btn-sm" type="submit"><AppIcon name="search" :size="15" />查询</button>
        <button v-if="filters.keyword || filters.classId" class="btn btn-subtle btn-sm" type="button" @click="reset">重置</button>
      </div>
      <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="17" />新建学生</button>
    </form>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载学生档案…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="学生档案加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!students.length" class="card card-pad">
      <EmptyState icon="users" :title="total ? '没有符合条件的学生' : '还没有学生档案'" :text="total ? '调整搜索关键词或班级筛选后重试。' : '可以逐个新建，或先导入班级与专业基础数据。'">
        <button v-if="total" class="btn btn-ghost" type="button" @click="reset">重置筛选</button>
        <button v-else class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="16" />新建学生</button>
      </EmptyState>
    </div>

    <template v-else>
      <div class="table-wrap">
        <table class="data-table students-table">
          <thead>
            <tr>
              <th>学生</th>
              <th>学号</th>
              <th>班级 / 专业</th>
              <th class="num">入学年份</th>
              <th>联系方式</th>
              <th>学籍状态</th>
              <th class="num">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in students" :key="row.id">
              <td class="nowrap">
                <div class="student-cell">
                  <span class="student-avatar" :class="row.gender === '女' ? 'female' : ''">{{ row.name.slice(0, 1) }}</span>
                  <div><span class="cell-main">{{ row.name }}</span><span class="cell-sub">{{ row.gender }} · 编号 #{{ row.id }}</span></div>
                </div>
              </td>
              <td><span class="mono student-no">{{ row.studentNo }}</span></td>
              <td>
                <span class="cell-main">{{ row.className }}</span>
                <span class="cell-sub">{{ row.majorName }} · {{ row.collegeName }}</span>
              </td>
              <td class="num">{{ row.enrollmentYear }} 年</td>
              <td>
                <span class="contact-line">{{ row.phone || '—' }}</span>
                <span class="cell-sub">{{ row.email || '未填写邮箱' }}</span>
              </td>
              <td><span class="badge badge-green"><span class="badge-dot"></span>{{ statusLabels[row.status] || row.status }}</span></td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-subtle btn-sm" type="button" @click="openEdit(row)"><AppIcon name="edit" :size="15" />编辑</button>
                  <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除学生" aria-label="删除学生" @click="askDelete(row)"><AppIcon name="trash" :size="16" /></button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar :page="filters.page" :size="filters.size" :total="total" @change="changePage" />
    </template>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.mode === 'create' ? '新建学生档案' : '编辑学生档案'"
    subtitle="学生档案与登录账号分离管理，可在“账号与权限”中为在籍学生开通登录账号"
    @close="closeModal"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">学号 <i class="required">*</i></span>
          <input v-model="form.studentNo" class="input" maxlength="12" inputmode="numeric" placeholder="8-12 位数字" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">姓名 <i class="required">*</i></span>
          <input v-model="form.name" class="input" maxlength="40" placeholder="请输入学生姓名" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">性别 <i class="required">*</i></span>
          <select v-model="form.gender" class="select" :disabled="saving"><option value="男">男</option><option value="女">女</option></select>
        </label>
        <label class="field">
          <span class="field-label">入学年份 <i class="required">*</i></span>
          <input v-model.number="form.enrollmentYear" class="input" type="number" min="2000" max="2100" step="1" :disabled="saving" />
        </label>
        <label class="field span-2">
          <span class="field-label">所属班级 <i class="required">*</i></span>
          <select v-model="form.classId" class="select" :disabled="saving">
            <option value="" disabled>请选择行政班</option>
            <option v-for="item in classes" :key="item.id" :value="item.id">{{ item.name }} · {{ item.majorName }}（{{ item.collegeName }}）</option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">手机号</span>
          <input v-model="form.phone" class="input" maxlength="20" placeholder="选填" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">邮箱</span>
          <input v-model="form.email" class="input" type="email" maxlength="80" placeholder="选填，例如：name@stu.campus.edu.cn" :disabled="saving" />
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
    title="删除学生档案"
    :message="`确定删除「${confirmDialog.row?.name || ''}」（${confirmDialog.row?.studentNo || ''}）的学生档案吗？已有成绩或关联登录账号的学生不允许删除。`"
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
.class-filter {
  min-width: 210px;
}

.student-avatar {
  display: grid;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  place-items: center;
  color: var(--blue);
  font-family: var(--font-display);
  font-size: 14px;
  font-weight: 650;
  background: var(--blue-soft);
  border-radius: 10px;
}

.student-avatar.female {
  color: var(--accent-strong);
  background: var(--accent-soft);
}

.student-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.student-no {
  color: var(--ink-700);
  font-size: 12px;
  letter-spacing: -0.01em;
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

@media (max-width: 600px) {
  .class-filter {
    flex: 1;
    min-width: 0;
  }
}
</style>
