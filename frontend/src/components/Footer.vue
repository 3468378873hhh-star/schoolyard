<template>
  <footer class="footer">
    <div class="footer-content">
      <p>🎓 校园博客系统 · 记录校园，分享青春</p>
      <p class="footer-sub">文章 · 视频 · 动态，与同学一起记录成长点滴</p>
    </div>
  </footer>
</template>

<script setup>
</script>

<style scoped>
.footer {
  background: linear-gradient(180deg, transparent, var(--md-surface-container));
  border-top: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  color: var(--md-on-surface-variant);
  text-align: center;
  padding: var(--md-space-6) 20px calc(var(--md-space-6) + env(safe-area-inset-bottom));
  margin-top: var(--md-space-7);
  font-size: var(--md-type-body-md);
  line-height: 1.7;
}
.footer-content {
  max-width: var(--md-content-max);
  margin: 0 auto;
}
.footer-sub {
  margin-top: 6px;
  font-size: var(--md-type-caption);
  letter-spacing: 0.08em;
  opacity: 0.85;
}
</style>
