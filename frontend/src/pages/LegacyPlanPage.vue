<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute,useRouter } from 'vue-router'
import { productApi } from '../product-api'
type Step={id:number;title:string;subjectHint:string;photographerHint:string;notes?:string}
type Plan={title:string;steps:Step[]}
const route=useRoute(),router=useRouter(),plan=ref<Plan|null>(null),message=ref(''),copying=ref(false)
async function copy(){copying.value=true;try{const result=await productApi<{id:number}>(`/my-methods/import-legacy/${route.params.id}`,{method:'POST'});await router.push('/my-methods/'+result.id)}catch(e){message.value=e instanceof Error?e.message:'复制失败'}finally{copying.value=false}}
onMounted(async()=>{try{plan.value=await productApi<Plan>(`/plans/${route.params.id}`)}catch(e){message.value=e instanceof Error?e.message:'历史计划不存在或无权访问'}})
</script>
<template><main class="shell page"><section class="inspiration-head"><div><p class="eyebrow">LEGACY · READ ONLY</p><h1>历史计划</h1><p>这是迁移前保存的记录，仅供查看；新的拍摄想法请使用灵感本和我的拍法。</p></div><RouterLink class="primary-button" to="/my-methods">查看我的拍法</RouterLink></section><p v-if="message" class="form-message">{{message}}</p><div v-else-if="!plan" class="empty-state">正在加载历史计划…</div><section v-else class="quick-capture"><h2>{{plan.title}}</h2><article v-for="step in plan.steps" :key="step.id"><h3>{{step.title}}</h3><p><b>出镜提示：</b>{{step.subjectHint}}</p><p><b>拍摄提示：</b>{{step.photographerHint}}</p><p v-if="step.notes"><b>备注：</b>{{step.notes}}</p></article><footer class="capture-actions"><button class="secondary-button" :disabled="copying" @click="copy">{{copying?'复制中…':'复制为我的拍法草稿'}}</button></footer></section></main></template>
