package com.hyrrapp.search.booleanquery;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Deterministic lexical analyzer for HUSP Boolean Search queries (Module 61).
 *
 * <p>Features:
 * <ul>
 *   <li>Identifies logical operators (case-insensitive {@code AND}, {@code OR}, {@code NOT}).</li>
 *   <li>Distinguishes operator keywords from embedded substrings (e.g. {@code Android}, {@code organic}, {@code notice}).</li>
 *   <li>Parses exact phrases delimited by double quotes ({@code "..."}), detecting unclosed quotes.</li>
 *   <li>Identifies grouping parentheses ({@code (}, {@code )}).</li>
 *   <li>Captures field-specific search prefixes (e.g. {@code skill:Java}, {@code title:"Senior Developer"}).</li>
 *   <li>Preserves technical identifiers (e.g. {@code C++}, {@code C#}, {@code .NET}, {@code Node.js}, {@code CI/CD}).</li>
 * </ul>
 */
@Component
public class BooleanQueryTokenizer {

    private static final Pattern BOOLEAN_SYNTAX_PATTERN = Pattern.compile(
            "\\b(AND|OR|NOT)\\b|[()\":]", Pattern.CASE_INSENSITIVE
    );

    /**
     * Determines whether a raw query string contains any Boolean operators, grouping parentheses,
     * quoted phrases, or field prefixes. If false, the query is purely standard keyword search.
     */
    public boolean hasBooleanSyntax(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return false;
        }
        return BOOLEAN_SYNTAX_PATTERN.matcher(rawQuery).find();
    }

    /**
     * Tokenizes the raw query into an ordered list of {@link BooleanQueryToken} instances, terminated with {@code EOF}.
     */
    public List<BooleanQueryToken> tokenize(String query) {
        if (query == null || query.isBlank()) {
            return List.of(new BooleanQueryToken(BooleanTokenType.EOF, "", null, 0, 0));
        }

        List<BooleanQueryToken> tokens = new ArrayList<>();
        int len = query.length();
        int idx = 0;

        while (idx < len) {
            char ch = query.charAt(idx);

            // 1. Skip whitespace
            if (Character.isWhitespace(ch)) {
                idx++;
                continue;
            }

            // 2. Grouping parentheses
            if (ch == '(') {
                tokens.add(new BooleanQueryToken(BooleanTokenType.LPAREN, "(", null, idx, idx + 1));
                idx++;
                continue;
            }
            if (ch == ')') {
                tokens.add(new BooleanQueryToken(BooleanTokenType.RPAREN, ")", null, idx, idx + 1));
                idx++;
                continue;
            }

            // 3. Exact quoted phrase (unqualified)
            if (ch == '"') {
                int phraseStart = idx;
                int endQuote = findClosingQuote(query, idx + 1);
                if (endQuote == -1) {
                    throw new BooleanQueryValidationException("Unclosed quotation mark starting at position " + (phraseStart + 1));
                }
                String phraseText = query.substring(idx + 1, endQuote).replace("\\\"", "\"");
                if (phraseText.isBlank()) {
                    throw new BooleanQueryValidationException("Empty phrase expression '\"\"' is not permitted");
                }
                tokens.add(new BooleanQueryToken(BooleanTokenType.PHRASE, phraseText.trim(), null, phraseStart, endQuote + 1));
                idx = endQuote + 1;
                continue;
            }

            // 4. Token scan: could be field-prefixed (e.g. skill:Java, title:"Spring Boot"), an operator, or a term
            int start = idx;
            while (idx < len && !Character.isWhitespace(query.charAt(idx))
                    && query.charAt(idx) != '(' && query.charAt(idx) != ')' && query.charAt(idx) != '"') {
                idx++;
            }
            String rawWord = query.substring(start, idx);

            // Check if this token is a field qualifier (e.g. "skill:" followed immediately by term or quote)
            int colonIdx = rawWord.indexOf(':');
            if (colonIdx > 0 && colonIdx < rawWord.length() - 1) {
                // e.g. "skill:Java"
                String field = rawWord.substring(0, colonIdx);
                String value = rawWord.substring(colonIdx + 1);
                if (isAlphaNumericIdentifier(field)) {
                    tokens.add(new BooleanQueryToken(BooleanTokenType.TERM, value, field, start, idx));
                    continue;
                }
            } else if (colonIdx == rawWord.length() - 1 && colonIdx > 0) {
                // e.g. "title:" followed by next token or quote
                String field = rawWord.substring(0, colonIdx);
                if (isAlphaNumericIdentifier(field)) {
                    // Check if followed by quote or space
                    int nextIdx = skipWhitespace(query, idx);
                    if (nextIdx < len && query.charAt(nextIdx) == '"') {
                        int endQuote = findClosingQuote(query, nextIdx + 1);
                        if (endQuote == -1) {
                            throw new BooleanQueryValidationException("Unclosed quotation mark following field '" + field + ":'");
                        }
                        String phraseText = query.substring(nextIdx + 1, endQuote).replace("\\\"", "\"");
                        if (phraseText.isBlank()) {
                            throw new BooleanQueryValidationException("Empty phrase expression for field '" + field + ":' is not permitted");
                        }
                        tokens.add(new BooleanQueryToken(BooleanTokenType.PHRASE, phraseText.trim(), field, start, endQuote + 1));
                        idx = endQuote + 1;
                        continue;
                    } else if (nextIdx < len && query.charAt(nextIdx) != '(' && query.charAt(nextIdx) != ')') {
                        int valStart = nextIdx;
                        int valEnd = valStart;
                        while (valEnd < len && !Character.isWhitespace(query.charAt(valEnd))
                                && query.charAt(valEnd) != '(' && query.charAt(valEnd) != ')') {
                            valEnd++;
                        }
                        String val = query.substring(valStart, valEnd);
                        tokens.add(new BooleanQueryToken(BooleanTokenType.TERM, val, field, start, valEnd));
                        idx = valEnd;
                        continue;
                    } else {
                        throw new BooleanQueryValidationException("Missing value for field qualifier '" + field + ":'");
                    }
                }
            }

            // Check for operator keywords (exact word match, case-insensitive)
            String upper = rawWord.toUpperCase(Locale.ROOT);
            if ("AND".equals(upper)) {
                tokens.add(new BooleanQueryToken(BooleanTokenType.AND, "AND", null, start, idx));
            } else if ("OR".equals(upper)) {
                tokens.add(new BooleanQueryToken(BooleanTokenType.OR, "OR", null, start, idx));
            } else if ("NOT".equals(upper)) {
                tokens.add(new BooleanQueryToken(BooleanTokenType.NOT, "NOT", null, start, idx));
            } else {
                tokens.add(new BooleanQueryToken(BooleanTokenType.TERM, rawWord, null, start, idx));
            }
        }

        tokens.add(new BooleanQueryToken(BooleanTokenType.EOF, "", null, len, len));
        return tokens;
    }

    private int findClosingQuote(String str, int fromIndex) {
        int len = str.length();
        for (int i = fromIndex; i < len; i++) {
            if (str.charAt(i) == '"' && (i == 0 || str.charAt(i - 1) != '\\')) {
                return i;
            }
        }
        return -1;
    }

    private int skipWhitespace(String str, int fromIndex) {
        int len = str.length();
        while (fromIndex < len && Character.isWhitespace(str.charAt(fromIndex))) {
            fromIndex++;
        }
        return fromIndex;
    }

    private boolean isAlphaNumericIdentifier(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);
            if (!Character.isLetterOrDigit(c) && c != '_') {
                return false;
            }
        }
        return true;
    }
}

