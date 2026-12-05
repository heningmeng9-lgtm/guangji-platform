<script setup lang="ts">
import { computed } from 'vue'
import type { GuideState, NormalizedBox } from '../vision/composition-quality'
import type { ScenePoint } from '../vision/scene-features'

const props = defineProps<{
  state: GuideState | 'FRAMING'
  hideAnalysisBubble?: boolean
  targetFrame?: NormalizedBox | null
  guidePoint: {x:number;y:number} | null
  instruction: string
  sceneAdjustment?: string
  setupInstruction?: string
  subjectInstruction?: string
  keepFrame?: boolean
  readyInstruction: string
  progress: number
  points: ScenePoint[]
  boxStyle: (box: NormalizedBox | null | undefined) => Record<string, string>
  pointStyle: (point: { x: number; y: number }) => Record<string, string>
}>()

const DOT_COLORS = ['#5ee7ff', '#7aa6ff', '#b98cff', '#ff8fd0', '#ffd166']
const ringColor = computed(() => {
  if (props.state === 'READY') return '#f5cf38'
  if (props.state === 'NEAR_READY') return '#9be89b'
  return props.progress > .6 ? '#7ee9f8' : '#61d7ff'
})
const arcDash = computed(() => `${Math.round(Math.min(1, Math.max(0, props.progress)) * 175)} 175`)
const showRing = computed(() => props.state === 'ALIGNING' || props.state === 'NEAR_READY')
const showDots = computed(() => props.state === 'ANALYZING')
const bubble = computed(() => {
  if (props.hideAnalysisBubble && props.state === 'ANALYZING') return null
  if (props.state==='DEGRADED' && props.sceneAdjustment) return {title:'调整取景', detail:props.sceneAdjustment}
  if (props.setupInstruction && ['FREE','ANALYZING','DEGRADED'].includes(props.state)) {
    const title = props.state === 'DEGRADED' ? '按拍法手动取景' : props.state === 'ANALYZING' ? '正在核对取景' : '先这样取景'
    return { title, detail: props.setupInstruction }
  }
  if (props.state === 'ANALYZING') return { title: 'AI 正在分析画面', detail: '请稳住手机，不要移动' }
  if (props.state === 'NEAR_READY') return { title: '已对准，请稳住手机', detail: '' }
  if (props.state === 'ALIGNING') return { title: '沿引导线移动手机', detail: props.instruction }
  if (props.state === 'FRAMING') return { title: '已对准，正在调整取景', detail: '' }
  if (props.state === 'READY' && props.subjectInstruction) return { title: '等动作出现，按快门', detail: props.subjectInstruction }
  if (props.state === 'READY') return { title: props.readyInstruction || '构图已对准，可以拍摄', detail: '' }
  if (props.state === 'LOST') return { title: '画面变化较大', detail: '重新识别一下当前画面' }
  if (props.state === 'DEGRADED') return { title: '构图建议暂不可用', detail: '仍可自由拍摄' }
  return null
})
</script>
<template>
 <div class="camera-guide-overlay" :class="`is-${state.toLowerCase()}`" aria-live="polite">
  <div v-if="(state==='FRAMING'||(state==='READY'&&keepFrame))&&targetFrame" class="ready-vignette" :style="boxStyle(targetFrame)" aria-hidden="true"></div>
  <span
    v-for="(point, index) in points"
    v-show="showDots"
    :key="`point-${index}`"
    class="scene-dot"
    :style="{ ...pointStyle(point), background: DOT_COLORS[index % DOT_COLORS.length] }"
    aria-hidden="true"></span>
  <template v-if="showRing && guidePoint">
   <svg class="move-guide" aria-hidden="true">
    <defs><marker id="move-arrow" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="5" markerHeight="5" orient="auto"><path d="M0 0 L10 5 L0 10" fill="none" stroke="white" stroke-width="2"/></marker></defs>
    <line x1="50%" y1="50%" :x2="guidePoint.x*100+'%'" :y2="guidePoint.y*100+'%'" stroke="white" stroke-width="2" stroke-dasharray="4 4" marker-end="url(#move-arrow)"/>
   </svg>
   <div class="guide-ring" :style="{left:guidePoint.x*100+'%',top:guidePoint.y*100+'%'}">
    <svg viewBox="0 0 60 60" aria-hidden="true"><circle class="guide-ring-track" cx="30" cy="30" r="28"/><circle class="guide-ring-arc" cx="30" cy="30" r="28" :style="{stroke:ringColor,strokeDasharray:arcDash}"/></svg>
   </div>
   <div class="camera-cross" aria-hidden="true">✛</div>
  </template>
  <div v-if="(state==='FRAMING'||(state==='READY'&&keepFrame))&&targetFrame" class="ready-frame" :style="boxStyle(targetFrame)" aria-hidden="true"></div>
  <div v-if="bubble" class="guide-bubble">
   <b>{{ bubble.title }}</b>
   <span v-if="bubble.detail">{{ bubble.detail }}</span>
  </div>
 </div>
</template>
<style scoped>
.camera-guide-overlay{position:absolute;inset:0;z-index:4;pointer-events:none;color:white}
.scene-dot{position:absolute;width:5px;height:5px;margin:-2.5px 0 0 -2.5px;border-radius:50%;opacity:.85;box-shadow:0 0 6px currentColor;animation:dot-in .35s ease-out both}
@keyframes dot-in{from{opacity:0;transform:scale(.4)}to{opacity:.85;transform:scale(1)}}
.guide-ring{position:absolute;width:32px;height:32px;margin:-16px 0 0 -16px}
.guide-ring svg{width:100%;height:100%;transform:rotate(-90deg)}
.guide-ring-track{fill:none;stroke:rgb(255 255 255 / 22%);stroke-width:2}
.guide-ring-arc{fill:none;stroke-width:3;stroke-linecap:round;transition:stroke-dasharray .18s ease-out}
.is-near_ready .guide-ring{animation:breathe .8s ease-in-out infinite}
.move-guide{position:absolute;inset:0;width:100%;height:100%;filter:drop-shadow(0 1px 2px #222)}
.camera-cross{position:absolute;left:50%;top:50%;transform:translate(-50%,-50%);font:24px/1 sans-serif;color:white;text-shadow:0 1px 3px #111}
.guide-bubble{position:absolute;top:14px;left:50%;display:grid;gap:3px;min-width:180px;max-width:82%;padding:10px 14px;border:1px solid rgb(255 255 255 / 26%);border-radius:14px;background:rgb(16 24 28 / 88%);box-shadow:0 8px 24px rgb(0 0 0 / 28%);text-align:center;transform:translateX(-50%)}
.guide-bubble b{font-size:14px;font-weight:700}
.guide-bubble span{color:rgb(255 255 255 / 78%);font-size:12px;line-height:1.5}
.ready-vignette{position:absolute;border-radius:22px;box-shadow:0 0 0 9999px rgb(5 13 18 / 35%);animation:fade-in .36s ease-out}
/* 成功框只画描边：内层必须用遮罩挖空，否则渐变会铺满整个框把画面挡住 */
.ready-frame{position:absolute;box-sizing:border-box;border-radius:22px;border:2px solid rgb(126 233 248 / 85%);animation:settle .36s ease-out}
@supports (mask-composite:exclude) or (-webkit-mask-composite:xor){
 .ready-frame{border-color:transparent;padding:2px;background:linear-gradient(110deg,#ffd174,#58d9e6);-webkit-mask:linear-gradient(#000 0 0) content-box,linear-gradient(#000 0 0);-webkit-mask-composite:xor;mask:linear-gradient(#000 0 0) content-box,linear-gradient(#000 0 0);mask-composite:exclude}
}
@keyframes breathe{50%{transform:scale(1.12)}}
@keyframes settle{from{transform:scale(1.08);opacity:.2}}
@keyframes fade-in{from{opacity:0}}
</style>
