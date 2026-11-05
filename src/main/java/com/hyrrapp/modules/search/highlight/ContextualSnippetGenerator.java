package com.hyrrapp.modules.search.highlight;

import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.HighlightSegmentDto;
import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.SearchResultSnippetDto;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Contextual Snippet Generator with Safe Segment Decomposition (HUSP Module 77).
 * Identifies highest-density match windows, preserves readable word boundaries, and generates safe HTML.
 */
@Component
public class ContextualSnippetGenerator {

    public record MatchSpan(int start, int end, String text, HighlightMatchType type, String term) {}

    public List<SearchResultSnippetDto> generateSnippets(
            String text,
            String field,
            List<String> positiveTerms,
            List<String> exactPhrases,
            int maxSnippetLength,
            int maxSnippets
    ) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyList();
        }

        int targetLen = Math.max(60, Math.min(maxSnippetLength, 400));
        int maxCount = Math.max(1, Math.min(maxSnippets, 5));

        // 1. Locate all match spans
        List<MatchSpan> spans = findMatchSpans(text, positiveTerms, exactPhrases);

        if (spans.isEmpty()) {
            // Fallback: Default prefix snippet
            String truncated = truncateToWordBoundary(text, targetLen);
            String safeText = escapeHtml(truncated);
            SearchResultSnippetDto snippet = SearchResultSnippetDto.builder()
                    .field(field)
                    .snippetText(truncated)
                    .snippetHtml(safeText)
                    .segments(List.of(HighlightSegmentDto.builder()
                            .text(truncated)
                            .matched(false)
                            .field(field)
                            .build()))
                    .matchCount(0)
                    .startOffset(0)
                    .endOffset(truncated.length())
                    .snippetIndex(0)
                    .build();
            return List.of(snippet);
        }

        // 2. Cluster spans into distinct non-overlapping window regions
        List<SearchResultSnippetDto> results = new ArrayList<>();
        Set<Integer> coveredSpanIndices = new HashSet<>();

        for (int sIdx = 0; sIdx < spans.size() && results.size() < maxCount; sIdx++) {
            if (coveredSpanIndices.contains(sIdx)) {
                continue;
            }

            MatchSpan anchor = spans.get(sIdx);
            int windowStart = Math.max(0, anchor.start() - (targetLen / 3));
            int windowEnd = Math.min(text.length(), windowStart + targetLen);

            if (windowEnd == text.length()) {
                windowStart = Math.max(0, windowEnd - targetLen);
            }

            // Snap to word/sentence boundaries
            int cleanStart = snapToWordStart(text, windowStart);
            int cleanEnd = snapToWordEnd(text, windowEnd);

            // Collect spans inside this window
            List<MatchSpan> windowSpans = new ArrayList<>();
            for (int i = 0; i < spans.size(); i++) {
                MatchSpan sp = spans.get(i);
                if (sp.start() >= cleanStart && sp.end() <= cleanEnd) {
                    windowSpans.add(sp);
                    coveredSpanIndices.add(i);
                }
            }

            if (windowSpans.isEmpty()) {
                windowSpans.add(anchor);
                coveredSpanIndices.add(sIdx);
            }

            // Build snippet text, HTML, and segments
            SearchResultSnippetDto snippet = buildSnippetDto(
                    text, field, cleanStart, cleanEnd, windowSpans, results.size()
            );
            results.add(snippet);
        }

        return results;
    }

    private List<MatchSpan> findMatchSpans(String text, List<String> positiveTerms, List<String> exactPhrases) {
        List<MatchSpan> rawSpans = new ArrayList<>();

        // 1. Exact phrases first (higher precedence)
        if (exactPhrases != null) {
            for (String phrase : exactPhrases) {
                if (phrase == null || phrase.trim().isEmpty()) continue;
                Pattern p = Pattern.compile("(?i)\\b" + Pattern.quote(phrase.trim()) + "\\b");
                Matcher m = p.matcher(text);
                while (m.find()) {
                    rawSpans.add(new MatchSpan(m.start(), m.end(), m.group(), HighlightMatchType.EXACT_PHRASE, phrase));
                }
            }
        }

        // 2. Individual positive terms
        if (positiveTerms != null) {
            for (String term : positiveTerms) {
                if (term == null || term.trim().length() < 2) continue;
                Pattern p = Pattern.compile("(?i)\\b" + Pattern.quote(term.trim()) + "\\b");
                Matcher m = p.matcher(text);
                while (m.find()) {
                    rawSpans.add(new MatchSpan(m.start(), m.end(), m.group(), HighlightMatchType.KEYWORD, term));
                }
            }
        }

        // Sort by start index ascending, longer spans first on collision
        rawSpans.sort((a, b) -> {
            if (a.start() != b.start()) return Integer.compare(a.start(), b.start());
            return Integer.compare(b.end(), a.end());
        });

        // Resolve overlapping spans
        List<MatchSpan> resolved = new ArrayList<>();
        int lastEnd = -1;
        for (MatchSpan sp : rawSpans) {
            if (sp.start() >= lastEnd) {
                resolved.add(sp);
                lastEnd = sp.end();
            }
        }

        return resolved;
    }

    private SearchResultSnippetDto buildSnippetDto(
            String fullText,
            String field,
            int start,
            int end,
            List<MatchSpan> spans,
            int index
    ) {
        boolean hasLeadingEllipsis = start > 0;
        boolean hasTrailingEllipsis = end < fullText.length();

        String rawWindow = fullText.substring(start, end);
        StringBuilder snippetText = new StringBuilder();
        StringBuilder snippetHtml = new StringBuilder();
        List<HighlightSegmentDto> segments = new ArrayList<>();

        if (hasLeadingEllipsis) {
            snippetText.append("... ");
            snippetHtml.append("... ");
            segments.add(HighlightSegmentDto.builder().text("... ").matched(false).field(field).build());
        }

        int curr = start;
        for (MatchSpan sp : spans) {
            if (sp.start() > curr) {
                String plain = fullText.substring(curr, sp.start());
                snippetText.append(plain);
                snippetHtml.append(escapeHtml(plain));
                segments.add(HighlightSegmentDto.builder().text(plain).matched(false).field(field).build());
            }

            String matchText = fullText.substring(sp.start(), sp.end());
            snippetText.append(matchText);
            snippetHtml.append("<mark class=\"srch-hl srch-hl-").append(sp.type().name().toLowerCase(Locale.ROOT))
                    .append("\">").append(escapeHtml(matchText)).append("</mark>");

            segments.add(HighlightSegmentDto.builder()
                    .text(matchText)
                    .matched(true)
                    .matchType(sp.type())
                    .term(sp.term())
                    .field(field)
                    .build());

            curr = sp.end();
        }

        if (curr < end) {
            String tail = fullText.substring(curr, end);
            snippetText.append(tail);
            snippetHtml.append(escapeHtml(tail));
            segments.add(HighlightSegmentDto.builder().text(tail).matched(false).field(field).build());
        }

        if (hasTrailingEllipsis) {
            snippetText.append(" ...");
            snippetHtml.append(" ...");
            segments.add(HighlightSegmentDto.builder().text(" ...").matched(false).field(field).build());
        }

        return SearchResultSnippetDto.builder()
                .field(field)
                .snippetText(snippetText.toString())
                .snippetHtml(snippetHtml.toString())
                .segments(segments)
                .matchCount(spans.size())
                .startOffset(start)
                .endOffset(end)
                .snippetIndex(index)
                .build();
    }

    private int snapToWordStart(String text, int pos) {
        if (pos <= 0) return 0;
        int p = pos;
        while (p > 0 && !Character.isWhitespace(text.charAt(p - 1))) {
            p--;
        }
        return p;
    }

    private int snapToWordEnd(String text, int pos) {
        if (pos >= text.length()) return text.length();
        int p = pos;
        while (p < text.length() && !Character.isWhitespace(text.charAt(p))) {
            p++;
        }
        return p;
    }

    private String truncateToWordBoundary(String text, int maxLen) {
        if (text.length() <= maxLen) return text;
        int end = snapToWordEnd(text, maxLen);
        if (end > maxLen + 20) {
            end = maxLen;
        }
        return text.substring(0, Math.min(text.length(), end)) + " ...";
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

