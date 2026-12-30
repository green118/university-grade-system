<script setup>
import BaseModal from './BaseModal.vue'

defineProps({
  open: { type: Boolean, default: false },
  title: { type: String, default: '请确认操作' },
  message: { type: String, default: '' },
  confirmText: { type: String, default: '确认' },
  cancelText: { type: String, default: '取消' },
  danger: { type: Boolean, default: false },
  loading: { type: Boolean, default: false },
})
const emit = defineEmits(['confirm', 'cancel'])
</script>

<template>
  <BaseModal :open="open" :title="title" size="sm" @close="emit('cancel')">
    <div class="confirm-body">
      <span class="confirm-icon" :class="{ danger }">
        <slot name="icon" />
      </span>
      <div>
        <p class="confirm-message">{{ message }}</p>
        <slot />
      </div>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" :disabled="loading" @click="emit('cancel')">
        {{ cancelText }}
      </button>
      <button
        class="btn"
        :class="danger ? 'btn-danger' : 'btn-primary'"
        type="button"
        :disabled="loading"
        @click="emit('confirm')"
      >
        <span v-if="loading" class="spinner spinner-light"></span>
        {{ loading ? '处理中…' : confirmText }}
      </button>
    </template>
  </BaseModal>
</template>
