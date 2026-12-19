import type { StatsModel } from '@/utils/stats'
import { rateOf } from '@/utils/stats'
import { DAY, fmtHM, fmtMD, parts } from '@/utils/time'
import { AXIS, TOOLTIP } from './echarts'

/** 总览页与分析页共用的“使用率趋势”图 */
export function slotLabeler(m: StatsModel) {
  const short = m.to - m.from <= DAY
  return (s: number) => (short ? fmtHM(s) : `${fmtMD(s)} ${String(parts(s).hh).padStart(2, '0')}时`)
}

export function trendOption(mm: StatsModel): Record<string, unknown> {
  const colors = ['#d9b879', '#8eb9e9', '#b7a2e6', '#83c9a6']
  const label = slotLabeler(mm)
  const pctAt = (acc?: { o: number; c: number }) => (acc?.c ? +(rateOf(acc) * 100).toFixed(1) : null)
  const series: Record<string, unknown>[] = [
    {
      name: '全部',
      type: 'line',
      smooth: 0.25,
      showSymbol: false,
      lineStyle: { width: 2.5, color: colors[0] },
      itemStyle: { color: colors[0] },
      areaStyle: { color: 'rgba(217,184,121,0.12)' },
      data: mm.slots.map((s) => pctAt(mm.bySlot.get(s)))
    }
  ]
  ;[...mm.byBuildingSlot.entries()].forEach(([b, per], i) =>
    series.push({
      name: b,
      type: 'line',
      smooth: 0.25,
      showSymbol: false,
      lineStyle: { width: 1.6, color: colors[i + 1] },
      itemStyle: { color: colors[i + 1] },
      data: mm.slots.map((s) => pctAt(per.get(s)))
    })
  )
  return {
    animation: false,
    grid: { left: 44, right: 16, top: 36, bottom: 28 },
    legend: { top: 0, right: 0, textStyle: { color: '#9299a5' }, icon: 'roundRect', itemHeight: 3 },
    tooltip: { trigger: 'axis', ...TOOLTIP, valueFormatter: (v: number | null) => (v == null ? '—' : `${v}%`) },
    xAxis: { type: 'category', data: mm.slots.map(label), ...AXIS, boundaryGap: false },
    yAxis: { type: 'value', min: 0, max: 100, axisLabel: { ...AXIS.axisLabel, formatter: '{value}%' }, splitLine: AXIS.splitLine },
    series
  }
}
