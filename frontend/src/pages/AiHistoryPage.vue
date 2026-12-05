<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { confirm } from '../dialog'
import { productApi } from '../product-api'

type Task = { id:number; kind:string; scene:string; status:string; createdAt:string; resultText?:string; errorMessage?:string; questions?:{text:string}[] }
const route = useRoute()
const tasks = ref<Task[]>([])
const detail = ref<Task|null>(null)
const loading = ref(true), message = ref('')
const filterNames = {ALL:'全部记录', SUCCEEDED:'已完成', ACTIVE:'生成中', ISSUE:'待处理'}
type Filter = keyof typeof filterNames
const filter = computed<Filter>(() => Object.hasOwn(filterNames,String(route.query.filter)) ? route.query.filter as Filter : 'ALL')
const group = (task:Task):Filter => task.status==='SUCCEEDED'?'SUCCEEDED':['QUEUED','RUNNING'].includes(task.status)?'ACTIVE':'ISSUE'
const filtered = computed(()=>tasks.value.filter(t=>filter.value==='ALL'||group(t)===filter.value))
const pageSize=8
const pages=computed(()=>Math.max(1,Math.ceil(filtered.value.length/pageSize)))
const page=computed(()=>Math.max(1,Math.min(pages.value,Math.floor(Number(route.query.page))||1)))
const cards=computed(()=>filtered.value.slice((page.value-1)*pageSize,page.value*pageSize))
const labels:Record<string,string>={COMPOSITION:'相机构图',METHOD_COMPOSE:'拍法草案',METHOD_REVISE:'拍法修订',METHOD_REFERENCE:'拍摄参考图',PHOTO_ASSISTANT:'拍摄助手',PLAN_DRAFT:'拍摄计划草案',QA:'摄影问答',ANALYSIS:'画面分析'}
const statuses:Record<string,string>={SUCCEEDED:'已完成',RUNNING:'生成中',QUEUED:'排队中',FAILED:'生成失败',TIMEOUT:'生成超时',CANCELLED:'已取消',NEEDS_INPUT:'待补充信息'}
function title(task:Task){
 const scene=(task.scene||'').trim()
 if(task.kind==='COMPOSITION'){
  try{const data=JSON.parse(scene);return data.mode==='FREE'?'自由拍摄构图建议':data.method?.title||'跟拍构图建议'}catch{return '相机构图建议'}
 }
 if(!scene || /^[[{]/.test(scene)||task.kind.startsWith('METHOD_'))return labels[task.kind]||'拍摄记录'
 return scene.split('\n')[0]
}
function date(value:string){return new Date(value).toLocaleString('zh-CN',{hour12:false})}
const fields:Record<string,string>={title:'标题',goal:'拍摄目标',recommendation:'建议',preparation:'拍摄准备',tips:'拍摄步骤',alternatives:'备选方案',subject:'出镜者',photographer:'拍摄者',subject_hint:'出镜提示',photographer_hint:'拍摄提示',shots:'分镜',subjectHints:'出镜提示',photographerHints:'拍摄提示',frameIdeas:'画面构想',description:'画面描述',conditions:'拍摄条件',assumptions:'前提',notes:'注意事项',compositionNote:'构图说明',cameraInstruction:'取景建议',readyInstruction:'拍摄时机',fallbackInstruction:'备选建议',notice:'说明',steps:'步骤',summary:'摘要',citations:'参考资料',scene:'场景',equipment:'设备',location:'地点'}
function paragraphs(value:unknown,prefix=''):string[]{
 if(typeof value==='string' && value.trim())return [prefix+value]
 if(Array.isArray(value))return value.flatMap((item,i)=>paragraphs(item,prefix+(value.length>1?(i+1)+'．':'')))
 if(value && typeof value==='object')return Object.entries(value).filter(([key])=>!['sourceInspirationIds','targetFrame','desiredSubjectBox','anchors','qualityGates','sceneType','direction','version'].includes(key)).flatMap(([key,item])=>paragraphs(item,prefix+(fields[key]?fields[key]+' · ':'')))
 return []
}
const content=computed(()=>{
 const raw=detail.value?.resultText
 if(!raw)return []
 try{return paragraphs(JSON.parse(raw))}catch{return [raw]}
})
const deleting=ref<number|null>(null)
const removed=new Set<number>()
function canDelete(task:Task){return ['SUCCEEDED','FAILED','TIMEOUT','CANCELLED'].includes(task.status)}
async function deleteRecord(task:Task){
 if(deleting.value!==null || !await confirm('从调用记录中删除「'+title(task)+'」？已保存的拍法和作品将保留。',{confirmText:'删除记录',destructive:true}))return
 deleting.value=task.id
 try{
  await productApi('/ai/tasks/'+task.id+'/history',{method:'DELETE'})
  removed.add(task.id)
  tasks.value=tasks.value.filter(t=>t.id!==task.id)
 }catch(e){message.value=e instanceof Error?e.message:'删除失败，请重试'}
 finally{deleting.value=null}
}
let generation=0,timer:number|undefined
watch(()=>route.params.id,async id=>{
 const current=++generation
 clearTimeout(timer);loading.value=true;detail.value=null;message.value=''
 async function load(){
  try{
   if(id){
    const result=await productApi<Task>('/ai/tasks/'+encodeURIComponent(String(id))+'/history')
    if(current!==generation)return
    detail.value=result
    if(group(result)==='ACTIVE')timer=window.setTimeout(load,2500)
   }else{
    const records:Task[]=[]
    for(let n=1;;n++){
     const result=await productApi<{items:Task[];total:number}>('/ai/tasks?page='+n+'&pageSize=100')
     if(current!==generation)return
     records.push(...result.items)
     if(records.length>=result.total||result.items.length<100)break
    }
    tasks.value=Array.from(new Map(records.map(t=>[t.id,t])).values()).filter(t=>!removed.has(t.id))
    if(tasks.value.some(t=>group(t)==='ACTIVE'))timer=window.setTimeout(load,5000)
   }
   message.value=''
  }catch(e){if(current===generation)message.value=e instanceof Error?e.message:'记录加载失败'}
  finally{if(current===generation)loading.value=false}
 }
 await load()
},{immediate:true})
onBeforeUnmount(()=>{generation++;clearTimeout(timer)})
</script>
<template>
 <main class="history-page shell page">
  <header class="history-head"><div><p class="eyebrow">AI HISTORY</p><h1>{{ route.params.id?'记录详情':'AI 调用记录' }}</h1></div>
   <RouterLink v-if="route.params.id" :to="{path:'/assistant/history',query:route.query}">← 返回记录</RouterLink>
   <RouterLink v-else class="primary-button" to="/assistant">打开拍摄助手</RouterLink>
  </header>
  <p v-if="message" class="form-message">{{ message }}</p>
  <p v-if="loading" role="status">正在读取记录…</p>
  <article v-else-if="route.params.id && detail" class="history-detail">
   <small>{{ labels[detail.kind] || '拍摄记录' }} · {{ date(detail.createdAt) }} · {{ statuses[detail.status] || detail.status }}</small>
   <h2>{{ title(detail) }}</h2>
   <p v-for="(line,index) in content" :key="index">{{ line }}</p>
   <p v-for="q in detail.questions" :key="q.text">{{ q.text }}</p>
   <p v-if="!content.length">{{ detail.errorMessage || (group(detail)==='ACTIVE'?'任务正在处理中…':'这条记录没有已保存的生成内容。') }}</p>
  </article>
  <template v-else-if="!route.params.id && !loading">
   <section class="history-overview" aria-label="记录筛选"><RouterLink v-for="(name,key) in filterNames" :key="key" :class="{on:filter===key}" :to="{query:{filter:key,page:1}}"><span>{{ name }}</span><b>{{key==='ALL'?tasks.length:tasks.filter(t=>group(t)===key).length}}</b></RouterLink></section>
   <section class="history-grid"><article v-for="task in cards" :key="task.id" class="history-card clickable">
    <header><span :class="['history-status',task.status.toLowerCase()]">{{ statuses[task.status] || task.status }}</span><time>{{date(task.createdAt)}}</time></header>
    <p class="history-kind">{{labels[task.kind]||'拍摄记录'}}</p><h2>{{title(task)}}</h2>
    <footer><RouterLink class="record-link" :to="{path:'/assistant/history/'+task.id,query:route.query}">{{ /METHOD|DRAFT/.test(task.kind)?'查看草案':'查看记录' }} →</RouterLink><button v-if="canDelete(task)" class="record-delete" :disabled="deleting!==null" @click="deleteRecord(task)">删除</button></footer>
   </article></section>
   <p v-if="!cards.length && !message" class="history-filter-empty">暂无此类记录</p>
   <nav v-if="pages>1" class="history-pagination" aria-label="记录分页"><RouterLink v-if="page>1" :to="{query:{filter,page:page-1}}">上一页</RouterLink><span>第 {{page}} / {{pages}} 页</span><RouterLink v-if="page<pages" :to="{query:{filter,page:page+1}}">下一页</RouterLink></nav>
  </template>
 </main>
</template>
<style scoped>
.history-page{padding-top:48px}.history-head{display:flex;justify-content:space-between;align-items:end;gap:24px;padding-bottom:20px;border-bottom:1px solid #e2dfd7}.history-head h1{margin:6px 0 8px;font-size:40px}.history-head p:last-child{margin:0;color:#6e797a;font-size:13px}.history-overview{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;margin-top:22px}.history-overview>div,.history-overview a{display:flex;min-height:82px;flex-direction:column;justify-content:space-between;border:1px solid #e2dfd7;border-radius:10px;background:#f5f2eb;padding:12px;text-align:left;color:#657269;font:inherit}.history-overview a{cursor:pointer}.history-overview a:hover,.history-overview a.on{border-color:#789b8a;background:#edf4ef;color:#315a45}.history-overview span{font-size:11px}.history-overview b{font:28px/1 Georgia,serif}.history-toolbar{display:flex;align-items:center;justify-content:space-between;gap:14px;margin-top:28px}.history-toolbar b{display:block;color:#39473e}.history-toolbar small{color:#829084;font-size:11px}.history-toolbar button,.history-filter-empty button{border:1px solid #d9dfd5;background:transparent;padding:7px 10px;color:#416d55;font:12px inherit;cursor:pointer}.history-toolbar button.on{background:#345b46;color:#fff}.history-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px;margin-top:13px}.history-card{display:flex;min-height:238px;flex-direction:column;padding:18px;border:1px solid #dfddd5;border-radius:13px;background:#fffefd;box-shadow:0 5px 15px rgba(75,85,86,.04);transition:transform .2s ease,box-shadow .2s ease,border-color .2s ease}.history-card.clickable{cursor:pointer}.history-card.clickable:hover,.history-card.clickable:focus-visible{transform:translateY(-4px);border-color:#7f9eaa;box-shadow:0 14px 28px rgba(75,85,86,.14);outline:0}.history-card.timeout,.history-card.failed,.history-card.cancelled{border-left:3px solid #d4957e}.history-card.running,.history-card.queued{border-left:3px solid #c6a65e}.history-card>header,.history-card footer{display:flex;align-items:center;justify-content:space-between;gap:12px}.history-card time{color:#879091;font-size:11px}.history-status{padding:3px 8px;border-radius:999px;background:#edf4ef;color:#416d55;font-size:11px;font-weight:600}.history-status.queued,.history-status.running{background:#f4f0e5;color:#806b3b}.history-status.timeout,.history-status.failed,.history-status.cancelled{background:#fbeeea;color:#9a604b}.history-kind{margin:19px 0 4px;color:#829084;font-size:11px;letter-spacing:.08em}.history-card h2{overflow:hidden;display:-webkit-box;margin:0;color:#354146;font-size:22px;line-height:1.4;-webkit-line-clamp:2;-webkit-box-orient:vertical}.history-conditions{display:flex;flex-wrap:wrap;gap:5px;margin-top:13px}.history-conditions span{padding:3px 7px;border-radius:4px;background:#f0eee7;color:#687576;font-size:10px}.history-card footer{margin-top:auto;padding-top:14px;border-top:1px solid #ebe8e0}.history-card small{color:#7b8583;font-size:11px;line-height:1.45}.history-card footer span{flex:none;color:#416d55;font-size:12px;font-weight:600}.history-loading{margin-top:24px;color:#7b8583}.history-filter-empty{margin-top:13px;padding:34px;border:1px dashed #d7d7d1;text-align:center;color:#7b8583}.history-empty{max-width:620px;margin:48px auto;padding:38px;text-align:center;border:1px dashed #d7d7d1;border-radius:13px}.history-empty h2{margin:8px 0}.history-empty p:not(.eyebrow){color:#6e797a;font-size:13px}.history-empty .primary-button{margin-top:10px}@media(max-width:760px){.history-page{padding-top:32px}.history-head{align-items:start;flex-direction:column;gap:14px}.history-head h1{font-size:32px}.history-overview{grid-template-columns:1fr 1fr}.history-toolbar{margin-top:22px}.history-grid{grid-template-columns:1fr;margin-top:14px}.history-card{min-height:210px}.history-empty{margin-top:28px;padding:28px 18px}}
.history-card,.history-overview a{text-decoration:none}.history-detail{max-width:760px;margin:24px auto;padding:24px;background:#fffefd;border:1px solid #dfddd5;border-radius:13px}.history-detail p{white-space:pre-wrap;overflow-wrap:anywhere;line-height:1.7}.history-pagination{display:flex;align-items:center;justify-content:center;gap:20px;margin:24px 0}.history-pagination a{padding:8px;color:#345b46}
.history-card{position:relative}.record-link::after{content:"";position:absolute;inset:0}.record-delete{position:relative;padding:6px 10px;color:#945343}.record-link{color:#416d55;font-size:13px}
</style>
