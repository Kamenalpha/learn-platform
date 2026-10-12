# 前端工程

Vue 3 + Vite。独立安装、测试和构建，输出 `dist/`，通过 HTTP `/api` 调用后端。

在本目录执行：

```powershell
npm ci
npm test
npm run dev
npm run build
```

开发地址 `http://localhost:5174`；Vite 把 `/api` 代理到后端 `http://localhost:8080`。
`npm run dev:mock` 可预览 mock 页面。生产把 `dist/` 发布给 Nginx，代理配置在 `deploy/server/nginx.conf`。

```text
src/
  views/ components/ layout/    页面与界面组件
  api/                         system/course/knowledge/learning/project/
                               exam/community/chat/news/admin 各域接口
    index.js                   统一 api 导出，保持页面调用方式
  router/ store/               路由与登录状态
  directives/                  v-reveal 滚动揭示、v-text-reveal 逐字显影
  utils/                       请求、引用与动效（开关/卡片转场/点击气泡/卡片聚光）等公共工具
  styles.css motion.css        设计系统；转场、过渡与微交互
tests/ scripts/                前端检查
```

接口只在对应业务文件维护；HTTP 认证和错误处理复用 `utils/request.js`，SSE 位于 `api/chat.js`。
页面转场与过渡动效集中在 `motion.css` 与 `directives/`，统一受右上角「动效」开关和系统"减少动态效果"控制，关闭时元素直接处于最终状态。
数据库与模型凭据由后端环境配置，前端不存放这些凭据。
工程归属见 [工程结构说明](../docs/开发/工程结构说明.md)，修改流程见 [项目规范](../docs/开发/项目规范.md)。
