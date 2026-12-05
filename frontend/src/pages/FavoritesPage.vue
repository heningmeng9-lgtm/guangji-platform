<script setup lang="ts">
import { computed,onMounted,ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError,productApi } from '../product-api'
type Style={id:number;title:string;sceneType:string;peopleCount:string;coverUrl?:string;subjectHint:string}
const router=useRouter(),styles=ref<Style[]>([]),loading=ref(true),message=ref(''),keyword=ref('')
const visible=computed(()=>{const q=keyword.value.trim().toLowerCase();return styles.value.filter(x=>!q||`${x.title} ${x.subjectHint}`.toLowerCase().includes(q))})
async function load(){loading.value=true;try{styles.value=await productApi<Style[]>('/me/style-favorites')}catch(e){message.value=e instanceof ApiError&&e.status===401?'请先登录后查看我的收藏。':'收藏加载失败，请稍后重试。'}finally{loading.value=false}}
async function remove(style:Style){try{await productApi(`/styles/${style.id}/favorite`,{method:'DELETE'});styles.value=styles.value.filter(x=>x.id!==style.id)}catch(e){message.value=e instanceof Error?e.message:'取消收藏失败'}}
function shoot(style:Style){void router.push({path:'/camera',query:{referenceType:'STYLE',referenceId:String(style.id)}})}
onMounted(load)
</script>
<template><main class="shell page"><header class="inspiration-head"><div><p class="eyebrow">MY FAVORITES</p><h1>我的收藏</h1><p>收藏公开拍法，随时查看或直接带入相机。</p></div><RouterLink class="secondary-button" to="/styles">找拍法</RouterLink></header><p v-if="message" class="form-message">{{message}}</p><label class="side-search">⌕ <input v-model="keyword" placeholder="搜索收藏拍法" /></label><p v-if="loading" class="empty-state">正在读取收藏…</p><section v-else-if="visible.length" class="featured-grid"><article v-for="style in visible" :key="style.id" class="feature-card"><RouterLink :to="`/styles/${style.id}`" class="feature-image" :style="style.coverUrl?{backgroundImage:`url(${style.coverUrl})`}:undefined"></RouterLink><div class="feature-card-body"><p class="feature-meta">{{style.sceneType}} · {{style.peopleCount}}</p><h3>{{style.title}}</h3><p>{{style.subjectHint}}</p><footer class="capture-actions"><RouterLink class="text-button" :to="`/styles/${style.id}`">查看</RouterLink><button class="secondary-button" @click="shoot(style)">按这个拍</button><button class="text-button" @click="remove(style)">取消收藏</button></footer></div></article></section><section v-else class="empty-state"><h2>还没有收藏</h2><p>在找拍法中收藏喜欢的公开拍法。</p><RouterLink class="primary-button" to="/styles">去找拍法</RouterLink></section></main></template>
