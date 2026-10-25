import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发环境将 /api 代理到后端 8080,避免跨域
export default defineConfig({
  plugins: [vue()],
  build: {
    // 警告线校准依据: element-plus 35 个组件在 main.js 手动注册, 实测入口基线约 668kB
    // (vendor-vue 分出后), 500kB 默认线对此架构恒报已知现状, 反而掩盖新劣化。
    // 根治需改为 unplugin 按需自动导入(涉及全量 CSS 与主题覆盖回归, 记入优化方案阶段 3 候选)。
    chunkSizeWarningLimit: 700,
    rollupOptions: {
      output: {
        // 第三方大件独立分包: 变更极少可长期缓存, 业务代码改动不使 vendor 哈希变化。
        // element-plus/echarts 不强制合并——整包合并会把懒加载页面才用的模块拉进
        // 首屏同步依赖(实测 953kB 净负优化), 保持 rollup 默认拆分。
        manualChunks: {
          'vendor-vue': ['vue', 'vue-router', 'pinia']
        }
      }
    }
  },
  server: {
    port: 5174,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
