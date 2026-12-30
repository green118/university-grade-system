<script setup>
import { computed } from 'vue'

const props = defineProps({
  buckets: { type: Array, default: () => [] },
})

const tones = ['', 'tone-blue', 'tone-amber', 'tone-accent', 'tone-red']
const maxPercent = computed(() => {
  const values = props.buckets.map((bucket) => Number(bucket.percent) || 0)
  return Math.max(1, ...values)
})

function widthOf(bucket) {
  const percent = Number(bucket.percent) || 0
  if (percent <= 0) return '0%'
  return `${Math.max(4, (percent / maxPercent.value) * 100)}%`
}
</script>

<template>
  <div class="bar-list">
    <div v-for="(bucket, index) in buckets" :key="bucket.label" class="bar-row">
      <div class="bar-label">
        {{ bucket.label }}
        <small>{{ bucket.range }}</small>
      </div>
      <div class="bar-track">
        <div class="bar-fill" :class="tones[index] || ''" :style="{ width: widthOf(bucket) }"></div>
      </div>
      <div class="bar-value">
        <strong>{{ bucket.count }}</strong> 人 · {{ Number(bucket.percent).toFixed(1) }}%
      </div>
    </div>
  </div>
</template>
