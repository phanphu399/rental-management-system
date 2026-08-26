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

// Emitted value keeps the option's bound type (number stays number, etc.).
const emit = defineEmits<{ 'update:modelValue': [value: string | number | null] }>()

const errorClasses = computed(() =>
  props.error
    ? 'border-red-300 focus:border-red-500 focus:ring-red-500'
    : 'border-slate-300 focus:border-brand-500 focus:ring-brand-500'
)

function onChange(event: Event): void {
  const el = event.target as HTMLSelectElement
  const option = el.selectedOptions?.[0]
  const raw = (option as unknown as { _value?: unknown } | undefined)?._value
  emit('update:modelValue', (raw === undefined ? el.value : raw) as string | number)
}
</script>

<template>
  <div>
    <label v-if="label" :for="id" class="mb-1.5 block text-sm font-medium text-slate-700">
      {{ label }}
      <span v-if="required" class="text-red-500">*</span>
    </label>
    <select
      :id="id"
      :value="modelValue"
      :required="required"
      class="w-full rounded-lg border bg-white px-3 py-2 text-sm text-slate-800 shadow-sm focus:outline-none focus:ring-2"
      :class="errorClasses"
      v-bind="$attrs"
      @change="onChange"
    >
      <slot />
    </select>
    <p v-if="hint && !error" class="mt-1 text-xs text-slate-500">{{ hint }}</p>
    <p v-if="error" class="mt-1 text-xs text-red-600">{{ error }}</p>
  </div>
</template>