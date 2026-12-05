<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { productApi } from '../product-api'
import { useSessionStore } from '../stores/session'

type Style = { id: number; title: string; coverUrl?: string; sceneType?: string; subjectHint?: string }
type Inspiration = { id: number; title?: string; note?: string }
type Method = { id: number; title: string; goal: string }

const styles = ref<Style[]>([])
const inspirations = ref<Inspiration[]>([])
const methods = ref<Method[]>([])
const session = useSessionStore()

onMounted(async () => {
  try { styles.value = (await productApi<Style[]>('/styles')).slice(0, 3) } catch { /* Public content can be unavailable offline. */ }
  if (!session.isAuthenticated) return
  try {
    const [ideas, own] = await Promise.all([
      productApi<Inspiration[]>('/inspirations'),
      productApi<{ items: Method[] }>('/my-methods?pageSize=1'),
    ])
    inspirations.value = ideas.slice(0, 1)
    methods.value = own.items.slice(0, 1)
  } catch { /* Keep the public landing page useful when private data fails to load. */ }
})
</script>

<template>
  <main class="home-page">
    <section class="home-hero shell">
      <div class="home-hero-copy">
        <p class="home-kicker"><span />YOUR PHOTO COMPANION</p>
        <h1>把想到的画面，<br><em>变成你的拍法。</em></h1>
        <p class="lede">记录喜欢的画面，找到适合的参考；准备好时，直接打开相机拍下来。</p>
        <div class="hero-actions">
          <RouterLink class="primary-button" to="/inspirations">记录灵感</RouterLink>
          <RouterLink class="secondary-button" to="/styles">找拍法</RouterLink>
          <RouterLink class="secondary-button" to="/camera">直接拍照</RouterLink>
        </div>
        <p class="trust-row"><span>随手记录</span><span>公开参考</span><span>现场拍摄</span></p>
      </div>
      <aside class="hero-panel">
        <p class="panel-label">QUICK START</p>
        <h2>今天想怎么拍？</h2>
        <RouterLink to="/assistant" class="quick-link accent"><span class="quick-icon">✦</span><span><b>问拍摄助手</b><small>直接问一个具体的拍摄问题</small></span><i>→</i></RouterLink>
        <RouterLink :to="{ path: '/assistant', query: { mode: 'PLAN' } }" class="quick-link"><span class="quick-icon">◎</span><span><b>帮我规划</b><small>填写需求，整理成完整拍摄建议</small></span><i>→</i></RouterLink>
        <RouterLink to="/inspirations/visual" class="quick-link"><span class="quick-icon">＋</span><span><b>记录一条灵感</b><small>一句想法或一张参考图都可以</small></span><i>→</i></RouterLink>
        <p class="hero-panel-foot"><span>从现在的灵感开始</span><RouterLink to="/inspirations/visual">打开灵感本 →</RouterLink></p>
      </aside>
    </section>

    <section class="home-continue shell" aria-labelledby="continue-title">
      <div class="continue-intro">
        <p class="home-kicker"><span />FIELD JOURNAL</p>
        <h2 id="continue-title">继续创作</h2>
        <p>回到最近记录的画面，或继续完善自己的拍法。</p>
      </div>
      <RouterLink v-if="inspirations[0]" class="continue-card" to="/inspirations/visual">
        <small>最近灵感</small><b>{{ inspirations[0].title || inspirations[0].note || '未命名灵感' }}</b><span>回到灵感本 →</span>
      </RouterLink>
      <RouterLink v-else class="continue-card" to="/inspirations/visual">
        <small>灵感本</small><b>把一个瞬间记下来</b><span>新建一条灵感 →</span>
      </RouterLink>
      <RouterLink v-if="methods[0]" class="continue-card" :to="`/my-methods/${methods[0].id}`">
        <small>最近拍法</small><b>{{ methods[0].title }}</b><span>{{ methods[0].goal }} →</span>
      </RouterLink>
      <RouterLink v-else class="continue-card" to="/styles">
        <small>我的拍法</small><b>从一张参考图开始</b><span>去找适合的拍法 →</span>
      </RouterLink>
    </section>

    <section class="featured-styles shell" aria-labelledby="styles-title">
      <div class="section-heading">
        <div><p class="home-kicker"><span />CURATED PHOTO METHODS</p><h2 id="styles-title">找拍法</h2><p>从公开参考中，找到适合眼前场景的拍摄方式。</p></div>
        <RouterLink class="archive-link" to="/styles">查看全部拍法 →</RouterLink>
      </div>
      <div v-if="styles.length" class="featured-grid">
        <article v-for="(style, index) in styles" :key="style.id" class="feature-card">
          <RouterLink :to="`/styles/${style.id}`" class="feature-image" :class="`feature-image-${index + 1}`" :style="style.coverUrl ? { backgroundImage: `url(${style.coverUrl})` } : undefined">
            <span class="image-tag">{{ style.sceneType || '摄影参考' }}</span><span class="image-time">查看拍法</span>
          </RouterLink>
          <div class="feature-card-body"><p class="feature-meta">{{ style.sceneType || '公开拍法' }}</p><h3>{{ style.title }}</h3><p>{{ style.subjectHint || '从光线、构图与动作开始，找到更适合此刻的拍摄方式。' }}</p><RouterLink class="feature-action" :to="`/styles/${style.id}`">查看拍法 →</RouterLink></div>
        </article>
      </div>
      <div v-else class="home-empty">精选拍法正在准备中。<RouterLink to="/styles">浏览全部拍法 →</RouterLink></div>
    </section>

    <section class="home-how shell" aria-labelledby="how-title">
      <p class="home-kicker"><span />A GENTLER WAY TO CREATE</p><h2 id="how-title">从喜欢，到拍下来。</h2><p class="how-lede">不必先做好计划。跟着一个心动的画面，慢慢找到自己的拍法。</p>
      <div class="home-steps">
        <article><div class="step-top"><span>01</span><small>COLLECT</small></div><h3>留住心动的瞬间</h3><p>一句话、一张图片或一个地点，都可以先放进灵感本。</p><div class="step-mini"><small>灵感本</small><b>傍晚的风，想拍得轻一点</b><strong>已保存</strong></div></article>
        <article><div class="step-top"><span>02</span><small>SHAPE</small></div><h3>整理成自己的拍法</h3><p>需要时让助手帮你梳理光线、构图和现场动作。</p><div class="step-mini"><small>拍摄助手</small><b>公园逆光的人像，该怎么取景？</b><strong>获取建议</strong></div></article>
        <article><div class="step-top"><span>03</span><small>SHOOT</small></div><h3>在现场，自在地拍</h3><p>带着参考打开相机，让眼前的光替你完成最后一笔。</p><div class="step-mini step-mini-last"><small>相机</small><b>构图提示已准备好</b><strong>开始拍摄</strong></div></article>
      </div>
    </section>

  </main>
</template>
