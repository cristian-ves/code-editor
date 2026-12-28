import { Maximize, ZoomIn, ZoomOut } from 'lucide-react'
import { useCallback, useEffect, useRef, useState, type PointerEvent } from 'react'
import { TipButton } from '../../../shared/ui/TipButton'
import { loadViz } from '../data/vizLoader'
import { MSG } from '../messages'

const MIN_SCALE = 0.1
const MAX_SCALE = 4
const STEP = 1.25
/** Room left around the drawing when it is fitted to the panel. */
const FIT_MARGIN = 48

interface Size {
  readonly width: number
  readonly height: number
}

type Status = 'loading' | 'ready' | 'failed'

const clamp = (scale: number) => Math.min(MAX_SCALE, Math.max(MIN_SCALE, scale))

// The drawing is resized instead of transformed, so the scrollbars match what is visible.
function applySize(svg: SVGSVGElement, natural: Size, scale: number) {
  svg.setAttribute('width', `${natural.width * scale}`)
  svg.setAttribute('height', `${natural.height * scale}`)
}

/**
 * Draws a Graphviz DOT graph with Viz.js on a light card. The SVG element is inserted as a node, never as markup.
 * Buttons zoom in, out and fit; the view scrolls with the wheel or by dragging. onFailure runs when it cannot draw.
 */
export function AstGraph({ dot, onFailure }: { dot: string; onFailure: () => void }) {
  const viewportRef = useRef<HTMLDivElement>(null)
  const canvasRef = useRef<HTMLDivElement>(null)
  const svgRef = useRef<SVGSVGElement | null>(null)
  const dragRef = useRef<{ x: number; y: number; left: number; top: number } | null>(null)
  const [status, setStatus] = useState<Status>('loading')
  const [size, setSize] = useState<Size | null>(null)
  const [scale, setScale] = useState(1)

  const fitScale = useCallback((natural: Size) => {
    const viewport = viewportRef.current
    if (!viewport) return 1
    const width = (viewport.clientWidth - FIT_MARGIN) / natural.width
    const height = (viewport.clientHeight - FIT_MARGIN) / natural.height
    return clamp(Math.min(width, height))
  }, [])

  useEffect(() => {
    let cancelled = false
    loadViz()
      .then((viz) => {
        if (cancelled) return
        const svg = viz.renderSVGElement(dot)
        const box = svg.viewBox.baseVal
        const natural = { width: box.width || 1, height: box.height || 1 }
        // A large tree starts fitted to the panel; a small one keeps its natural size.
        const initial = Math.min(1, fitScale(natural))
        applySize(svg, natural, initial)
        canvasRef.current?.replaceChildren(svg)
        svgRef.current = svg
        setSize(natural)
        setScale(initial)
        setStatus('ready')
      })
      .catch((error: unknown) => {
        if (cancelled) return
        console.error('Failed to draw the AST', error)
        setStatus('failed')
        onFailure()
      })
    return () => {
      cancelled = true
    }
  }, [dot, fitScale, onFailure])

  useEffect(() => {
    if (svgRef.current && size) applySize(svgRef.current, size, scale)
  }, [scale, size])

  const onPointerDown = (event: PointerEvent<HTMLDivElement>) => {
    if (event.button !== 0) return
    const viewport = event.currentTarget
    dragRef.current = { x: event.clientX, y: event.clientY, left: viewport.scrollLeft, top: viewport.scrollTop }
    viewport.setPointerCapture(event.pointerId)
  }

  const onPointerMove = (event: PointerEvent<HTMLDivElement>) => {
    const drag = dragRef.current
    if (!drag) return
    event.currentTarget.scrollLeft = drag.left - (event.clientX - drag.x)
    event.currentTarget.scrollTop = drag.top - (event.clientY - drag.y)
  }

  const onPointerUp = () => {
    dragRef.current = null
  }

  const ready = status === 'ready'
  return (
    <div className="ast-graph">
      <div className="ast-toolbar">
        <TipButton label={MSG.zoomOut} icon={ZoomOut} disabled={!ready} onClick={() => setScale((s) => clamp(s / STEP))} />
        <span className="ast-zoom" aria-live="polite">
          {Math.round(scale * 100)}%
        </span>
        <TipButton label={MSG.zoomIn} icon={ZoomIn} disabled={!ready} onClick={() => setScale((s) => clamp(s * STEP))} />
        <TipButton label={MSG.zoomFit} icon={Maximize} disabled={!ready} onClick={() => size && setScale(fitScale(size))} />
        <span className="sp" />
        <span className="ast-hint">{status === 'loading' ? MSG.drawing : MSG.dragHint}</span>
      </div>
      <div
        className="ast-viewport"
        ref={viewportRef}
        tabIndex={0}
        aria-label={MSG.astImage}
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerUp}
        onPointerCancel={onPointerUp}
      >
        <div className="ast-canvas" ref={canvasRef} hidden={!ready} />
      </div>
    </div>
  )
}
