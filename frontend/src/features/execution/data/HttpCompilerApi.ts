import type { CompileRequest, CompileResponse, DiagnosticsResponse, RunRequest, RunResponse } from '../model/types'
import { CompileRequestError, CompilerUnavailableError, type CompilerApi } from './CompilerApi'

/** Calls the compiler server. The URL is relative: in development Vite proxies /api to the server. */
export class HttpCompilerApi implements CompilerApi {
  private readonly baseUrl: string

  constructor(baseUrl = '/api') {
    this.baseUrl = baseUrl
  }

  async compile(request: CompileRequest): Promise<CompileResponse> {
    const body = await this.post('/compile', request)
    if (!isCompileResponse(body)) throw new CompilerUnavailableError('Unexpected compile response')
    return body
  }

  async run(request: RunRequest): Promise<RunResponse> {
    const body = await this.post('/run', request)
    if (!isRunResponse(body)) throw new CompilerUnavailableError('Unexpected run response')
    return body
  }

  async diagnostics(request: CompileRequest, signal?: AbortSignal): Promise<DiagnosticsResponse> {
    const body = await this.post('/diagnostics', request, signal)
    if (!hasErrors(body)) throw new CompilerUnavailableError('Unexpected diagnostics response')
    return body
  }

  /** The parsed JSON body of a 200 answer; a 400 becomes CompileRequestError, anything else unavailable. */
  private async post(path: string, request: CompileRequest, signal?: AbortSignal): Promise<unknown> {
    let response: Response
    try {
      response = await fetch(`${this.baseUrl}${path}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(request),
        signal,
      })
    } catch (error) {
      if (signal?.aborted) throw error
      throw new CompilerUnavailableError(error)
    }
    const body: unknown = await response.json().catch(() => null)
    if (response.status === 400 && hasMessage(body)) throw new CompileRequestError(body.message)
    if (!response.ok) throw new CompilerUnavailableError(`HTTP ${response.status}`)
    return body
  }
}

function hasMessage(body: unknown): body is { message: string } {
  return typeof body === 'object' && body !== null && typeof (body as { message?: unknown }).message === 'string'
}

function isCompileResponse(body: unknown): body is CompileResponse {
  if (!hasErrors(body)) return false
  const { quadruples, cCode, riscvCode } = body as { quadruples?: unknown; cCode?: unknown; riscvCode?: unknown }
  return Array.isArray(quadruples) && typeof cCode === 'string' && typeof riscvCode === 'string'
}

function isRunResponse(body: unknown): body is RunResponse {
  if (typeof body !== 'object' || body === null) return false
  const { status, output } = body as { status?: unknown; output?: unknown }
  return typeof status === 'string' && typeof output === 'string'
}

function hasErrors(body: unknown): body is DiagnosticsResponse {
  return typeof body === 'object' && body !== null && Array.isArray((body as { errors?: unknown }).errors)
}
