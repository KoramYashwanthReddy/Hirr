package com.hyrrapp.modules.resumeintelligence.extraction.normalizer;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic text normalizer for extracted resume content.
 * Normalizes Unicode (NFC), line endings, and whitespace while strictly preserving
 * technical terminology, programming languages (C++, C#, .NET), punctuation, URLs, emails, and dates.
 */
@Component
public class TextNormalizer {

    // Non-breaking spaces and alternate space characters -> ASCII space
    private static final Pattern NON_BREAKING_SPACES = Pattern.compile("[\u00A0\u2007\u202F\u1680\u2000-\u200A\u205F\u3000]");

    // Zero-width characters, BOM, and bidirectional formatting characters
    private static final Pattern INVISIBLE_CHARS = Pattern.compile("[\uFEFF\u200B\u200C\u200D\u200E\u200F\u00AD]");

    // Control characters to strip (preserving \n and \t)
    private static final Pattern HARMFUL_CONTROL_CHARS = Pattern.compile("[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]");

    // Bullet characters at start of line or after whitespace -> standard bullet
    private static final Pattern BULLET_CHARS = Pattern.compile("^[ \\t]*[\u2022\u2023\u25E6\u2043\u2219\u25AA\u25AB\u25CB\u25CF][ \\t]*", Pattern.MULTILINE);

    // Consecutive horizontal whitespace (tabs and spaces) -> single space
    private static final Pattern MULTIPLE_HORIZONTAL_SPACES = Pattern.compile("[^\\S\\r\\n]+");

    // Trailing horizontal whitespace on any line
    private static final Pattern TRAILING_LINE_WHITESPACE = Pattern.compile("[^\\S\\r\\n]+$", Pattern.MULTILINE);

    // Three or more consecutive newlines -> two newlines (preserves paragraph separation without excessive vertical gaps)
    private static final Pattern EXCESSIVE_NEWLINES = Pattern.compile("\n{3,}");

    public record NormalizationResult(
            String normalizedText,
            int lineCount,
            int wordCount,
            int characterCount
    ) {}

    /**
     * Normalizes raw extracted text deterministically.
     *
     * @param rawText raw input text from document extractor
     * @return structured NormalizationResult containing normalized text and metric counts
     */
    public NormalizationResult normalize(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return new NormalizationResult("", 0, 0, 0);
        }

        // 1. Unicode Canonical Decomposition followed by Canonical Composition (NFC)
        String text = Normalizer.normalize(rawText, Normalizer.Form.NFC);

        // 2. Normalize all line breaks to standard Unix '\n'
        text = text.replace("\r\n", "\n").replace('\r', '\n');

        // 3. Strip invisible control and zero-width characters
        text = INVISIBLE_CHARS.matcher(text).replaceAll("");
        text = HARMFUL_CONTROL_CHARS.matcher(text).replaceAll("");

        // 4. Convert non-breaking space variants to standard space
        text = NON_BREAKING_SPACES.matcher(text).replaceAll(" ");

        // 5. Standardize bullet points at line starts to standard '• '
        text = BULLET_CHARS.matcher(text).replaceAll("• ");

        // 6. Split into lines to clean horizontal spaces without mangling line breaks
        String[] lines = text.split("\n", -1);
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            // Collapse multiple horizontal spaces within each line
            line = MULTIPLE_HORIZONTAL_SPACES.matcher(line).replaceAll(" ");
            // Trim leading/trailing horizontal whitespace
            line = line.strip();
            sb.append(line);
            if (i < lines.length - 1) {
                sb.append('\n');
            }
        }
        text = sb.toString();

        // 7. Collapse 3+ consecutive newlines into 2
        text = EXCESSIVE_NEWLINES.matcher(text).replaceAll("\n\n");

        // 8. Trim total text boundaries
        text = text.trim();

        // Metric calculations
        int lineCount = text.isEmpty() ? 0 : text.split("\n").length;
        int wordCount = text.isEmpty() ? 0 : text.split("\\s+").length;
        int characterCount = text.length();

        return new NormalizationResult(text, lineCount, wordCount, characterCount);
    }
}

