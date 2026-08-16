<script setup lang="ts">
import { ref } from 'vue'
import { useAiStore } from '../store'

const store = useAiStore()
const message = ref('')

async function send(): Promise<void> {
  const text = message.value.trim()
  if (!text) return
  message.value = ''
  await store.sendQuery(text).catch(() => undefined)
}
</script>

<template>
  <main class="min-h-screen bg-slate-50">
    <div class="mx-auto max-w-5xl px-4 py-8">
      <h1 class="text-2xl font-bold text-slate-800">AI Assistant</h1>
      <p class="mt-1 text-sm text-slate-500">Ask about debt, revenue, consumption and anomalies.</p>
      <RouterLink to="/me" class="mt-4 inline-block text-sm text-slate-600 hover:underline">Back to menu</RouterLink>

      <div class="mt-6 rounded-lg bg-white p-4 shadow">
        <div class="min-h-40 space-y-3">
          <p v-if="store.chatMessages.length === 0" class="text-sm text-slate-500">
            Example: "doanh thu toa nha 1", "tieu thu dien toa nha 1", "bat thuong tieu thu dien toa nha 1",
            "phong 1 con no bao nhieu".
          </p>
          <div v-for="(entry, index) in store.chatMessages" :key="index"
               :class="entry.role === 'user' ? 'text-right' : 'text-left'">
            <div :class="entry.role === 'user'
                ? 'inline-block rounded-lg bg-slate-800 px-3 py-2 text-sm text-white'
                : 'inline-block rounded-lg bg-slate-100 px-3 py-2 text-sm text-slate-800'">
              {{ entry.text }}
            </div>
          </div>
        </div>

        <p v-if="store.errorMessage" class="mt-4 rounded bg-red-50 p-3 text-red-700">{{ store.errorMessage }}</p>

        <div class="mt-4 flex gap-2">
          <input v-model="message" type="text" placeholder="Ask a question..."
                 class="flex-1 rounded border border-slate-300 px-2 py-1 text-sm"
                 @keyup.enter="send">
          <button :disabled="store.querying || !message.trim()" @click="send"
                  class="rounded bg-slate-800 px-4 py-1 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50">
            {{ store.querying ? 'Thinking...' : 'Ask' }}
          </button>
        </div>
      </div>
    </div>
  </main>
</template>