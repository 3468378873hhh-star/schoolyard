<template>
  <div class="not-found-page">
    <div class="empty-state">
      <div class="empty-state-icon">🧭</div>
      <div class="empty-state-title">这个页面不存在</div>
      <p class="empty-state-text">链接可能写错了，或者内容已经搬家。回首页或去动态页继续逛吧。</p>
      <div class="empty-state-actions">
        <router-link to="/" class="btn-primary">回首页</router-link>
        <router-link to="/feed" class="btn-tonal">看动态</router-link>
      </div>
    </div>
  </div>
</template>

<style scoped>
.not-found-page {
  max-width: 720px;
  margin: 0 auto;
  padding: 48px 16px;
}
</style>
