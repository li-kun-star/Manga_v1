const STAGGER_MS = 28
const STAGGER_LIMIT = 7
const HEADER_OFFSET = 84

export function landStyle(index) {
  const step = Math.min(Math.max(Number(index) || 0, 0), STAGGER_LIMIT)
  return { '--land-delay': `${step * STAGGER_MS}ms` }
}

export function scrollListTo(element, offset = HEADER_OFFSET) {
  if (!element) return
  const reduce = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  const top = element.getBoundingClientRect().top + window.scrollY - offset
  window.scrollTo({ top: Math.max(0, top), behavior: reduce ? 'auto' : 'smooth' })
}
