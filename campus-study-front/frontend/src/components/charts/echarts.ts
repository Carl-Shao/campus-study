import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, HeatmapChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent, VisualMapComponent, MarkLineComponent } from 'echarts/components'

use([CanvasRenderer, BarChart, HeatmapChart, LineChart, GridComponent, LegendComponent, TooltipComponent, VisualMapComponent, MarkLineComponent])

export const AXIS = {
  axisLine: { lineStyle: { color: '#353c46' } },
  axisTick: { show: false },
  axisLabel: { color: '#9299a5', fontSize: 11 },
  splitLine: { lineStyle: { color: '#232830' } }
}

export const TOOLTIP = {
  backgroundColor: '#11161df2',
  borderColor: '#555e6a',
  textStyle: { color: '#c3c7ce', fontSize: 12 },
  extraCssText: 'border-radius:8px;box-shadow:0 10px 30px #0008;'
}

/** tooltip 里拼 HTML 的值都要转义（ECharts 旧版本存在 tooltip XSS 通告） */
export const esc = (s: unknown) =>
  String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!)
