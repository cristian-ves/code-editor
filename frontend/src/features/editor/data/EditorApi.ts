import type { SourceToken } from '../model/types'

export interface TokenizeRequest {
  /** File name or path; the server takes the language from its extension. */
  readonly path: string
  readonly content: string
}

/** What the editor asks the server. An aborted signal rejects with the browser's AbortError. */
export interface EditorApi {
  tokenize(request: TokenizeRequest, signal?: AbortSignal): Promise<readonly SourceToken[]>
}
