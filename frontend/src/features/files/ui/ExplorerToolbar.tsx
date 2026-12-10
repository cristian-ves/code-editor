import { Download, FilePlus, FolderPlus, Upload } from 'lucide-react'
import type { MouseEvent } from 'react'
import { TipButton } from '../../../shared/ui/TipButton'
import { MSG } from '../messages'

interface ExplorerToolbarProps {
  /** Where new files go, as shown to the user ("modelos/" or "la raíz"). */
  targetText: string
  onNewFile: () => void
  onNewFolder: () => void
  onOpenDisk: (event: MouseEvent<HTMLButtonElement>) => void
  onDownloadProject: () => void
}

/** Header of the explorer pane with its action buttons. */
export function ExplorerToolbar({ targetText, onNewFile, onNewFolder, onOpenDisk, onDownloadProject }: ExplorerToolbarProps) {
  return (
    <div className="pane-h">
      {MSG.explorer}
      <div className="acts">
        <TipButton label={MSG.newFileIn(targetText)} icon={FilePlus} onClick={onNewFile} />
        <TipButton label={MSG.newFolderIn(targetText)} icon={FolderPlus} onClick={onNewFolder} />
        <TipButton label={MSG.openFromDisk} icon={Upload} onClick={onOpenDisk} />
        <TipButton label={MSG.downloadProjectZip} icon={Download} onClick={onDownloadProject} />
      </div>
    </div>
  )
}
