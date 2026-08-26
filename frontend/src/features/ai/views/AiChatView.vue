<script setup lang="ts">
import { ref } from 'vue'
import { useAiStore } from '../store'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseButton from '@/core/ui/BaseButton.vue'
import AppIcon from '@/core/ui/AppIcon.vue'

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
  <div class="mx-auto max-w-3xl space-y-6">
    <PageHeader title="Trợ lý AI" description="Hỏi về công nợ, doanh thu, tiêu thụ và bất thường." />

    <BaseCard class="flex min-h-96 flex-col">
      <div class="flex-1 space-y-3 overflow-y-auto">
        <p v-if="store.chatMessages.length === 0" class="text-sm text-slate-500">
          Ví dụ: "doanh thu toa nha 1", "tieu thu dien toa nha 1", "bat thuong tieu thu dien toa nha 1",
          "phong 1 con no bao nhieu".
        </p>
        <div
          v-for="(entry, index) in store.chatMessages"
          :key="index"
          :class="entry.role === 'user' ? 'flex justify-end' : 'flex justify-start'"
        >
          <div
            :class="
              entry.role === 'user'
                ? 'rounded-2xl rounded-br-sm bg-brand-600 px-3.5 py-2 text-sm text-white'
                : 'rounded-2xl rounded-bl-sm bg-slate-100 px-3.5 py-2 text-sm text-slate-800'
            "
            class="max-w-[85%] whitespace-pre-wrap"
          >
            {{ entry.text }}
          </div>
        </div>
      </div>

      <p v-if="store.errorMessage" class="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700">{{ store.errorMessage }}</p>

      <form class="mt-4 flex items-center gap-2 border-t border-slate-100 pt-4" @submit.prevent="send">
        <input
          v-model="message"
          type="text"
          placeholder="Nhập tin nhắn..."
          class="flex-1 rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-800 shadow-sm placeholder:text-slate-400 focus:border-brand-500 focus:outline-none focus:ring-2 focus:ring-brand-500"
        />
        <BaseButton type="submit" :disabled="store.querying || !message.trim()" :loading="store.querying">
          <template v-if="!store.querying">
            <AppIcon name="arrow-right" :size="16" />
          </template>
          Hỏi
        </BaseButton>
      </form>
    </BaseCard>
  </div>
</template>