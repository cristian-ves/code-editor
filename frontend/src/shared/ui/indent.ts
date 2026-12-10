import type { CSSProperties } from 'react'

/** Inline style that sets the --d custom property the tree rows use for their indentation. */
export function indent(depth: number): CSSProperties {
  return { '--d': depth } as CSSProperties
}
