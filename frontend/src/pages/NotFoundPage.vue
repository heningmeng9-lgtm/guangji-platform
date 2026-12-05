<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <main class="route-status shell page">
    <p class="eyebrow">ROUTE NOT FOUND · 404</p>
    <section class="route-status-card">
      <span class="route-status-code">404</span>
      <div>
        <h1>这条光迹，暂时还没有延伸到这里。</h1>
        <p>“{{ route.fullPath }}”不是可访问页面，或它已经被移动。你的拍法、灵感和收藏不会受影响。</p>
        <div class="route-status-actions">
          <RouterLink class="primary-button" to="/">回到首页</RouterLink>
          <RouterLink class="text-button" to="/my-methods">查看我的拍法</RouterLink>
        </div>
      </div>
    </section>
  </main>
</template>
