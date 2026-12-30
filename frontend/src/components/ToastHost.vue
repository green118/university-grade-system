<script setup>
import AppIcon from './AppIcon.vue'
import { removeToast, toasts } from '../stores/toast'

const iconMap = { success: 'check', error: 'alert', info: 'info', warning: 'alert' }
</script>

<template>
  <Teleport to="body">
    <div class="toast-stack" aria-live="polite" aria-atomic="false">
      <TransitionGroup name="toast">
        <div v-for="item in toasts" :key="item.id" class="toast" :class="`toast-${item.type}`">
          <span class="toast-icon"><AppIcon :name="iconMap[item.type] || 'info'" :size="17" /></span>
          <p>{{ item.message }}</p>
          <button type="button" aria-label="关闭提示" @click="removeToast(item.id)">
            <AppIcon name="x" :size="15" />
          </button>
        </div>
      </TransitionGroup>
    </div>
  </Teleport>
</template>
