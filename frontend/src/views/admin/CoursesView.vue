<script setup>
import { onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'
import { categoryLabels, categoryTone, formatCredits } from '../../utils/format'

const courses = ref([])
const colleges = ref([])
const loading = ref(true)
const error = ref('')
const filters = reactive({ keyword: '', collegeId: '' })

const categoryOptions = [
  { value: 'GENERAL_REQUIRED', label: '通识必修', hint: '面向全校学生的通识教育必修课程' },
  { value: 'MAJOR_REQUIRED', label: '专业必修', hint: '专业培养方案中的核心必修课程' },
  { value: 'MAJOR_ELECTIVE', label: '专业选修', hint: '供专业方向选择的选修课程' },
  { value: 'GENERAL_ELECTIVE', label: '通识选修', hint: '拓展视野的通识类选修课程' },
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    courses.value = await http.get('/admin/courses', {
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
const form = reactive({ code: '', name: '', collegeId: '', category: 'MAJOR_REQUIRED', credits: 3.0, totalHours: 48 })
const formError = ref('')
const saving = ref(false)

function openCreate() {
  Object.assign(form, {
    code: '',
    name: '',
    collegeId: filters.collegeId || colleges.value[0]?.id || '',
    category: 'MAJOR_REQUIRED',
    credits: 3.0,
    totalHours: 48,
  })
  modal.mode = 'create'
  modal.id = null
  formError.value = ''
  modal.open = true
}

function openEdit(row) {
  Object.assign(form, {
    code: row.code,
    name: row.name,
    collegeId: row.collegeId,
    category: row.category,
    credits: Number(row.credits),
    totalHours: row.totalHours,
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
  if (!/^[A-Za-z0-9_-]{2,20}$/.test(form.code.trim())) {
    formError.value = '课程代码应为 2-20 位字母、数字、下划线或短横线'
    return
  }
  if (!form.name.trim()) {
    formError.value = '请填写课程名称'
    return
  }
  if (!form.collegeId) {
    formError.value = '请选择开课学院'
    return
  }
  const credits = Number(form.credits)
  if (!Number.isFinite(credits) || credits < 0.5 || credits > 10) {
    formError.value = '学分应在 0.5 到 10.0 之间'
    return
  }
  if (Math.abs(credits * 10 - Math.round(credits * 10)) > 1e-6) {
    formError.value = '学分最多保留 1 位小数'
    return
  }
  const hours = Number(form.totalHours)
  if (!Number.isInteger(hours) || hours < 8 || hours > 256) {
    formError.value = '总学时应为 8 到 256 之间的整数'
    return
  }
  saving.value = true
  try {
    const payload = {
      code: form.code.trim(),
      name: form.name.trim(),
      collegeId: Number(form.collegeId),
      category: form.category,
      credits,
      totalHours: hours,
    }
    if (modal.mode === 'create') {
      await http.post('/admin/courses', payload)
      notify.success('课程已创建')
    } else {
      await http.put(`/admin/courses/${modal.id}`, payload)
      notify.success('课程信息已更新')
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
    await http.delete(`/admin/courses/${confirmDialog.row.id}`)
    notify.success('课程已删除')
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
          <input v-model="filters.keyword" class="input input-sm" type="search" placeholder="搜索课程代码或名称" />
        </span>
        <select v-model="filters.collegeId" class="select input-sm college-filter" aria-label="按开课学院筛选" @change="load">
          <option value="">全部开课学院</option>
          <option v-for="college in colleges" :key="college.id" :value="college.id">{{ college.name }}</option>
        </select>
        <button class="btn btn-ghost btn-sm" type="submit"><AppIcon name="search" :size="15" />查询</button>
        <button v-if="filters.keyword || filters.collegeId" class="btn btn-subtle btn-sm" type="button" @click="reset">重置</button>
      </div>
      <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="17" />新建课程</button>
    </form>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载课程库…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="课程库加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!courses.length" class="card card-pad">
      <EmptyState icon="book" title="没有符合条件的课程" text="调整搜索关键词或学院筛选，或新建一门课程。">
        <button class="btn btn-ghost" type="button" @click="reset">重置筛选</button>
      </EmptyState>
    </div>
    <div v-else class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>课程代码</th>
            <th>课程名称</th>
            <th>开课学院</th>
            <th>课程类别</th>
            <th class="num">学分</th>
            <th class="num">总学时</th>
            <th class="num">开课次数</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in courses" :key="row.id">
            <td><span class="course-code">{{ row.code }}</span></td>
            <td><span class="cell-main">{{ row.name }}</span><span class="cell-sub">课程编号 #{{ row.id }}</span></td>
            <td>{{ row.collegeName }}</td>
            <td>
              <span class="badge" :class="`badge-${categoryTone[row.category] || 'muted'}`">
                <span class="badge-dot"></span>{{ categoryLabels[row.category] || row.category }}
              </span>
            </td>
            <td class="num">{{ formatCredits(row.credits) }}</td>
            <td class="num">{{ row.totalHours }} 学时</td>
            <td class="num">{{ row.offeringCount }} 次</td>
            <td>
              <div class="row-actions">
                <button class="btn btn-subtle btn-sm" type="button" @click="openEdit(row)"><AppIcon name="edit" :size="15" />编辑</button>
                <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除课程" aria-label="删除课程" @click="askDelete(row)"><AppIcon name="trash" :size="16" /></button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modal.mode === 'create' ? '新建课程' : '编辑课程'"
    subtitle="课程信息会带入教学班、成绩单和学业统计，已有开课记录的课程不建议随意调整学分"
    @close="closeModal"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">课程代码 <i class="required">*</i></span>
          <input v-model="form.code" class="input" maxlength="20" placeholder="例如：CS305" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">课程名称 <i class="required">*</i></span>
          <input v-model="form.name" class="input" maxlength="80" placeholder="例如：软件测试技术" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">开课学院 <i class="required">*</i></span>
          <select v-model="form.collegeId" class="select" :disabled="saving">
            <option value="" disabled>请选择学院</option>
            <option v-for="college in colleges" :key="college.id" :value="college.id">{{ college.name }}</option>
          </select>
        </label>
        <label class="field">
          <span class="field-label">课程类别 <i class="required">*</i></span>
          <select v-model="form.category" class="select" :disabled="saving">
            <option v-for="item in categoryOptions" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
          <span class="field-hint">{{ categoryOptions.find((item) => item.value === form.category)?.hint }}</span>
        </label>
        <label class="field">
          <span class="field-label">学分 <i class="required">*</i></span>
          <input v-model.number="form.credits" class="input" type="number" min="0.5" max="10" step="0.5" :disabled="saving" />
          <span class="field-hint">0.5–10.0，最多 1 位小数</span>
        </label>
        <label class="field">
          <span class="field-label">总学时 <i class="required">*</i></span>
          <input v-model.number="form.totalHours" class="input" type="number" min="8" max="256" step="1" :disabled="saving" />
          <span class="field-hint">8–256 的整数</span>
        </label>
      </div>
      <div class="alert alert-info">
        <AppIcon name="info" :size="16" />
        <span>成绩单中的课程类别与学分直接取自课程库，请确保课程名称、类别和学分与培养方案一致。</span>
      </div>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeModal">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="save">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />{{ saving ? '正在保存…' : '保存课程' }}
      </button>
    </template>
  </BaseModal>

  <ConfirmDialog
    :open="confirmDialog.open"
    title="删除课程"
    :message="`确定删除「${confirmDialog.row?.name || ''}」（${confirmDialog.row?.code || ''}）吗？已有教学班开课记录的课程不允许删除。`"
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

.course-code {
  display: inline-block;
  padding: 2px 8px;
  color: var(--ink-500);
  font-family: var(--font-mono);
  font-size: 11px;
  background: var(--green-soft);
  border-radius: 6px;
}

.danger-hover:hover {
  color: var(--red) !important;
  background: var(--red-soft) !important;
}
</style>
