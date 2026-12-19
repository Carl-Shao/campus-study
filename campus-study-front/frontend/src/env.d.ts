/// <reference types="vite/client" />

declare module '*.vue' {
  import type { DefineComponent } from 'vue'
  const component: DefineComponent<Record<string, unknown>, Record<string, unknown>, unknown>
  export default component
}

interface ImportMetaEnv {
  /** 接口前缀，默认 /api（开发由 Vite 代理，生产由 nginx 转发到网关） */
  readonly VITE_API_BASE?: string
  readonly VITE_GATEWAY_URL?: string
}
