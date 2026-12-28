import { useEffect, useRef } from 'react'

interface Shortcuts {
  /** Ctrl/Cmd+Enter. */
  onRun: () => void
  /** Ctrl/Cmd+S; the browser's "save page" never opens. */
  onSave: () => void
}

/** Global keyboard shortcuts. The listener is attached once and always calls the latest handlers. */
export function useShortcuts(shortcuts: Shortcuts) {
  const handlers = useRef(shortcuts)
  useEffect(() => {
    handlers.current = shortcuts
  })

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return
      if (event.key === 'Enter') {
        event.preventDefault()
        handlers.current.onRun()
      } else if (event.key.toLowerCase() === 's') {
        event.preventDefault()
        handlers.current.onSave()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])
}
