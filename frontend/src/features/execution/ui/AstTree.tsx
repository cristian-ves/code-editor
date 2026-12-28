import { ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { indent } from '../../../shared/ui/indent'
import type { AstNode } from '../model/types'

/** Levels open on first show; deeper nodes start folded. */
const OPEN_DEPTH = 2

function AstBranch({ node, depth }: { node: AstNode; depth: number }) {
  const [open, setOpen] = useState(depth < OPEN_DEPTH)
  const leaf = node.children.length === 0
  return (
    <li>
      <button
        type="button"
        className="row ast-row"
        style={indent(depth)}
        aria-expanded={leaf ? undefined : open}
        onClick={() => !leaf && setOpen(!open)}
      >
        {leaf ? <span className="gap" /> : <ChevronRight className="chev" size={12} strokeWidth={2.2} />}
        <span className="name">{node.label}</span>
      </button>
      {!leaf && open && (
        <ul>
          {node.children.map((child, index) => (
            <AstBranch key={index} node={child} depth={depth + 1} />
          ))}
        </ul>
      )}
    </li>
  )
}

/** The AST as a foldable list, used when the server sends no image. */
export function AstTree({ root, label }: { root: AstNode; label: string }) {
  return (
    <ul className="tree ast-tree" aria-label={label}>
      <AstBranch node={root} depth={0} />
    </ul>
  )
}
