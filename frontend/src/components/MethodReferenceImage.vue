<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { productApi, productBlob } from '../product-api'

type Reference = { status: string; errorMessage?: string | null }
const props = defineProps<{ methodId: number; version: number; source?: string; plan?: number; draftText?: {title:string; goal:string}; viewOnly?: boolean }>()
const path = `/plan-references/${props.source || 'method'}/${props.methodId}/${props.version}/${props.plan || 1}`
const reference = ref<Reference>()
const url = ref('')
const error = ref('')
const loading = ref(true)
const submitting = ref(false)
const preview = ref<HTMLDialogElement>()
const pending = computed(() => ['QUEUED', 'RUNNING'].includes(reference.value?.status ?? ''))
let timer: number | undefined
let active = true

async function refresh(generate = false) {
  error.value = ''
  loading.value = !generate
  submitting.value = generate
  try {
    const options: RequestInit = props.draftText ? {
      method: 'POST', body: JSON.stringify(props.draftText), headers: {'Content-Type':'application/json'}
    } : {}
    const state = await productApi<Reference>(generate ? path : path + '/status', generate ? {
      ...options, method: 'POST', headers: {...options.headers, 'Idempotency-Key': crypto.randomUUID()}
    } : options)
    if (!active) return
    reference.value = state
    if (state.status === 'SUCCEEDED') {
      const image = await productBlob(path + '/file', options)
      if (active) url.value = URL.createObjectURL(image)
    } else if (pending.value) {
      timer = window.setTimeout(() => void refresh(), 2500)
    }
  } catch (cause) {
    if (active) error.value = cause instanceof Error ? cause.message : '暂时无法查看参考图'
  } finally {
    loading.value = false
    submitting.value = false
  }
}

onMounted(() => { timer = window.setTimeout(() => void refresh(), props.draftText ? 350 : 0) })
onUnmounted(() => {
  active = false
  window.clearTimeout(timer)
  if (url.value) URL.revokeObjectURL(url.value)
})
</script>

<template>
  <section v-if="!viewOnly || url" class="method-reference" aria-label="拍摄参考图">
    <h3 v-if="!viewOnly && url">拍摄参考图</h3>
    <template v-if="url">
      <button type="button" class="reference-preview" aria-label="放大拍摄参考图" @click="preview?.showModal()">
        <img :src="url" alt="按当前拍法生成的取景、站位和光线参考">
      </button>
      <p>AI 参考图 · 对照人物位置、画面边缘和光线方向</p>
      <dialog ref="preview" class="reference-dialog" aria-label="拍摄参考图大图">
        <button type="button" class="secondary-button" @click="preview?.close()">关闭大图</button>
        <img :src="url" alt="按当前拍法生成的取景、站位和光线参考">
      </dialog>
    </template>
    <template v-else>
      <p v-if="pending || submitting" role="status">正在生成这条方案的参考图…</p>
      <p v-else-if="loading" role="status">正在查看参考图…</p>
      <p v-if="error || (!submitting && reference?.errorMessage)" class="form-message" role="status">{{ error || reference?.errorMessage }}</p>
      <button v-if="error && (!reference || pending || reference.status === 'SUCCEEDED')" type="button"
        class="secondary-button" :disabled="loading || submitting" @click="refresh()">重新查看</button>
      <button v-else-if="reference && !pending && !loading && reference.status !== 'SUCCEEDED'" type="button" class="secondary-button"
        :disabled="submitting" @click="refresh(true)">
        {{ submitting ? '正在提交…' : reference?.status === 'NONE' ? '生成参考图 · 1 AI 额度' : '重新生成 · 1 AI 额度' }}
      </button>
    </template>
  </section>
</template>

<style scoped>
.method-reference { margin-block: 1.25rem; }
.reference-preview { display: block; padding: 0; border: 0; background: transparent; cursor: zoom-in; }
.reference-preview img { display: block; width: min(100%, 28rem); height: auto; border-radius: .85rem; }
.free-guide .reference-preview img { width: auto; max-width: 100%; max-height: 9rem; }
.reference-dialog { max-width: calc(100vw - 2rem); max-height: calc(100dvh - 2rem); border: 0; border-radius: 1rem; padding: .75rem; }
.reference-dialog::backdrop { background: #152823b3; }
.reference-dialog img { display: block; width: auto; height: auto; max-width: 100%; max-height: calc(100dvh - 7rem); margin: .5rem auto 0; }
</style>
