<template>
  <footer class="footer">
    <div class="footer-content">
      <div class="footer-top">
        <span class="mono-meta">Campus Journal — 记录校园，分享青春</span>
        <nav class="footer-links" aria-label="页脚导航">
          <router-link to="/">首页</router-link>
          <router-link to="/videos">视频</router-link>
          <router-link to="/feed">动态</router-link>
          <router-link to="/search">搜索</router-link>
        </nav>
      </div>
      <p class="footer-name">校园博客<span class="footer-dot">.</span></p>
      <p class="footer-sub"><span class="serif-it">Stories from campus, written by us.</span> 文章 · 视频 · 动态，与同学一起记录成长点滴。</p>
    </div>
  </footer>
</template>

<script setup>
</script>

<style scoped>
.footer {
  border-top: 1px solid var(--v3-line);
  color: var(--v3-muted);
  padding: 40px 20px calc(36px + env(safe-area-inset-bottom));
  margin-top: 72px;
  overflow: hidden;
}
.footer-content { max-width: var(--md-content-max); margin: 0 auto; }
.footer-top {
  display: flex; align-items: center; justify-content: space-between;
  gap: 16px; flex-wrap: wrap; padding-bottom: 22px; border-bottom: 1px solid var(--v3-line);
}
.footer-links { display: flex; gap: 8px; flex-wrap: wrap; }
.footer-links a {
  color: var(--v3-ink); text-decoration: none; font-size: 13px; font-weight: 700;
  padding: 7px 16px; border: 1px solid var(--v3-line); border-radius: 999px; background: var(--v3-card);
}
.footer-links a:hover { background: var(--v3-accent); color: #111110; border-color: var(--v3-accent); }
.footer-name {
  font-size: clamp(56px, 11vw, 132px); font-weight: 900; letter-spacing: -0.04em;
  line-height: 1.05; color: var(--v3-ink); margin-top: 26px; white-space: nowrap;
}
.footer-dot { color: var(--v3-accent); -webkit-text-stroke: 1px rgba(17,17,16,0.25); }
.footer-sub { margin-top: 10px; font-size: 14px; line-height: 1.8; }
.footer-sub .serif-it { font-size: 16px; color: var(--v3-ink); margin-right: 8px; }
</style>
