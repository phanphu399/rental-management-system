<script setup lang="ts">
import { ref } from 'vue'
import { useAuthStore } from '@/features/auth/authStore'
import { sendEmail } from '../emailApi'
import PageHeader from '@/core/ui/PageHeader.vue'
import BaseCard from '@/core/ui/BaseCard.vue'
import BaseInput from '@/core/ui/BaseInput.vue'
import BaseTextarea from '@/core/ui/BaseTextarea.vue'
import BaseButton from '@/core/ui/BaseButton.vue'

const auth = useAuthStore()
const isLandlord = auth.user?.role === 'LANDLORD'

const to = ref('')
const subject = ref('')
const body = ref('')
const sending = ref(false)
const successMessage = ref<string | null>(null)
const errorMessage = ref<string | null>(null)

async function onSend(): Promise<void> {
  errorMessage.value = null
  successMessage.value = null
  if (!to.value.trim() || !subject.value.trim() || !body.value.trim()) {
    errorMessage.value = 'Vui lòng nhập đầy đủ thông tin.'
    return
  }
  sending.value = true
  try {
    await sendEmail(to.value.trim(), subject.value.trim(), body.value.trim())
    successMessage.value = 'Đã gửi email thành công!'
    to.value = ''
    subject.value = ''
    body.value = ''
  } catch {
    errorMessage.value = 'Không thể gửi email. Vui lòng thử lại.'
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-xl space-y-6">
    <PageHeader title="Gửi email" description="Gửi thông báo email đến khách thuê hoặc địa chỉ bất kỳ." />

    <p v-if="!isLandlord" class="rounded-lg bg-amber-50 p-4 text-sm text-amber-700">
      Chỉ chủ nhà mới có thể gửi email.
    </p>

    <template v-else>
      <BaseCard>
        <form class="space-y-4" @submit.prevent="onSend">
          <BaseInput id="emailTo" v-model="to" label="Gửi đến" type="email" required placeholder="ten@example.com" />
          <BaseInput id="emailSubject" v-model="subject" label="Tiêu đề" required maxlength="200" />
          <BaseTextarea id="emailBody" v-model="body" label="Nội dung" :rows="6" required />

          <p v-if="successMessage" class="rounded-lg bg-green-50 p-3 text-sm text-green-700">{{ successMessage }}</p>
          <p v-if="errorMessage" class="rounded-lg bg-red-50 p-3 text-sm text-red-700">{{ errorMessage }}</p>

          <BaseButton type="submit" class="w-full" :disabled="sending" :loading="sending">
            {{ sending ? 'Đang gửi...' : 'Gửi email' }}
          </BaseButton>
        </form>
      </BaseCard>
    </template>
  </div>
</template>
