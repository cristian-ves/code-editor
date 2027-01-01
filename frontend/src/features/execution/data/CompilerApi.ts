import type { CompileRequest, CompileResponse, DiagnosticsResponse, RunRequest, RunResponse } from '../model/types'

/** The server could not be reached, or it answered something that is not a compile result. */
export class CompilerUnavailableError extends Error {
  constructor(cause?: unknown) {
    super('Compiler server unavailable', { cause })
    this.name = 'CompilerUnavailableError'
  }
}

/** The server rejected the request (400); message is user-facing. */
export class CompileRequestError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'CompileRequestError'
  }
}

export interface CompilerApi {
  compile(request: CompileRequest): Promise<CompileResponse>
  /** Compiles a .pig to C or RISC-V and runs it; a program that fails still resolves, with its status. */
  run(request: RunRequest): Promise<RunResponse>
  /** Same request as compile; only the errors. An aborted signal rejects with the browser's AbortError. */
  diagnostics(request: CompileRequest, signal?: AbortSignal): Promise<DiagnosticsResponse>
}
