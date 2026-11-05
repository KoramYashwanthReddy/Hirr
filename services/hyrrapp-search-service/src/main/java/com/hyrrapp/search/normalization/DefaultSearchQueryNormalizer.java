package com.hyrrapp.search.normalization;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic, bounded implementation of {@link SearchQueryNormalizer} (Module 19).
 *
 * <p>Processing pipeline:
 * <ol>
 *   <li>Hard pre-scan length check ({@code maxInputScanLength}) to guarantee bounded CPU/memory.</li>
 *   <li>Single-pass code-point sanitization: strips ISO control ({@code Cc}) and invisible format ({@code Cf})
 *       characters (ZWSP, ZWNJ, ZWJ, BOM, soft hyphen), unifies Unicode whitespace to ASCII space, and
 *       normalizes typographic quotes/dashes.</li>
 *   <li>Unicode Canonical Composition ({@link Normalizer.Form#NFC}).</li>
 *   <li>Whitespace collapsing and repeated punctuation bounding without unintended word concatenation.</li>
 *   <li>Enforces {@code maxQueryLength} (200 chars) on the NFC-normalized representation.</li>
 *   <li>Lexical tokenization preserving technical identifiers ({@code C++}, {@code C#}, {@code .NET},
 *       {@code Node.js}, {@code full-stack}, {@code CI/CD}, {@code O'Reilly}) and enforcing {@code maxTokenCount}.</li>
 *   <li>Produces {@code canonicalDisplayQuery}, {@code normalizedMatchingQuery} ({@link Locale#ROOT}),
 *       and {@code asciiFoldedQuery} (Latin diacritic folding aligned with OpenSearch {@code asciifolding}).</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class DefaultSearchQueryNormalizer implements SearchQueryNormalizer {

    private final SearchQueryNormalizationProperties properties;

    public DefaultSearchQueryNormalizer() {
        this(new SearchQueryNormalizationProperties());
    }

    @Override
    public NormalizedSearchQuery normalize(String rawQuery) {
        if (rawQuery == null) {
            return NormalizedSearchQuery.empty("Search query is required and must not be null");
        }

        if (rawQuery.length() > properties.getMaxInputScanLength()) {
            return NormalizedSearchQuery.rejectedLimit(
                    "Search query exceeds maximum permitted length of " + properties.getMaxQueryLength() + " characters",
                    rawQuery.length(),
                    0
            );
        }

        // Step 1: Strip invisible/control characters and unify whitespace & typographic punctuation
        String preNfc = sanitizeAndUnifyCodePoints(rawQuery);
        if (preNfc.isEmpty()) {
            return NormalizedSearchQuery.empty("Search query must contain valid printable characters");
        }

        // Step 2: Apply Unicode NFC canonical normalization
        String nfc = Normalizer.normalize(preNfc, Normalizer.Form.NFC);

        // Step 3: Collapse whitespace and bound repeated punctuation without concatenating words
        String canonicalDisplay = properties.isEnabled()
                ? collapseWhitespaceAndRepeatedPunctuation(nfc, properties.getMaxRepeatedPunctuation())
                : collapseWhitespaceOnly(nfc);

        if (canonicalDisplay.isEmpty()) {
            return NormalizedSearchQuery.empty("Search query must not be blank");
        }

        // Step 4: Enforce character length limit on the NFC-normalized display query
        if (canonicalDisplay.length() > properties.getMaxQueryLength()) {
            return NormalizedSearchQuery.rejectedLimit(
                    "Search query exceeds maximum permitted length of " + properties.getMaxQueryLength() + " characters",
                    canonicalDisplay.length(),
                    0
            );
        }

        // Step 5: Extract bounded, normalized lexical tokens
        List<String> tokens = extractLexicalTokens(canonicalDisplay);
        if (tokens.isEmpty()) {
            return NormalizedSearchQuery.empty("Search query must contain at least one searchable term");
        }

        if (tokens.size() > properties.getMaxTokenCount()) {
            return NormalizedSearchQuery.rejectedLimit(
                    "Search query exceeds maximum permitted token count of " + properties.getMaxTokenCount(),
                    canonicalDisplay.length(),
                    tokens.size()
            );
        }

        String matchingQuery = String.join(" ", tokens);
        String asciiFolded = foldLatinDiacriticsToAscii(matchingQuery);
        QueryNormalizationOutcome outcome = rawQuery.equals(canonicalDisplay)
                ? QueryNormalizationOutcome.UNCHANGED
                : QueryNormalizationOutcome.NORMALIZED;

        return NormalizedSearchQuery.builder()
                .canonicalDisplayQuery(canonicalDisplay)
                .normalizedMatchingQuery(matchingQuery)
                .asciiFoldedQuery(asciiFolded)
                .tokens(Collections.unmodifiableList(tokens))
                .characterLength(canonicalDisplay.length())
                .tokenCount(tokens.size())
                .outcome(outcome)
                .diagnosticReason(null)
                .build();
    }

    private String sanitizeAndUnifyCodePoints(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        int length = input.length();
        for (int offset = 0; offset < length; ) {
            int cp = input.codePointAt(offset);
            offset += Character.charCount(cp);

            if (isInvisibleOrControl(cp)) {
                continue;
            }
            if (isUnicodeWhitespace(cp)) {
                sb.append(' ');
                continue;
            }
            sb.appendCodePoint(unifyTypographicPunctuation(cp));
        }
        return sb.toString();
    }

    private boolean isInvisibleOrControl(int cp) {
        if (Character.isISOControl(cp)) {
            return true;
        }
        int type = Character.getType(cp);
        // Strip CONTROL (Cc), FORMAT (Cf: ZWSP, ZWNJ, ZWJ, BOM, soft-hyphen), PRIVATE_USE (Co), SURROGATE (Cs), UNASSIGNED (Cn)
        return type == Character.CONTROL
                || type == Character.FORMAT
                || type == Character.PRIVATE_USE
                || type == Character.SURROGATE
                || type == Character.UNASSIGNED;
    }

    private boolean isUnicodeWhitespace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }

    private int unifyTypographicPunctuation(int cp) {
        return switch (cp) {
            // Curly single quotes, modifier apostrophe, grave accent -> ASCII apostrophe
            case '\u2018', '\u2019', '\u201A', '\u201B', '\u02BC', '`' -> '\'';
            // Curly double quotes and guillemets -> ASCII double quote
            case '\u201C', '\u201D', '\u201E', '\u201F', '\u00AB', '\u00BB' -> '"';
            // Hyphens, non-breaking hyphen, en-dash, em-dash, horizontal bar, minus sign -> ASCII hyphen-minus
            case '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2015', '\u2212' -> '-';
            // Fullwidth ASCII variants (e.g. ＋, ＃, ．)
            case '\uFF0B' -> '+';
            case '\uFF03' -> '#';
            case '\uFF0E' -> '.';
            default -> cp;
        };
    }

    private String collapseWhitespaceOnly(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        boolean inSpace = true;
        for (int i = 0; i < input.length(); ) {
            int cp = input.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == ' ') {
                if (!inSpace) {
                    sb.append(' ');
                    inSpace = true;
                }
            } else {
                sb.appendCodePoint(cp);
                inSpace = false;
            }
        }
        if (!sb.isEmpty() && sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    private String collapseWhitespaceAndRepeatedPunctuation(String input, int maxRepeatPunct) {
        // First pass: replace multi-dash ("--+") or multi-dot ("..+") directly between alphanumeric characters
        // with a single space so separated words are never accidentally concatenated.
        StringBuilder separated = new StringBuilder(input.length());
        int len = input.length();
        int idx = 0;
        while (idx < len) {
            int cp = input.codePointAt(idx);
            int charCount = Character.charCount(cp);

            if (cp == '-' || cp == '.') {
                int runEnd = idx + charCount;
                int runLen = 1;
                while (runEnd < len && input.codePointAt(runEnd) == cp) {
                    runEnd += Character.charCount(cp);
                    runLen++;
                }
                if (runLen >= 2) {
                    boolean precededByWord = idx > 0 && Character.isLetterOrDigit(input.codePointBefore(idx));
                    boolean followedByWord = runEnd < len && Character.isLetterOrDigit(input.codePointAt(runEnd));
                    if (precededByWord && followedByWord) {
                        separated.append(' ');
                    } else {
                        separated.appendCodePoint(cp);
                    }
                    idx = runEnd;
                    continue;
                }
            }
            separated.appendCodePoint(cp);
            idx += charCount;
        }

        // Second pass: collapse repeated spaces and cap repeated identical punctuation
        String intermediate = separated.toString();
        StringBuilder sb = new StringBuilder(intermediate.length());
        boolean inSpace = true;
        int prevPunct = -1;
        int punctRun = 0;

        for (int i = 0; i < intermediate.length(); ) {
            int cp = intermediate.codePointAt(i);
            i += Character.charCount(cp);

            if (cp == ' ') {
                if (!inSpace) {
                    sb.append(' ');
                    inSpace = true;
                }
                prevPunct = -1;
                punctRun = 0;
                continue;
            }

            inSpace = false;
            if (!Character.isLetterOrDigit(cp) && !isCombiningMark(cp)) {
                int allowedRepeat = (cp == '+') ? Math.max(2, maxRepeatPunct) : maxRepeatPunct;
                if (cp == prevPunct) {
                    punctRun++;
                    if (punctRun > allowedRepeat) {
                        continue;
                    }
                } else {
                    prevPunct = cp;
                    punctRun = 1;
                }
            } else {
                prevPunct = -1;
                punctRun = 0;
            }

            sb.appendCodePoint(cp);
        }

        if (!sb.isEmpty() && sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
        return sb.toString();
    }

    private List<String> extractLexicalTokens(String canonicalDisplay) {
        List<String> tokens = new ArrayList<>();
        int start = 0;
        int len = canonicalDisplay.length();

        while (start < len) {
            int spaceIdx = canonicalDisplay.indexOf(' ', start);
            String segment = (spaceIdx == -1)
                    ? canonicalDisplay.substring(start)
                    : canonicalDisplay.substring(start, spaceIdx);

            String cleanedToken = cleanTokenBoundaries(segment);
            if (!cleanedToken.isEmpty() && containsSearchableCharacter(cleanedToken)) {
                tokens.add(cleanedToken.toLowerCase(Locale.ROOT));
            }

            if (spaceIdx == -1) {
                break;
            }
            start = spaceIdx + 1;
        }

        return tokens;
    }

    /**
     * Trims decorative outer punctuation from a whitespace-delimited token while preserving:
     * <ul>
     *   <li>A single leading {@code '.'} when immediately followed by a letter or digit (e.g. {@code .NET}, {@code .env})</li>
     *   <li>Trailing {@code '+'} (up to 2) or {@code '#'} (up to 1) when preceded by a letter or digit (e.g. {@code C++}, {@code C#})</li>
     * </ul>
     */
    private String cleanTokenBoundaries(String rawSegment) {
        if (rawSegment == null || rawSegment.isEmpty()) {
            return "";
        }

        int start = 0;
        int end = rawSegment.length();

        // Trim leading decorative punctuation, except a single '.' followed by letter/digit
        while (start < end) {
            int cp = rawSegment.codePointAt(start);
            if (Character.isLetterOrDigit(cp)) {
                break;
            }
            if (cp == '.' && (start + 1 < end) && Character.isLetterOrDigit(rawSegment.codePointAt(start + 1))) {
                break;
            }
            start += Character.charCount(cp);
        }

        // Trim trailing decorative punctuation, except '+' or '#' preceded by letter/digit (or '++' preceded by letter/digit)
        while (end > start) {
            int cp = rawSegment.codePointBefore(end);
            if (Character.isLetterOrDigit(cp) || isCombiningMark(cp)) {
                break;
            }
            if (cp == '#') {
                int beforeHash = end - Character.charCount(cp);
                if (beforeHash > start && Character.isLetterOrDigit(rawSegment.codePointBefore(beforeHash))) {
                    break;
                }
            }
            if (cp == '+') {
                int beforePlus = end - Character.charCount(cp);
                if (beforePlus > start) {
                    int prevCp = rawSegment.codePointBefore(beforePlus);
                    if (Character.isLetterOrDigit(prevCp)) {
                        break;
                    }
                    if (prevCp == '+') {
                        int beforeSecondPlus = beforePlus - Character.charCount(prevCp);
                        if (beforeSecondPlus > start && Character.isLetterOrDigit(rawSegment.codePointBefore(beforeSecondPlus))) {
                            break;
                        }
                    }
                }
            }
            end -= Character.charCount(cp);
        }

        return (start < end) ? rawSegment.substring(start, end) : "";
    }

    private boolean containsSearchableCharacter(String token) {
        for (int i = 0; i < token.length(); ) {
            int cp = token.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp)) {
                return true;
            }
        }
        return false;
    }

    private boolean isCombiningMark(int cp) {
        int type = Character.getType(cp);
        return type == Character.NON_SPACING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    /**
     * Folds Latin script diacritics and common ligatures to basic ASCII to align with OpenSearch's
     * {@code asciifolding} filter, while preserving non-Latin scripts (Devanagari, Han, Hiragana,
     * Katakana, Cyrillic, Arabic, etc.) in their canonical NFC representation.
     */
    private String foldLatinDiacriticsToAscii(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); ) {
            int cp = input.codePointAt(i);
            i += Character.charCount(cp);

            if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.LATIN) {
                switch (cp) {
                    case 'ß' -> sb.append("ss");
                    case 'æ' -> sb.append("ae");
                    case 'œ' -> sb.append("oe");
                    case 'ø' -> sb.append('o');
                    case 'ł' -> sb.append('l');
                    case 'đ', 'ð' -> sb.append('d');
                    case 'þ' -> sb.append("th");
                    default -> {
                        String decomposed = Normalizer.normalize(Character.toString(cp), Normalizer.Form.NFD);
                        for (int j = 0; j < decomposed.length(); ) {
                            int dcp = decomposed.codePointAt(j);
                            j += Character.charCount(dcp);
                            if (!isCombiningMark(dcp)) {
                                sb.appendCodePoint(dcp);
                            }
                        }
                    }
                }
            } else {
                sb.appendCodePoint(cp);
            }
        }
        return sb.toString();
    }
}

