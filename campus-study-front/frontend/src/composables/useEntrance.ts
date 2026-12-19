import { animate, stagger } from 'animejs'

const prefersReducedMotion = () =>
  typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

function clearInline(els: HTMLElement[]) {
  for (const el of els) {
    el.style.opacity = ''
    el.style.transform = ''
  }
}

/**
 * 入场动画：依次淡入并上浮。
 * 有 [data-animate] 子元素时动画它们（交错），否则动画根元素的第一个子元素（整页切换时用）。
 * 动画结束后清除内联样式，避免 transform 长期存在影响页面内 fixed 元素定位。
 */
export function animateEntrance(root: HTMLElement | null) {
  if (!root || prefersReducedMotion()) return
  const marked = root.querySelectorAll<HTMLElement>('[data-animate]')
  const firstChild = root.firstElementChild instanceof HTMLElement ? root.firstElementChild : null
  const els = marked.length ? [...marked] : firstChild ? [firstChild] : [root]
  animate(els, {
    opacity: [0, 1],
    translateY: [14, 0],
    duration: 550,
    delay: stagger(60),
    ease: 'outCubic',
    onComplete: () => clearInline(els)
  })
}

/** 楼栋切换时地图+侧栏整体淡入的过渡动画。 */
export function animateSwitch(el: HTMLElement | null) {
  if (!el || prefersReducedMotion()) return
  animate(el, {
    opacity: [0.35, 1],
    translateY: [8, 0],
    duration: 360,
    ease: 'outCubic',
    onComplete: () => clearInline([el])
  })
}
