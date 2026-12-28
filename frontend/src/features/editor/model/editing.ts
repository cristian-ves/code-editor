import type { KeyboardEvent } from 'react'
import type { EditorLanguage } from './types'

const INDENT = '    '

/** A line ending like this opens an indented block, so Enter adds one level after it. */
const BLOCK_OPENERS: Record<EditorLanguage, RegExp> = {
  y: /(:|\bentonces|\bhacer|\bcontrario)$/,
  zetariano: /\{$/,
  pig: /\{$/,
}

/**
 * Inserts text at the selection through execCommand, so the browser's undo (Ctrl+Z) keeps working; setRangeText is
 * the fallback where execCommand is not available.
 */
function insert(textarea: HTMLTextAreaElement, text: string): void {
  textarea.focus()
  if (document.execCommand('insertText', false, text)) return
  textarea.setRangeText(text, textarea.selectionStart, textarea.selectionEnd, 'end')
  textarea.dispatchEvent(new Event('input', { bubbles: true }))
}

/** Tab inserts four spaces; Enter keeps the indentation of the line and adds a level after a block opener. */
export function handleEditorKey(event: KeyboardEvent<HTMLTextAreaElement>, language: EditorLanguage | null): void {
  if (event.ctrlKey || event.metaKey || event.altKey || event.nativeEvent.isComposing) return
  const textarea = event.currentTarget

  if (event.key === 'Tab' && !event.shiftKey) {
    event.preventDefault()
    insert(textarea, INDENT)
    return
  }

  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    const before = textarea.value.slice(0, textarea.selectionStart)
    const line = before.slice(before.lastIndexOf('\n') + 1)
    const indent = /^[ \t]*/.exec(line)?.[0] ?? ''
    const opens = language !== null && BLOCK_OPENERS[language].test(line.trimEnd())
    insert(textarea, `\n${indent}${opens ? INDENT : ''}`)
  }
}
