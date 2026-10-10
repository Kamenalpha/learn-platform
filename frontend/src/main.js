import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import './styles.css'
import { installWaterFx } from './utils/waterFx'
import { applyMotionFlag } from './utils/motionFx'

// mock 演示模式:npm run dev:mock 启用时,用内置示例数据代替后端接口(用于预览/截图)
if (import.meta.env.MODE === 'mock') {
  import('./mock-dev')
}

// 动态效果开关:默认跟随系统 prefers-reduced-motion;?motion=on/off 可显式覆盖。
// 必须在挂载前写 <html class="fx-on">,否则首帧会先用错的状态渲染。
applyMotionFlag()

// 委托点击反馈；阅读和作答区域保持稳定。
installWaterFx()

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.mount('#app')
