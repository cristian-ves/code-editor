import { useEffect, useRef } from 'react'

interface Shortcuts {
  /** Ctrl/Cmd+Enter. */
  onRun: () => void
  /** Ctrl/Cmd+S; the browser's "save page" never opens. */
  onSave: () => void
  /** Ctrl/Cmd+Shift+S. */
  onSaveAll: () => void
}

/** Global keyboard shortcuts. The listener is attached once and always calls the latest handlers. */
export function useShortcuts(shortcuts: Shortcuts) {
  const handlers = useRef(shortcuts)
  useEffect(() => {
    handlers.current = shortcuts
  })

  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (!(event.ctrlKey || event.metaKey) || event.altKey) return
      if (event.key === 'Enter' && !event.shiftKey) {
        event.preventDefault()
        handlers.current.onRun()
      } else if (event.key.toLowerCase() === 's') {
        event.preventDefault()
        if (event.shiftKey) handlers.current.onSaveAll()
        else handlers.current.onSave()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [])
}
