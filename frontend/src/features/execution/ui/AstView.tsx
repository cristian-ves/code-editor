import { useCallback, useState } from 'react'
import { MSG } from '../messages'
import type { CompileResponse } from '../model/types'
import { AstGraph } from './AstGraph'
import { AstTree } from './AstTree'

/** The tree drawn with Viz.js; if it cannot be drawn, the same tree as a foldable list. */
export function AstView({ result }: { result: CompileResponse }) {
  const [failedDot, setFailedDot] = useState<string | null>(null)
  const { ast, astDot } = result
  const onFailure = useCallback(() => setFailedDot(astDot), [astDot])

  if (!ast) return <p className="panel-empty">{MSG.noTree}</p>
  if (astDot && failedDot !== astDot) return <AstGraph dot={astDot} onFailure={onFailure} />
  return (
    <div className="ast-fallback">
      <p className="panel-note">{MSG.treeFallback}</p>
      <AstTree root={ast} label={MSG.astImage} />
    </div>
  )
}
