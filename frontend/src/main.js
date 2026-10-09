import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import './styles.css'
// 副作用导入:该模块在**求值时**记录入口路径,用于判定"是否通过网址直达首页"。
// 必须早于任何路由导航完成求值,否则 SPA 跳转已经改掉 location.pathname,判定会失真。
import './utils/entryIntro'
import { installWaterFx } from './utils/waterFx'
import { applyMotionFlag } from './utils/motionFx'

// mock 演示模式:npm run dev:mock 启用时,用内置示例数据代替后端接口(用于预览/截图)
if (import.meta.env.MODE === 'mock') {
  import('./mock-dev')
}

// 动态效果开关:默认跟随系统 prefers-reduced-motion;?motion=on/off 可显式覆盖。
// 必须在挂载前写 <html class="fx-on">,否则首帧会先用错的状态渲染。
applyMotionFlag()

// 全站水体微交互:点击的气泡破裂粒子 + 滚动时卡片的水体拖拽(事件委托,挂在 document 上)。
// 偏好减少动态效果时,该函数内部直接不装(brief:关闭全部粒子与转场)。
installWaterFx()

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.mount('#app')
