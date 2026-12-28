import type { SourceToken } from '../model/types'
import type { EditorApi, TokenizeRequest } from './EditorApi'

/** Calls POST /api/tokenize. The URL is relative: in development Vite proxies /api to the server. */
export class HttpEditorApi implements EditorApi {
  private readonly baseUrl: string

  constructor(baseUrl = '/api') {
    this.baseUrl = baseUrl
  }

  async tokenize(request: TokenizeRequest, signal?: AbortSignal): Promise<readonly SourceToken[]> {
    const response = await fetch(`${this.baseUrl}/tokenize`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(request),
      signal,
    })
    const body: unknown = await response.json().catch(() => null)
    if (!response.ok || !hasTokens(body)) throw new Error(`Tokenize failed: HTTP ${response.status}`)
    return body.tokens
  }
}

function hasTokens(body: unknown): body is { tokens: SourceToken[] } {
  return typeof body === 'object' && body !== null && Array.isArray((body as { tokens?: unknown }).tokens)
}
