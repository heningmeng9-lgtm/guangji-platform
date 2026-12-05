<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute,useRouter } from 'vue-router'
import { productApi } from '../product-api'
import { useSessionStore } from '../stores/session'
type Style={id:number;title:string;sceneType:string;peopleCount:string;device:string;coverUrl?:string;subjectHint:string;photographerHint:string;notes?:string}
const route=useRoute(),router=useRouter(),session=useSessionStore(),style=ref<Style|null>(null),message=ref(''),saving=ref(false)
async function login(){await router.push({path:'/login',query:{redirect:route.fullPath}})}
async function save(){if(!session.isAuthenticated)return login();saving.value=true;try{await productApi(`/styles/${route.params.id}/inspiration`,{method:'POST'});message.value='已保存到灵感本，可与自己的灵感一起让 AI 整理。'}catch(e){message.value=e instanceof Error?e.message:'保存失败'}finally{saving.value=false}}
function shoot(){if(!session.isAuthenticated){void login();return}void router.push({path:'/camera',query:{referenceType:'STYLE',referenceId:String(route.params.id)}})}
onMounted(async()=>{try{style.value=await productApi<Style>(`/styles/${route.params.id}`)}catch{message.value='拍法不存在或暂时无法加载。'}})
</script>
<template><main class="style-exhibit shell page"><p v-if="message&&!style" class="form-message">{{message}}</p><div v-else-if="!style" class="empty-state">正在加载拍法…</div><section v-else class="quick-capture"><p class="eyebrow">PUBLIC PHOTO METHOD</p><h1>{{style.title}}</h1><img v-if="style.coverUrl" :src="style.coverUrl" :alt="style.title" style="max-width:100%;border-radius:12px"/><p>{{style.sceneType}} · {{style.peopleCount}} · {{style.device}}</p><article><h2>出镜者怎么做</h2><p>{{style.subjectHint}}</p></article><article><h2>拍摄者怎么拍</h2><p>{{style.photographerHint}}</p></article><article v-if="style.notes"><h2>注意事项</h2><p>{{style.notes}}</p></article><p v-if="message" class="form-message">{{message}}</p><footer class="capture-actions"><button class="secondary-button" :disabled="saving" @click="save">{{saving?'保存中…':'收藏到灵感本'}}</button><RouterLink class="secondary-button" :to="{path:'/assistant',query:{styleId:String(style.id)}}">让 AI 解释这个拍法</RouterLink><button class="primary-button" @click="shoot">按这个拍</button></footer></section></main></template>
