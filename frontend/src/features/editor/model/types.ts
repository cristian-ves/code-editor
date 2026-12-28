// Shapes the editor works with. Positions count from 1, as the compiler reports them.

/** Syntax categories of POST /api/tokenize; each one is a CSS class (tok-keyword, tok-type, ...). */
export type TokenCategory =
  | 'keyword'
  | 'type'
  | 'identifier'
  | 'number'
  | 'string'
  | 'character'
  | 'comment'
  | 'operator'
  | 'punctuation'
  | 'section'
  | 'error'

/** A colored range of the source. A block comment may span several lines. */
export interface SourceToken {
  readonly line: number
  readonly column: number
  readonly length: number
  readonly category: TokenCategory
}

/** Where an error starts; its line is marked and the token at its column underlined. */
export interface ErrorMarker {
  readonly line: number
  readonly column: number
}

/** A request to put the cursor at a position and scroll to it; nonce tells two requests for one place apart. */
export interface Reveal {
  readonly line: number
  readonly column: number
  readonly nonce: number
}

/** Languages with their own Enter rules, named like the file languages. */
export type EditorLanguage = 'y' | 'zetariano' | 'pig'
