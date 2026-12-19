import { createDiscreteApi, darkTheme } from 'naive-ui'
import { themeOverrides } from '@/theme/naive'

/** 在 store / http 等非组件代码里也能弹提示 */
export const { message, dialog } = createDiscreteApi(['message', 'dialog'], {
  configProviderProps: { theme: darkTheme, themeOverrides },
  messageProviderProps: { placement: 'top', duration: 2600, containerStyle: { top: '84px' } }
})
