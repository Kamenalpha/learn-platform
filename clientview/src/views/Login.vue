<template>
  <div class="login-page">
    <PublicHeader />
    <div class="login-content">
    <aside class="brand-panel">
      <div class="brand-body">
        <span class="intro-label">你的个人学习空间</span>
        <h1>整理知识，<br>让理解更进一步。</h1>
        <p>基于 RAG 的智能学习平台：上传你的教材，AI 的回答附带可追溯的原文引用，学习有据可依。</p>
        <ul class="brand-points">
          <li><span class="point-dot"></span>资料入库，按课程与知识点整理</li>
          <li><span class="point-dot"></span>问答溯源，引用直达教材原文</li>
          <li><span class="point-dot"></span>计划、测验与画像，记录成长</li>
        </ul>
      </div>
    </aside>
    <main class="form-panel">
      <div class="form-box water-deck" data-page-surface>
        <h2>{{ tab === 'login' ? '欢迎回来' : '创建学习账号' }}</h2>
        <p class="form-intro">{{ tab === 'login' ? '继续探索你的知识与学习进度。' : '从一份资料，开启自己的学习空间。' }}</p>
        <div class="form-switch" role="tablist">
          <button
            v-for="t in [['login', '登录'], ['register', '注册']]"
            :key="t[0]"
            type="button"
            class="switch-btn"
            :class="{ active: tab === t[0] }"
            role="tab"
            :aria-selected="tab === t[0]"
            @click="tab = t[0]"
          >{{ t[1] }}</button>
        </div>

        <form v-if="tab === 'login'" class="form" @submit.prevent="doLogin">
          <div class="field">
            <label for="login-username">用户名</label>
            <el-input id="login-username" v-model="loginForm.username" placeholder="输入用户名" size="large" autocomplete="username" />
          </div>
          <div class="field">
            <label for="login-password">密码</label>
            <el-input id="login-password" v-model="loginForm.password" type="password" show-password placeholder="输入密码" size="large" autocomplete="current-password" />
          </div>
          <el-button type="primary" size="large" class="submit" native-type="submit" :loading="loading">
            进入学习空间
          </el-button>
          <p class="tip">演示账号：admin / admin123（管理员）· student / 123456（学习者）</p>
          <p class="guest-tip">只想先看看？<router-link to="/explore">逛逛公开资源</router-link> · <router-link to="/news">知识资讯</router-link>，无需登录即可学习。</p>
        </form>

        <form v-else class="form" @submit.prevent="doRegister">
          <div class="field">
            <label for="reg-username">用户名</label>
            <el-input id="reg-username" v-model="regForm.username" placeholder="3-20 位字符" size="large" autocomplete="username" />
          </div>
          <div class="field">
            <label for="reg-nickname">昵称<span class="optional">（选填）</span></label>
            <el-input id="reg-nickname" v-model="regForm.nickname" placeholder="将显示在社区与问答中" size="large" />
          </div>
          <div class="field">
            <label for="reg-password">密码</label>
            <el-input id="reg-password" v-model="regForm.password" type="password" show-password placeholder="6-32 位" size="large" autocomplete="new-password" />
          </div>
          <el-button type="primary" size="large" class="submit" native-type="submit" :loading="loading">
            创建账号
          </el-button>
        </form>
      </div>
    </main>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { useUserStore } from '../store/user'
import PublicHeader from '../components/PublicHeader.vue'
import { safeReturnTo } from '../router'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const tab = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', nickname: '' })

watch(() => route.query.tab, (value) => {
  tab.value = value === 'register' ? 'register' : 'login'
}, { immediate: true })

const doLogin = async () => {
  if (loading.value) return
  if (!loginForm.username || !loginForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const data = await api.login({ ...loginForm })
    userStore.setLogin(data.token, {
      userId: data.userId,
      username: data.username,
      nickname: data.nickname,
      role: data.role
    })
    ElMessage.success('登录成功')
    await router.replace(safeReturnTo(route.query.returnTo))
  } finally {
    loading.value = false
  }
}

const doRegister = async () => {
  if (loading.value) return
  if (!regForm.username || !regForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await api.register({ ...regForm })
    ElMessage.success('注册成功，请登录')
    loginForm.username = regForm.username
    tab.value = 'login'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { min-height: 100dvh; }
.login-content { width: min(1080px, calc(100% - 96px)); min-height: calc(100dvh - 80px); margin: auto; display: grid; grid-template-columns: 1fr 420px; align-items: center; gap: 72px; padding: 60px 0 80px; }
.brand-panel { color: var(--on-water); }
.intro-label { display: block; margin-bottom: 20px; color: var(--on-water-accent); font-size: 13px; letter-spacing: .1em; }
.brand-body h1 { margin: 0 0 24px; font-size: clamp(32px, 3.5vw, 46px); line-height: 1.4; font-weight: 550; letter-spacing: -.03em; }
.brand-body > p { max-width: 440px; margin: 0; color: var(--on-water-2); line-height: 1.9; font-size: 14px; }
.brand-points { list-style: none; margin: 32px 0 0; padding: 0; display: grid; gap: 16px; }
.brand-points li { display: flex; align-items: center; gap: 12px; color: var(--on-water-2); font-size: 13px; }
.point-dot { flex: none; width: 6px; height: 6px; border-radius: 50%; background: var(--on-water-accent); }
.form-panel { min-width: 0; }
.form-box { padding: 32px; }
.form-box h2 { margin: 0 0 8px; font-size: 24px; color: var(--paper); font-weight: 600; }
.form-intro { margin: 0 0 26px; font-size: 13px; line-height: 1.6; color: var(--ink-3); }
.form-switch { display: grid; grid-template-columns: 1fr 1fr; gap: 4px; padding: 4px; margin-bottom: 24px; background: var(--surface-2); border-radius: 10px; }
.switch-btn { min-height: 38px; border: none; border-radius: 7px; background: transparent; color: var(--ink-2); font: inherit; font-size: 14px; font-weight: 600; cursor: pointer; transition: background .15s, color .15s, box-shadow .15s; }
.switch-btn.active { background: var(--surface); color: var(--accent-strong); box-shadow: 0 1px 3px rgba(28, 37, 52, .1); }
.form { display: grid; gap: 18px; }
.field { display: grid; gap: 7px; }
.field label { font-size: 13px; font-weight: 600; color: var(--paper); }
.field .optional { color: var(--ink-3); font-weight: 400; }
.submit { width: 100%; margin-top: 6px; }
.tip, .guest-tip { margin: 4px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.guest-tip a { color: var(--accent-strong); text-decoration: none; }
.guest-tip a:hover { text-decoration: underline; }
@media (max-width: 900px) { .login-content { width: min(800px, calc(100% - 40px)); grid-template-columns: 1fr 380px; gap: 32px; min-height: calc(100dvh - 116px); } .brand-body h1 { font-size: 32px; } }
@media (max-width: 720px) { .login-content { width: min(460px, calc(100% - 32px)); grid-template-columns: 1fr; gap: 28px; padding: 32px 0 48px; min-height: 0; } .brand-body h1 { font-size: 28px; margin-bottom: 12px; } .brand-body h1 br { display: none; } .intro-label { margin-bottom: 12px; } .brand-points { display: none; } .brand-body > p { font-size: 13px; } .form-box { padding: 24px; } }
</style>
