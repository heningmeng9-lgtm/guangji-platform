<script setup lang="ts">
import { computed,nextTick,onMounted,ref } from 'vue';import { useRoute,useRouter } from 'vue-router';import { ApiError,productApi } from '../product-api';import { useSessionStore } from '../stores/session';import { confirm } from '../dialog'
import MethodReferenceImage from '../components/MethodReferenceImage.vue'
type Card={recommendation:string;preparation:string[];tips:{title?:string;subject:string;photographer:string;guestPlanToken?:string;shots?:unknown[]}[];alternatives?:string[];insufficient?:boolean;degraded?:boolean;notice?:string};type Chat={id:number;role:string;question?:string;content?:Card;references?:{knowledgeId:number;title:string;url?:string}[]}
type CarriedStyle={id:number;title:string;sceneType:string;peopleCount:string;device:string;subjectHint:string;photographerHint:string;notes?:string}
const carriedStyle=ref<CarriedStyle|null>(null)
function styleQuestion(s:CarriedStyle){const lines=[`请解释这个拍法《${s.title}》，并拆解成能照着拍的步骤。`,`场景：${s.sceneType} · ${s.peopleCount} · ${s.device}`,`出镜者怎么做：${s.subjectHint}`,`拍摄者怎么拍：${s.photographerHint}`];if(s.notes)lines.push(`注意事项：${s.notes}`);return lines.join('\n').slice(0,900)}
async function loadStyleContext(){const id=Number(route.query.styleId);if(!(id>0))return;try{const s=await productApi<CarriedStyle>(`/styles/${id}`);carriedStyle.value=s;if(!question.value.trim())question.value=styleQuestion(s)}catch{notice.value='带入的拍法不存在或已下架，可继续自由提问。'}}
const route=useRoute(),router=useRouter(),session=useSessionStore(),mode=ref<'ASK'|'PLAN'>(route.query.mode==='PLAN'?'PLAN':'ASK'),question=ref(''),scene=ref(''),people=ref(''),light=ref(''),device=ref(''),items=ref<{id:number;title:string}[]>([]),messages=ref<Chat[]>([]),conversation=ref<number>(),busy=ref(false),notice=ref(''),showHistory=ref(false);type Generation = {
 question: string
 mode: 'ASK' | 'PLAN'
 context: Record<string, number>
 authenticated: boolean
 key: string
 task?: {id:number;conversationId:number}
}
const generation = ref<Generation>()
const generationError = ref('')
const generationStatus = ref<HTMLElement>()
const openingConversation = ref(Number(route.query.conversationId) > 0)
const loggedIn=computed(()=>session.isAuthenticated);const examples=['傍晚公园拍两个人，用手机怎么拍？','阴天在咖啡馆窗边拍人像，怎样不显灰？','旅行时怎么把朋友和建筑一起拍好？','室内生日聚会，手机怎样抓到自然瞬间？'];const context=()=>{const x:Record<string,number>={};for(const k of ['inspirationId','methodId','styleId']){const v=Number(route.query[k]);if(v>0)x[k]=v}return x};function useExample(x:string){mode.value='ASK';question.value=x};function asked(){return mode.value==='ASK'?question.value.trim():[question.value.trim(),scene.value&&`场景：${scene.value}`,people.value&&`人数：${people.value}`,light.value&&`时间/光线：${light.value}`,device.value&&`设备：${device.value}`].filter(Boolean).join('\n')}
async function loadHistory() {
 if (!loggedIn.value) return
 items.value = (await productApi<{items:{id:number;title:string}[]}>('/assistant/conversations')).items
}

async function loadConversation(id: number) {
 const result = await productApi<{conversation:{id:number};messages:Chat[]}>(`/assistant/conversations/${id}`)
 conversation.value = result.conversation.id
 messages.value = result.messages
}

function generationKey() {
 return crypto.randomUUID().replaceAll('-', '')
}

async function poll(attempt: Generation, taskId: number) {
 for (let i = 0; i < 75; i++) {
  await new Promise(resolve => setTimeout(resolve, 800))
  const task = await productApi<{status:string;errorMessage?:string}>(`/ai/tasks/${taskId}`)
  if (task.status === 'SUCCEEDED') return
  if (['FAILED', 'TIMEOUT', 'CANCELLED'].includes(task.status)) {
   attempt.task = undefined
   attempt.key = generationKey()
   throw new Error(task.errorMessage || '生成失败，请重试。')
  }
 }
 throw new Error('生成时间较长，重试可再次查看结果。')
}

async function send() {
 if (busy.value || openingConversation.value || generation.value) return
 const text = asked()
 if (!text) return
 if (mode.value === 'PLAN' && !question.value.trim()) {
  notice.value = '请先填写需求描述。'
  return
 }
 generation.value = {
  question: text,
  mode: mode.value,
  context: context(),
  authenticated: loggedIn.value,
  key: generationKey()
 }
 await generate()
}

async function generate() {
 const attempt = generation.value
 if (!attempt || busy.value || openingConversation.value) return
 busy.value = true
 generationError.value = ''
 notice.value = ''
 void nextTick(() => generationStatus.value?.scrollIntoView({block:'nearest'}))
 try {
  if (attempt.authenticated) {
   if (!loggedIn.value) throw new Error('登录已失效，请重新登录后再试。')
   if (!attempt.task) {
    const id = conversation.value
    const payload = id
     ? {question:attempt.question}
     : {question:attempt.question, mode:attempt.mode, context:attempt.context}
    try {
     const result = await productApi<{conversationId:number;taskId:number}>(
      id ? `/assistant/conversations/${id}/messages` : '/assistant/conversations',
      {method:'POST', headers:{'Idempotency-Key':attempt.key}, body:JSON.stringify(payload)}
     )
     conversation.value = result.conversationId
     attempt.task = {id:result.taskId, conversationId:result.conversationId}
    } catch (error) {
     if (error instanceof ApiError) attempt.key = generationKey()
     throw error
    }
   }
   await poll(attempt, attempt.task.id)
   await loadConversation(attempt.task.conversationId)
   void loadHistory().catch(() => { notice.value = '暂时无法刷新对话历史。' })
  } else {
   const result = await productApi<{content:Card}>('/assistant/guest/messages', {
    method:'POST',
    headers:{'Idempotency-Key':attempt.key},
    body:JSON.stringify({question:attempt.question})
   })
   const id = Date.now()
   messages.value.push(
    {id, role:'USER', question:attempt.question},
    {id:id+1, role:'ASSISTANT', content:result.content, references:[]}
   )
  }
  question.value = ''
  generation.value = undefined
 } catch (error) {
  generationError.value = error instanceof Error ? error.message : '生成失败，请重试。'
 } finally {
  busy.value = false
 }
}
function editQuestion() {
 if (!busy.value && !openingConversation.value) generation.value = undefined
}
async function save(id:number){if(!loggedIn.value){await router.push({path:'/login',query:{redirect:route.fullPath}});return}if(!await confirm('确认保存为一张新的“我的拍法”？',{confirmText:'确认保存'}))return;const r=await productApi<{id:number}>(`/assistant/messages/${id}/save-as-method`,{method:'POST',body:'{}'});await router.push(`/my-methods/${r.id}`)}
onMounted(async () => {
 try {
  await loadStyleContext()
  if (loggedIn.value) {
   const id = Number(route.query.conversationId)
   if (id > 0) await loadConversation(id)
   await loadHistory()
  }
 } catch (error) {
  if (!(error instanceof ApiError && error.status === 401)) notice.value = '无法读取历史'
 } finally {
  openingConversation.value = false
 }
})

function startNew(){
 if (busy.value || openingConversation.value) return
 generation.value = undefined
 conversation.value=undefined;messages.value=[];notice.value='';showHistory.value=false;const query={...route.query};delete query.conversationId;void router.replace({query})
}

async function openConversation(id: number) {
 if (busy.value || openingConversation.value) return
 openingConversation.value = true
 try {
  await loadConversation(id)
  generation.value = undefined
  showHistory.value = false
  notice.value = ''
  await router.replace({query:{...route.query,conversationId:String(id)}})
 } catch (error) {
  notice.value = error instanceof Error ? error.message : '无法打开这条对话'
 } finally {
  openingConversation.value = false
 }
}
function follow(reply:Chat,index:number){
 if(!loggedIn.value){
  const tip=reply.content?.tips[index]
  if(!tip)return
  const token=crypto.randomUUID()
  sessionStorage.setItem('camera-guest-'+token,JSON.stringify({title:reply.content?.recommendation,photographer_hint:tip.photographer,subject_hint:tip.subject,shots:tip.shots,guestPlanToken:tip.guestPlanToken}))
  void router.push({path:'/camera',query:{guestPlan:token}})
  return
 }
 void router.push({path:'/camera',query:{referenceType:'AI_PLAN',referenceId:reply.id,referenceVersion:index+1}})
}
</script>
<template><main class="assistant-stitch"><div class="assistant-ribbon">● FIELD JOURNAL ASSISTANT · 光影记录模块 <span>自然柔光度 84%　·　色温预估 4800K　·　漫射柔光条件适宜</span></div><div class="assistant-layout"><aside class="journal-rail"><section><p>✣　GUIDE NOTES</p><h2>拍摄助手</h2><div>把场景、人物、光线或设备告诉我。光迹将从构图、美学与可执行建议出发，为你梳理取景方案。</div><hr><p>♧　登录后可保存对话和拍法，也能随时从自己的灵感继续提问。</p><RouterLink v-if="!loggedIn" :to="{path:'/login',query:{redirect:route.fullPath}}">登录后保存　→</RouterLink><template v-else><button :disabled="busy || openingConversation" @click="startNew">开始新问题　→</button><button class="history-trigger" :aria-expanded="showHistory" @click="showHistory=!showHistory">{{showHistory?'收起':'对话历史'}}　{{items.length?`(${items.length})`:''}} →</button><div v-if="showHistory" class="conversation-history"><p v-if="!items.length">还没有保存的对话。</p><button v-for="item in items" :key="item.id" :class="{active:conversation===item.id}" :disabled="busy || openingConversation" @click="openConversation(item.id)">{{item.title||'未命名对话'}}</button></div></template></section><section class="rail-note"><small>今日光线观察　<em>柔光时段</em></small><b>17:42 — 18:25</b><span>黄金光时刻，适宜人像</span><i></i></section></aside><section class="assistant-paper"><header><p>●　YOUR PHOTO COMPANION · 拍摄助手</p><h1>今天想拍什么？</h1><span>输入场景或具体问题，获得可直接照着拍的取景角度、光影利用与拍摄建议。</span><p v-if="carriedStyle" class="carried-style">已带入公开拍法《{{carriedStyle.title}}》，提问将结合该拍法回答。</p></header><div v-if="!messages.length && !generation" class="assistant-workspace"><div class="mode-grid"><button :class="{active:mode==='ASK'}" @click="mode='ASK'"><b>✦　问摄影</b><small>直接提出一个具体拍摄问题</small></button><button :class="{active:mode==='PLAN'}" @click="mode='PLAN'"><b>▣　帮我规划</b><small>填写需求，整理成完整拍摄建议单</small></button></div><div class="prompt-label"><span>灵感速查 · 常见场景范例</span><small>轻触填充至输入框</small></div><div class="example-grid"><button v-for="(x,i) in examples" :key="x" @click="useExample(x)"><i>{{['♧','☕','▦','⌂'][i]}}</i>{{x}}</button></div><form class="question-pad" @submit.prevent="send"><div class="question-title"><b>摄影问题　·　针对光影、焦段、视角或情绪传达</b><small>支持手机、微单与胶片参数</small></div><template v-if="mode==='PLAN'"><textarea v-model="question" placeholder="需求描述（必填）：例如，想拍一组自然的朋友互动照"></textarea><div class="plan-fields"><input v-model="scene" placeholder="场景（选填）"><input v-model="people" placeholder="人数（选填）"><input v-model="light" placeholder="时间 / 光线（选填）"><input v-model="device" placeholder="设备（选填）"></div></template><textarea v-else v-model="question" placeholder="例如：傍晚公园拍两个人，用手机怎么拍？"></textarea><footer><span>●　准备就绪，随时为你拆解镜头焦段与构图建议</span><button :disabled="busy || openingConversation">{{busy?'正在生成…':mode==='ASK'?'问摄影　→':'开始规划　→'}}</button></footer></form><p v-if="!loggedIn" class="login-hint">登录后可保存对话、拍法手记并关联个人相机型号。<RouterLink :to="{path:'/login',query:{redirect:route.fullPath}}">去登录　›</RouterLink></p></div><section v-for="m in messages" :key="m.id" class="assistant-result"><p v-if="m.role==='USER'"><b>你的问题：</b>{{m.question}}</p><template v-else-if="m.content"><p v-if="m.content.insufficient||m.content.degraded" class="notice">{{m.content.notice||'资料不足，以下为通用建议。'}}</p><h2>{{m.content.recommendation}}</h2><p><b>拍前准备：</b>{{m.content.preparation.join(' · ')}}</p><article v-for="(tip,i) in m.content.tips" :key="i"><b>{{tip.title || tip.subject.split(/[，。；！？]/)[0].slice(0,20) || `方案 ${i+1}`}}</b><p>出镜者：{{tip.subject}}</p><p>拍摄者：{{tip.photographer}}</p><MethodReferenceImage v-if="loggedIn" source="assistant" :method-id="m.id" :version="1" :plan="i+1" /><RouterLink v-else :to="{path:'/login',query:{redirect:route.fullPath}}">登录后可生成参考图</RouterLink> <button v-if="tip.subject && tip.photographer" @click="follow(m,i)">按此方案拍</button></article><details v-if="m.references?.length" class="assistant-references"><summary>参考专业摄影资料（{{m.references.length}}）</summary><ul><li v-for="reference in m.references" :key="reference.knowledgeId"><a v-if="reference.url" :href="reference.url" target="_blank" rel="noopener noreferrer">{{reference.title}}</a><span v-else>{{reference.title}}</span></li></ul></details><footer><button @click="save(m.id)">保存整份拍法</button></footer></template></section>
<section v-if="generation" class="assistant-result">
 <p><b>你的问题：</b>{{ generation.question }}</p>
</section>
<div ref="generationStatus" class="generation-status" role="status">
 <div v-if="busy" class="assistant-result generation-progress">
  <span>正在生成拍摄建议…</span>
  <span class="generation-dots" aria-hidden="true"><i></i><i></i><i></i></span>
 </div>
 <div v-else-if="generation && generationError" class="assistant-result generation-failure">
  <span class="assistant-error">{{ generationError }}</span>
  <button type="button" :disabled="openingConversation" @click="generate">重试</button>
  <button v-if="!messages.length && !generation.task" type="button" :disabled="openingConversation" @click="editQuestion">修改问题</button>
 </div>
</div>
<p v-if="notice" class="assistant-error">{{notice}}</p></section></div><blockquote>“光是自然的画笔，而你只需感知它的倾角与温度。”</blockquote></main></template>
<style scoped>.assistant-stitch{width:min(1360px,calc(100% - 48px));margin:0 auto;padding:46px 0 80px;color:#23292b}.assistant-ribbon{display:flex;justify-content:space-between;color:#3c5963;font-size:12px;letter-spacing:.1em}.assistant-ribbon span{color:#675d4d}.assistant-layout{display:grid;grid-template-columns:310px 1fr;gap:36px;margin-top:40px}.journal-rail{display:grid;align-content:start;gap:24px}.journal-rail section{padding:28px;border-radius:18px;background:#f3ede3}.journal-rail p{font-size:14px;line-height:1.7}.journal-rail h2,.assistant-paper h1{font:36px/1.25 "Noto Serif SC",Georgia,"Songti SC",serif}.journal-rail hr{border:0;border-top:1px solid #d9cbb7;margin:25px 0}.journal-rail a,.journal-rail button{display:block;width:100%;margin-top:22px;border:0;border-radius:9px;background:#fff;padding:13px;color:#23292b;text-align:center;font:14px inherit}.rail-note{background:#f7f3ea!important}.rail-note small,.rail-note b,.rail-note span{display:block;margin-bottom:9px}.rail-note em{float:right;border-radius:99px;background:#c5e8f4;padding:2px 8px;font-style:normal}.rail-note i{display:block;width:70%;height:6px;border-radius:9px;background:#42636d}.assistant-paper{min-width:0;padding:45px;border:1px solid #e5e2d9;border-radius:18px;background:#fff;box-shadow:0 16px 40px -18px rgb(44 47 38 / 14%)}.assistant-paper header>p{color:#42636d;font-size:12px;font-weight:700;letter-spacing:.15em}.assistant-paper h1{margin:12px 0}.assistant-paper header>span{color:#556064}.mode-grid{display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-top:36px}.mode-grid button{display:grid;gap:8px;border:0;border-radius:10px;background:#f7f3ea;padding:20px;text-align:left;color:#23292b}.mode-grid button.active{background:#42636d;color:#fff}.mode-grid b{font-size:16px}.mode-grid small{font-size:13px}.prompt-label,.question-title{display:flex;justify-content:space-between;margin:30px 0 12px;color:#675d4d;font-size:12px}.example-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}.example-grid button{display:flex;align-items:center;gap:12px;min-height:68px;border:0;border-radius:10px;background:#f7f3ea;padding:14px;text-align:left;color:#23292b}.example-grid i{display:grid;place-items:center;width:32px;height:32px;border-radius:8px;background:#e5e2d9;color:#42636d;font-style:normal}.question-pad{margin-top:34px;padding:22px;border-radius:14px;background:#f3f0e9}.question-pad textarea{box-sizing:border-box;width:100%;min-height:145px;border:0;border-radius:10px;background:#fff;padding:16px;color:#23292b;font:16px/1.6 inherit;resize:vertical}.plan-fields{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-top:10px}.plan-fields input{border:0;border-radius:8px;background:#fff;padding:12px;font:14px inherit}.question-pad footer{display:flex;align-items:center;justify-content:space-between;gap:16px;margin-top:18px;color:#556064;font-size:12px}.question-pad footer button{border:0;border-radius:8px;background:#42636d;padding:13px 23px;color:#fff;font:14px inherit}.login-hint{text-align:center;color:#556064;font-size:12px}.login-hint a{color:#42636d;font-weight:700}.assistant-result{margin-top:24px;padding:24px;border-radius:12px;background:#f7f3ea}.assistant-result h2{font:28px Georgia,"Songti SC",serif}.assistant-result article{margin-top:12px;padding:15px;border-radius:9px;background:#fff}.assistant-result article>b{color:#42636d;font-size:12px}.assistant-result p{line-height:1.7}.assistant-references{margin:16px 0;border-top:1px solid #e4dccd;padding-top:12px;color:#4d625a;font-size:13px}.assistant-references summary{cursor:pointer;font-weight:700}.assistant-references ul{margin:9px 0 0;padding-left:1.25rem}.assistant-references li+li{margin-top:6px}.assistant-references a{color:#42636d}.assistant-result footer{display:flex;gap:12px}.assistant-result footer>*{border:0;border-radius:8px;background:#42636d;padding:10px 14px;color:#fff;font:13px inherit}.notice,.assistant-error{color:#9a523e}.assistant-paper header>p.carried-style{display:inline-block;margin-top:10px;border-radius:99px;background:#e8f1f4;padding:6px 12px;color:#42636d;font-size:13px;font-weight:400;letter-spacing:normal}blockquote{margin:56px 0 0;color:#675d4d;font:italic 16px Georgia,"Songti SC",serif;text-align:center}@media(max-width:760px){.assistant-stitch{width:min(100% - 32px,1360px);padding-top:28px}.assistant-ribbon span,.journal-rail{display:none}.assistant-layout{display:block;margin-top:20px}.assistant-paper{padding:24px 18px}.assistant-paper h1{font-size:36px}.mode-grid,.example-grid,.plan-fields{grid-template-columns:1fr}.prompt-label small,.question-title small{display:none}.question-pad footer{align-items:start;flex-direction:column}.question-pad footer button{width:100%}}
.generation-progress,.generation-failure{display:flex;align-items:center;gap:12px}
.generation-progress{color:#3c5963}
.generation-failure{flex-wrap:wrap}
.generation-failure button{border:1px solid #42636d;border-radius:8px;background:#fff;color:#42636d;padding:8px 14px;cursor:pointer}
.generation-dots{display:inline-flex;gap:4px}
.generation-dots i{width:5px;height:5px;border-radius:50%;background:currentColor;animation:generation-bounce 1s ease-in-out infinite}
.generation-dots i:nth-child(2){animation-delay:.12s}
.generation-dots i:nth-child(3){animation-delay:.24s}
@keyframes generation-bounce{0%,60%,100%{transform:translateY(0)}30%{transform:translateY(-4px)}}
@media(prefers-reduced-motion:reduce){.generation-dots i{animation:none}}
</style>
   await router.replace({query:{...route.query,conversationId:String(attempt.task.conversationId)}})
