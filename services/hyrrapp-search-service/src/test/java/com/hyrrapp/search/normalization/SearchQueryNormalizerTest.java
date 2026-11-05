package com.hyrrapp.search.normalization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.index.candidate.CandidateIndexDefinition;
import com.hyrrapp.search.index.company.CompanyIndexDefinition;
import com.hyrrapp.search.index.document.DocumentIndexDefinition;
import com.hyrrapp.search.index.job.JobIndexDefinition;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 19 — SearchQueryNormalizer & Analyzer Compatibility Unit Tests")
class SearchQueryNormalizerTest {

    private SearchQueryNormalizationProperties properties;
    private DefaultSearchQueryNormalizer normalizer;

    @BeforeEach
    void setUp() {
        properties = new SearchQueryNormalizationProperties();
        normalizer = new DefaultSearchQueryNormalizer(properties);
    }

    @Test
    @DisplayName("1. Normal query produces deterministic UNCHANGED output and lowercase tokens")
    void testNormalQuery() {
        NormalizedSearchQuery result = normalizer.normalize("Senior Java Backend Engineer");

        assertThat(result.isValidSearchable()).isTrue();
        assertThat(result.getOutcome()).isEqualTo(QueryNormalizationOutcome.UNCHANGED);
        assertThat(result.getCanonicalDisplayQuery()).isEqualTo("Senior Java Backend Engineer");
        assertThat(result.getNormalizedMatchingQuery()).isEqualTo("senior java backend engineer");
        assertThat(result.getAsciiFoldedQuery()).isEqualTo("senior java backend engineer");
        assertThat(result.getTokens()).containsExactly("senior", "java", "backend", "engineer");
        assertThat(result.getCharacterLength()).isEqualTo(28);
        assertThat(result.getTokenCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("2. Leading, trailing, and repeated whitespace (ASCII, tabs, newlines, NBSP, ideographic) are normalized")
    void testWhitespaceNormalization() {
        String input = " \t\n  Principal\u00A0\u00A0Distributed\u3000Systems   Architect \r\n ";
        NormalizedSearchQuery result = normalizer.normalize(input);

        assertThat(result.isValidSearchable()).isTrue();
        assertThat(result.getOutcome()).isEqualTo(QueryNormalizationOutcome.NORMALIZED);
        assertThat(result.getCanonicalDisplayQuery()).isEqualTo("Principal Distributed Systems Architect");
        assertThat(result.getNormalizedMatchingQuery()).isEqualTo("principal distributed systems architect");
        assertThat(result.getTokens()).containsExactly("principal", "distributed", "systems", "architect");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "     ", "\t\r\n", "\u00A0\u3000", "\u200B\u200C\u200D\uFEFF", "\u0000\u0007\u001F"})
    @DisplayName("3. Blank, whitespace-only, control-only, and zero-width-only inputs produce EMPTY_AFTER_NORMALIZATION")
    void testBlankAndInvisibleInputs(String raw) {
        NormalizedSearchQuery result = normalizer.normalize(raw);

        assertThat(result.isValidSearchable()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION);
        assertThat(result.getTokens()).isEmpty();
        assertThat(result.getCanonicalDisplayQuery()).isEmpty();
    }

    @Test
    @DisplayName("4. Null input safely produces EMPTY_AFTER_NORMALIZATION without throwing NPE")
    void testNullInput() {
        NormalizedSearchQuery result = normalizer.normalize(null);

        assertThat(result.isValidSearchable()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION);
        assertThat(result.getDiagnosticReason()).isNotBlank();
    }

    @Test
    @DisplayName("5. Maximum allowed query length (200 chars) is accepted; 201 chars and >1000 scan limit are rejected")
    void testLengthLimits() {
        // Exact 200-char query (ten 19-char words + 9 spaces = 199 + 1 trailing char = 200)
        String word19 = "abcdefghij123456789"; // 19 chars
        String exact200 = IntStream.range(0, 10).mapToObj(i -> word19).collect(Collectors.joining(" ")) + "a";
        assertThat(exact200.length()).isEqualTo(200);

        NormalizedSearchQuery valid200 = normalizer.normalize(exact200);
        assertThat(valid200.isValidSearchable()).isTrue();
        assertThat(valid200.getCharacterLength()).isEqualTo(200);

        // 201 characters -> rejected
        String over200 = exact200 + "c";
        NormalizedSearchQuery rejected201 = normalizer.normalize(over200);
        assertThat(rejected201.isValidSearchable()).isFalse();
        assertThat(rejected201.getOutcome()).isEqualTo(QueryNormalizationOutcome.REJECTED_LIMIT_EXCEEDED);

        // > 1000 characters -> rejected by pre-scan guard
        String overScan = "a".repeat(1005);
        NormalizedSearchQuery rejectedScan = normalizer.normalize(overScan);
        assertThat(rejectedScan.isValidSearchable()).isFalse();
        assertThat(rejectedScan.getOutcome()).isEqualTo(QueryNormalizationOutcome.REJECTED_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("6. Maximum token count (32 tokens) is enforced")
    void testMaxTokenCountLimit() {
        String thirtyTwoTokens = IntStream.rangeClosed(1, 32)
                .mapToObj(i -> "t" + i)
                .collect(Collectors.joining(" "));
        NormalizedSearchQuery valid32 = normalizer.normalize(thirtyTwoTokens);
        assertThat(valid32.isValidSearchable()).isTrue();
        assertThat(valid32.getTokenCount()).isEqualTo(32);

        String thirtyThreeTokens = thirtyTwoTokens + " t33";
        NormalizedSearchQuery rejected33 = normalizer.normalize(thirtyThreeTokens);
        assertThat(rejected33.isValidSearchable()).isFalse();
        assertThat(rejected33.getOutcome()).isEqualTo(QueryNormalizationOutcome.REJECTED_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("7. Case handling is locale-independent (Locale.ROOT) and preserves display case separately")
    void testLocaleIndependentCaseHandling() {
        Locale previous = Locale.getDefault();
        try {
            // Set default locale to Turkish to verify no locale-sensitive 'I' -> 'ı' corruption occurs
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            NormalizedSearchQuery result = normalizer.normalize("SENIOR IT ARCHITECT");

            assertThat(result.getCanonicalDisplayQuery()).isEqualTo("SENIOR IT ARCHITECT");
            assertThat(result.getNormalizedMatchingQuery()).isEqualTo("senior it architect");
            assertThat(result.getTokens()).containsExactly("senior", "it", "architect");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    @DisplayName("8. Unicode composed (NFC) and combining (NFD) sequences produce identical NFC output and ASCII-folded form")
    void testUnicodeComposedAndCombiningNormalization() {
        String composedNfc = "Café München Résumé";
        String decomposedNfd = Normalizer.normalize(composedNfc, Normalizer.Form.NFD);
        assertThat(decomposedNfd).isNotEqualTo(composedNfc);

        NormalizedSearchQuery fromNfc = normalizer.normalize(composedNfc);
        NormalizedSearchQuery fromNfd = normalizer.normalize(decomposedNfd);

        assertThat(fromNfd.getCanonicalDisplayQuery()).isEqualTo(fromNfc.getCanonicalDisplayQuery());
        assertThat(fromNfd.getCanonicalDisplayQuery()).isEqualTo("Café München Résumé");
        assertThat(fromNfd.getNormalizedMatchingQuery()).isEqualTo("café münchen résumé");
        assertThat(fromNfd.getAsciiFoldedQuery()).isEqualTo("cafe munchen resume");
        assertThat(fromNfd.getTokens()).containsExactly("café", "münchen", "résumé");
    }

    @Test
    @DisplayName("9. Non-Latin scripts (Devanagari, Kanji, Cyrillic, Arabic) are preserved without corruption")
    void testNonLatinScriptsPreserved() {
        String multilingual = "Software बेंगलुरु 東京 Москва القاهرة";
        NormalizedSearchQuery result = normalizer.normalize(multilingual);

        assertThat(result.isValidSearchable()).isTrue();
        assertThat(result.getCanonicalDisplayQuery()).isEqualTo(multilingual);
        assertThat(result.getAsciiFoldedQuery()).isEqualTo("software बेंगलुरु 東京 москва القاهرة");
        assertThat(result.getTokens()).containsExactly("software", "बेंगलुरु", "東京", "москва", "القاهرة");
    }

    @Test
    @DisplayName("10. Technical symbols (C++, C#, F#, .NET, Node.js, CI/CD) are preserved deliberately")
    void testTechnicalSymbolsPreserved() {
        String input = "(C++ / C# / .NET / Node.js / CI/CD Developer!)";
        NormalizedSearchQuery result = normalizer.normalize(input);

        assertThat(result.isValidSearchable()).isTrue();
        assertThat(result.getTokens()).containsExactly("c++", "c#", ".net", "node.js", "ci/cd", "developer");
    }

    @Test
    @DisplayName("11. Hyphenated terms, apostrophes, and multi-dash word separators never concatenate words accidentally")
    void testHyphensAndApostrophes() {
        NormalizedSearchQuery hyphenated = normalizer.normalize("Full-Stack Cloud\u2013Native O\u2019Reilly Engineer");
        assertThat(hyphenated.getCanonicalDisplayQuery()).isEqualTo("Full-Stack Cloud-Native O'Reilly Engineer");
        assertThat(hyphenated.getTokens()).containsExactly("full-stack", "cloud-native", "o'reilly", "engineer");

        // Multi-dash or multi-dot between words must separate rather than concatenate
        NormalizedSearchQuery multiDash = normalizer.normalize("Java---Spring...Boot");
        assertThat(multiDash.getCanonicalDisplayQuery()).isEqualTo("Java Spring Boot");
        assertThat(multiDash.getTokens()).containsExactly("java", "spring", "boot");
    }

    @ParameterizedTest
    @ValueSource(strings = {"...", "!!!", "???", "---", "!@#$%^&*()", "... --- !!!"})
    @DisplayName("12. Punctuation-only queries produce empty token output (EMPTY_AFTER_NORMALIZATION)")
    void testPunctuationOnlyProducesEmptyOutcome(String punctOnly) {
        NormalizedSearchQuery result = normalizer.normalize(punctOnly);

        assertThat(result.isValidSearchable()).isFalse();
        assertThat(result.getOutcome()).isEqualTo(QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION);
        assertThat(result.getTokens()).isEmpty();
    }

    @Test
    @DisplayName("13. Repeated punctuation and idempotence invariants hold across repeated invocations")
    void testRepeatedPunctuationAndIdempotence() {
        String noisy = "  C++++   Developer!!!!   (Remote)...  ";
        NormalizedSearchQuery firstPass = normalizer.normalize(noisy);

        assertThat(firstPass.getCanonicalDisplayQuery()).isEqualTo("C++ Developer! (Remote).");
        assertThat(firstPass.getTokens()).containsExactly("c++", "developer", "remote");

        // Second invocation on identical input produces identical output
        NormalizedSearchQuery repeatCall = normalizer.normalize(noisy);
        assertThat(repeatCall).isEqualTo(firstPass);

        // Idempotence: normalizing the canonicalDisplayQuery again leaves it UNCHANGED with identical tokens
        NormalizedSearchQuery secondPass = normalizer.normalize(firstPass.getCanonicalDisplayQuery());
        assertThat(secondPass.getOutcome()).isEqualTo(QueryNormalizationOutcome.UNCHANGED);
        assertThat(secondPass.getCanonicalDisplayQuery()).isEqualTo(firstPass.getCanonicalDisplayQuery());
        assertThat(secondPass.getNormalizedMatchingQuery()).isEqualTo(firstPass.getNormalizedMatchingQuery());
        assertThat(secondPass.getTokens()).isEqualTo(firstPass.getTokens());
    }

    @Test
    @DisplayName("14. OpenSearchAnalyzerCompatibilityAssessor inspects all 4 canonical index mappings accurately")
    void testAnalyzerCompatibilityAssessor() {
        OpenSearchAnalyzerCompatibilityAssessor assessor = new OpenSearchAnalyzerCompatibilityAssessor(
                new JobIndexDefinition(),
                new CandidateIndexDefinition(),
                new CompanyIndexDefinition(),
                new DocumentIndexDefinition(),
                new ObjectMapper()
        );

        Map<IndexFamily, OpenSearchAnalyzerCompatibilityAssessor.AnalyzerCompatibilityReport> reports =
                assessor.assessAllIndexFamilies();

        assertThat(reports).hasSize(4);
        assertThat(reports).containsKeys(IndexFamily.JOB, IndexFamily.CANDIDATE, IndexFamily.COMPANY, IndexFamily.DOCUMENT);

        for (OpenSearchAnalyzerCompatibilityAssessor.AnalyzerCompatibilityReport report : reports.values()) {
            assertThat(report.lowercaseAligned()).isTrue();
            assertThat(report.asciiFoldingAligned()).isTrue();
            assertThat(report.configuredAnalyzers()).isNotEmpty();
            assertThat(report.configuredNormalizers()).isNotEmpty();
            assertThat(report.documentedMismatches()).hasSize(2);
        }
    }
}
