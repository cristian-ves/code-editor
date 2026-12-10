import Menu from '@mui/material/Menu'
import MenuItem from '@mui/material/MenuItem'
import { useRef, type InputHTMLAttributes } from 'react'
import { MSG } from '../messages'
import type { DiskKind } from '../state/filesContext'

const KINDS: readonly { kind: DiskKind; label: string; input: InputHTMLAttributes<HTMLInputElement> }[] = [
  { kind: 'files', label: MSG.menu.openFiles, input: { multiple: true, accept: '.pig,.y,.z' } },
  // webkitdirectory is not in React's input types; the spread passes it to the DOM as is.
  { kind: 'folder', label: MSG.menu.openFolder, input: { webkitdirectory: '' } as InputHTMLAttributes<HTMLInputElement> },
  { kind: 'zip', label: MSG.menu.openZip, input: { accept: '.zip' } },
]

interface DiskOpenMenuProps {
  anchorEl: HTMLElement | null
  onClose: () => void
  onPick: (kind: DiskKind, files: File[]) => void
}

/** The "Open from disk" menu and the hidden file inputs behind it. */
export function DiskOpenMenu({ anchorEl, onClose, onPick }: DiskOpenMenuProps) {
  const files = useRef<HTMLInputElement>(null)
  const folder = useRef<HTMLInputElement>(null)
  const zip = useRef<HTMLInputElement>(null)
  const inputs = { files, folder, zip }

  return (
    <>
      <Menu open={anchorEl !== null} anchorEl={anchorEl} onClose={onClose}>
        {KINDS.map(({ kind, label }) => (
          <MenuItem
            key={kind}
            onClick={() => {
              onClose()
              inputs[kind].current?.click()
            }}
          >
            {label}
          </MenuItem>
        ))}
      </Menu>
      {KINDS.map(({ kind, input }) => (
        <input
          key={kind}
          ref={inputs[kind]}
          type="file"
          hidden
          {...input}
          onChange={(event) => {
            // The FileList is live: copy it before resetting the input or the files vanish during the async read.
            const picked = Array.from(event.target.files ?? [])
            event.target.value = ''
            if (picked.length > 0) onPick(kind, picked)
          }}
        />
      ))}
    </>
  )
}
