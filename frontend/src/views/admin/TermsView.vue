<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'
import { formatDate } from '../../utils/format'

const terms = ref([])
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  error.value = ''
  try {
    terms.value = await http.get('/admin/terms')
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function weeksOf(term) {
  const start = new Date(`${term.startDate}T00:00:00`)
  const end = new Date(`${term.endDate}T00:00:00`)
  if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) return '—'
  return Math.max(1, Math.round((end - start) / (7 * 24 * 3600 * 1000)))
}

const formModal = reactive({ open: false, mode: 'create', id: null })
const form = reactive({ name: '', startDate: '', endDate: '', current: false })
const formError = ref('')
const saving = ref(false)

function openCreate() {
  Object.assign(form, { name: '', startDate: '', endDate: '', current: false })
  formError.value = ''
  formModal.mode = 'create'
  formModal.id = null
  formModal.open = true
}

function openEdit(row) {
  Object.assign(form, { name: row.name, startDate: row.startDate, endDate: row.endDate, current: row.current })
  formError.value = ''
  formModal.mode = 'edit'
  formModal.id = row.id
  formModal.open = true
}

function closeForm() {
  if (saving.value) return
  formModal.open = false
}

function validateForm() {
  if (!form.name.trim()) return '请填写学期名称，例如：2026-2027学年第一学期'
  if (!form.startDate || !form.endDate) return '请选择学期开始与结束日期'
  if (form.endDate <= form.startDate) return '结束日期必须晚于开始日期'
  return ''
}

async function save() {
  formError.value = validateForm()
  if (formError.value) return
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      startDate: form.startDate,
      endDate: form.endDate,
      current: form.current,
    }
    if (formModal.mode === 'create') {
      await http.post('/admin/terms', payload)
      notify.success('学期已创建')
    } else {
      await http.put(`/admin/terms/${formModal.id}`, payload)
      notify.success('学期信息已更新')
    }
    formModal.open = false
    await load()
  } catch (err) {
    formError.value = err.message
  } finally {
    saving.value = false
  }
}

const settingCurrentId = ref(null)

async function setCurrent(row) {
  if (row.current) return
  settingCurrentId.value = row.id
  try {
    await http.put(`/admin/terms/${row.id}`, {
      name: row.name,
      startDate: row.startDate,
      endDate: row.endDate,
      current: true,
    })
    notify.success(`已将「${row.name}」设为当前学期，工作台默认统计该学期`)
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    settingCurrentId.value = null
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

async function removeTerm() {
  if (!confirmDialog.row) return
  confirmDialog.loading = true
  try {
    await http.delete(`/admin/terms/${confirmDialog.row.id}`)
    notify.success('学期已删除')
    confirmDialog.open = false
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

const currentCount = computed(() => terms.value.filter((item) => item.current).length)

onMounted(load)
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <p class="toolbar-note">
        <AppIcon name="info" :size="15" />
        当前共有 <strong>{{ terms.length }}</strong> 个学期，其中 <strong>{{ currentCount }}</strong> 个被标记为当前学期。工作台与教师端默认读取当前学期。
      </p>
      <button class="btn btn-primary" type="button" @click="openCreate">
        <AppIcon name="plus" :size="17" />新建学期
      </button>
    </div>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载学期列表…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="学期列表加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>
    <div v-else-if="!terms.length" class="card card-pad">
      <EmptyState icon="calendar" title="还没有学期" text="创建第一个学期并设置起止日期，之后即可在学期下编排教学班。">
        <button class="btn btn-primary" type="button" @click="openCreate"><AppIcon name="plus" :size="16" />新建学期</button>
      </EmptyState>
    </div>
    <div v-else class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>学期名称</th>
            <th>开始日期</th>
            <th>结束日期</th>
            <th class="num">教学周</th>
            <th class="num">教学班</th>
            <th>状态</th>
            <th class="num">操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="row in terms" :key="row.id">
            <td>
              <span class="cell-main">{{ row.name }}</span>
              <span class="cell-sub">学期编号 #{{ row.id }}</span>
            </td>
            <td class="nowrap num">{{ formatDate(row.startDate) }}</td>
            <td class="nowrap num">{{ formatDate(row.endDate) }}</td>
            <td class="num">{{ weeksOf(row) }} 周</td>
            <td class="num">{{ row.offeringCount }}</td>
            <td>
              <span v-if="row.current" class="badge badge-green"><span class="badge-dot"></span>当前学期</span>
              <span v-else class="badge badge-muted"><span class="badge-dot"></span>历史 / 规划</span>
            </td>
            <td>
              <div class="row-actions">
                <button
                  v-if="!row.current"
                  class="btn btn-ghost btn-sm"
                  type="button"
                  :disabled="settingCurrentId === row.id"
                  @click="setCurrent(row)"
                >
                  <span v-if="settingCurrentId === row.id" class="spinner"></span>
                  {{ settingCurrentId === row.id ? '设置中' : '设为当前' }}
                </button>
                <button class="btn btn-subtle btn-icon" type="button" title="编辑学期" aria-label="编辑学期" @click="openEdit(row)">
                  <AppIcon name="edit" :size="16" />
                </button>
                <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除学期" aria-label="删除学期" @click="askDelete(row)">
                  <AppIcon name="trash" :size="16" />
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>

  <BaseModal
    :open="formModal.open"
    :title="formModal.mode === 'create' ? '新建学期' : '编辑学期'"
    subtitle="设置教学周期与当前学期标记，供教学班、成绩统计和教师工作台使用"
    @close="closeForm"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>
      <label class="field">
        <span class="field-label">学期名称 <i class="required">*</i></span>
        <input v-model="form.name" class="input" maxlength="40" placeholder="例如：2026-2027学年第一学期" :disabled="saving" />
        <span class="field-hint">建议使用“学年 + 学期”格式，便于按学期归档与查询。</span>
      </label>
      <div class="form-grid">
        <label class="field">
          <span class="field-label">开始日期 <i class="required">*</i></span>
          <input v-model="form.startDate" class="input" type="date" :disabled="saving" />
        </label>
        <label class="field">
          <span class="field-label">结束日期 <i class="required">*</i></span>
          <input v-model="form.endDate" class="input" type="date" :disabled="saving" />
        </label>
      </div>
      <label class="check-card" :class="{ checked: form.current }">
        <input v-model="form.current" type="checkbox" :disabled="saving" />
        <span class="check-mark"><AppIcon v-if="form.current" name="check" :size="13" /></span>
        <span>
          <strong>设为当前学期</strong>
          <small>设置后，其他学期的“当前”标记会自动取消；教务工作台与教师工作台将默认统计该学期。</small>
        </span>
      </label>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeForm">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="save">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />{{ saving ? '正在保存…' : (formModal.mode === 'create' ? '创建学期' : '保存修改') }}
      </button>
    </template>
  </BaseModal>

  <ConfirmDialog
    :open="confirmDialog.open"
    title="删除学期"
    :message="`确定删除「${confirmDialog.row?.name || ''}」吗？仅当该学期下没有教学班时才允许删除。`"
    confirm-text="删除学期"
    danger
    :loading="confirmDialog.loading"
    @cancel="closeConfirm"
    @confirm="removeTerm"
  >
    <template #icon><AppIcon name="trash" :size="19" /></template>
  </ConfirmDialog>
</template>

<style scoped>
.toolbar-note {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.7;
}

.toolbar-note .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
  color: var(--ink-500);
}

.toolbar-note strong {
  color: var(--ink);
  font-weight: 650;
}

.danger-hover:hover {
  color: var(--red) !important;
  background: var(--red-soft) !important;
}

.check-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 13px 14px;
  cursor: pointer;
  background: var(--surface-soft);
  border: 1px solid var(--line);
  border-radius: 12px;
  transition: all 0.16s ease;
}

.check-card.checked {
  background: #f1f8f4;
  border-color: #c7dfd2;
}

.check-card input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}

.check-mark {
  display: grid;
  flex: 0 0 auto;
  width: 17px;
  height: 17px;
  margin-top: 1px;
  place-items: center;
  color: #fff;
  background: var(--surface);
  border: 1.5px solid var(--line-strong);
  border-radius: 5px;
}

.check-card.checked .check-mark {
  background: var(--ink-500);
  border-color: var(--ink-500);
}

.check-card strong {
  display: block;
  color: var(--ink);
  font-size: 12.5px;
  font-weight: 650;
}

.check-card small {
  display: block;
  margin-top: 2px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.65;
}
</style>
