package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.booleanquery.ast.*;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Deterministic recursive-descent parser for HUSP Boolean Search queries (Module 61).
 *
 * <p>Operator precedence (highest to lowest):
 * <ol>
 *   <li>Grouping: {@code ( ... )}</li>
 *   <li>Negation: {@code NOT}</li>
 *   <li>Conjunction: {@code AND} (and implicit adjacent operands)</li>
 *   <li>Disjunction: {@code OR}</li>
 * </ol>
 */
@Component
public class BooleanQueryParser {

    private final BooleanQueryTokenizer tokenizer;

    public BooleanQueryParser() {
        this(new BooleanQueryTokenizer());
    }

    public BooleanQueryParser(BooleanQueryTokenizer tokenizer) {
        this.tokenizer = tokenizer != null ? tokenizer : new BooleanQueryTokenizer();
    }

    /**
     * Parses the raw query string into an AST {@link BooleanExpressionNode}.
     */
    public BooleanExpressionNode parse(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            throw new BooleanQueryValidationException("Search query is required and must not be blank");
        }

        List<BooleanQueryToken> tokens = tokenizer.tokenize(rawQuery);
        ParserState state = new ParserState(tokens);
        BooleanExpressionNode expr = parseExpression(state);

        if (!state.isAtEnd()) {
            BooleanQueryToken remaining = state.peek();
            if (remaining.getType() == BooleanTokenType.RPAREN) {
                throw new BooleanQueryValidationException("Unbalanced parenthesis: unexpected ')' without matching '(' at position " + (remaining.getStartOffset() + 1));
            }
            throw new BooleanQueryValidationException("Unexpected token '" + remaining.getValue() + "' at position " + (remaining.getStartOffset() + 1));
        }

        return expr;
    }

    private BooleanExpressionNode parseExpression(ParserState state) {
        return parseOr(state);
    }

    private BooleanExpressionNode parseOr(ParserState state) {
        BooleanExpressionNode left = parseAnd(state);

        while (state.match(BooleanTokenType.OR)) {
            BooleanQueryToken orToken = state.previous();
            if (state.isAtEnd() || state.check(BooleanTokenType.RPAREN)) {
                throw new BooleanQueryValidationException("Missing operand following 'OR' at position " + (orToken.getStartOffset() + 1));
            }
            if (state.check(BooleanTokenType.OR) || state.check(BooleanTokenType.AND)) {
                BooleanQueryToken nextOp = state.peek();
                throw new BooleanQueryValidationException("Unexpected consecutive operator '" + nextOp.getValue()
                        + "' following 'OR' at position " + (nextOp.getStartOffset() + 1));
            }

            BooleanExpressionNode right = parseAnd(state);
            left = new OrNode(left, right);
        }

        return left;
    }

    private BooleanExpressionNode parseAnd(ParserState state) {
        BooleanExpressionNode left = parseNot(state);

        while (true) {
            if (state.match(BooleanTokenType.AND)) {
                BooleanQueryToken andToken = state.previous();
                if (state.isAtEnd() || state.check(BooleanTokenType.RPAREN)) {
                    throw new BooleanQueryValidationException("Missing operand following 'AND' at position " + (andToken.getStartOffset() + 1));
                }
                if (state.check(BooleanTokenType.AND) || state.check(BooleanTokenType.OR)) {
                    BooleanQueryToken nextOp = state.peek();
                    throw new BooleanQueryValidationException("Unexpected consecutive operator '" + nextOp.getValue()
                            + "' following 'AND' at position " + (nextOp.getStartOffset() + 1));
                }
                BooleanExpressionNode right = parseNot(state);
                left = new AndNode(left, right);
            } else if (canStartExpression(state.peek())) {
                // Implicit AND between adjacent terms/expressions (e.g. "Java NOT Android", "Java Spring")
                BooleanExpressionNode right = parseNot(state);
                left = new AndNode(left, right);
            } else {
                break;
            }
        }

        return left;
    }

    private BooleanExpressionNode parseNot(ParserState state) {
        if (state.match(BooleanTokenType.NOT)) {
            BooleanQueryToken notToken = state.previous();
            if (state.isAtEnd() || state.check(BooleanTokenType.RPAREN)) {
                throw new BooleanQueryValidationException("Missing operand following 'NOT' at position " + (notToken.getStartOffset() + 1));
            }
            if (state.check(BooleanTokenType.AND) || state.check(BooleanTokenType.OR)) {
                BooleanQueryToken nextOp = state.peek();
                throw new BooleanQueryValidationException("Unexpected operator '" + nextOp.getValue()
                        + "' following 'NOT' at position " + (nextOp.getStartOffset() + 1));
            }
            BooleanExpressionNode operand = parseNot(state);
            return new NotNode(operand);
        }
        return parsePrimary(state);
    }

    private BooleanExpressionNode parsePrimary(ParserState state) {
        if (state.match(BooleanTokenType.LPAREN)) {
            BooleanQueryToken lparenToken = state.previous();
            if (state.match(BooleanTokenType.RPAREN)) {
                throw new BooleanQueryValidationException("Empty grouped expression '()' is not permitted at position " + (lparenToken.getStartOffset() + 1));
            }
            BooleanExpressionNode inner = parseExpression(state);
            if (!state.match(BooleanTokenType.RPAREN)) {
                throw new BooleanQueryValidationException("Unbalanced parenthesis: missing closing ')' for '(' opened at position " + (lparenToken.getStartOffset() + 1));
            }
            return new GroupNode(inner);
        }

        if (state.match(BooleanTokenType.TERM)) {
            BooleanQueryToken token = state.previous();
            return new TermNode(token.getValue(), token.getFieldQualifier());
        }

        if (state.match(BooleanTokenType.PHRASE)) {
            BooleanQueryToken token = state.previous();
            return new PhraseNode(token.getValue(), token.getFieldQualifier());
        }

        BooleanQueryToken cur = state.peek();
        if (cur.getType() == BooleanTokenType.AND || cur.getType() == BooleanTokenType.OR) {
            throw new BooleanQueryValidationException("Unexpected operator '" + cur.getValue() + "' at position " + (cur.getStartOffset() + 1));
        }
        if (cur.getType() == BooleanTokenType.RPAREN) {
            throw new BooleanQueryValidationException("Unbalanced parenthesis: unexpected ')' without matching '(' at position " + (cur.getStartOffset() + 1));
        }
        if (cur.getType() == BooleanTokenType.EOF) {
            throw new BooleanQueryValidationException("Unexpected end of search expression");
        }

        throw new BooleanQueryValidationException("Unexpected token '" + cur.getValue() + "' at position " + (cur.getStartOffset() + 1));
    }

    private boolean canStartExpression(BooleanQueryToken token) {
        if (token == null) {
            return false;
        }
        BooleanTokenType type = token.getType();
        return type == BooleanTokenType.TERM
                || type == BooleanTokenType.PHRASE
                || type == BooleanTokenType.LPAREN
                || type == BooleanTokenType.NOT;
    }

    private static class ParserState {
        private final List<BooleanQueryToken> tokens;
        private int current = 0;

        ParserState(List<BooleanQueryToken> tokens) {
            this.tokens = tokens;
        }

        boolean match(BooleanTokenType... types) {
            for (BooleanTokenType type : types) {
                if (check(type)) {
                    advance();
                    return true;
                }
            }
            return false;
        }

        boolean check(BooleanTokenType type) {
            if (isAtEnd()) {
                return type == BooleanTokenType.EOF;
            }
            return peek().getType() == type;
        }

        BooleanQueryToken advance() {
            if (!isAtEnd()) {
                current++;
            }
            return previous();
        }

        boolean isAtEnd() {
            return peek().getType() == BooleanTokenType.EOF;
        }

        BooleanQueryToken peek() {
            return tokens.get(current);
        }

        BooleanQueryToken previous() {
            return tokens.get(current - 1);
        }
    }
}

