<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ApiError, productApi } from '../product-api'
type Item = { id: number; title: string; body: string; eventKey: string; targetPath: string; createdAt: string; readAt: string | null }
type Page = { items: Item[]; total: number; unread: number }
const items = ref<Item[]>([]), page = ref(1), total = ref(0), unread = ref(0), loading = ref(true), message = ref(''), filter = ref<'ALL' | 'UNREAD' | 'ACTION' | 'COLLAB' | 'AI' | 'SYSTEM'>('ALL')
// Keep the notification hub within one comfortable screenful. Older messages
// remain available through pagination instead of making the feed endlessly tall.
const pageSize = 5, pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
function categoryOf(key: string): 'COLLAB' | 'AI' | 'SYSTEM' | 'OTHER' {
  if (/^SHARE_|^LIVE_/.test(key)) return 'COLLAB'
  if (/^AI_|^CREDIT|QUOTA|EDU?/.test(key)) return 'AI'
  if (/^SYSTEM|BACKUP|SECURITY|ACCOUNT/.test(key)) return 'SYSTEM'
  return 'OTHER'
}
const filtered = computed(() => items.value.filter(it => {
  if (filter.value === 'UNREAD') return !it.readAt
  if (filter.value === 'ACTION') return Boolean(it.targetPath)
  if (filter.value === 'COLLAB') return categoryOf(it.eventKey) === 'COLLAB'
  if (filter.value === 'AI') return categoryOf(it.eventKey) === 'AI'
  if (filter.value === 'SYSTEM') return categoryOf(it.eventKey) === 'SYSTEM'
  return true
}))
const groups = computed(() => {
  const today = new Date(); today.setHours(0, 0, 0, 0)
  const weekStart = new Date(today.getTime() - 6 * 86400000)
  const result: { label: string; items: Item[] }[] = []
  for (const it of filtered.value) {
    const d = new Date(it.createdAt).getTime()
    const label = d >= today.getTime() ? '今天 · 现场协作与光线预警' : d >= weekStart.getTime() ? '本周 · 计划产出与安全备份' : '更早'
    const group = result.find(g => g.label === label)
    if (group) group.items.push(it); else result.push({ label, items: [it] })
  }
  return result
})
async function load(silent = false) {
  if (!silent) loading.value = true
  message.value = ''
  try {
    const result = await productApi<Page>(`/notifications?page=${page.value}&pageSize=${pageSize}`)
    items.value = result.items; total.value = result.total; unread.value = result.unread
  } catch (error) { message.value = error instanceof ApiError && error.status === 401 ? '请先登录后查看通知。' : error instanceof Error ? error.message : '通知加载失败' } finally { if (!silent) loading.value = false }
}
async function read(item: Item) {
  if (item.readAt) return
  try { await productApi(`/notifications/${item.id}/read`, { method: 'POST' }); item.readAt = new Date().toISOString(); unread.value = Math.max(0, unread.value - 1); window.dispatchEvent(new Event('guangji:notifications-changed')) } catch (error) { message.value = error instanceof Error ? error.message : '标记已读失败' }
}
async function readAll() {
  try { await productApi('/notifications/read-all', { method: 'POST' }); await load(); window.dispatchEvent(new Event('guangji:notifications-changed')) } catch (error) { message.value = error instanceof Error ? error.message : '操作失败' }
}
function go(delta: number) { const next = page.value + delta; if (next < 1 || next > pages.value) return; page.value = next; void load() }
function setFilter(next: typeof filter.value) { filter.value = next; page.value = 1; void load() }
let timer: number | undefined
onMounted(() => { void load(); timer = window.setInterval(() => void load(true), 30000) })
onUnmounted(() => { if (timer !== undefined) window.clearInterval(timer) })
</script>
<template>
  <main class="notice-hub shell page">
    <header class="nh-head"><div><p class="eyebrow">NOTIFICATION HUB · 现场回映与光景日历</p><h1>消息与<em>协作通知</em></h1></div><p class="nh-status">共 {{ total }} 条流转记录<i>{{ unread ? `${unread} 条未读` : '全部已读' }}</i></p></header>
    <p v-if="message" class="form-message">{{ message }} <RouterLink v-if="message.startsWith('请先登录')" to="/login">去登录</RouterLink></p>
    <div class="nh-layout">
      <aside class="nh-side">
        <div class="nh-control"><p class="eyebrow">现场调度看板</p><div class="nh-count"><b>{{ unread }}</b><span>条未读通知</span></div><button class="primary-button" :disabled="!unread" @click="readAll">全部设为已读</button><button v-if="filter !== 'ALL'" class="text-button" @click="setFilter('ALL')">回到全部</button></div>
        <div class="nh-cats"><p class="eyebrow">流转分类</p><button :class="{ on: filter === 'ALL' }" @click="setFilter('ALL')">全部流转通知 <span>{{ total }}</span></button><button :class="{ on: filter === 'COLLAB' }" @click="setFilter('COLLAB')">同行协作与分享 <span>{{ items.filter(i => categoryOf(i.eventKey) === 'COLLAB').length }}</span></button><button :class="{ on: filter === 'AI' }" @click="setFilter('AI')">AI 策划与额度 <span>{{ items.filter(i => categoryOf(i.eventKey) === 'AI').length }}</span></button><button :class="{ on: filter === 'SYSTEM' }" @click="setFilter('SYSTEM')">系统与账号安全 <span>{{ items.filter(i => categoryOf(i.eventKey) === 'SYSTEM').length }}</span></button><button :class="{ on: filter === 'ACTION' }" @click="setFilter('ACTION')">需我响应 <span>{{ items.filter(i => i.targetPath).length }}</span></button><button :class="{ on: filter === 'UNREAD' }" @click="setFilter('UNREAD')">仅看未读 <span>{{ unread }}</span></button></div>
        <div class="nh-tip">通知保留最近记录，每 30 秒自动刷新；点击条目即可进入对应页面。</div>
      </aside>
      <section class="nh-feed">
        <div class="nh-toolbar"><div><button :class="{ on: filter !== 'UNREAD' }" @click="setFilter('ALL')">全部展示</button><button :class="{ on: filter === 'UNREAD' }" @click="setFilter('UNREAD')">未读优先</button></div><span>{{ loading ? '正在同步流转记录…' : `本页 ${filtered.length} 条 · 每页 ${pageSize} 条` }}</span></div>
        <div v-if="loading && !items.length" class="empty-state">正在加载通知…</div>
        <template v-else>
          <section v-for="g in groups" :key="g.label" class="nh-group"><p class="nh-day"><span>{{ g.label }}</span></p><article v-for="item in g.items" :key="item.id" class="nh-card" :class="{ unread: !item.readAt }"><i class="nh-dot" /><div class="nh-body"><p class="nh-time">{{ String(item.createdAt).replace('T', ' ').slice(0, 16) }}</p><h2>{{ item.title }}</h2><p class="nh-text">{{ item.body }}</p><div class="nh-actions"><RouterLink v-if="item.targetPath && item.targetPath.startsWith('/')" class="text-button" :to="item.targetPath">前往处理 →</RouterLink><button v-if="!item.readAt" class="text-button" @click="read(item)">标记已读</button></div></div></article></section>
          <p v-if="!filtered.length" class="empty-state">这个分类里还没有通知。</p>
          <nav v-if="pages > 1" class="pager" aria-label="通知分页"><button class="text-button" :disabled="page === 1" @click="go(-1)">上一页</button><span class="card-meta">第 {{ page }} / {{ pages }} 页</span><button class="text-button" :disabled="page >= pages" @click="go(1)">下一页</button></nav>
          <p class="nh-foot">已显示本页 {{ items.length }} 条 · 日志与通知均走私有协议保护</p>
        </template>
      </section>
    </div>
  </main>
</template>
