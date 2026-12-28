import { useEffect, useMemo, useRef, useState, type SyntheticEvent } from 'react'
import { handleEditorKey } from '../model/editing'
import { buildLineModel, offsetOf, positionOf } from '../model/lineModel'
import type { EditorLanguage, ErrorMarker, Reveal, SourceToken } from '../model/types'

/** Must match the line height of .code in the stylesheet. */
const LINE_HEIGHT = 23

interface CodeEditorProps {
  /** Accessible name, e.g. the file name. */
  label: string
  value: string
  language: EditorLanguage | null
  tokens: readonly SourceToken[]
  errors: readonly ErrorMarker[]
  reveal: Reveal | null
  /** Called once the reveal request has been carried out, so the parent can drop it. */
  onRevealed: () => void
  onChange: (text: string) => void
}

/**
 * A transparent textarea on top of a layer of colored lines. The colors come from the server's tokens and the marks
 * from the compiler's errors; the editor itself recognizes no language. Give it a key per file so that each file
 * starts with its own cursor and scroll.
 */
export function CodeEditor(props: CodeEditorProps) {
  const { label, value, language, tokens, errors, reveal, onRevealed, onChange } = props
  const scrollRef = useRef<HTMLDivElement>(null)
  const areaRef = useRef<HTMLTextAreaElement>(null)
  const handledReveal = useRef<number | null>(null)
  const [currentLine, setCurrentLine] = useState(1)

  const lines = useMemo(() => buildLineModel(value, tokens, errors), [value, tokens, errors])

  const syncCursor = (textarea: HTMLTextAreaElement) => {
    setCurrentLine(positionOf(textarea.value, textarea.selectionStart).line)
  }

  // Each reveal request is handled once: cursor at the position, line about a third from the top.
  useEffect(() => {
    const textarea = areaRef.current
    const scroller = scrollRef.current
    if (!reveal || !textarea || !scroller || handledReveal.current === reveal.nonce) return
    handledReveal.current = reveal.nonce
    const offset = offsetOf(textarea.value, reveal.line, reveal.column)
    textarea.focus({ preventScroll: true })
    textarea.setSelectionRange(offset, offset)
    scroller.scrollTop = Math.max(0, (reveal.line - 1) * LINE_HEIGHT - scroller.clientHeight / 3)
    setCurrentLine(positionOf(textarea.value, offset).line)
    onRevealed()
  }, [reveal, onRevealed])

  const onSelect = (event: SyntheticEvent<HTMLTextAreaElement>) => syncCursor(event.currentTarget)

  return (
    <div className="editor" ref={scrollRef}>
      <div className="code" onMouseDown={(event) => event.target !== areaRef.current && areaRef.current?.focus()}>
        {lines.map((line) => (
          <div key={line.number} className={`l${line.number === currentLine ? ' cur' : ''}${line.hasError ? ' err' : ''}`}>
            <span className="n">{line.number}</span>
            <span className="tx">
              {line.segments.map((segment, index) => (
                <span
                  key={index}
                  className={[segment.category && `tok-${segment.category}`, segment.squiggle && 'tok-sq']
                    .filter(Boolean)
                    .join(' ')}
                >
                  {segment.text}
                </span>
              ))}
            </span>
          </div>
        ))}
        <textarea
          ref={areaRef}
          value={value}
          spellCheck={false}
          autoCapitalize="off"
          autoComplete="off"
          autoCorrect="off"
          wrap="off"
          aria-label={label}
          onChange={(event) => {
            onChange(event.target.value)
            syncCursor(event.target)
          }}
          onSelect={onSelect}
          onKeyDown={(event) => handleEditorKey(event, language)}
        />
      </div>
    </div>
  )
}
