import type { Viz } from '@viz-js/viz'

let pending: Promise<Viz> | null = null

/**
 * The Graphviz (WebAssembly) instance, created once. The module is imported on the first call, so it stays out of
 * the initial bundle; a failed load is forgotten so that the next call tries again.
 */
export function loadViz(): Promise<Viz> {
  pending ??= import('@viz-js/viz')
    .then((module) => module.instance())
    .catch((error: unknown) => {
      pending = null
      throw error
    })
  return pending
}
