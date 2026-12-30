<template>
  <div class="login-page">
    <div class="login-container">
      <p class="mono-meta auth-eyebrow">Campus Journal — Welcome back</p>
      <h1 class="login-title">欢迎回来<span class="auth-dot">.</span></h1>
      <form @submit.prevent="handleLogin" class="login-form">
        <div class="form-item">
          <label>用户名</label>
          <input v-model="username" type="text" placeholder="请输入用户名" class="form-input"
            autocomplete="username" autocapitalize="none" autocorrect="off" spellcheck="false" />
        </div>
        <div class="form-item">
          <label>密码</label>
          <input v-model="password" type="password" placeholder="请输入密码" class="form-input"
            autocomplete="current-password" />
        </div>
        <button type="submit" class="login-btn" :disabled="loggingIn">
          {{ loggingIn ? (slowHint ? '服务器唤醒中，请稍候…' : '登录中…') : '登录' }}
        </button>
        <p v-if="loggingIn && slowHint" class="slow-hint">后端休眠后首次唤醒可能需要约 1 分钟，请不要重复点击</p>
      </form>
      <div class="register-link">
        <span>还没有账号？</span>
        <a href="javascript:;" @click="goToRegister">立即注册</a>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { login, warmUpBackend, resetPassword } from '../api/user'

const router = useRouter()
const username = ref('')
const password = ref('')
const loggingIn = ref(false)
const slowHint = ref(false)

// 打开登录页就预热后端：填表单期间完成冷启动唤醒（v2.8.1）
onMounted(warmUpBackend)

const handleLogin = async () => {
  if (loggingIn.value) return
  // 去掉首尾空格：手机键盘/自动填充常带空格，此前会直接报用户名或密码错误
  username.value = username.value.trim()
  if (!username.value || !password.value) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loggingIn.value = true
  slowHint.value = false
  const slowTimer = window.setTimeout(() => { slowHint.value = true }, 4000)

  try {
    const res = await login({
      username: username.value,
      password: password.value
    })
    
    if (res.success) {
      localStorage.setItem('user', JSON.stringify(res.data))
      // 默认密码强制改密（v3.1.0）：种子账号仍用默认密码时先弹窗改密再进入
      if (res.mustChangePassword) {
        const changed = await promptChangePassword(res.data.id)
        if (changed) return
        ElMessage.warning('你仍在使用默认密码，请尽快修改后再公开使用')
      }
      if (res.data.role === 1) {
        router.push('/admin/articles')
      } else {
        router.push('/')
      }
    } else {
      ElMessage.error(res.message || '登录失败')
    }
  } catch (err) {
    console.error('登录失败:', err)
    // 请求失败 toast 由拦截器统一提示
  } finally {
    window.clearTimeout(slowTimer)
    loggingIn.value = false
    slowHint.value = false
  }
}

const promptChangePassword = async (userId) => {
  try {
    const { value } = await ElMessageBox.prompt(
      '检测到你仍在使用默认密码，公开上线前必须修改。请输入新密码（至少 6 位）：',
      '修改默认密码',
      {
        confirmButtonText: '修改密码',
        cancelButtonText: '稍后再说',
        inputType: 'password',
        inputValidator: (v) => (v && v.length >= 6 && v !== '123456') || '新密码至少 6 位且不能是默认密码'
      })
    const res = await resetPassword(userId, {
      password: value,
      currentPassword: password.value
    })
    if (res.success) {
      ElMessage.success('密码已修改，请用新密码重新登录')
      localStorage.removeItem('user')
      password.value = ''
      return true
    }
    ElMessage.error(res.message || '改密失败')
    return false
  } catch {
    return false
  }
}

const goToRegister = () => {
  router.push('/register')
}
</script>

<style scoped>
.login-page {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 60vh;
}

.login-container {
  width: min(400px, calc(100vw - 28px));
  background: var(--md-surface-container-low);
  border: 1px solid color-mix(in srgb, var(--md-outline-variant) 55%, transparent);
  padding: clamp(24px, 6vw, 40px);
  border-radius: var(--md-radius-xl);
  box-shadow: var(--md-shadow-2);
}

.login-title {
  text-align: center;
  font-size: 28px;
  margin-bottom: 30px;
  color: var(--md-on-surface);
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.form-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.form-item label {
  font-size: 14px;
  color: var(--md-on-surface-variant);
}

.form-input {
  padding: 12px 15px;
  border: 1px solid var(--md-outline-variant);
  background: var(--md-surface-container-lowest);
  color: var(--md-on-surface);
  min-height: var(--md-touch);
  border-radius: var(--md-radius-md);
  font-size: 16px;
  transition: border-color 0.3s;
}

.form-input:focus {
  outline: none;
  border-color: var(--md-primary);
  box-shadow: var(--md-focus-ring);
}

.login-btn {
  background: var(--md-primary);
  color: var(--md-on-primary);
  min-height: var(--md-touch);
  font-weight: 700;
  padding: 12px;
  border: none;
  border-radius: var(--md-radius-full);
  font-size: 16px;
  cursor: pointer;
  margin-top: 10px;
}

.login-btn:hover:not(:disabled) {
  box-shadow: var(--md-shadow-glow);
}
.login-btn:disabled {
  opacity: 0.6;
  cursor: wait;
}

.slow-hint {
  margin: 0;
  text-align: center;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}

.register-link {
  text-align: center;
  margin-top: 15px;
  font-size: 14px;
  color: var(--md-on-surface-variant);
}

.register-link a {
  color: var(--md-primary);
  font-weight: 700;
  text-decoration: none;
  margin-left: 5px;
}

.register-link a:hover {
  text-decoration: underline;
}


/* v3.0.0 */
.login-container { border-color: var(--v3-line); border-radius: 28px; box-shadow: var(--md-shadow-2); }
.auth-eyebrow { margin-bottom: 10px; }
.login-title { text-align: left; font-size: 34px; font-weight: 900; letter-spacing: -0.03em; margin-bottom: 28px; }
.auth-dot { color: var(--v3-accent); -webkit-text-stroke: 1px rgba(17,17,16,0.35); }
.form-input { border-radius: 14px; border-color: var(--v3-line); background: var(--v3-card); }
.form-input:focus { border-color: var(--v3-ink); }
.login-btn { background: var(--v3-accent); color: #111110; border-radius: 999px; font-weight: 900; min-height: 50px; }

</style>