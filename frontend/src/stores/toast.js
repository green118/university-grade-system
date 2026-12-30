import { reactive } from 'vue'

let sequence = 0

export const toasts = reactive([])

export function removeToast(id) {
  const index = toasts.findIndex((item) => item.id === id)
  if (index >= 0) toasts.splice(index, 1)
}

export function pushToast(message, type = 'success', duration = 3600) {
  const id = ++sequence
  toasts.push({ id, message, type })
  if (duration > 0) {
    window.setTimeout(() => removeToast(id), duration)
  }
  return id
}

export const notify = {
  success(message) {
    return pushToast(message, 'success')
  },
  error(message) {
    return pushToast(message, 'error', 4800)
  },
  info(message) {
    return pushToast(message, 'info')
  },
  warning(message) {
    return pushToast(message, 'warning', 4200)
  },
}
