import { defineStore } from 'pinia'

export type ToastTone = 'success' | 'error' | 'info'

export interface Toast {
  id: number
  title: string
  message?: string
  tone: ToastTone
}

let nextId = 1

export const useToastStore = defineStore('toast', () => {
  const toasts: Toast[] = []

  function push(title: string, options: { message?: string; tone?: ToastTone } = {}): number {
    const id = nextId++
    toasts.push({ id, title, message: options.message, tone: options.tone ?? 'success' })
    return id
  }

  function dismiss(id: number): void {
    const index = toasts.findIndex((toast) => toast.id === id)
    if (index >= 0) toasts.splice(index, 1)
  }

  function success(title: string, message?: string): void {
    push(title, { message, tone: 'success' })
  }

  function error(title: string, message?: string): void {
    push(title, { message, tone: 'error' })
  }

  function info(title: string, message?: string): void {
    push(title, { message, tone: 'info' })
  }

  return { toasts, push, dismiss, success, error, info }
})
