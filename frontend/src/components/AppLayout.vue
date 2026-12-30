<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'
import { authState, clearAuth } from '../stores/auth'
import { notify } from '../stores/toast'
import { roleLabels, todayText } from '../utils/format'

const route = useRoute()
const router = useRouter()
const mobileOpen = ref(false)

const navigation = {
  ADMIN: [
    {
      label: '教学运行',
      items: [
        { label: '工作台', to: '/admin/dashboard', icon: 'dashboard' },
        { label: '教学班与成绩审核', to: '/admin/offerings', icon: 'book-open' },
        { label: '成绩复查', to: '/admin/appeals', icon: 'message' },
        { label: '学业质量分析', to: '/admin/statistics', icon: 'chart' },
      ],
    },
    {
      label: '基础数据',
      items: [
        { label: '学期管理', to: '/admin/terms', icon: 'calendar' },
        { label: '院系与班级', to: '/admin/organization', icon: 'building' },
        { label: '学生档案', to: '/admin/students', icon: 'users' },
        { label: '教师档案', to: '/admin/teachers', icon: 'user-check' },
        { label: '课程库', to: '/admin/courses', icon: 'book' },
      ],
    },
    { label: '系统管理', items: [{ label: '账号与权限', to: '/admin/users', icon: 'shield' }] },
  ],
  TEACHER: [
    {
      label: '教学管理',
      items: [
        { label: '教学工作台', to: '/teacher/dashboard', icon: 'dashboard' },
        { label: '我的教学班', to: '/teacher/offerings', icon: 'book-open' },
      ],
    },
  ],
  STUDENT: [
    {
      label: '学业中心',
      items: [
        { label: '学业概览', to: '/student/dashboard', icon: 'dashboard' },
        { label: '成绩查询', to: '/student/grades', icon: 'award' },
        { label: '成绩单', to: '/student/transcript', icon: 'file-text' },
        { label: '复查申请', to: '/student/appeals', icon: 'message' },
      ],
    },
  ],
}

const navGroups = computed(() => navigation[authState.user?.role] || [])
const user = computed(() => authState.user || {})
const roleLabel = computed(() => roleLabels[user.value.role] || '用户')
const initial = computed(() => (user.value.displayName || '知').slice(0, 1))

function isActive(item) {
  return route.path === item.to || route.path.startsWith(`${item.to}/`)
}

function closeMobile() {
  mobileOpen.value = false
}

function logout() {
  clearAuth()
  closeMobile()
  notify.info('已安全退出登录')
  router.replace({ name: 'login' })
}

function onKeydown(event) {
  if (event.key === 'Escape') closeMobile()
}

watch(() => route.fullPath, closeMobile)
onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div class="app-shell">
    <transition name="fade">
      <div v-if="mobileOpen" class="sidebar-overlay" @click="closeMobile"></div>
    </transition>

    <aside class="sidebar" :class="{ open: mobileOpen }">
      <router-link to="/" class="brand" aria-label="知行教务首页">
        <span class="brand-mark">知</span>
        <span class="brand-text">
          <span class="brand-name">知行教务</span>
          <span class="brand-sub">University Grade System</span>
        </span>
      </router-link>

      <nav class="sidebar-nav" aria-label="主导航">
        <div v-for="group in navGroups" :key="group.label" class="nav-group">
          <p class="nav-label">{{ group.label }}</p>
          <router-link
            v-for="item in group.items"
            :key="item.to"
            :to="item.to"
            class="nav-item"
            :class="{ active: isActive(item) }"
            @click="closeMobile"
          >
            <AppIcon :name="item.icon" :size="18" />
            <span>{{ item.label }}</span>
            <span v-if="isActive(item)" class="nav-indicator"></span>
          </router-link>
        </div>
      </nav>

      <div class="sidebar-foot">
        <div class="side-role-note">
          <AppIcon name="cap" :size="17" />
          <span>让每一份成绩，都有据可查。</span>
        </div>
        <div class="side-user">
          <span class="avatar">{{ initial }}</span>
          <div class="side-user-text">
            <strong>{{ user.displayName }}</strong>
            <small>{{ roleLabel }}</small>
          </div>
          <button class="side-logout" type="button" title="退出登录" aria-label="退出登录" @click="logout">
            <AppIcon name="logout" :size="18" />
          </button>
        </div>
      </div>
    </aside>

    <div class="app-main">
      <header class="topbar">
        <button class="menu-btn" type="button" aria-label="打开导航" @click="mobileOpen = true">
          <AppIcon name="menu" :size="22" />
        </button>
        <div class="topbar-title">
          <p class="eyebrow">{{ route.meta.section }}</p>
          <h1>{{ route.meta.title }}</h1>
          <p class="subtitle">{{ route.meta.subtitle }}</p>
        </div>
        <div class="top-actions">
          <span class="date-chip"><AppIcon name="calendar" :size="15" />{{ todayText() }}</span>
          <div class="user-chip">
            <span class="avatar avatar-sm">{{ initial }}</span>
            <div class="user-chip-text">
              <strong>{{ user.displayName }}</strong>
              <small>{{ roleLabel }}</small>
            </div>
          </div>
        </div>
      </header>

      <main class="page">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>
