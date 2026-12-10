import IconButton from '@mui/material/IconButton'
import Tooltip from '@mui/material/Tooltip'
import type { LucideIcon } from 'lucide-react'
import type { MouseEvent } from 'react'

interface TipButtonProps {
  label: string
  icon: LucideIcon
  onClick: (event: MouseEvent<HTMLButtonElement>) => void
  disabled?: boolean
}

/** Icon button with the shared tooltip; the span lets the tooltip show on a disabled button too. */
export function TipButton({ label, icon: Icon, onClick, disabled = false }: TipButtonProps) {
  return (
    <Tooltip title={label} placement="bottom">
      <span>
        <IconButton aria-label={label} onClick={onClick} disabled={disabled}>
          <Icon size={16} strokeWidth={1.9} />
        </IconButton>
      </span>
    </Tooltip>
  )
}
