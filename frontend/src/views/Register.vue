<template>
  <div class="register-page">
    <div class="register-container">
      <p class="mono-meta auth-eyebrow">Campus Journal — Join us</p>
      <h1 class="register-title">加入校园博客<span class="auth-dot">.</span></h1>
      <form @submit.prevent="handleRegister" class="register-form">
        <div class="form-item">
          <label>用户名</label>
          <input 
            v-model="form.username" 
            type="text" 
            placeholder="请输入用户名（3-20个字符，只能包含字母、数字和下划线）"
            autocomplete="username" autocapitalize="none" autocorrect="off" spellcheck="false" 
            class="form-input"
            @blur="validateUsername"
            :class="{ 'error': errors.username }"
          />
          <span v-if="errors.username" class="error-message">{{ errors.username }}</span>
          <span v-if="usernameStatus === 'success'" class="success-message">✓ 用户名可用</span>
          <span v-if="usernameStatus === 'checking'" class="hint-message">正在验证...</span>
        </div>

        <div class="form-item">
          <label>电子邮箱</label>
          <input 
            v-model="form.email" 
            type="email" 
            placeholder="请输入电子邮箱"
            autocomplete="email" autocapitalize="none" autocorrect="off" spellcheck="false" 
            class="form-input"
            @blur="validateEmail"
            :class="{ 'error': errors.email }"
          />
          <span v-if="errors.email" class="error-message">{{ errors.email }}</span>
          <span v-if="emailStatus === 'success'" class="success-message">✓ 邮箱可用</span>
          <span v-if="emailStatus === 'checking'" class="hint-message">正在验证...</span>
        </div>

        <div class="form-item">
          <label>密码</label>
          <input 
            v-model="form.password" 
            type="password" 
            placeholder="请输入密码（6-30个字符）"
            autocomplete="new-password" 
            class="form-input"
            @blur="validatePassword"
            :class="{ 'error': errors.password }"
          />
          <span v-if="errors.password" class="error-message">{{ errors.password }}</span>
          <div v-if="form.password && !errors.password" class="password-strength">
            <span class="strength-label">密码强度：</span>
            <div class="strength-bars">
              <span 
                v-for="i in 4" 
                :key="i" 
                class="strength-bar"
                :class="getStrengthClass(i)"
              ></span>
            </div>
            <span class="strength-text">{{ getStrengthText() }}</span>
          </div>
        </div>

        <div class="form-item">
          <label>确认密码</label>
          <input 
            v-model="form.confirmPassword" 
            type="password" 
            placeholder="请再次输入密码"
            autocomplete="new-password" 
            class="form-input"
            @blur="validateConfirmPassword"
            :class="{ 'error': errors.confirmPassword }"
          />
          <span v-if="errors.confirmPassword" class="error-message">{{ errors.confirmPassword }}</span>
        </div>

        <button type="submit" class="register-btn" :disabled="isSubmitting">
          <span v-if="isSubmitting">{{ slowHint ? '服务器唤醒中，请稍候…' : '注册中...' }}</span>
          <span v-else>立即注册</span>
        </button>

        <p v-if="isSubmitting && slowHint" class="slow-hint">后端休眠后首次唤醒可能需要约 1 分钟，请不要重复点击</p>

        <div class="login-link">
          <span>已有账号？</span>
          <a href="javascript:;" @click="goToLogin">立即登录</a>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
// ElMessage/ElMessageBox 由 unplugin-auto-import + ElementPlusResolver 按需注入（v2.6.0）
import { register, warmUpBackend } from '../api/user'

const router = useRouter()
const isSubmitting = ref(false)
const slowHint = ref(false)

// 打开注册页就预热后端：填表单期间完成冷启动唤醒（v2.8.1）
onMounted(warmUpBackend)
const usernameStatus = ref('')
const emailStatus = ref('')

const form = reactive({
  username: '',
  email: '',
  password: '',
  confirmPassword: ''
})

const errors = reactive({
  username: '',
  email: '',
  password: '',
  confirmPassword: ''
})

const validateUsername = () => {
  form.username = form.username.trim()
  if (!form.username) {
    errors.username = '用户名不能为空'
    return false
  }
  if (form.username.length < 3 || form.username.length > 20) {
    errors.username = '用户名长度必须在3-20个字符之间'
    return false
  }
  if (!/^[a-zA-Z0-9_]+$/.test(form.username)) {
    errors.username = '用户名只能包含字母、数字和下划线'
    return false
  }
  errors.username = ''
  return true
}

const validateEmail = () => {
  form.email = form.email.trim()
  if (!form.email) {
    errors.email = '邮箱不能为空'
    return false
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(form.email)) {
    errors.email = '请输入有效的邮箱地址'
    return false
  }
  errors.email = ''
  return true
}

const validatePassword = () => {
  if (!form.password) {
    errors.password = '密码不能为空'
    return false
  }
  if (form.password.length < 6 || form.password.length > 30) {
    errors.password = '密码长度必须在6-30个字符之间'
    return false
  }
  errors.password = ''
  return true
}

const validateConfirmPassword = () => {
  if (!form.confirmPassword) {
    errors.confirmPassword = '确认密码不能为空'
    return false
  }
  if (form.password !== form.confirmPassword) {
    errors.confirmPassword = '两次输入的密码不一致'
    return false
  }
  errors.confirmPassword = ''
  return true
}

const validateForm = () => {
  let isValid = true
  isValid = validateUsername() && isValid
  isValid = validateEmail() && isValid
  isValid = validatePassword() && isValid
  isValid = validateConfirmPassword() && isValid
  return isValid
}

const getPasswordStrength = () => {
  let score = 0
  if (form.password.length >= 6) score++
  if (form.password.length >= 10) score++
  if (/[a-z]/.test(form.password)) score++
  if (/[A-Z]/.test(form.password)) score++
  if (/[0-9]/.test(form.password)) score++
  return Math.min(score, 4)
}

const getStrengthClass = (level) => {
  const strength = getPasswordStrength()
  if (level <= strength) {
    if (strength === 1) return 'weak'
    if (strength === 2) return 'medium'
    if (strength === 3) return 'strong'
    return 'very-strong'
  }
  return 'empty'
}

const getStrengthText = () => {
  const strength = getPasswordStrength()
  if (strength === 1) return '弱'
  if (strength === 2) return '中等'
  if (strength === 3) return '强'
  return '非常强'
}

const handleRegister = async () => {
  if (!validateForm()) return

  isSubmitting.value = true
  slowHint.value = false
  const slowTimer = window.setTimeout(() => { slowHint.value = true }, 4000)

  try {
    const res = await register(form)
    
    if (res.success) {
      if (res.data) localStorage.setItem('user', JSON.stringify(res.data))
      ElMessage.success('注册成功，已自动登录')
      router.push('/')
    } else {
      if (res.errors) {
        Object.keys(res.errors).forEach(key => {
          if (errors[key] !== undefined) {
            errors[key] = res.errors[key]
          }
        })
      } else {
        ElMessage.error(res.message || '注册失败')
      }
    }
  } catch (err) {
    console.error('注册失败:', err)
    const fieldErrors = err?.response?.data?.errors
    if (fieldErrors) {
      Object.keys(fieldErrors).forEach((key) => {
        if (errors[key] !== undefined) errors[key] = fieldErrors[key]
      })
    }
    // 其余请求失败 toast 由拦截器统一提示
  } finally {
    window.clearTimeout(slowTimer)
    isSubmitting.value = false
    slowHint.value = false
  }
}

const goToLogin = () => {
  router.push('/login')
}
</script>

<style scoped>
.register-page {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 70vh;
  padding: 20px 14px;
}

.register-container {
  width: min(450px, 100%);
  background: var(--md-surface-container-low);
  padding: clamp(24px, 6vw, 40px);
  border-radius: 15px;
  box-shadow: 0 5px 30px rgba(0, 0, 0, 0.1);
}

.register-title {
  text-align: center;
  font-size: 28px;
  margin-bottom: 30px;
  color: var(--md-on-surface);
}

.register-form {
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
  font-weight: 500;
}

.form-input {
  padding: 12px 15px;
  border: 1px solid var(--md-outline-variant);
  border-radius: 8px;
  font-size: 16px;
  transition: border-color 0.3s, box-shadow 0.3s;
}

.form-input:focus {
  outline: none;
  border-color: var(--md-primary);
  box-shadow: 0 0 0 3px rgba(198, 242, 78, 0.5);
}

.form-input.error {
  border-color: var(--md-error);
}

.error-message {
  color: var(--md-error);
  font-size: 12px;
}

.success-message {
  color: var(--md-success);
  font-size: 12px;
}

.hint-message {
  color: var(--md-primary);
  font-size: 12px;
}

.password-strength {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 5px;
}

.strength-label {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}

.strength-bars {
  display: flex;
  gap: 4px;
}

.strength-bar {
  width: 25px;
  height: 8px;
  border-radius: 4px;
  transition: all 0.3s;
}

.strength-bar.empty {
  background: var(--v3-soft);
}

.strength-bar.weak {
  background: #ff4757;
}

.strength-bar.medium {
  background: #ffa502;
}

.strength-bar.strong {
  background: #2ed573;
}

.strength-bar.very-strong {
  background: #1dd1a1;
}

.strength-text {
  font-size: 12px;
  color: var(--md-on-surface-variant);
}

.register-btn {
  background: var(--v3-accent);
  color: #111110;
  padding: 12px;
  border: none;
  border-radius: 8px;
  font-size: 16px;
  cursor: pointer;
  margin-top: 10px;
  transition: opacity 0.3s;
}

.register-btn:hover:not(:disabled) {
  opacity: 0.9;
}

.register-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.slow-hint {
  margin: 0;
  text-align: center;
  font-size: 13px;
  color: var(--md-on-surface-variant);
}

.login-link {
  text-align: center;
  margin-top: 10px;
  font-size: 14px;
  color: var(--md-on-surface-variant);
}

.login-link a {
  color: var(--md-primary);
  text-decoration: none;
  margin-left: 5px;
}

.login-link a:hover {
  text-decoration: underline;
}

/* v3.0.0 */
.register-container { border: 1px solid var(--v3-line); border-radius: 28px; box-shadow: var(--md-shadow-2); background: var(--v3-card); }
.auth-eyebrow { margin-bottom: 10px; }
.register-title { text-align: left; font-size: 32px; font-weight: 900; letter-spacing: -0.03em; margin-bottom: 28px; color: var(--v3-ink); }
.auth-dot { color: var(--v3-accent); -webkit-text-stroke: 1px rgba(17,17,16,0.35); }
.form-input { border-radius: 14px; border-color: var(--v3-line); background: var(--v3-card); color: var(--v3-ink); min-height: 48px; }
.form-input:focus { border-color: var(--v3-ink); }
.register-btn { border-radius: 999px; font-weight: 900; min-height: 50px; }

</style>