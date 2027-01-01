import type { KeyboardEvent } from 'react'
import { MSG } from '../messages'
import type { CompileError, CompileResponse, QuadrupleRow, ResultTab, SymbolRow, TypeRow } from '../model/types'
import { useExecution } from '../state/executionContext'
import { AstView } from './AstView'
import { ConsoleView } from './ConsoleView'
import { ErrorList } from './ErrorList'
import { GeneratedCodeView } from './GeneratedCodeView'
import { ResultTable, type Column } from './ResultTable'

const TABS: readonly ResultTab[] = ['ast', 'symbols', 'types', 'quadruples', 'c', 'riscv', 'console', 'errors']

const SYMBOL_COLUMNS: readonly Column<SymbolRow>[] = [
  { header: MSG.columns.name, cell: (row) => row.name, kind: 'code' },
  { header: MSG.columns.category, cell: (row) => row.category },
  { header: MSG.columns.type, cell: (row) => row.type, kind: 'code' },
  { header: MSG.columns.scope, cell: (row) => row.scope, kind: 'code' },
  { header: MSG.columns.line, cell: (row) => row.line, kind: 'num' },
  { header: MSG.columns.column, cell: (row) => row.column, kind: 'num' },
]

const TYPE_COLUMNS: readonly Column<TypeRow>[] = [
  { header: MSG.columns.name, cell: (row) => row.name, kind: 'code' },
  { header: MSG.columns.category, cell: (row) => row.category },
  { header: MSG.columns.detail, cell: (row) => row.detail },
]

const QUADRUPLE_COLUMNS: readonly Column<QuadrupleRow>[] = [
  { header: MSG.columns.index, cell: (row) => row.index, kind: 'num' },
  { header: MSG.columns.op, cell: (row) => row.op, kind: 'code' },
  { header: MSG.columns.arg1, cell: (row) => row.arg1, kind: 'code' },
  { header: MSG.columns.arg2, cell: (row) => row.arg2, kind: 'code' },
  { header: MSG.columns.result, cell: (row) => row.result, kind: 'code' },
]

/** Function limits and labels stand out from the other instructions. */
function quadrupleClass({ op }: QuadrupleRow): string | undefined {
  if (op === 'func' || op === 'endfunc') return 'quad-func'
  return op === 'label' ? 'quad-label' : undefined
}

/** Tree and tables of the last run. The errors tab is drawn apart, since it also follows the typing. */
function TabBody({ tab, result, onRun }: { tab: Exclude<ResultTab, 'errors'>; result: CompileResponse; onRun: () => void }) {
  switch (tab) {
    case 'ast':
      return <AstView result={result} />
    case 'symbols':
      return result.symbols ? (
        <ResultTable columns={SYMBOL_COLUMNS} rows={result.symbols} label={MSG.tabs.symbols} />
      ) : (
        <p className="panel-empty">{MSG.noTable}</p>
      )
    case 'types':
      return result.types ? (
        <ResultTable columns={TYPE_COLUMNS} rows={result.types} label={MSG.tabs.types} />
      ) : (
        <p className="panel-empty">{MSG.noTable}</p>
      )
    case 'quadruples':
      return result.errors.length === 0 ? (
        <ResultTable
          columns={QUADRUPLE_COLUMNS}
          rows={result.quadruples}
          label={MSG.tabs.quadruples}
          rowClass={quadrupleClass}
        />
      ) : (
        <p className="panel-empty">{MSG.noQuadruples}</p>
      )
    case 'c':
    case 'riscv':
      return <GeneratedCodeView result={result} target={tab} />
    case 'console':
      return <ConsoleView result={result} onRun={onRun} />
  }
}

/** Bottom panel: the tree and tables of the last run, and the newest errors (from the run or from typing). */
export function ResultsPanel({ onJump, onRun }: { onJump: (error: CompileError) => void; onRun: () => void }) {
  const { state, actions } = useExecution()
  const { result, live, tab } = state

  // Arrow keys move between tabs, as in a native tab strip.
  const onKeyDown = (event: KeyboardEvent<HTMLButtonElement>) => {
    const step = event.key === 'ArrowRight' ? 1 : event.key === 'ArrowLeft' ? -1 : 0
    if (step === 0) return
    event.preventDefault()
    const next = TABS[(TABS.indexOf(tab) + step + TABS.length) % TABS.length]
    actions.showTab(next)
    event.currentTarget.parentElement?.querySelector<HTMLButtonElement>(`[data-tab-id="${next}"]`)?.focus()
  }

  return (
    <section className="bottom" aria-label={MSG.results} aria-busy={state.status === 'running'}>
      <div className="ptabs" role="tablist" aria-label={MSG.results}>
        {TABS.map((id) => (
          <button
            key={id}
            type="button"
            className="ptab"
            role="tab"
            data-tab-id={id}
            aria-selected={tab === id}
            aria-controls="results-panel"
            tabIndex={tab === id ? 0 : -1}
            onClick={() => actions.showTab(id)}
            onKeyDown={onKeyDown}
          >
            {MSG.tabs[id]}
            {id === 'errors' && live && live.errors.length > 0 && <span className="count">{live.errors.length}</span>}
          </button>
        ))}
        <span className="sp" />
        {tab === 'errors' && live ? (
          <span className="ptabs-info">{MSG.liveOf(live.entry, live.status)}</span>
        ) : (
          result && state.entry && <span className="ptabs-info">{MSG.resultOf(state.entry, result.language)}</span>
        )}
      </div>
      <div className="pbody" id="results-panel" role="tabpanel" key={tab}>
        {tab === 'errors' && live ? (
          <ErrorList errors={live.errors} onJump={onJump} />
        ) : tab !== 'errors' && result ? (
          <TabBody tab={tab} result={result} onRun={onRun} />
        ) : (
          <p className="panel-empty">{state.status === 'running' ? MSG.waiting : MSG.idle}</p>
        )}
      </div>
    </section>
  )
}
