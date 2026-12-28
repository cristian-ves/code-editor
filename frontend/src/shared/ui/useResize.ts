import { useCallback, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react'

const MIN = 120
const STEP = 24

const clamp = (value: number) => Math.max(MIN, Math.min(value, window.innerHeight - 300))

/** Horizontal splitter: dragging up makes the bottom panel taller. The max keeps the upper area usable. */
export function useResize(initial: number) {
  const [height, setHeight] = useState(initial)
  const drag = useRef<{ startY: number; startHeight: number } | null>(null)

  const onPointerDown = useCallback(
    (event: PointerEvent<HTMLElement>) => {
      drag.current = { startY: event.clientY, startHeight: height }
      event.currentTarget.setPointerCapture(event.pointerId)
    },
    [height],
  )

  const onPointerMove = useCallback((event: PointerEvent<HTMLElement>) => {
    const start = drag.current
    if (start) setHeight(clamp(start.startHeight - (event.clientY - start.startY)))
  }, [])

  const onPointerUp = useCallback(() => {
    drag.current = null
  }, [])

  const onKeyDown = useCallback((event: KeyboardEvent<HTMLElement>) => {
    if (event.key === 'ArrowUp') setHeight((value) => clamp(value + STEP))
    else if (event.key === 'ArrowDown') setHeight((value) => clamp(value - STEP))
    else return
    event.preventDefault()
  }, [])

  return { height, handlers: { onPointerDown, onPointerMove, onPointerUp, onKeyDown } }
}
