import { createApp } from 'vue'
import { createPinia } from 'pinia'
import {
  ElAlert, ElAvatar, ElButton, ElCard, ElCheckbox, ElCheckboxGroup, ElCol,
  ElDatePicker, ElDescriptions, ElDescriptionsItem, ElDialog, ElDivider, ElDrawer,
  ElDropdown, ElDropdownItem, ElDropdownMenu, ElEmpty, ElForm, ElFormItem, ElIcon,
  ElInput, ElInputNumber, ElMain, ElOption, ElPagination, ElRadio, ElRadioGroup,
  ElRow, ElSelect, ElSlider, ElSpace, ElSwitch, ElTabPane, ElTable, ElTableColumn,
  ElTabs, ElTag, ElTooltip, ElTree, ElLoading, provideGlobalConfig
} from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'

import App from './App.vue'
import router from './router'
import { installMotionDirectives } from './directives/motion'
import './styles.css'
import './motion.css'
import { installWaterFx } from './utils/waterFx'
import { installSpotlightFx } from './utils/spotlightFx'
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
// 可点击卡片的指针聚光。
installSpotlightFx()

const app = createApp(App)

app.use(createPinia())
app.use(router)
installMotionDirectives(app)
// 当前模板使用的组件；图标由所在组件本地导入，动态 :is 也直接使用组件对象。
for (const component of [
  ElAlert, ElAvatar, ElButton, ElCard, ElCheckbox, ElCheckboxGroup, ElCol,
  ElDatePicker, ElDescriptions, ElDescriptionsItem, ElDialog, ElDivider, ElDrawer,
  ElDropdown, ElDropdownItem, ElDropdownMenu, ElEmpty, ElForm, ElFormItem, ElIcon,
  ElInput, ElInputNumber, ElMain, ElOption, ElPagination, ElRadio, ElRadioGroup,
  ElRow, ElSelect, ElSlider, ElSpace, ElSwitch, ElTabPane, ElTable, ElTableColumn,
  ElTabs, ElTag, ElTooltip, ElTree
]) app.component(component.name, component)
// ElMain 等子组件的 install 是空函数，显式注册保证独立使用；Loading 是指令插件。
app.use(ElLoading)
provideGlobalConfig({ locale: zhCn }, app, true)

app.mount('#app')
