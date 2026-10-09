<template>
  <div class="login-page">
    <!-- 全站统一的水体背景(视觉只借鉴水下质感,不使用任何海洋生物/海底景观) -->
    <WaterBackground />

    <!-- 左:品牌面板(深水色面,与首页同一套水体 token,登录页成为同一世界的一角) -->
    <aside class="brand-panel">
      <router-link class="brand" to="/">
        <span class="brand-mark">智</span>
        <span class="brand-name">学习平台</span>
      </router-link>
      <div class="brand-body">
        <h1>让每一次回答，<br>都有出处可循。</h1>
        <p>基于 RAG 的智能学习平台：上传你的教材，AI 的回答附带可追溯的原文引用，学习有据可依。</p>
        <ul class="brand-points">
          <li><span class="point-dot"></span>资料入库，按课程与知识点整理</li>
          <li><span class="point-dot"></span>问答溯源，引用直达教材原文</li>
          <li><span class="point-dot"></span>计划、测验与画像，记录成长</li>
        </ul>
      </div>
      <p class="brand-foot">全学科 · 以你自己的教材为核心</p>
    </aside>

    <!-- 右:表单 -->
    <main class="form-panel">
      <div class="form-box water-deck">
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
            登 录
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
            注 册
          </el-button>
        </form>
      </div>
    </main>
    <!-- 登录成功的海水冲刷转场:水从左侧涌入覆盖当前页 → 切路由 → 向右侧褪去露出新页面。
         转场期间有少量气泡上浮迸发;结束后整体移除,气泡回到背景常态粒子场。 -->
    <WaterFlush ref="flushRef" />
  </div>
</template>

<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { api } from '../api'
import { useUserStore } from '../store/user'
import WaterBackground from '../components/WaterBackground.vue'
import WaterFlush from '../components/WaterFlush.vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const tab = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', nickname: '' })
const flushRef = ref(null)

watch(() => route.query.tab, (value) => {
  tab.value = value === 'register' ? 'register' : 'login'
}, { immediate: true })

const doLogin = async () => {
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
    // 转场在水幕完全覆盖页面的那一刻切路由,所以新页面是在水下渲染完成的,
    // 水褪去时直接露出成品,不会看到中间的白屏/加载态。
    // 偏好减少动态效果的用户由组件内部直接跳过转场,这里无需再判一次。
    await flushRef.value?.play(() => router.push('/chat'))
  } finally {
    loading.value = false
  }
}

const doRegister = async () => {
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
.login-page {
  position: relative;
  height: 100%;
  display: grid;
  grid-template-columns: minmax(380px, 46%) 1fr;
  /* 底色交给海面水体(SeaScene 是 fixed,不参与这个 grid) */
  background: transparent;
}

/* 两栏必须抬到水体之上:场景层是定位元素,静态流内的内容默认会被它盖住 */
.brand-panel,
.form-panel { z-index: 1; }

/* —— 左:品牌面板(深海色面,与首页同一套水体 token,登录页成为同一世界的一角) —— */
.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 40px 48px;
  background:
    radial-gradient(ellipse 90% 60% at 110% 110%,
      rgba(95, 208, 216, .20) 0%, rgba(95, 208, 216, 0) 60%),
    linear-gradient(158deg,
      var(--deep-top) 0%, var(--deep-mid) 54%, var(--deep-bottom) 100%);
  color: var(--deep-text);
}
.brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: var(--deep-text);
  text-decoration: none;
  width: fit-content;
}
.brand-mark {
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border-radius: 7px;
  background: var(--seal);
  color: #fff;
  font-weight: 700;
  font-size: 19px;
  box-shadow: inset 0 0 0 1.5px rgba(255, 255, 255, 0.28);
}
.brand-name { font-weight: 700; font-size: 17px; }

.brand-body { margin: auto 0; max-width: 420px; }
.brand-body h1 {
  margin: 0 0 18px;
  font-size: clamp(30px, 2.8vw, 40px);
  line-height: 1.35;
  letter-spacing: .01em;
  text-wrap: balance;
  color: var(--deep-text);
}
.brand-body > p {
  margin: 0;
  color: var(--deep-text-2);
  line-height: 1.9;
  font-size: 15px;
}
.brand-points {
  list-style: none;
  margin: 34px 0 0;
  padding: 0;
  display: grid;
  gap: 14px;
}
.brand-points li {
  display: flex;
  align-items: center;
  gap: 12px;
  color: var(--deep-text-2);
  font-size: 14px;
}
.point-dot {
  flex: none;
  width: 8px;
  height: 8px;
  border-radius: 2px;
  background: var(--deep-glow);
}
.brand-foot {
  margin: 0;
  color: var(--deep-text-3);
  font-size: 12.5px;
  letter-spacing: .08em;
}

/* —— 右:表单(水面上的工作面) —— */
.form-panel {
  position: relative;
  z-index: 1;
  display: grid;
  place-items: center;
  padding: 40px 24px;
}
.form-box { width: min(398px, 100%); padding: 30px 30px 26px; }

.form-switch {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  padding: 4px;
  margin-bottom: 30px;
  background: var(--surface-2);
  border-radius: 10px;
}
.switch-btn {
  height: 38px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: var(--ink-2);
  font-size: 14.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background .15s, color .15s, box-shadow .15s;
}
.switch-btn.active {
  background: var(--surface);
  color: var(--accent-strong);
  box-shadow: 0 1px 3px rgba(28, 37, 52, 0.1);
}

.form { display: grid; gap: 18px; }
.field { display: grid; gap: 7px; }
.field label {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--paper);
}
.field .optional { color: var(--ink-3); font-weight: 400; }

.submit { width: 100%; margin-top: 6px; }
.tip {
  margin: 4px 0 0;
  color: var(--ink-3);
  font-size: 12.5px;
  text-align: center;
  line-height: 1.7;
}
.guest-tip {
  margin: 10px 0 0;
  color: var(--ink-3);
  font-size: 12.5px;
  text-align: center;
  line-height: 1.7;
}
.guest-tip a { color: var(--accent-strong); text-decoration: none; }
.guest-tip a:hover { text-decoration: underline; }

/* —— 响应式 —— */
@media (max-width: 860px) {
  .login-page { grid-template-columns: 1fr; }
  .brand-panel { display: none; }
}
</style>
