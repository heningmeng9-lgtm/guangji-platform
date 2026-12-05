<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { apiUrl, productApi } from '../product-api'
type Release = { versionName: string; versionCode: number; sizeBytes: number; sha256: string; changelog?: string; publishedAt?: string }
const release = ref<Release | null>(null); const message = ref(''); const loading = ref(true)
function sizeLabel(bytes: number) { return bytes >= 1024 * 1024 ? `${(bytes / 1024 / 1024).toFixed(1)} MB` : `${Math.ceil(bytes / 1024)} KB` }
async function load() { try { release.value = await productApi<Release>('/app/releases/latest') } catch (error) { message.value = error instanceof Error ? error.message : '版本信息暂时无法读取' } finally { loading.value = false } }
async function copyDigest() { if (!release.value) return; try { await navigator.clipboard.writeText(release.value.sha256); message.value = 'SHA-256 已复制，请与安装包校验值核对。' } catch { message.value = '当前浏览器无法自动复制，请手动选择校验值。' } }
onMounted(load)
</script>
<template>
  <main class="shell page download-page">
    <header class="download-head"><p class="eyebrow">ANDROID APP</p><h1>把光迹带到<em>拍摄现场。</em></h1><p>安装包仅由管理员在后台发布；未发布的构建不会出现在这里，也不会提供下载地址。</p></header>
    <p v-if="message" class="form-message">{{ message }}</p>
    <section v-if="loading" class="download-card"><p>正在读取版本信息…</p></section>
    <section v-else-if="release" class="download-card">
      <div><p class="eyebrow">LATEST RELEASE</p><h2>光迹 Android {{ release.versionName }}</h2><p>版本号 {{ release.versionCode }} · {{ sizeLabel(release.sizeBytes) }}<template v-if="release.publishedAt"> · 发布于 {{ release.publishedAt }}</template></p></div>
      <p v-if="release.changelog" class="download-note">{{ release.changelog }}</p>
      <div class="download-digest"><span>SHA-256</span><code>{{ release.sha256 }}</code><button type="button" class="ghost-button" @click="copyDigest">复制校验值</button></div>
      <a class="primary-button download-button" :href="apiUrl('/app/releases/latest/download')">下载 APK <i>↓</i></a>
      <small>下载后请先核对 SHA-256 再安装。Android 可能要求允许来自浏览器的安装；本项目未提供应用商店分发。</small>
    </section>
    <section v-else class="download-card download-empty"><h2>暂未发布 Android 版本</h2><p>当前没有已发布且带校验信息的 APK。请等待管理员上传并在后台发布后再访问此页。</p></section>
  </main>
</template>
<style scoped>
.download-page { max-width: 880px; padding-top: 4rem; padding-bottom: 6rem; }
.download-head h1 { margin: .4rem 0 1rem; font-size: clamp(2.2rem, 4vw, 3.4rem); font-weight: 400; }
.download-head h1 em { font-style: normal; color: #4d6b5c; }
.download-head > p:last-child { max-width: 620px; color: #6b6b63; line-height: 1.9; }
.download-card { margin-top: 2.5rem; padding: 2rem; border: 1px solid #e6e2d8; border-radius: 20px; background: #fbfaf6; }
.download-card h2 { margin: .3rem 0 .8rem; font-weight: 500; }
.download-note { padding: 1rem 1.2rem; border-left: 2px solid #b9c4b8; background: #f4f3ec; color: #55564f; white-space: pre-wrap; line-height: 1.8; }
.download-digest { display: grid; gap: .5rem; margin: 1.5rem 0; padding: 1rem; border: 1px dashed #d9d4c7; border-radius: 12px; }
.download-digest span { color: #8a8a80; font-size: .8rem; letter-spacing: .1em; }
.download-digest code { word-break: break-all; font-size: .85rem; line-height: 1.7; }
.download-digest .ghost-button { justify-self: start; }
.download-button { display: inline-flex; gap: .6rem; align-items: center; }
.download-card small { display: block; margin-top: 1.2rem; color: #8a8a80; line-height: 1.7; }
.download-empty { color: #6b6b63; }
</style>
