import type { ErrorMarker, SourceToken, TokenCategory } from './types'

// Pure helpers that turn text + tokens + errors into the colored lines the editor draws under its textarea.

export interface Segment {
  readonly text: string
  /** Null for text no token covers (spaces, or text typed after the last answer of the server). */
  readonly category: TokenCategory | null
  readonly squiggle: boolean
}

export interface LineView {
  readonly number: number
  readonly segments: readonly Segment[]
  readonly hasError: boolean
}

interface Range {
  readonly start: number
  readonly end: number
  readonly category: TokenCategory
}

/** Splits every token into ranges per line; a token that spans lines (a block comment) gives one range each. */
function rangesByLine(lines: readonly string[], tokens: readonly SourceToken[]): Map<number, Range[]> {
  const byLine = new Map<number, Range[]>()
  for (const token of tokens) {
    let line = token.line
    let start = token.column - 1
    let remaining = token.length
    while (remaining > 0 && line >= 1 && line <= lines.length) {
      const text = lines[line - 1]
      const end = Math.min(text.length, start + remaining)
      if (end > start) {
        const ranges = byLine.get(line) ?? []
        ranges.push({ start, end, category: token.category })
        byLine.set(line, ranges)
      }
      // What is left continues on the next line, after this line's break.
      remaining -= Math.max(0, text.length - start) + 1
      line += 1
      start = 0
    }
  }
  for (const ranges of byLine.values()) ranges.sort((a, b) => a.start - b.start)
  return byLine
}

function paint(text: string, ranges: readonly Range[]): Segment[] {
  const segments: Segment[] = []
  let cursor = 0
  for (const range of ranges) {
    const start = Math.max(range.start, cursor)
    if (start >= range.end) continue
    if (start > cursor) segments.push({ text: text.slice(cursor, start), category: null, squiggle: false })
    segments.push({ text: text.slice(start, range.end), category: range.category, squiggle: false })
    cursor = range.end
  }
  if (cursor < text.length) segments.push({ text: text.slice(cursor), category: null, squiggle: false })
  return segments
}

/** Marks the characters from..to (exclusive) with the wavy underline, splitting segments where needed. */
function underline(segments: readonly Segment[], from: number, to: number): Segment[] {
  const out: Segment[] = []
  let position = 0
  for (const segment of segments) {
    const a = position
    const b = position + segment.text.length
    position = b
    if (b <= from || a >= to) {
      out.push(segment)
      continue
    }
    const i = Math.max(from, a) - a
    const j = Math.min(to, b) - a
    if (i > 0) out.push({ ...segment, text: segment.text.slice(0, i) })
    out.push({ ...segment, text: segment.text.slice(i, j), squiggle: true })
    if (j < segment.text.length) out.push({ ...segment, text: segment.text.slice(j) })
  }
  return out
}

/** The token under the error column; with no token there, the single character at it (or the last one). */
function errorSpan(text: string, ranges: readonly Range[], column: number): [number, number] | null {
  if (text.length === 0) return null
  const index = column - 1
  const token = ranges.find((range) => index >= range.start && index < range.end)
  if (token) return [token.start, token.end]
  const start = Math.min(Math.max(index, 0), text.length - 1)
  return [start, start + 1]
}

export function buildLineModel(
  text: string,
  tokens: readonly SourceToken[],
  errors: readonly ErrorMarker[],
): LineView[] {
  const lines = text.split('\n')
  const byLine = rangesByLine(lines, tokens)
  const errorsByLine = new Map<number, ErrorMarker[]>()
  for (const error of errors) {
    errorsByLine.set(error.line, [...(errorsByLine.get(error.line) ?? []), error])
  }

  return lines.map((line, index) => {
    const number = index + 1
    const ranges = byLine.get(number) ?? []
    let segments = paint(line, ranges)
    const lineErrors = errorsByLine.get(number) ?? []
    for (const error of lineErrors) {
      const span = errorSpan(line, ranges, error.column)
      if (span) segments = underline(segments, span[0], span[1])
    }
    return { number, segments, hasError: lineErrors.length > 0 }
  })
}

/** Line and column (from 1) → offset in the text, kept inside the text. */
export function offsetOf(text: string, line: number, column: number): number {
  const lines = text.split('\n')
  const target = Math.min(Math.max(line, 1), lines.length)
  let offset = 0
  for (let i = 0; i < target - 1; i += 1) offset += lines[i].length + 1
  return offset + Math.min(Math.max(column - 1, 0), lines[target - 1].length)
}

/** Offset in the text → line and column, from 1. */
export function positionOf(text: string, offset: number): { line: number; column: number } {
  const before = text.slice(0, offset)
  return { line: before.split('\n').length, column: offset - before.lastIndexOf('\n') }
}
