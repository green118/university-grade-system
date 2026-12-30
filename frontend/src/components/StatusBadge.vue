<script setup>
import { computed } from 'vue'

const props = defineProps({
  type: { type: String, default: 'grade' },
  value: { type: String, default: '' },
})

const maps = {
  offering: {
    DRAFT: ['待录入', 'badge-amber'],
    SUBMITTED: ['待审核', 'badge-blue'],
    PUBLISHED: ['已发布', 'badge-green'],
    REOPENED: ['更正中', 'badge-red'],
    EMPTY: ['无名单', 'badge-muted'],
  },
  grade: {
    DRAFT: ['草稿', 'badge-amber'],
    SUBMITTED: ['待审核', 'badge-blue'],
    PUBLISHED: ['已发布', 'badge-green'],
  },
  appeal: {
    PENDING: ['待处理', 'badge-amber'],
    ACCEPTED: ['已受理', 'badge-green'],
    REJECTED: ['已驳回', 'badge-red'],
  },
  exam: {
    NORMAL: ['正常', 'badge-muted'],
    ABSENT: ['缺考', 'badge-red'],
    DEFERRED: ['缓考', 'badge-blue'],
    CHEAT: ['违纪', 'badge-red'],
  },
}

const pair = computed(() => maps[props.type]?.[props.value] || [props.value || '未知', 'badge-muted'])
</script>

<template>
  <span class="badge" :class="pair[1]">
    <span class="badge-dot"></span>{{ pair[0] }}
  </span>
</template>
