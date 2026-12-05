<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { productApi, productBlob } from '../product-api'
import { confirm } from '../dialog'
import { saveBlobToDevice } from '../native-save'
type Work={id:number;width:number;height:number;bytes:number;sourceType?:string;caption?:string;createdAt:string;previewFileId:number}
const items=ref<Work[]>([]),urls=ref<Record<number,string>>({}),loading=ref(true),message=ref(''),page=ref(1),total=ref(0),selected=ref<Work|null>(null)
async function load(){loading.value=true;message.value='';try{const result=await productApi<{items:Work[];total:number}>(`/works?page=${page.value}&pageSize=24`);items.value=result.items;total.value=result.total;for(const url of Object.values(urls.value))URL.revokeObjectURL(url);urls.value={};await Promise.all(items.value.map(async item=>{try{urls.value[item.id]=URL.createObjectURL(await productBlob(`/works/${item.id}/image?thumbnail=true`))}catch{}}))}catch(e){message.value=e instanceof Error?e.message:'作品暂时无法加载。'}finally{loading.value=false}}
async function remove(work:Work){if(!await confirm('删除后将不再在作品列表显示。确定删除吗？',{destructive:true,confirmText:'删除'}))return;try{await productApi(`/works/${work.id}`,{method:'DELETE'});selected.value=null;await load()}catch(e){message.value=e instanceof Error?e.message:'删除失败。'}}
async function download(work:Work){try{const outcome=await saveBlobToDevice(await productBlob(`/works/${work.id}/image`),`guangji-work-${work.id}.jpg`);if(outcome==='shared')message.value='已打开系统分享面板，请选择保存位置。'}catch{message.value='下载失败，请稍后重试。'}}
async function collect(work:Work){try{await productApi(`/works/${work.id}/inspiration`,{method:'POST'});message.value='已收为灵感，可在灵感本继续整理。'}catch(e){message.value=e instanceof Error?e.message:'收为灵感失败。'}}
const originalUrl=ref(''), originalLoading=ref(false), originalError=ref('')
let previewEpoch=0
watch(selected, async work=>{
 const epoch=++previewEpoch
 if(originalUrl.value)URL.revokeObjectURL(originalUrl.value)
 originalUrl.value='';originalError.value='';originalLoading.value=!!work
 if(!work)return
 try{const blob=await productBlob(`/works/${work.id}/image`);if(epoch===previewEpoch)originalUrl.value=URL.createObjectURL(blob)}
 catch{if(epoch===previewEpoch)originalError.value='原图加载失败，请重新打开或下载。'}
 finally{if(epoch===previewEpoch)originalLoading.value=false}
})
async function changePage(next:number){page.value=Math.max(1,Math.min(next,Math.ceil(total.value/24)));await load()}
onMounted(load);onBeforeUnmount(()=>{previewEpoch++;if(originalUrl.value)URL.revokeObjectURL(originalUrl.value);Object.values(urls.value).forEach(URL.revokeObjectURL)})
</script>
<template><main class="works-page shell page"><header class="works-head"><div><p class="eyebrow">MY WORKS · PRIVATE</p><h1>我的<em>作品</em></h1><p>照片独立保存，随时可以继续自由拍摄。</p></div><RouterLink class="primary-button" to="/camera">✦ 开始拍摄</RouterLink></header><p v-if="message" class="form-message">{{message}}</p><p v-else-if="loading" class="card-meta">正在读取作品…</p><section v-else-if="items.length" class="works-grid"><button v-for="work in items" :key="work.id" class="work-card" @click="selected=work"><img v-if="urls[work.id]" :src="urls[work.id]" alt="作品缩略图"><span v-else>缩略图不可用</span><small>{{new Date(work.createdAt).toLocaleDateString()}}</small></button></section><section v-else class="works-empty"><h2>还没有作品</h2><p>现在就可以自由拍一张。</p><RouterLink class="primary-button" to="/camera">打开相机</RouterLink></section><nav v-if="total>24" class="plan-pagination" aria-label="作品分页"><button :disabled="loading||page<=1" @click="changePage(page-1)">上一页</button><span>{{page}} / {{Math.ceil(total/24)}} · 共 {{total}} 张</span><button :disabled="loading||page*24>=total" @click="changePage(page+1)">下一页</button></nav><Teleport to="body"><div v-if="selected" class="works-modal" @click.self="selected=null"><article><button class="works-close" @click="selected=null">×</button><p v-if="originalLoading" role="status">正在加载原图…</p><p v-if="originalError" role="alert">{{originalError}}</p><img v-if="originalUrl" :src="originalUrl" alt="作品原图"><p>{{selected.width}} × {{selected.height}} · {{Math.ceil(selected.bytes/1024)}} KB</p><footer><button @click="collect(selected)">收为灵感</button><button @click="download(selected)">下载原图</button><button class="danger" @click="remove(selected)">删除</button></footer></article></div></Teleport></main></template>
