<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AppIcon from '../../components/AppIcon.vue'
import BaseModal from '../../components/BaseModal.vue'
import ConfirmDialog from '../../components/ConfirmDialog.vue'
import EmptyState from '../../components/EmptyState.vue'
import { http } from '../../api/http'
import { notify } from '../../stores/toast'

const activeTab = ref('college')
const keyword = ref('')
const colleges = ref([])
const majors = ref([])
const classes = ref([])
const loading = ref(true)
const error = ref('')

const tabs = computed(() => [
  { value: 'college', label: '学院', count: colleges.value.length, icon: 'building' },
  { value: 'major', label: '专业', count: majors.value.length, icon: 'book' },
  { value: 'class', label: '班级', count: classes.value.length, icon: 'users' },
])

const addLabel = computed(() => ({ college: '新建学院', major: '新建专业', class: '新建班级' }[activeTab.value]))

const filteredColleges = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  return q ? colleges.value.filter((item) => `${item.name}${item.code}`.toLowerCase().includes(q)) : colleges.value
})
const filteredMajors = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  return q ? majors.value.filter((item) => `${item.name}${item.code}${item.collegeName}`.toLowerCase().includes(q)) : majors.value
})
const filteredClasses = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  return q ? classes.value.filter((item) => `${item.name}${item.majorName}${item.collegeName}${item.counselor || ''}`.toLowerCase().includes(q)) : classes.value
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [collegeData, majorData, classData] = await Promise.all([
      http.get('/admin/colleges'),
      http.get('/admin/majors'),
      http.get('/admin/classes'),
    ])
    colleges.value = collegeData || []
    majors.value = majorData || []
    classes.value = classData || []
  } catch (err) {
    error.value = err.message
  } finally {
    loading.value = false
  }
}

function switchTab(value) {
  activeTab.value = value
  keyword.value = ''
}

const modal = reactive({ open: false, mode: 'create', type: 'college', id: null })
const form = reactive({ code: '', name: '', collegeId: '', duration: 4, majorId: '', gradeYear: new Date().getFullYear(), counselor: '' })
const formError = ref('')
const saving = ref(false)

const modalMeta = computed(() => {
  const typeLabel = { college: '学院', major: '专业', class: '班级' }[modal.type]
  return { title: `${modal.mode === 'create' ? '新建' : '编辑'}${typeLabel}` }
})

function openCreate() {
  Object.assign(form, {
    code: '',
    name: '',
    collegeId: colleges.value[0]?.id || '',
    duration: 4,
    majorId: majors.value[0]?.id || '',
    gradeYear: new Date().getFullYear(),
    counselor: '',
  })
  modal.type = activeTab.value
  modal.mode = 'create'
  modal.id = null
  formError.value = ''
  modal.open = true
}

function openEdit(type, row) {
  Object.assign(form, {
    code: row.code || '',
    name: row.name || '',
    collegeId: row.collegeId || '',
    duration: row.duration || 4,
    majorId: row.majorId || '',
    gradeYear: row.gradeYear || new Date().getFullYear(),
    counselor: row.counselor || '',
  })
  modal.type = type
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
  let payload
  if (modal.type === 'college') {
    if (!form.code.trim() || !form.name.trim()) {
      formError.value = '请填写学院编码与名称'
      return
    }
    payload = { code: form.code.trim(), name: form.name.trim() }
  } else if (modal.type === 'major') {
    if (!form.collegeId || !form.code.trim() || !form.name.trim()) {
      formError.value = '请完整填写所属学院、专业编码与名称'
      return
    }
    payload = { collegeId: Number(form.collegeId), code: form.code.trim(), name: form.name.trim(), duration: Number(form.duration) }
  } else {
    if (!form.majorId || !form.name.trim() || !form.gradeYear) {
      formError.value = '请完整填写所属专业、班级名称与年级'
      return
    }
    payload = { majorId: Number(form.majorId), name: form.name.trim(), gradeYear: Number(form.gradeYear), counselor: form.counselor.trim() || null }
  }
  saving.value = true
  try {
    if (modal.type === 'college') {
      if (modal.mode === 'create') await http.post('/admin/colleges', payload)
      else await http.put(`/admin/colleges/${modal.id}`, payload)
    } else if (modal.type === 'major') {
      if (modal.mode === 'create') await http.post('/admin/majors', payload)
      else await http.put(`/admin/majors/${modal.id}`, payload)
    } else if (modal.mode === 'create') {
      await http.post('/admin/classes', payload)
    } else {
      await http.put(`/admin/classes/${modal.id}`, payload)
    }
    notify.success(`${modalMeta.value.title}成功`)
    modal.open = false
    await load()
  } catch (err) {
    formError.value = err.message
  } finally {
    saving.value = false
  }
}

const confirmDialog = reactive({ open: false, type: '', row: null, loading: false })

const deleteInfo = computed(() => {
  const row = confirmDialog.row
  if (!row) return { name: '', message: '' }
  if (confirmDialog.type === 'college') {
    return { name: row.name, message: `确定删除学院「${row.name}」吗？该学院下仍有专业或教师时不允许删除。` }
  }
  if (confirmDialog.type === 'major') {
    return { name: row.name, message: `确定删除专业「${row.name}」吗？该专业下仍有班级时不允许删除。` }
  }
  return { name: row.name, message: `确定删除班级「${row.name}」吗？该班级下仍有学生或教学班时不允许删除。` }
})

function askDelete(type, row) {
  confirmDialog.type = type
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
    if (confirmDialog.type === 'college') {
      await http.delete(`/admin/colleges/${confirmDialog.row.id}`)
    } else if (confirmDialog.type === 'major') {
      await http.delete(`/admin/majors/${confirmDialog.row.id}`)
    } else {
      await http.delete(`/admin/classes/${confirmDialog.row.id}`)
    }
    notify.success('删除成功')
    confirmDialog.open = false
    await load()
  } catch (err) {
    notify.error(err.message)
  } finally {
    confirmDialog.loading = false
  }
}

onMounted(load)
</script>

<template>
  <div class="stack">
    <div class="toolbar">
      <div class="tabs">
        <button
          v-for="tab in tabs"
          :key="tab.value"
          class="tab"
          :class="{ active: activeTab === tab.value }"
          type="button"
          @click="switchTab(tab.value)"
        >
          <AppIcon :name="tab.icon" :size="15" />{{ tab.label }}
          <span class="tab-count">{{ tab.count }}</span>
        </button>
      </div>
      <div class="toolbar-group">
        <span class="search-box">
          <AppIcon name="search" :size="16" />
          <input v-model="keyword" class="input input-sm" type="search" placeholder="搜索名称或编码" />
        </span>
        <button class="btn btn-primary" type="button" @click="openCreate">
          <AppIcon name="plus" :size="17" />{{ addLabel }}
        </button>
      </div>
    </div>

    <p class="org-tip">
      <AppIcon name="info" :size="15" />
      组织架构是学籍、排课和学业统计的基础：学生隶属于行政班，班级隶属于专业，专业隶属于学院；已有下级数据或业务记录时禁止直接删除。
    </p>

    <div v-if="loading" class="card card-pad loading-block"><span class="spinner"></span>正在加载组织架构…</div>
    <div v-else-if="error" class="card card-pad">
      <EmptyState icon="alert" title="组织架构加载失败" :text="error">
        <button class="btn btn-primary" type="button" @click="load">重新加载</button>
      </EmptyState>
    </div>

    <template v-else-if="activeTab === 'college'">
      <div v-if="filteredColleges.length" class="table-wrap">
        <table class="data-table compact">
          <thead>
            <tr><th>学院名称</th><th>学院编码</th><th class="num">专业数</th><th class="num">教师数</th><th class="num">操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="row in filteredColleges" :key="row.id">
              <td><span class="cell-main">{{ row.name }}</span><span class="cell-sub">学院编号 #{{ row.id }}</span></td>
              <td><span class="code-tag">{{ row.code }}</span></td>
              <td class="num">{{ row.majorCount }} 个</td>
              <td class="num">{{ row.teacherCount }} 人</td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-subtle btn-sm" type="button" @click="openEdit('college', row)"><AppIcon name="edit" :size="15" />编辑</button>
                  <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除学院" aria-label="删除学院" @click="askDelete('college', row)"><AppIcon name="trash" :size="16" /></button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="card card-pad"><EmptyState icon="building" title="没有匹配的学院" text="调整搜索关键词，或新建一个学院。" /></div>
    </template>

    <template v-else-if="activeTab === 'major'">
      <div v-if="filteredMajors.length" class="table-wrap">
        <table class="data-table compact">
          <thead>
            <tr><th>专业名称</th><th>专业编码</th><th>所属学院</th><th class="num">学制</th><th class="num">班级数</th><th class="num">操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="row in filteredMajors" :key="row.id">
              <td><span class="cell-main">{{ row.name }}</span><span class="cell-sub">专业编号 #{{ row.id }}</span></td>
              <td><span class="code-tag">{{ row.code }}</span></td>
              <td>{{ row.collegeName }}</td>
              <td class="num">{{ row.duration }} 年</td>
              <td class="num">{{ row.classCount }} 个</td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-subtle btn-sm" type="button" @click="openEdit('major', row)"><AppIcon name="edit" :size="15" />编辑</button>
                  <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除专业" aria-label="删除专业" @click="askDelete('major', row)"><AppIcon name="trash" :size="16" /></button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="card card-pad"><EmptyState icon="book" title="没有匹配的专业" text="调整搜索关键词，或新建一个专业。" /></div>
    </template>

    <template v-else>
      <div v-if="filteredClasses.length" class="table-wrap">
        <table class="data-table">
          <thead>
            <tr><th>班级名称</th><th>所属专业</th><th>所属学院</th><th class="num">年级</th><th>辅导员</th><th class="num">学生数</th><th class="num">操作</th></tr>
          </thead>
          <tbody>
            <tr v-for="row in filteredClasses" :key="row.id">
              <td><span class="cell-main">{{ row.name }}</span><span class="cell-sub">班级编号 #{{ row.id }}</span></td>
              <td>{{ row.majorName }}</td>
              <td>{{ row.collegeName }}</td>
              <td class="num">{{ row.gradeYear }} 级</td>
              <td>{{ row.counselor || '—' }}</td>
              <td class="num">{{ row.studentCount }} 人</td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-subtle btn-sm" type="button" @click="openEdit('class', row)"><AppIcon name="edit" :size="15" />编辑</button>
                  <button class="btn btn-subtle btn-icon danger-hover" type="button" title="删除班级" aria-label="删除班级" @click="askDelete('class', row)"><AppIcon name="trash" :size="16" /></button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else class="card card-pad"><EmptyState icon="users" title="没有匹配的班级" text="调整搜索关键词，或新建一个班级。" /></div>
    </template>
  </div>

  <BaseModal
    :open="modal.open"
    :title="modalMeta.title"
    :subtitle="modal.type === 'college' ? '学院是专业与教师的归属单位' : modal.type === 'major' ? '专业归属于学院，是人才培养的基本单元' : '行政班级用于组织学生与承载教学班'"
    @close="closeModal"
  >
    <form class="stack" @submit.prevent="save">
      <div v-if="formError" class="alert alert-danger"><AppIcon name="alert" :size="16" /><span>{{ formError }}</span></div>

      <template v-if="modal.type === 'college'">
        <div class="form-grid">
          <label class="field">
            <span class="field-label">学院编码 <i class="required">*</i></span>
            <input v-model="form.code" class="input" maxlength="20" placeholder="例如：CS" :disabled="saving" />
            <span class="field-hint">2-20 位字母、数字、下划线或短横线</span>
          </label>
          <label class="field">
            <span class="field-label">学院名称 <i class="required">*</i></span>
            <input v-model="form.name" class="input" maxlength="80" placeholder="例如：计算机与信息工程学院" :disabled="saving" />
          </label>
        </div>
      </template>

      <template v-else-if="modal.type === 'major'">
        <div class="form-grid">
          <label class="field span-2">
            <span class="field-label">所属学院 <i class="required">*</i></span>
            <select v-model="form.collegeId" class="select" :disabled="saving">
              <option value="" disabled>请选择学院</option>
              <option v-for="college in colleges" :key="college.id" :value="college.id">{{ college.name }}</option>
            </select>
          </label>
          <label class="field">
            <span class="field-label">专业编码 <i class="required">*</i></span>
            <input v-model="form.code" class="input" maxlength="20" placeholder="例如：SE" :disabled="saving" />
          </label>
          <label class="field">
            <span class="field-label">学制（年） <i class="required">*</i></span>
            <input v-model.number="form.duration" class="input" type="number" min="2" max="8" step="1" :disabled="saving" />
          </label>
          <label class="field span-2">
            <span class="field-label">专业名称 <i class="required">*</i></span>
            <input v-model="form.name" class="input" maxlength="80" placeholder="例如：软件工程" :disabled="saving" />
          </label>
        </div>
      </template>

      <template v-else>
        <div class="form-grid">
          <label class="field span-2">
            <span class="field-label">所属专业 <i class="required">*</i></span>
            <select v-model="form.majorId" class="select" :disabled="saving">
              <option value="" disabled>请选择专业</option>
              <option v-for="major in majors" :key="major.id" :value="major.id">{{ major.name }}（{{ major.collegeName }}）</option>
            </select>
          </label>
          <label class="field">
            <span class="field-label">班级名称 <i class="required">*</i></span>
            <input v-model="form.name" class="input" maxlength="60" placeholder="例如：软工2601班" :disabled="saving" />
          </label>
          <label class="field">
            <span class="field-label">年级（入学年份） <i class="required">*</i></span>
            <input v-model.number="form.gradeYear" class="input" type="number" min="2000" max="2100" step="1" :disabled="saving" />
          </label>
          <label class="field span-2">
            <span class="field-label">辅导员</span>
            <input v-model="form.counselor" class="input" maxlength="40" placeholder="选填，例如：刘敏" :disabled="saving" />
          </label>
        </div>
      </template>
    </form>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="saving" @click="closeModal">取消</button>
      <button class="btn btn-primary" type="button" :disabled="saving" @click="save">
        <span v-if="saving" class="spinner spinner-light"></span>
        <AppIcon v-else name="save" :size="16" />{{ saving ? '正在保存…' : '保存' }}
      </button>
    </template>
  </BaseModal>

  <ConfirmDialog
    :open="confirmDialog.open"
    title="删除组织数据"
    :message="deleteInfo.message"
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
.org-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.7;
}

.org-tip .app-icon {
  flex: 0 0 auto;
  margin-top: 2px;
  color: var(--ink-500);
}

.code-tag {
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
