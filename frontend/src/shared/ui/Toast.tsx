import Snackbar from '@mui/material/Snackbar'
import { Check, TriangleAlert } from 'lucide-react'

export interface ToastData {
  readonly id: number
  readonly message: string
  readonly tone: 'ok' | 'info' | 'error'
}

const DURATION = { ok: 3000, info: 3500, error: 9000 }

/** One notification at a time, in the bottom right corner. */
export function Toast({ toast, onClose }: { toast: ToastData | null; onClose: () => void }) {
  if (!toast) return null
  const isError = toast.tone === 'error'
  const Icon = isError ? TriangleAlert : Check
  return (
    <Snackbar
      key={toast.id}
      open
      autoHideDuration={DURATION[toast.tone]}
      onClose={(_event, reason) => reason !== 'clickaway' && onClose()}
      anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
      sx={{ bottom: { xs: 44 }, right: { xs: 16 } }}
      message={
        <span className="toast-line" role={isError ? 'alert' : 'status'}>
          <Icon size={16} className={isError ? 'bad' : 'ok'} />
          {toast.message}
        </span>
      }
      slotProps={{ content: { className: isError ? 'toast-error' : '' } }}
    />
  )
}
