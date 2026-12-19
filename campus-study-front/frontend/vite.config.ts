import { fileURLToPath, URL } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import Components from 'unplugin-vue-components/vite'
import { NaiveUiResolver } from 'unplugin-vue-components/resolvers'

// 开发时把 /api 代理到网关；容器里由 nginx 完成同样的转发（见 nginx.conf）
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const gateway = env.VITE_GATEWAY_URL || 'http://localhost:8080'
  return {
    plugins: [
      vue(),
      Components({
        resolvers: [NaiveUiResolver()],
        dts: 'src/components.d.ts',
        dirs: [] // 自有组件显式 import，避免隐式依赖
      })
    ],
    resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
    server: {
      port: 5173,
      host: true,
      proxy: { '/api': { target: gateway, changeOrigin: true } }
    },
    build: {
      target: 'es2020',
      chunkSizeWarningLimit: 900,
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (id.includes('node_modules/three')) return 'three'
            if (id.includes('node_modules/echarts') || id.includes('node_modules/zrender')) return 'echarts'
            if (id.includes('node_modules/naive-ui') || id.includes('node_modules/vueuc') || id.includes('node_modules/@css-render')) return 'naive'
            if (id.includes('node_modules/vue') || id.includes('node_modules/pinia') || id.includes('node_modules/@vue')) return 'vue'
          }
        }
      }
    },
    test: { environment: 'node', include: ['tests/**/*.test.ts'] }
  }
})
