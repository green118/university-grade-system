<script setup>
import AppIcon from './AppIcon.vue'

defineProps({
  icon: { type: String, default: 'inbox' },
  title: { type: String, default: '暂时没有数据' },
  text: { type: String, default: '调整筛选条件或稍后再来看看。' },
})
</script>

<template>
  <div class="empty">
    <span class="empty-icon"><AppIcon :name="icon" :size="26" /></span>
    <h3>{{ title }}</h3>
    <p>{{ text }}</p>
    <slot />
  </div>
</template>
