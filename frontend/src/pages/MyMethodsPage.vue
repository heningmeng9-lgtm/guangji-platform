<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { productApi } from '../product-api'
import { confirm } from '../dialog'
import { useRouter } from 'vue-router'
type Method={id:number;title:string;goal:string;currentVersion:number;sourceCount:number;updatedAt:string}
const router=useRouter(),items=ref<Method[]>([]),loading=ref(true),message=ref(''),q=ref(''),page=ref(1),total=ref(0)
const pageSize=12
async function load(){loading.value=true;try{const data=await productApi<{items:Method[];total:number}>(`/my-methods?q=${encodeURIComponent(q.value)}&page=${page.value}&pageSize=${pageSize}`);items.value=data.items;total.value=data.total}catch(e){message.value=e instanceof Error?e.message:'加载失败'}finally{loading.value=false}}
async function remove(item:Method){if(!await confirm(`删除「${item.title}」？历史版本会按数据保留规则保存。`,{confirmText:'删除',destructive:true}))return;try{await productApi(`/my-methods/${item.id}`,{method:'DELETE'});await load()}catch(e){message.value=e instanceof Error?e.message:'删除失败'}}
onMounted(load)
</script>
<template><main class="shell page"><section class="inspiration-head"><div><p class="eyebrow">MY PHOTO METHODS</p><h1>我的拍法</h1><p>把灵感整理成可复用的私人拍摄方法。</p></div><RouterLink class="primary-button" to="/inspirations/visual">记录灵感</RouterLink></section><div class="inspiration-toolbar"><label class="idea-search">⌕ <input v-model="q" @keyup.enter="page=1;load()" placeholder="搜索我的拍法"/></label><button class="secondary-button" @click="page=1;load()">搜索</button></div><p v-if="message" class="form-message">{{message}}</p><div v-if="loading" class="empty-state">正在加载我的拍法…</div><div v-else-if="!items.length" class="empty-state">还没有保存的拍法。先在灵感本选中内容，让 AI 帮你整理。</div><div v-else class="unified-idea-grid"><article v-for="item in items" :key="item.id" class="unified-idea-card"><div class="unified-idea-copy"><p class="eyebrow">VERSION {{item.currentVersion}} · {{item.sourceCount}} 条灵感</p><h3>{{item.title}}</h3><p>{{item.goal}}</p><small>更新于 {{new Date(item.updatedAt).toLocaleDateString()}}</small><footer><button @click="router.push('/my-methods/'+item.id)">查看 / 编辑</button><button class="danger" @click="remove(item)">删除</button></footer></div></article></div><footer v-if="total>pageSize" class="capture-actions"><button class="secondary-button" :disabled="page===1" @click="page--;load()">上一页</button><span>{{page}} / {{Math.ceil(total/pageSize)}}</span><button class="secondary-button" :disabled="page>=Math.ceil(total/pageSize)" @click="page++;load()">下一页</button></footer></main></template>
