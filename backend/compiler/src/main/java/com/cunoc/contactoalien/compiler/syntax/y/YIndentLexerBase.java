package com.cunoc.contactoalien.compiler.syntax.y;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CommonToken;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Token;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Queue;
import java.util.Set;

/**
 * Lexer superclass for Y: turns line breaks and leading whitespace into NEWLINE, INDENT and DEDENT tokens.
 *
 * <p>The lexer keeps a stack of frames:
 * <ul>
 *   <li>the <b>root</b> frame: indentation levels of the file, starting at 0;</li>
 *   <li>a <b>brace block</b> frame for the {@code '{'} of {@code elegir (...) {}}: its own indentation levels,
 *       whose base is the first line inside the braces; its open levels are closed before its {@code '}'};</li>
 *   <li>a <b>group</b> frame for {@code ( )}, {@code [ ]} and literal braces: line breaks inside are ignored.</li>
 * </ul>
 *
 * <p>A badly indented line is reported once and treated as if it were at the current level, so the following
 * lines do not produce a cascade of errors.
 */
public abstract class YIndentLexerBase extends Lexer {

    private static final int TAB_WIDTH = 4;

    /** Tokens that end a line which opens an indented block. */
    private static final Set<Integer> BLOCK_OPENERS =
            Set.of(YLexer.COLON, YLexer.ENTONCES, YLexer.HACER, YLexer.CONTRARIO);

    private enum FrameKind { ROOT, BRACE_BLOCK, GROUP }

    private static final class Frame {
        final FrameKind kind;
        /** Token type that closes the frame; unused for the root. */
        final int closer;
        /** Open indentation levels, innermost on top; empty in a brace block until its first line. */
        final Deque<Integer> levels = new ArrayDeque<>();

        Frame(FrameKind kind, int closer) {
            this.kind = kind;
            this.closer = closer;
        }

        boolean tracksIndentation() {
            return kind != FrameKind.GROUP;
        }

        /** Number of levels opened above the frame's base. */
        int openLevels() {
            return Math.max(0, levels.size() - 1);
        }
    }

    private final Deque<Frame> frames = new ArrayDeque<>();
    private final Queue<Token> pendingTokens = new LinkedList<>();
    private boolean hasSeenFirstStatement = false;
    private boolean eofHandled = false;
    private int lastEmittedType = Token.INVALID_TYPE;
    /** An 'elegir' was seen on this line: its '{' opens a brace block. */
    private boolean switchBracePending = false;

    protected YIndentLexerBase(CharStream input) {
        super(input);
        Frame root = new Frame(FrameKind.ROOT, Token.INVALID_TYPE);
        root.levels.push(0);
        frames.push(root);
    }

    @Override
    public Token nextToken() {
        Token token = produceToken();
        if (token.getChannel() == Token.DEFAULT_CHANNEL) {
            lastEmittedType = token.getType();
        }
        return token;
    }

    private Token produceToken() {
        while (true) {
            if (!pendingTokens.isEmpty()) {
                return pendingTokens.poll();
            }
            Token next = super.nextToken();
            int type = next.getType();

            if (type == Token.EOF) {
                handleEndOfFile(next);
                continue;
            }
            if (type == YLexer.NEWLINE) {
                if (frames.peek().tracksIndentation()) {
                    handleNewline(next);
                }
                // Inside ( ), [ ] or literal braces the line break does not count.
                continue;
            }
            if (next.getChannel() != Token.DEFAULT_CHANNEL) {
                return next;
            }

            hasSeenFirstStatement = true;
            switch (type) {
                case YLexer.ELEGIR -> {
                    if (frames.peek().tracksIndentation()) {
                        switchBracePending = true;
                    }
                }
                case YLexer.LPAREN -> frames.push(new Frame(FrameKind.GROUP, YLexer.RPAREN));
                case YLexer.LBRACK -> frames.push(new Frame(FrameKind.GROUP, YLexer.RBRACK));
                case YLexer.LBRACE -> {
                    boolean block = switchBracePending && frames.peek().tracksIndentation();
                    switchBracePending = false;
                    frames.push(new Frame(block ? FrameKind.BRACE_BLOCK : FrameKind.GROUP, YLexer.RBRACE));
                }
                case YLexer.RPAREN, YLexer.RBRACK, YLexer.RBRACE -> {
                    closeFrame(next);
                    continue;
                }
                default -> {
                    // Any other token is emitted as is.
                }
            }
            return next;
        }
    }

    /**
     * Closes the innermost frame matching {@code closer} (and any unclosed frame above it), emitting DEDENT for
     * the levels a brace block still has open, then the closer itself. An unmatched closer is left to the parser.
     */
    private void closeFrame(Token closer) {
        boolean matched = false;
        for (Iterator<Frame> it = frames.iterator(); it.hasNext(); ) {
            Frame frame = it.next();
            if (frame.kind != FrameKind.ROOT && frame.closer == closer.getType()) {
                matched = true;
                break;
            }
        }
        if (matched) {
            while (true) {
                Frame frame = frames.pop();
                for (int i = 0; i < frame.openLevels(); i++) {
                    pendingTokens.add(syntheticToken(YLexer.DEDENT, "<DEDENT>", closer));
                }
                if (frame.closer == closer.getType()) {
                    break;
                }
            }
        }
        pendingTokens.add(closer);
    }

    private void handleNewline(Token newlineToken) {
        switchBracePending = false;
        if (getInputStream().LA(1) == Token.EOF) {
            // Only blanks follow: the line break closes the last logical line and changes no indentation.
            if (hasSeenFirstStatement && lastEmittedType != YLexer.NEWLINE) {
                pendingTokens.add(newlineToken);
            }
            return;
        }
        if (isBlankOrCommentOnlyLineAhead() || !hasSeenFirstStatement) {
            return;
        }

        Frame frame = frames.peek();
        pendingTokens.add(newlineToken);

        if (frame.kind == FrameKind.BRACE_BLOCK) {
            if (getInputStream().LA(1) == '}') {
                // The closing brace closes the open levels itself.
                return;
            }
            if (frame.levels.isEmpty()) {
                // First line inside the braces: it sets the base level of the block.
                frame.levels.push(widthOf(newlineToken));
                return;
            }
        }

        int width = widthOf(newlineToken);
        int currentLevel = frame.levels.peek();
        if (width > currentLevel) {
            if (BLOCK_OPENERS.contains(lastEmittedType)) {
                frame.levels.push(width);
                pendingTokens.add(lineStartToken(YLexer.INDENT, "<INDENT>", newlineToken));
            } else {
                reportIndentation(newlineToken, "Indentación inesperada");
            }
        } else if (width < currentLevel) {
            if (frame.levels.contains(width)) {
                while (frame.levels.peek() > width) {
                    frame.levels.pop();
                    pendingTokens.add(lineStartToken(YLexer.DEDENT, "<DEDENT>", newlineToken));
                }
            } else {
                // Treated as a line at the current level, so the next lines are not affected.
                reportIndentation(newlineToken, "La indentación no coincide con ningún bloque abierto");
            }
        }
    }

    private void handleEndOfFile(Token eofToken) {
        if (!eofHandled) {
            eofHandled = true;
            if (hasSeenFirstStatement && lastEmittedType != YLexer.NEWLINE && lastEmittedType != YLexer.DEDENT) {
                pendingTokens.add(syntheticToken(YLexer.NEWLINE, "\n", eofToken));
            }
            for (Frame frame : frames) {
                for (int i = 0; i < frame.openLevels(); i++) {
                    pendingTokens.add(syntheticToken(YLexer.DEDENT, "<DEDENT>", eofToken));
                }
            }
        }
        pendingTokens.add(eofToken);
    }

    private void reportIndentation(Token newlineToken, String message) {
        getErrorListenerDispatch().syntaxError(this, null, newlineToken.getLine() + 1,
                leadingCharsOf(newlineToken), message, null);
    }

    // A tab counts as TAB_WIDTH columns so files indented with tabs open the same blocks as spaces would.
    private static int widthOf(Token newlineToken) {
        String text = newlineToken.getText();
        int width = 0;
        for (int i = breakIndexOf(text) + 1; i < text.length(); i++) {
            width += text.charAt(i) == '\t' ? TAB_WIDTH : 1;
        }
        return width;
    }

    /** Number of whitespace characters at the start of the line that follows the break. */
    private static int leadingCharsOf(Token newlineToken) {
        String text = newlineToken.getText();
        return text.length() - breakIndexOf(text) - 1;
    }

    private static int breakIndexOf(String text) {
        return Math.max(text.lastIndexOf('\n'), text.lastIndexOf('\r'));
    }

    /**
     * True when the line that starts at the current input position has no code: it is empty or holds only
     * comments ({@code //}, or {@code /* *}{@code /} blocks, even if a block spans several lines).
     */
    private boolean isBlankOrCommentOnlyLineAhead() {
        CharStream input = getInputStream();
        int i = 1;
        while (true) {
            int c = input.LA(i);
            if (c == ' ' || c == '\t') {
                i++;
            } else if (c == CharStream.EOF || c == '\r' || c == '\n') {
                return true;
            } else if (c == '/' && input.LA(i + 1) == '/') {
                return true;
            } else if (c == '/' && input.LA(i + 1) == '*') {
                i += 2;
                while (!(input.LA(i) == '*' && input.LA(i + 1) == '/')) {
                    if (input.LA(i) == CharStream.EOF) {
                        return true;
                    }
                    i++;
                }
                i += 2;
            } else {
                return false;
            }
        }
    }

    private static Token syntheticToken(int type, String text, Token basedOn) {
        CommonToken token = new CommonToken(basedOn);
        token.setType(type);
        token.setText(text);
        token.setChannel(Token.DEFAULT_CHANNEL);
        return token;
    }

    /** A synthetic token placed at the first character of the line that follows {@code newlineToken}. */
    private static Token lineStartToken(int type, String text, Token newlineToken) {
        CommonToken token = (CommonToken) syntheticToken(type, text, newlineToken);
        token.setLine(newlineToken.getLine() + 1);
        token.setCharPositionInLine(leadingCharsOf(newlineToken));
        return token;
    }
}
