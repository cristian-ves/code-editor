import type { ReactNode } from 'react'
import { MSG } from '../messages'

export interface Column<T> {
  readonly header: string
  readonly cell: (row: T) => ReactNode
  /** Code-like values (names, types) use the code font; numbers align right. */
  readonly kind?: 'code' | 'num'
}

/** Read-only table with a sticky header. */
export function ResultTable<T>({
  columns,
  rows,
  label,
  rowClass,
}: {
  columns: readonly Column<T>[]
  rows: readonly T[]
  label: string
  rowClass?: (row: T) => string | undefined
}) {
  if (rows.length === 0) return <p className="panel-empty">{MSG.emptyTable}</p>
  return (
    <table className="rtable" aria-label={label}>
      <thead>
        <tr>
          {columns.map((column) => (
            <th key={column.header} className={column.kind}>
              {column.header}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {rows.map((row, index) => (
          <tr key={index} className={rowClass?.(row)}>
            {columns.map((column) => (
              <td key={column.header} className={column.kind}>
                {column.cell(row)}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  )
}
