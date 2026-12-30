<script setup>
import { computed } from 'vue'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  page: { type: Number, default: 1 },
  size: { type: Number, default: 10 },
  total: { type: Number, default: 0 },
})
const emit = defineEmits(['change'])

const totalPages = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
const pages = computed(() => {
  const last = totalPages.value
  const current = props.page
  const result = []
  for (let number = 1; number <= last; number += 1) {
    if (number === 1 || number === last || Math.abs(number - current) <= 1) result.push(number)
    else if (result[result.length - 1] !== '…') result.push('…')
  }
  return result
})
const start = computed(() => (props.total === 0 ? 0 : (props.page - 1) * props.size + 1))
const end = computed(() => Math.min(props.page * props.size, props.total))

function go(number) {
  if (number < 1 || number > totalPages.value || number === props.page) return
  emit('change', number)
}
</script>

<template>
  <div v-if="total > 0" class="pagination">
    <p class="pagination-summary">共 <strong>{{ total }}</strong> 条，当前第 {{ start }}–{{ end }} 条</p>
    <div class="pagination-controls">
      <button class="page-btn" type="button" :disabled="page <= 1" aria-label="上一页" @click="go(page - 1)">
        <AppIcon name="chevron-left" :size="16" />
      </button>
      <template v-for="(item, index) in pages" :key="`${item}-${index}`">
        <span v-if="item === '…'" class="page-gap">…</span>
        <button
          v-else
          class="page-btn"
          :class="{ active: item === page }"
          type="button"
          @click="go(item)"
        >
          {{ item }}
        </button>
      </template>
      <button class="page-btn" type="button" :disabled="page >= totalPages" aria-label="下一页" @click="go(page + 1)">
        <AppIcon name="chevron-right" :size="16" />
      </button>
    </div>
  </div>
</template>
