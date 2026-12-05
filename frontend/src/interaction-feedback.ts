const interactiveSelector = [
  'button',
  'a[href]',
  'summary',
  'label',
  'input:not([type="hidden"])',
  'select',
  'textarea',
  '[role="button"]',
].join(', ')

function targetFrom(event: Event): HTMLElement | null {
  const source = event.target
  if (!(source instanceof Element)) return null
  const target = source.closest<HTMLElement>(interactiveSelector)
  if (!target || target.matches(':disabled, [aria-disabled="true"]')) return null
  // The Inspiration notebook's top-level tab uses a persistent filled state as
  // its only affordance, so it intentionally has no transient click animation.
  if (target.matches('a[href="/inspirations"]') && target.closest('.site-nav')) return null
  return target
}

/**
 * Gives every native and router-driven control the same immediate acknowledgement.
 * This deliberately listens in the capture phase, so page-specific click handlers
 * do not need to opt in and continue to own their business state.
 */
export function installInteractionFeedback(): void {
  let pressed: HTMLElement | null = null
  let releaseTimer: number | undefined

  const release = () => {
    if (pressed) pressed.classList.remove('is-pressing')
    pressed = null
  }

  document.addEventListener('pointerdown', (event) => {
    release()
    const target = targetFrom(event)
    if (!target) return
    pressed = target
    target.classList.add('interaction-feedback-target', 'is-pressing')
  }, true)

  document.addEventListener('pointerup', release, true)
  document.addEventListener('pointercancel', release, true)
  document.addEventListener('click', (event) => {
    const target = targetFrom(event)
    if (!target) return
    target.classList.add('interaction-feedback-target', 'interaction-confirmed')
    window.clearTimeout(releaseTimer)
    releaseTimer = window.setTimeout(() => target.classList.remove('interaction-confirmed'), 460)
  }, true)
}
