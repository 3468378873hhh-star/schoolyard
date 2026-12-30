import { createRouter, createWebHistory } from 'vue-router'
import { handleChunkLoadError, clearChunkReloadMark } from '../utils/chunk-reload'

const routes = [
  {
    path: '/',
    name: 'Home',
    component: () => import('../views/Home.vue')
  },
  {
    path: '/videos',
    name: 'VideoList',
    component: () => import('../views/VideoList.vue')
  },
  {
    path: '/video/:id',
    name: 'VideoDetail',
    component: () => import('../views/VideoDetail.vue')
  },
  {
    path: '/publish-video',
    name: 'PublishVideo',
    component: () => import('../views/PublishVideo.vue')
  },
  {
    path: '/channel/:id',
    name: 'Channel',
    component: () => import('../views/Channel.vue')
  },
  {
    path: '/feed',
    name: 'Feed',
    component: () => import('../views/Feed.vue')
  },
  {
    path: '/notifications',
    name: 'Notifications',
    component: () => import('../views/Notifications.vue')
  },
  {
    path: '/search',
    name: 'SearchCenter',
    component: () => import('../views/SearchCenter.vue')
  },
  {
    path: '/favorites',
    name: 'Favorites',
    component: () => import('../views/Favorites.vue')
  },
  {
    path: '/write',
    name: 'WriteArticle',
    component: () => import('../views/WriteArticle.vue')
  },
  {
    path: '/profile/:id',
    name: 'UserProfile',
    component: () => import('../views/UserProfile.vue')
  },
  {
    path: '/article/:id',
    name: 'ArticleDetail',
    component: () => import('../views/ArticleDetail.vue')
  },
  {
    path: '/category/:id',
    name: 'Category',
    component: () => import('../views/Category.vue')
  },
  {
    path: '/login',
    name: 'Login',
    component: () => import('../views/Login.vue')
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('../views/Register.vue')
  },
  {
    // 常见别名：动态页曾被猜成 /moments，直接落到真正的动态页
    path: '/moments',
    redirect: '/feed'
  },
  {
    path: '/admin',
    name: 'Admin',
    component: () => import('../views/admin/Admin.vue'),
    meta: { requiresAdmin: true },
    children: [
      {
        path: '',
        // v3.1.0：相对 redirect 解析错误致 /admin 跳 404，改绝对路径
        redirect: '/admin/articles'
      },
      {
        path: 'articles',
        name: 'AdminArticles',
        component: () => import('../views/admin/AdminArticles.vue')
      },
      {
        path: 'categories',
        name: 'AdminCategories',
        component: () => import('../views/admin/AdminCategories.vue')
      },
      {
        path: 'comments',
        name: 'AdminComments',
        component: () => import('../views/admin/AdminComments.vue')
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('../views/admin/AdminUsers.vue')
      }
    ]
  },
  {
    // 兜底：未知路径不再白屏，给出明确提示和回首页入口
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('../views/NotFound.vue')
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  }
})

// 后台前端守卫（v3.1.0）：未登录跳登录、非管理员回首页；
 // 后端接口鉴权仍是最终防线，此处避免未授权用户看到后台界面与数据
router.beforeEach((to) => {
  if (!to.matched.some((r) => r.meta.requiresAdmin)) return true
  let user = null
  try { user = JSON.parse(localStorage.getItem('user') || 'null') } catch { user = null }
  if (!user) return { path: '/login', query: { redirect: to.fullPath } }
  if (user.role !== 1) return { path: '/' }
  return true
})

// 部署后旧 index.html 引用的懒加载 chunk 已失效时，首次点击会静默失败；
// 捕获动态导入失败并对目标路径硬刷新一次（sessionStorage 防死循环）。
router.onError((error, to) => {
  handleChunkLoadError(error, to?.fullPath)
})

// 成功到达目标页后清除自愈标记，下次部署仍可再次自愈
router.afterEach((to, from, failure) => {
  if (!failure) clearChunkReloadMark(to.fullPath)
})

export default router
