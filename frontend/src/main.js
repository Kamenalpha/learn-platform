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
import { installRipple } from './utils/ripple'

// mock 演示模式:npm run dev:mock 启用时,用内置示例数据代替后端接口(用于预览/截图)
if (import.meta.env.MODE === 'mock') {
  import('./mock-dev')
}

// 全站点击反馈(水波涟漪 + 按压脉冲):事件委托,挂在 document 上
installRipple()

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.mount('#app')
