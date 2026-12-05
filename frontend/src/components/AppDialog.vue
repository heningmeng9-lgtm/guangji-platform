<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { closeDialog, dialog } from '../dialog'

const input = ref<HTMLInputElement | null>(null)
watch(() => dialog.open, open => { if (open && dialog.kind === 'prompt') void nextTick(() => input.value?.focus()) })
function submit() { closeDialog(dialog.kind === 'prompt' ? dialog.value : true) }
function onKeydown(event: KeyboardEvent) { if (event.key === 'Escape') closeDialog(null) }
</script>

<template>
  <Teleport to="body">
    <div v-if="dialog.open" class="app-dialog-backdrop" @click.self="closeDialog(null)" @keydown="onKeydown">
      <form class="app-dialog" role="dialog" aria-modal="true" aria-labelledby="app-dialog-title" @submit.prevent="submit">
        <p class="eyebrow">LIGHT TRAIL</p>
        <h2 id="app-dialog-title">{{ dialog.kind === 'prompt' ? '请填写信息' : '请确认操作' }}</h2>
        <p class="app-dialog-message">{{ dialog.message }}</p>
        <label v-if="dialog.kind === 'prompt'" class="app-dialog-input"><input ref="input" v-model="dialog.value" :placeholder="dialog.placeholder" /></label>
        <footer><button type="button" class="secondary-button" @click="closeDialog(null)">取消</button><button type="submit" :class="dialog.destructive ? 'remove-button' : 'primary-button'">{{ dialog.confirmText }}</button></footer>
      </form>
    </div>
  </Teleport>
</template>
