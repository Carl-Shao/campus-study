/**
 * 信用规则（对应后端 user 服务的 CreditPolicy）。
 * 用于“规则说明 / 下次违约扣多少 / 还能违约几次”的提示；实际扣分以服务端账本为准。
 */
export const INITIAL_CREDIT = 100
export const BLACKLIST_BELOW = 60
export const PENALTY_STEPS = [10, 15, 20] as const

/** 在已连续违约 n 次的基础上，下一次违约的扣分 */
export function nextPenalty(consecutiveNoShows: number): number {
  const next = consecutiveNoShows + 1
  return PENALTY_STEPS[Math.min(next, PENALTY_STEPS.length) - 1]
}

/** 如果继续连续违约，第几次会被拉黑；已被拉黑返回 0；永远不会返回 null（信用分有下限） */
export function violationsUntilBlocked(credit: number, consecutiveNoShows: number): number {
  if (credit < BLACKLIST_BELOW) return 0
  let c = credit
  let n = consecutiveNoShows
  let times = 0
  while (c >= BLACKLIST_BELOW && times < 20) {
    n += 1
    c = Math.max(0, c - PENALTY_STEPS[Math.min(n, PENALTY_STEPS.length) - 1])
    times += 1
  }
  return times
}

export type CreditLevel = 'good' | 'warn' | 'danger'
export function creditLevel(credit: number, blocked: boolean): CreditLevel {
  if (blocked || credit < BLACKLIST_BELOW) return 'danger'
  if (credit < 80) return 'warn'
  return 'good'
}

export const CREDIT_COLOR: Record<CreditLevel, string> = {
  good: '#83c9a6',
  warn: '#e69a4a',
  danger: '#c8707a'
}
