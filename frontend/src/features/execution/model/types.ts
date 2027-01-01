// Shapes of POST /api/compile. Field names follow the API; labels inside them come already in Spanish.

export interface SourceFile {
  readonly path: string
  readonly content: string
}

export interface CompileRequest {
  /** Path of the file to run; it must be one of files. */
  readonly entry: string
  /** Every file of the workspace, so the compiler can resolve imports. */
  readonly files: readonly SourceFile[]
}

/** What a program can be executed as: C compiled with gcc, or RISC-V in the RARS simulator. */
export type RunTarget = 'c' | 'riscv'

export const TARGETS: Readonly<Record<RunTarget, { label: string; extension: string }>> = {
  c: { label: 'C', extension: '.c' },
  riscv: { label: 'RISC-V', extension: '.s' },
}

export interface RunRequest extends CompileRequest {
  /** What the program reads, one value per line. */
  readonly input: string
  readonly target: RunTarget
}

/** Result of POST /api/run. */
export interface RunResponse {
  readonly status:
    | 'ok'
    | 'library'
    | 'compile_error'
    | 'gcc_error'
    | 'rars_error'
    | 'runtime_error'
    | 'timeout'
    | 'output_limit'
  /** What the program printed, even if it was stopped. */
  readonly output: string
  /** Explanation for the user; empty when status is ok. */
  readonly message: string
  readonly exitCode: number | null
}

/** Result of POST /api/diagnostics: only the errors, for marking the editor while the user types. */
export interface DiagnosticsResponse {
  readonly errors: readonly CompileError[]
}

export interface CompileError {
  readonly phase: string
  readonly message: string
  readonly line: number
  readonly column: number
  /** Workspace path of the imported file that has the error; empty for the file that was compiled. */
  readonly file: string
}

export interface AstNode {
  readonly label: string
  readonly children: readonly AstNode[]
}

export interface SymbolRow {
  readonly name: string
  readonly category: string
  readonly type: string
  readonly scope: string
  readonly line: number
  readonly column: number
}

export interface TypeRow {
  readonly name: string
  readonly category: string
  readonly detail: string
}

/** A three-address instruction; unused fields are empty strings. */
export interface QuadrupleRow {
  readonly index: number
  readonly op: string
  readonly arg1: string
  readonly arg2: string
  readonly result: string
}

/**
 * ast, astDot, symbols and types are null after lexical or syntax errors. astDot is the tree in Graphviz DOT.
 * quadruples and cCode are empty after any error. cMessage tells why a file without errors has no C code;
 * riscvCode and riscvMessage are the same for RISC-V.
 */
export interface CompileResponse {
  readonly language: string
  readonly success: boolean
  readonly errors: readonly CompileError[]
  readonly ast: AstNode | null
  readonly astDot: string | null
  readonly symbols: readonly SymbolRow[] | null
  readonly types: readonly TypeRow[] | null
  readonly quadruples: readonly QuadrupleRow[]
  readonly cCode: string
  readonly cMessage: string
  readonly riscvCode: string
  readonly riscvMessage: string
}

/** The code of a target or, when it is empty, the message that tells why. */
export function generatedCode(result: CompileResponse, target: RunTarget): { code: string; message: string } {
  return target === 'c'
    ? { code: result.cCode, message: result.cMessage }
    : { code: result.riscvCode, message: result.riscvMessage }
}

export type ResultTab = 'ast' | 'symbols' | 'types' | 'quadruples' | RunTarget | 'console' | 'errors'

/** Errors of one file: from the last run, or from the validation that runs while the user types. */
export interface LiveErrors {
  readonly entry: string
  readonly errors: readonly CompileError[]
  /** checking: a validation is on its way (errors are the previous ones); failed: the server did not answer. */
  readonly status: 'checking' | 'done' | 'failed'
}
