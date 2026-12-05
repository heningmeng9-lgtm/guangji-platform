<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { productApi } from './product-api'
import { useSessionStore } from './stores/session'
import AppDialog from './components/AppDialog.vue'
import { confirm } from './dialog'
const route = useRoute(); const router = useRouter(); const open = ref(false); const session = useSessionStore(); const unread = ref(0); let timer: number | undefined
const isAdmin = computed(() => route.path.startsWith('/admin'))
const pageBackTarget = computed(() => typeof route.meta.backTo === 'string' ? route.meta.backTo : '')
function goBack() {
  if (window.history.state?.back) { router.back(); return }
  void router.push(pageBackTarget.value || '/')
}
// Keep the camera entry where people make shooting decisions.  It deliberately
// does not appear while the full-screen camera, dialogs, or unrelated account
// pages are open.
const showCameraFab = computed(() => !isAdmin.value && (
  route.path !== '/camera' && route.path !== '/login'
))
const offline = ref(!navigator.onLine)
function updateConnectivity() { offline.value = !navigator.onLine }
async function refreshUnread() { if (!session.token || isAdmin.value) { unread.value = 0; return } try { const result = await productApi<{ unread: number }>('/notifications/unread-count'); unread.value = result.unread } catch { /* 未登录或暂时不可用时保持静默 */ } }
async function logout() { if (!await confirm('确定退出当前设备吗？', { confirmText: '退出登录', destructive: true })) return; try { await productApi('/auth/logout', { method: 'POST' }) } catch { /* Clear a stale local session even if the server session has expired. */ }; session.clear(); await router.push('/') }
function onNotificationsChanged() { void refreshUnread() }
onMounted(() => { void refreshUnread(); timer = window.setInterval(refreshUnread, 30000); window.addEventListener('guangji:notifications-changed', onNotificationsChanged); window.addEventListener('online', updateConnectivity); window.addEventListener('offline', updateConnectivity) })
onUnmounted(() => { if (timer !== undefined) window.clearInterval(timer); window.removeEventListener('guangji:notifications-changed', onNotificationsChanged); window.removeEventListener('online', updateConnectivity); window.removeEventListener('offline', updateConnectivity) })
watch(() => session.token, () => void refreshUnread())
watch(() => route.fullPath, () => void refreshUnread())
</script>
<template>
  <p v-if="offline" class="network-status" role="status">当前处于离线状态。已打开的页面仍可查看；上传、保存与 AI 请求会在恢复网络后才可继续。</p>
  <header v-if="!isAdmin && route.path !== '/login' && route.path !== '/camera'" class="site-header"><div class="site-nav shell">
    <button v-if="pageBackTarget" class="page-back" type="button" @click="goBack">← 返回</button>
    <div class="brand" aria-label="光迹"><span class="brand-mark">◒</span><span>光迹 <small>LIGHT TRAIL</small></span></div>
    <button class="menu-button" type="button" :aria-expanded="open" @click="open = !open">{{ open ? '收起' : '菜单' }}</button>
    <nav :class="{ open }" aria-label="主导航"><RouterLink to="/" @click="open = false">首页</RouterLink><RouterLink to="/styles" @click="open = false">找拍法</RouterLink><RouterLink to="/assistant" @click="open = false">拍摄助手</RouterLink><RouterLink to="/inspirations" @click="open = false">灵感本</RouterLink><RouterLink to="/my-methods" @click="open = false">我的拍法</RouterLink></nav>
    <div class="nav-actions"><RouterLink v-if="session.isAuthenticated" class="account-entry" to="/profile"><span class="account-avatar">{{ (session.user?.nickname || '我').slice(0, 1) }}</span><span class="account-label">{{ session.user?.nickname || '我的' }}</span></RouterLink><RouterLink v-else class="login-link" to="/login">登录</RouterLink></div><RouterLink class="mobile-create" to="/profile">{{ session.isAuthenticated ? '◉ 我的' : '登录 / 我的' }}</RouterLink>
  </div></header>
  <RouterView />
  <RouterLink v-if="showCameraFab" class="camera-fab" to="/camera" aria-label="开始拍摄">✦ <span>开始拍摄</span></RouterLink>
  <AppDialog />
  <RouterLink v-if="!isAdmin && route.path !== '/login' && route.path !== '/camera'" class="assistant-fab" to="/assistant">✦ 助手</RouterLink>
  <nav v-if="!isAdmin && route.path !== '/login' && route.path !== '/camera'" class="mobile-tabbar" aria-label="移动端主导航">
    <RouterLink to="/"><span>⌂</span>首页</RouterLink><RouterLink to="/styles"><span>◇</span>找拍法</RouterLink><RouterLink class="mobile-camera" to="/camera"><span>◎</span>相机</RouterLink><RouterLink to="/inspirations"><span>✦</span>灵感本</RouterLink><RouterLink to="/profile"><span>◉</span>我的</RouterLink>
  </nav>
  <footer v-if="!isAdmin && route.path !== '/login' && route.path !== '/camera'" class="site-footer shell">
    <p class="footer-motto">把喜欢的画面，变成下一步能做的事。</p>
    <div class="footer-legal"><small>© 光迹</small><a class="footer-icp-link" href="https://beian.miit.gov.cn/" target="_blank" rel="noopener noreferrer">浙ICP备2026094424号-1</a></div>
  </footer>
</template>
<style scoped>
.nav-badge { display: inline-block; min-width: 1.4em; margin-left: .3em; padding: 0 .35em; border-radius: 999px; background: #4d6b5c; color: #fff; font-size: .72em; line-height: 1.5; text-align: center; }
.login-link { background: transparent; cursor: pointer; font: inherit; color: inherit; }
.page-back{flex:none;border:0;background:transparent;padding:.45rem .25rem;color:#52635f;font:inherit;cursor:pointer;white-space:nowrap}.page-back:hover{color:#304b3d}
.site-footer { display: grid; justify-items: center; gap: 6px; padding-block: 22px; text-align: center; }
.footer-motto { margin: 0; font-size: 14px; color: #52635b; }
.footer-legal { display: flex; align-items: center; gap: 12px; color: #616a64; font: 12px/1.5 system-ui, sans-serif; }
.footer-legal small { font: inherit; }
.footer-icp-link { display: inline-flex; align-items: center; min-height: 32px; color: inherit; text-decoration: none; }
.footer-icp-link::before { content: ''; height: 12px; border-left: 1px solid #c9cdc4; margin-right: 12px; }
.footer-icp-link:is(:hover, :focus-visible) { color: #304b3d; text-decoration: underline; text-underline-offset: 3px; }
.download-link { color: inherit; text-decoration: none; white-space: nowrap; }
.download-link:hover { color: #4d6b5c; }
.account-entry{display:flex;align-items:center;gap:.42rem;color:inherit;text-decoration:none}.account-entry:hover{color:#345b46}.account-avatar{display:grid;place-items:center;width:28px;height:28px;border-radius:50%;background:#dce9dd;color:#345b46;font-size:.8rem;font-weight:700}
.camera-fab { position: fixed; z-index: 20; right: max(1.25rem, calc((100vw - 1180px) / 2)); bottom: 2rem; display: inline-flex; align-items: center; gap: .4rem; min-height: 3rem; padding: 0 1rem; border-radius: 999px; background: #304b3d; box-shadow: 0 10px 28px rgb(22 41 31 / 28%); color: #fff; font-weight: 700; text-decoration: none; transition: transform .16s ease, background .16s ease; }
.camera-fab:hover { background: #213b2d; transform: translateY(-2px); }
.assistant-fab{display:none}
@media (max-width: 720px) { .download-link,.account-label,.camera-fab { display: none; } .page-back{font-size:.9rem}.account-popover { right: -1rem; } }
@media (max-width:720px){.assistant-fab{display:block;position:fixed;right:1rem;bottom:calc(8rem + env(safe-area-inset-bottom));z-index:21;padding:.7rem .9rem;border-radius:99px;background:#fff;color:#304b3d;box-shadow:0 5px 18px #0002;text-decoration:none;font-weight:700}.mobile-camera span{font-size:1.55rem;line-height:.8;color:#304b3d}.mobile-camera{transform:translateY(-.35rem)}}
</style>
