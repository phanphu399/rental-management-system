<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    id?: string
    label?: string
    hint?: string
    error?: string
    required?: boolean
    modelValue?: string | number | null
  }>(),
  { required: false }
)

const emit = defineEmits<{ 'update:modelValue': [value: string | number] }>()

const errorClasses = computed(() =>
  props.error
    ? 'border-red-300 focus:border-red-500 focus:ring-red-500'
    : 'border-slate-300 focus:border-brand-500 focus:ring-brand-500'
)

function onInput(event: Event): void {
  emit('update:modelValue', (event.target as HTMLInputElement).value)
}
</script>

<template>
  <div>
    <label v-if="label" :for="id" class="mb-1.5 block text-sm font-medium text-slate-700">
      {{ label }}
      <span v-if="required" class="text-red-500">*</span>
    </label>
    <div class="relative">
      <input
        :id="id"
        :value="modelValue"
        :required="required"
        class="w-full rounded-lg border px-3 py-2 text-sm text-slate-800 shadow-sm placeholder:text-slate-400 focus:outline-none focus:ring-2"
        :class="errorClasses"
        v-bind="$attrs"
        @input="onInput"
      />
    </div>
    <p v-if="hint && !error" class="mt-1 text-xs text-slate-500">{{ hint }}</p>
    <p v-if="error" class="mt-1 text-xs text-red-600">{{ error }}</p>
  </div>
</template>