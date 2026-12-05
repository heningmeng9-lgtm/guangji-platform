<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { copyDraft } from '../personal-method'
import { ApiError, productApi } from '../product-api'
import { detectScenePoints, resetScenePoints, type ScenePoint } from '../vision/scene-features'
import { saveBlobToDevice } from '../native-save'
import CameraGuideOverlay from '../components/CameraGuideOverlay.vue'
import MethodReferenceImage from '../components/MethodReferenceImage.vue'
import { cameraShift, sampleCamera, type MotionSample } from '../vision/camera-motion'
import { CompositionQualityMachine, canCropGuide, gatesFor, type CompositionGuide, type GuideState, type NormalizedBox } from '../vision/composition-quality'
import { ZOOM_STEPS, clampZoom, frameGeometry, sourceToView, type FrameGeometry, type NormalizedRect } from '../vision/camera-frame'

const route=useRoute(),router=useRouter(),video=ref<HTMLVideoElement|null>(null),preview=ref<HTMLElement|null>(null),viewArea=ref<HTMLElement|null>(null)
const open=ref(false),loading=ref(true),message=ref(''),sessionId=ref<number|null>(null),saved=ref(false),saving=ref(false),facing=ref<'user'|'environment'>('environment'),analyzing=ref(false),showMethodHint=ref(false),retryBlob=ref<Blob|null>(null),recentPreview=ref('')
const state=ref<GuideState>('FREE'),guide=ref<CompositionGuide|null>(null)
const zoom=ref(1),ratio=ref(.75),showGrid=ref(true),showFrameGuide=ref(false),flash=ref<'off'|'on'>('off'),flashSupported=ref(false),points=ref<ScenePoint[]>([]),layoutTick=ref(0),metaTick=ref(0),alignment=ref(0)
const targetSource=ref<NormalizedRect|null>(null),cropProgress=ref(0),framing=ref(false)
let animationFrame=0, startGeneration=0, autoTimer:number|undefined
let stream:MediaStream|null=null,detectorTimer:number|undefined,activeFrameId='',guideExpiresAt=0,autoGuided=false,resizeObserver:ResizeObserver|undefined
const machine=new CompositionQualityMachine()
const draftText=route.query.referenceType==='METHOD_DRAFT' && typeof history.state?.draftTitle==='string' ? {title:String(history.state.draftTitle),goal:String(history.state.draftGoal)} : undefined
const reference=computed(()=>({plan:Number(route.query.plan)||undefined,draftTitle:draftText?.title,draftGoal:draftText?.goal,referenceType:typeof route.query.referenceType==='string'?route.query.referenceType:'',referenceId:Number(route.query.referenceId)||null,referenceVersion:Number(route.query.referenceVersion)||null}))
type Shot={title?:string;photographer_hint?:string;subject_hint?:string;photographerHints?:string[];subjectHints?:string[];goal?:string;notes?:string|string[]}
const method=ref<(Shot & {shots?:Shot[];guestPlanToken?:string})|null>(null)
const following=computed(()=>Boolean(reference.value.referenceType || route.query.guestPlan))
const freeAssist=ref(false)
const assistEnabled=computed(()=>following.value || freeAssist.value)
function toggleFreeAssist(){
 freeAssist.value=!freeAssist.value
 if(freeAssist.value){
  beginDetect()
  void analyze()
 }else{
  window.clearTimeout(autoTimer)
  window.clearInterval(detectorTimer)
  points.value=[]
  resetScenePoints()
  if(state.value!=='FREE' && !retryBlob.value)message.value=''
  resetGuide()
 }
}
const shotIndex=ref(0), shotTaken=ref(false)
const shot=computed(()=>method.value?.shots?.[shotIndex.value] || method.value)
const methodHint=computed(()=>shot.value?.photographer_hint ||shot.value?.photographerHints?.[0]||shot.value?.goal||'')
const actionHint=computed(()=>shot.value?.subject_hint||shot.value?.subjectHints?.[0]||'')
function firstSentence(hint:string){return hint.trim().split(/[。！？\n]/)[0]}
const cameraTitle=computed(()=>{
 if(!following.value)return '自由拍摄'
 const title=method.value?.title?.trim()
 if(!title)return '按拍法跟拍'
 if(title.length<=24)return title
 return title.split(/[，。；！？\n]/)[0].replace(/^在(.+)时$/,'$1')
})
const sceneAdjustment=ref('')
const setupInstruction=computed(()=>firstSentence(methodHint.value))
const subjectInstruction=computed(()=>{
 const action=firstSentence(actionHint.value)
 if(!action)return ''
 const timing=guide.value?.readyInstruction?.trim()
 if(!timing||timing.includes(action))return timing||action
 return action+'。'+timing
})
const fixedZoom=computed(()=>{
 const match=(methodHint.value+' '+(shot.value?.notes||'')).match(/(0\.5|[123](?:\.\d+)?)\s*[×x倍]/i)
 return match?clampZoom(Number(match[1])):null
})
const guestKey='camera-guest-'+String(route.query.guestPlan)
if(route.query.guestPlan){
 const plan=sessionStorage.getItem(guestKey)
 sessionStorage.removeItem(guestKey)
 if(plan)method.value=JSON.parse(plan)
}
// Public instructions remain usable while the session or frame analysis is offline.
async function loadPublicInstructions(){
 const {referenceType,referenceId}=reference.value
 if(referenceType!=='STYLE'||!referenceId)return
 const generation=sessionGeneration
 try{
  const style=await productApi<{title:string;photographerHint:string;subjectHint:string;notes?:string}>('/styles/'+referenceId)
  if(generation!==sessionGeneration || method.value)return
  method.value={title:style.title,photographer_hint:style.photographerHint,subject_hint:style.subjectHint,notes:style.notes}
  if(fixedZoom.value!==null)zoom.value=fixedZoom.value
 }catch{/* Session validation supplies the reference error or a frozen snapshot. */}
}
let sessionGeneration=0
async function leaveMethod(){
 const id=sessionId.value
 window.clearTimeout(autoTimer);sessionGeneration++;pendingSession=null;sessionId.value=null;method.value=null;shotIndex.value=0;shotTaken.value=false
 exitComposition();message.value=''
 await router.replace('/camera')
 if(id && !retryBlob.value && !saving.value)void productApi('/camera/sessions/'+id+'/close',{method:'POST'}).catch(()=>undefined)
 window.clearInterval(detectorTimer)
 freeAssist.value=false
}
function changeShot(next:number){
 resetGuide();shotIndex.value=next;shotTaken.value=false;zoom.value=fixedZoom.value??1
 void analyze()
}
const RATIOS=[{value:.75,label:'3:4'},{value:1,label:'1:1'},{value:9/16,label:'9:16'}]
const ratioLabel=computed(()=>RATIOS.find(r=>Math.abs(r.value-ratio.value)<.01)?.label||'3:4')
const geometry=computed<FrameGeometry|null>(()=>{const area=viewArea.value,source=video.value;layoutTick.value;metaTick.value;if(!area||!source?.videoWidth)return null;return frameGeometry(area.clientWidth,area.clientHeight,ratio.value,source.videoWidth,source.videoHeight,zoom.value,targetSource.value,cropProgress.value)})
const frameStyle=computed(()=>{const g=geometry.value;if(!g)return {};return{left:`${g.frame.left}px`,top:`${g.frame.top}px`,width:`${g.frame.width}px`,height:`${g.frame.height}px`}})
const videoStyle=computed(()=>{const g=geometry.value;if(!g)return {};return{left:`${facing.value==='user'?g.frame.width-g.element.width-g.element.left:g.element.left}px`,top:`${g.element.top}px`,width:`${g.element.width}px`,height:`${g.element.height}px`}})
const targetFrame=computed(()=>targetSource.value),ready=computed(()=>state.value==='READY'&&!framing.value),instruction=computed(()=>guide.value?.cameraInstruction||'请对准彩色圆环'),compositionMode=computed(()=>!!guide.value)
const displayZoom=computed(()=>{
  const g=geometry.value,source=video.value
  if(!cropProgress.value||!g||!source)return zoom.value
  return g.element.width/Math.max(g.frame.width,g.frame.height*source.videoWidth/source.videoHeight)
})
const motionCanvas=document.createElement('canvas')
let analysisSample:MotionSample|null=null, originalTarget:NormalizedRect|null=null
let shift={x:0,y:0}, alignedSince:number|null=null
const guidePoint=computed(()=>{
  const box=targetSource.value,g=geometry.value
  if(!box||!g)return null
  return sourceToView({x:box.x+box.width/2,y:box.y+box.height/2,width:0,height:0},g,facing.value==='user')
})
const zoomSlots=[0,1,2,3]
function zoomSlotLabel(index:number){if(index===0)return'.5';if(index===1){const preset=ZOOM_STEPS.some(p=>Math.abs(p-displayZoom.value)<.02);return preset?'1x':`${Math.round(displayZoom.value*10)/10}x`}return String(ZOOM_STEPS[index])}
function zoomSlotActive(index:number){const preset=ZOOM_STEPS.some(p=>Math.abs(p-displayZoom.value)<.02);if(index===1)return!preset||Math.abs(displayZoom.value-1)<.02;return Math.abs(ZOOM_STEPS[index]-displayZoom.value)<.02}
function selectZoom(index:number){resetGuide();zoom.value=ZOOM_STEPS[index]===1?1:ZOOM_STEPS[index]}
function cycleRatio(){resetGuide();const index=RATIOS.findIndex(r=>Math.abs(r.value-ratio.value)<.01);ratio.value=RATIOS[(index+1)%RATIOS.length].value}
function resetGuide(next:GuideState='FREE'){sceneAdjustment.value='';analyzing.value=false;alignment.value=0;analysisSample=null;originalTarget=null;shift={x:0,y:0};alignedSince=null;activeFrameId='';guideExpiresAt=0;guide.value=null;targetSource.value=null;cancelAnimationFrame(animationFrame);framing.value=false;cropProgress.value=0;state.value=machine.reset(next)}
/** Guides are normalized to the final object-fit preview crop, exactly like capture(). */
function boxStyle(box:NormalizedRect|null|undefined):Record<string,string>{const g=geometry.value;if(!g||!box)return{};const view=sourceToView(box,g,facing.value==='user');return {left:`${view.x*100}%`,top:`${view.y*100}%`,width:`${view.width*100}%`,height:`${view.height*100}%`}}
function pointStyle(point:{x:number;y:number}):Record<string,string>{const g=geometry.value;if(!g)return{};const view=sourceToView({x:point.x,y:point.y,width:0,height:0},g,facing.value==='user');return {left:`${view.x*100}%`,top:`${view.y*100}%`}}
/** 分析帧坐标 → 源图归一化坐标；自拍模式下分析画面与预览同为镜像，需要反向还原。 */
function analysisBoxToSource(box:NormalizedRect,g:FrameGeometry,mirrored:boolean):NormalizedRect{const width=box.width*g.visible.width,height=box.height*g.visible.height;const x=mirrored?g.visible.x+(1-box.x-box.width)*g.visible.width:g.visible.x+box.x*g.visible.width;return {x,y:g.visible.y+box.y*g.visible.height,width,height}}
function finishFraming(){
  const box=targetSource.value
  if(following.value && (fixedZoom.value!==null || !canCropGuide(guide.value) || !box ||
    box.x<0 || box.y<0 || box.x+box.width>1 || box.y+box.height>1))return
  framing.value=true
  const start=performance.now()
  function animate(now:number){
    const t=Math.min(1,Math.max(0,(now-start-450)/650))
    cropProgress.value=t*t*(3-2*t)
    if(t<1) animationFrame=requestAnimationFrame(animate)
    else {framing.value=false;navigator.vibrate?.(35)}
  }
  animationFrame=requestAnimationFrame(animate)
}
function updateQuality(){
  if(state.value==='READY')return
  const current=guide.value,source=video.value,g=geometry.value
  if(!current||!source||!g)return
  if(guideExpiresAt&&Date.now()>guideExpiresAt){
    message.value='构图建议已过期，请重新识别当前画面。'
    resetGuide()
    return
  }
  if(!analysisSample||!originalTarget){alignedSince=null;state.value='LOST';return}
  const delta=cameraShift(analysisSample,sampleCamera(source,motionCanvas),shift)
  if(!delta){alignedSince=null;state.value='LOST';return}
  shift=delta
  targetSource.value={...originalTarget,x:originalTarget.x+shift.x,y:originalTarget.y+shift.y}
  const point=guidePoint.value!
  const distance=Math.hypot((point.x-.5)*g.frame.width,(point.y-.5)*g.frame.height)
  alignment.value=Math.max(0,1-distance/Math.min(g.frame.width,g.frame.height))
  if(distance>14){alignedSince=null;state.value='ALIGNING';return}
  const now=performance.now()
  alignedSince??=now
  state.value='NEAR_READY'
  if(now-alignedSince>=gatesFor(current).stableMillis){state.value='READY';finishFraming()}

}
let pendingSession:Promise<void>|null=null
function ensureSession(){
 if(!pendingSession){
  const pending=openSession().finally(()=>{if(pendingSession===pending)pendingSession=null})
  pendingSession=pending
 }
 return pendingSession
}
async function openSession(){
 if(route.query.guestPlan){if(!method.value?.guestPlanToken)throw new Error('临时方案已失效，请重新选择');zoom.value=fixedZoom.value??1;return}
 const generation=sessionGeneration
 const selected=reference.value
 const s=await productApi<{id:number;methodSnapshot?:string}>('/camera/sessions',{method:'POST',body:JSON.stringify(selected)})
 if(generation!==sessionGeneration){void productApi('/camera/sessions/'+s.id+'/close',{method:'POST'}).catch(()=>undefined);return}
 let snapshot=typeof s.methodSnapshot==='string'?JSON.parse(s.methodSnapshot):s.methodSnapshot
 if(selected.referenceType==='PERSONAL_METHOD' && !snapshot?.title){
  try{
   const version=selected.referenceVersion
   const query=version?'?version='+version:''
   const detail=await productApi<{viewingVersion:number;content:{content:unknown}}>('/my-methods/'+selected.referenceId+query)
   if(version && detail.viewingVersion!==version)throw new Error('拍法版本不匹配，请重新选择')
   snapshot=copyDraft(detail.content.content)
  }catch(error){
   void productApi('/camera/sessions/'+s.id+'/close',{method:'POST'}).catch(()=>undefined)
   throw error
  }
 }
 if(generation!==sessionGeneration){void productApi('/camera/sessions/'+s.id+'/close',{method:'POST'}).catch(()=>undefined);return}
 if(snapshot)method.value=snapshot
 sessionId.value=s.id
 if(fixedZoom.value!==null)zoom.value=fixedZoom.value
}
async function start(){
 if(!navigator.mediaDevices?.getUserMedia){message.value='当前浏览器不支持摄像头。';loading.value=false;return}
 const generation=++startGeneration
 loading.value=true;message.value='';saved.value=false;autoGuided=false;resetGuide()
 try{
  const device=await navigator.mediaDevices.getUserMedia({video:{facingMode:{ideal:facing.value},width:{ideal:1920},height:{ideal:1080}},audio:false})
  if(generation!==startGeneration){device.getTracks().forEach(track=>track.stop());return}
  stream=device;open.value=true;await nextTick()
  if(!video.value)return
  video.value.srcObject=device
  video.value.onloadedmetadata=()=>{metaTick.value++}
  await video.value.play()
  if(generation!==startGeneration)return
  metaTick.value++;layoutTick.value++
  if(viewArea.value)resizeObserver?.observe(viewArea.value)
  const track=device.getVideoTracks()[0]
  flashSupported.value=!!track && 'torch' in (track.getCapabilities?.()||{})
  if(assistEnabled.value)beginDetect()
  if(!sessionId.value)await ensureSession()
  if(generation!==startGeneration)return
  if(assistEnabled.value)autoTimer=window.setTimeout(()=>{
   if(!autoGuided && open.value && navigator.onLine)void analyze()
  },850)
 }catch(e){
  if(generation!==startGeneration)return
  if(open.value && stream){
   message.value=following.value?'无法载入拍法，请重选或退出跟拍，仍可手动拍摄。':assistEnabled.value?'构图建议暂不可用，仍可拍摄和保存。':''
  }else{message.value='无法打开摄像头。请允许相机权限后重试。';stopTracks()}
 }finally{if(generation===startGeneration || !open.value)loading.value=false}
}
function stopTracks(){startGeneration++;window.clearTimeout(autoTimer);if(detectorTimer)window.clearInterval(detectorTimer);detectorTimer=undefined;stream?.getTracks().forEach(t=>t.stop());stream=null;if(video.value)video.value.srcObject=null;flashSupported.value=false;flash.value='off';resetScenePoints();points.value=[];resetGuide()}
function close(){const id=sessionId.value;stopTracks();open.value=false;sessionId.value=null;if(id)void productApi(`/camera/sessions/${id}/close`,{method:'POST'}).catch(()=>undefined);void router.back()}
function beginDetect(){
  window.clearInterval(detectorTimer)
  detectorTimer=window.setInterval(()=>{
    const source=video.value
    if(!source||source.readyState<2)return
    if(state.value==='ANALYZING')points.value=detectScenePoints(source)
    updateQuality()
  },120)
}
async function switchCamera(){facing.value=facing.value==='user'?'environment':'user';stopTracks();zoom.value=fixedZoom.value??1;await start()}
async function toggleFlash(){const track=stream?.getVideoTracks()[0];if(!track||!flashSupported.value)return;const next=flash.value==='off'?'on':'off';try{await track.applyConstraints({advanced:[{torch:next==='on'}]} as unknown as MediaTrackConstraints);flash.value=next}catch{message.value='当前设备无法控制闪光灯。'}}
function zoomIn(){const next=clampZoom(displayZoom.value*1.15);if(next>displayZoom.value){resetGuide();zoom.value=next}}
function exitComposition(){resetGuide();zoom.value=1;alignment.value=0}
let photoSession:number|null=null
async function saveBlob(blob:Blob){saved.value=false;saving.value=true;message.value='';retryBlob.value=blob;URL.revokeObjectURL(recentPreview.value);recentPreview.value=URL.createObjectURL(blob);try{const form=new FormData();form.append('file',new File([blob],`guangji-${Date.now()}.jpg`,{type:'image/jpeg'}));if(photoSession)form.append('sessionId',String(photoSession));await productApi('/works',{method:'POST',body:form});retryBlob.value=null;saved.value=true;shotTaken.value=true;navigator.vibrate?.(18);window.setTimeout(()=>saved.value=false,1800)}catch(e){message.value=e instanceof ApiError?`${e.message}；照片仍保留在此页面，可重试或下载。`:'保存失败；照片仍保留在此页面，可重试或下载。'}finally{saving.value=false}}
async function capture(){
 const source=video.value,g=geometry.value
 if(!source?.videoWidth||!g){message.value='相机尚未准备好，请稍后重试。';return}
 if(retryBlob.value||saving.value){message.value='请先保存或下载上一张照片。';return}
 saving.value=true
 // Freeze the sensor-to-preview transform at the instant of the shutter.
 const canvas=document.createElement('canvas')
 const pixelScale=source.videoWidth/g.element.width
 canvas.width=Math.max(1,Math.round(g.frame.width*pixelScale))
 canvas.height=Math.max(1,Math.round(g.frame.height*pixelScale))
 const ctx=canvas.getContext('2d')
 if(!ctx){saving.value=false;return}
 ctx.fillRect(0,0,canvas.width,canvas.height)
 if(facing.value==='user'){ctx.translate(canvas.width,0);ctx.scale(-1,1)}
 ctx.drawImage(source,g.element.left*pixelScale,g.element.top*pixelScale,g.element.width*pixelScale,g.element.height*pixelScale)
 const sourceSession=pendingSession
 photoSession=sessionId.value
 const generation=sessionGeneration
 try{
  const blob=await new Promise<Blob|null>(resolve=>canvas.toBlob(resolve,'image/jpeg',.9))
  if(!blob)throw new Error()
  if(!photoSession && sourceSession){
   await sourceSession.catch(()=>undefined)
   if(generation===sessionGeneration)photoSession=sessionId.value
  }
  await saveBlob(blob)
 }catch{message.value='未能生成照片，请重试。'}finally{saving.value=false}
}
function acceptGuide(result:CompositionGuide,analysis:FrameGeometry){
 if(result.supported===false||!result.targetFrame){
  state.value=machine.degrade()
  sceneAdjustment.value=result.cameraInstruction||'请调整站位，让拍法要求的人物和环境进入画面。'
  message.value=following.value?'调整后可重新识别。':sceneAdjustment.value
  return
 }
 guide.value=result
 guideExpiresAt=Date.now()+Math.min(60,Math.max(5,result.validForSeconds||30))*1000
 targetSource.value=analysisBoxToSource(result.targetFrame,analysis,facing.value==='user')
 originalTarget=targetSource.value
 state.value=machine.reset('ALIGNING')
 updateQuality()
}
async function submit(blob:Blob,frameId:string,analysis:FrameGeometry){
 if(!sessionId.value)await ensureSession()
 if(activeFrameId!==frameId)return
 const form=new FormData()
 form.append('file',new File([blob],frameId+'.jpg',{type:'image/jpeg'}))
 form.append('shotIndex',String(shotIndex.value))
 if(route.query.guestPlan){
  form.append('token',method.value!.guestPlanToken!)
  const guide=await productApi<CompositionGuide>('/assistant/guest/analysis',{method:'POST',body:form})
  if(activeFrameId===frameId)acceptGuide(guide,analysis)
  return
 }
 form.append('frameId',frameId)
 const task=await productApi<{id:number}>('/camera/sessions/'+sessionId.value+'/analysis',{method:'POST',headers:{'Idempotency-Key':crypto.randomUUID()},body:form})
 for(let i=0;i<25;i++){
  await new Promise(r=>setTimeout(r,800))
  if(activeFrameId!==frameId)return
  const now=await productApi<{status:string;resultText?:string;errorMessage?:string}>('/ai/tasks/'+task.id)
  if(activeFrameId!==frameId)return
  if(now.status==='SUCCEEDED'){acceptGuide(JSON.parse(now.resultText||'{}'),analysis);return}
  if(['FAILED','TIMEOUT','CANCELLED'].includes(now.status))throw new Error(now.errorMessage||'实时构图分析失败')
 }
 throw new Error('分析超时')
}
async function analyze(){const source=video.value;if(!assistEnabled.value||!source?.videoWidth||analyzing.value)return;autoGuided=true;resetGuide();const g=geometry.value;if(!g)return;analyzing.value=true;message.value='';state.value=machine.analyze();const frameId=crypto.randomUUID();activeFrameId=frameId;try{analysisSample=sampleCamera(source,motionCanvas);const sx=g.visible.x*source.videoWidth,sy=g.visible.y*source.videoHeight,sw=g.visible.width*source.videoWidth,sh=g.visible.height*source.videoHeight;const scale=Math.min(1,720/Math.max(sw,sh)),c=document.createElement('canvas');c.width=Math.round(sw*scale);c.height=Math.round(sh*scale);const ctx=c.getContext('2d');if(!ctx)throw new Error();if(facing.value==='user'){ctx.translate(c.width,0);ctx.scale(-1,1)}ctx.drawImage(source,sx,sy,sw,sh,0,0,c.width,c.height);const blob=await new Promise<Blob|null>(r=>c.toBlob(r,'image/jpeg',.78));if(!blob)throw new Error();await submit(blob,frameId,g)}catch(e){if(frameId!==activeFrameId)return;state.value=machine.degrade();message.value=(e instanceof Error?e.message:'构图分析失败')+'，可重新识别或手动拍照。'}finally{if(frameId===activeFrameId)analyzing.value=false}}
async function downloadRetry(){if(!retryBlob.value)return;try{const result=await saveBlobToDevice(retryBlob.value,`guangji-retry-${Date.now()}.jpg`);retryBlob.value=null;message.value=result==='shared'?'已打开系统分享面板，请选择保存位置。':'已下载照片'}catch{message.value='下载失败，请稍后重试；照片仍保留在此页面。'}}
onMounted(()=>{void loadPublicInstructions();resizeObserver=new ResizeObserver(()=>{layoutTick.value++});if(viewArea.value)resizeObserver.observe(viewArea.value);void start()});onBeforeUnmount(()=>{sessionGeneration++;stopTracks();resizeObserver?.disconnect();URL.revokeObjectURL(recentPreview.value)})
</script>
<template><main class="camera-route"><section v-if="!open" class="camera-launch shell"><p class="eyebrow">AI CAMERA · FREE SHOOT</p><h1>{{loading?'正在打开相机…':'暂时无法打开相机'}}</h1><p>{{message||'首次使用时，请允许相机权限。'}}</p><button v-if="!loading" class="primary-button" @click="start">重新打开相机</button></section><section v-else :class="{'with-method':following && methodHint}" class="free-camera" aria-label="AI 拍照"><header class="camera-header"><div class="camera-nav" :style="{width:frameStyle.width}">
  <button @click="close"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="m14 5-7 7 7 7"/></svg>返回</button><span :title="method?.title">{{cameraTitle}}</span><button @click="switchCamera"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 10a8 8 0 0 1 13-5l3 3m0-5v5h-5M20 14a8 8 0 0 1-13 5l-3-3m0 5v-5h5"/></svg>切换镜头</button>
</div></header><div ref="preview" class="free-preview"><div ref="viewArea" class="free-viewarea"><div class="free-frame" :style="frameStyle"><video ref="video" autoplay muted playsinline :style="videoStyle" :class="{mirror:facing==='user'}"></video><div v-if="showGrid" class="free-grid"></div><div v-if="showFrameGuide" class="free-frame-guide" aria-hidden="true"><i></i><i></i><i></i><i></i></div><span v-if="!following && analyzing" class="free-analysis-status" role="status">正在分析…</span><CameraGuideOverlay v-if="assistEnabled" :hide-analysis-bubble="!following" :scene-adjustment="sceneAdjustment" :setup-instruction="setupInstruction" :subject-instruction="subjectInstruction" :state="framing?'FRAMING':state" :target-frame="targetFrame" :guide-point="guidePoint" :instruction="instruction" :keep-frame="following && cropProgress===0" :ready-instruction="guide?.readyInstruction||actionHint||'构图已对准，可以拍摄'" :progress="alignment" :points="points" :box-style="boxStyle" :point-style="pointStyle"/><button class="free-flash" :class="{on:flash==='on'}" :disabled="!flashSupported" aria-label="闪光灯" @click="toggleFlash">⚡</button><div class="free-zoombar"><button v-for="(slot, index) in zoomSlots" :key="slot" :disabled="fixedZoom!==null" :class="{on:zoomSlotActive(index)}" @click="selectZoom(index)">{{zoomSlotLabel(index)}}</button></div><button v-if="following" class="free-wand" :disabled="analyzing" aria-label="AI 帮我构图" @click="analyze">{{analyzing?'…':'✦'}}</button></div></div><p v-if="message && !(following && methodHint && state==='DEGRADED')" class="free-error">{{message}}</p></div>
<aside v-if="following && methodHint" class="follow-instructions">
 <header><button @click="showMethodHint=!showMethodHint" :aria-expanded="showMethodHint">{{showMethodHint?'收起拍法':['PERSONAL_METHOD','AI_PLAN','METHOD_DRAFT'].includes(reference.referenceType)?'查看拍法与参考图':'查看完整拍法'}}</button></header>
 <div v-if="showMethodHint" class="free-guide">
  <p><strong>{{method?.title}}</strong></p>
  <p><b>拍摄者</b>{{methodHint}}</p>
  <p v-if="actionHint"><b>出镜者</b>{{actionHint}}</p>
  <MethodReferenceImage v-if="['PERSONAL_METHOD','AI_PLAN','METHOD_DRAFT'].includes(reference.referenceType) && reference.referenceId && reference.referenceVersion"
   :source="reference.referenceType==='AI_PLAN'?'assistant':reference.referenceType==='METHOD_DRAFT'?'draft':'method'"
   :draft-text="draftText" :plan="reference.referenceType==='AI_PLAN'?reference.referenceVersion:reference.plan || 1"
   :key="`${reference.referenceId}:${reference.referenceVersion}`" :method-id="reference.referenceId"
   :version="reference.referenceType==='AI_PLAN'?1:reference.referenceVersion" view-only />
 </div>
 <p v-if="state==='DEGRADED'" role="status">{{message}} <button @click="analyze">重新识别</button></p>
</aside>
<footer class="capture-panel">
  <div class="capture-controls">
    <div v-if="shotTaken && method?.shots?.length" class="capture-settings"><button @click="changeShot(shotIndex)">重拍</button><button v-if="shotIndex+1<method.shots.length" @click="changeShot(shotIndex+1)">下一镜</button></div>
    <div class="capture-settings" role="group" aria-label="取景设置">
      <button @click="cycleRatio" :aria-label="'切换取景比例，当前 '+ratioLabel"><span aria-hidden="true">▯</span>{{ratioLabel}}</button>
      <button :aria-pressed="showGrid" @click="showGrid=!showGrid"><span aria-hidden="true">⊞</span>参考线</button>
      <button :aria-pressed="showFrameGuide" @click="showFrameGuide=!showFrameGuide"><span aria-hidden="true">⌗</span>构图框</button>
      <button v-if="!following" :aria-pressed="freeAssist" @click="toggleFreeAssist"><span aria-hidden="true">✧</span>AI 辅助</button>
    </div>
    <div class="capture-actions">
      <button class="capture-side" @click="compositionMode?zoomIn():close()" :disabled="compositionMode && (displayZoom>=3 || following)">
        <svg viewBox="0 0 24 24" aria-hidden="true"><g v-if="compositionMode"><circle cx="10" cy="10" r="6"/><path d="m15 15 5 5M7 10h6m-3-3v6"/></g><path v-else d="m13 6-6 6 6 6M7 12h13"/></svg>
        {{compositionMode?'继续拉近':'退出'}}
      </button>
      <div class="capture-center">
        <button class="free-shutter" :disabled="saving" aria-label="拍照" @click="capture"><i></i></button>
        <small role="status" :class="{'capture-saved':saved&&!saving}">{{saving?'正在保存…':saved?'✓ 已保存到作品':framing?'正在构图…':ready?'构图就绪':'拍照'}}</small>
      </div>
      <button v-if="following" class="capture-side" @click="leaveMethod">退出跟拍</button>
      <button v-else-if="compositionMode" class="capture-side" @click="exitComposition">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 4H5v4m10-4h4v4M5 16v4h4m10-4v4h-4m-6-11 6 6m0-6-6 6"/></svg>退出构图
      </button>
      <RouterLink v-else class="capture-side" to="/works">
        <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3"/><path d="m4 16 5-5 4 4 3-3 4 4"/><circle cx="15" cy="9" r="1"/></svg>作品
      </RouterLink>
    </div>
  </div>
</footer><aside v-if="retryBlob" class="camera-retry"><button :disabled="saving" @click="saveBlob(retryBlob)">重试保存</button><button @click="downloadRetry">下载照片</button></aside></section></main></template>

<style scoped>
.free-camera > .camera-header { justify-content: center; padding: 0; background: #050807; }
.camera-nav { display: grid; grid-template-columns: max-content minmax(0,1fr) max-content; align-items: center; width: 360px; min-width: min(280px, 100%); max-width: 100%; padding: 0 6px; box-sizing: border-box; }
.camera-nav button { white-space:nowrap; display: inline-flex; gap: 5px; align-items: center; justify-self: start; min-height: 44px; padding: 0 6px; color: #d3dcd7; font-size: 12px; }
.camera-nav button:last-child { justify-self: end; }
.camera-nav svg { width: 16px; height: 16px; fill: none; stroke: currentColor; stroke-width: 1.6; stroke-linecap: round; stroke-linejoin: round; }
.camera-nav span { min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; text-align:center; color: #eff3f0; font-size: 13px; }
.capture-center small { white-space: nowrap; }
.capture-center .capture-saved { color: #b8e4c4; }

.free-camera { grid-template-rows: 54px minmax(0, 1fr) auto; }
.free-camera > .capture-panel {
  display: flex;
  justify-content: center;
  padding: 6px 12px max(8px, env(safe-area-inset-bottom));
  background: #111715;
  border-top: 1px solid #ffffff17;
}
.capture-panel > .capture-controls { width: min(100%, 360px); gap: 4px; }
.capture-settings { display: flex; gap: 2px; padding: 2px; background: #202825; border-radius: 24px; }
.capture-settings button { display: flex; align-items: center; gap: 5px; min-height: 32px; padding: 0 12px; border-radius: 20px; font-size: 12px; color: #c3cdc8; }
.capture-settings button[aria-pressed="true"] { color: #dcf6e3; background: #36473e; }
.free-analysis-status { position: absolute; top: 12px; right: 12px; z-index: 3; padding: 5px 10px; border-radius: 16px; background: #101715cc; color: white; font-size: 12px; pointer-events: none; }
@media (max-width: 380px) {
  .capture-settings button { padding-inline: 7px; white-space: nowrap; }
}
.capture-settings span { font: 16px/1 sans-serif; }
.capture-actions { width: 100%; display: grid; grid-template-columns: 1fr 76px 1fr; align-items: center; justify-items: center; }
.capture-actions .capture-side { display: grid; justify-items: center; gap: 4px; padding: 6px; min-width: 62px; color: #c4cec8; font-size: 12px; text-decoration: none; border-radius: 10px; }
.capture-side svg { width: 21px; height: 21px; fill: none; stroke: currentColor; stroke-width: 1.6; stroke-linecap: round; stroke-linejoin: round; }
.capture-side:disabled { opacity: .45; }
.capture-center { display: grid; justify-items: center; gap: 3px; }
.capture-center small { font-size: 11px; line-height: 15px; }
.capture-panel :is(button,a):focus-visible { outline: 2px solid #a8e8bc; outline-offset: 2px; }
@media (max-height: 500px) and (min-width: 600px) {
  .capture-panel > .capture-controls { display: flex; width: min(100%, 640px); gap: 24px; }
}
.free-camera.with-method { grid-template-rows:54px minmax(0,1fr) auto auto; }
.follow-instructions { width:min(100%,560px); box-sizing:border-box; justify-self:center; padding:6px 14px; background:#18211e; font-size:13px; line-height:1.45; max-height:26dvh; overflow:auto; }
.follow-instructions header {display:flex;align-items:center;justify-content:flex-end;gap:8px}
.follow-instructions button {white-space:nowrap;color:#c4e5d4;text-decoration:underline}
.follow-instructions .free-guide {position:static;inset:auto;display:block;margin:0;padding:0;transform:none;width:auto;max-width:none;background:transparent;color:inherit;text-align:left;}
.follow-instructions p {margin:4px 0}
.follow-instructions b {color:#b8d5c5;margin-right:.6em}
</style>
