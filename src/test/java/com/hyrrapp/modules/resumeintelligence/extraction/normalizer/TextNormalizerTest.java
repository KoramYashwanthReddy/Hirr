package com.hyrrapp.modules.resumeintelligence.extraction.normalizer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("TextNormalizer Unit Tests — Deterministic Resume Text Normalization")
class TextNormalizerTest {

    private TextNormalizer normalizer;

    @BeforeEach
    void setUp() {
        normalizer = new TextNormalizer();
    }

    @Test
    @DisplayName("Should normalize line endings across Windows, Mac, and Unix conventions")
    void testNormalizeLineEndings() {
        String input = "Line 1\r\nLine 2\rLine 3\nLine 4";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertFalse(result.normalizedText().contains("\r"));
        assertEquals("Line 1\nLine 2\nLine 3\nLine 4", result.normalizedText());
        assertEquals(4, result.lineCount());
    }

    @Test
    @DisplayName("Should strip invisible zero-width and control characters without corrupting text")
    void testStripInvisibleAndControlCharacters() {
        // Zero-width space (\u200B), BOM (\uFEFF), bell (\u0007)
        String input = "Senior\u200B Java\uFEFF Developer\u0007";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertEquals("Senior Java Developer", result.normalizedText());
    }

    @Test
    @DisplayName("Should convert non-breaking spaces to standard ASCII spaces")
    void testConvertNonBreakingSpaces() {
        // \u00A0 (NBSP), \u202F (Narrow NBSP)
        String input = "Distributed\u00A0Systems\u202FArchitect";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertEquals("Distributed Systems Architect", result.normalizedText());
    }

    @Test
    @DisplayName("Should strictly preserve C++, C#, .NET, and dotjs framework names")
    void testPreserveTechnicalTerminology() {
        String input = "Skills: C++, C#, .NET Core, ASP.NET, Node.js, Next.js, Vue.js, React.js";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertEquals("Skills: C++, C#, .NET Core, ASP.NET, Node.js, Next.js, Vue.js, React.js", result.normalizedText());
        assertTrue(result.normalizedText().contains("C++"));
        assertTrue(result.normalizedText().contains("C#"));
        assertTrue(result.normalizedText().contains(".NET Core"));
        assertTrue(result.normalizedText().contains("Node.js"));
    }

    @Test
    @DisplayName("Should strictly preserve slash-separated terms like CI/CD and TCP/IP")
    void testPreserveSlashSeparatedTerms() {
        String input = "Experience with CI/CD pipelines, DevOps, and TCP/IP networking.";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertTrue(result.normalizedText().contains("CI/CD"));
        assertTrue(result.normalizedText().contains("TCP/IP"));
    }

    @Test
    @DisplayName("Should preserve email addresses, URLs, version numbers, and phone numbers")
    void testPreserveContactsUrlsAndDates() {
        String input = "Email: candidate@hyrrapp.com | URL: https://github.com/hyrrapp/project | Phone: +1 (555) 019-2834 | Java 21 LTS | 2021-2026";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertTrue(result.normalizedText().contains("candidate@hyrrapp.com"));
        assertTrue(result.normalizedText().contains("https://github.com/hyrrapp/project"));
        assertTrue(result.normalizedText().contains("+1 (555) 019-2834"));
        assertTrue(result.normalizedText().contains("Java 21 LTS"));
        assertTrue(result.normalizedText().contains("2021-2026"));
    }

    @Test
    @DisplayName("Should collapse consecutive horizontal spaces while trimming line endings")
    void testCollapseHorizontalSpaces() {
        String input = "Senior    Staff     Engineer   \n   Bangalore,    India   ";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertEquals("Senior Staff Engineer\nBangalore, India", result.normalizedText());
    }

    @Test
    @DisplayName("Should standardize diverse bullet characters to consistent bullet point")
    void testStandardizeBullets() {
        String input = "• Led backend team\n- Architected microservices\n* Reduced p99 latency";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertTrue(result.normalizedText().contains("• Led backend team"));
    }

    @Test
    @DisplayName("Should collapse 3+ consecutive newlines to two newlines for paragraph preservation")
    void testCollapseExcessiveNewlines() {
        String input = "Section 1: Experience\n\n\n\n\nSection 2: Education";
        TextNormalizer.NormalizationResult result = normalizer.normalize(input);

        assertEquals("Section 1: Experience\n\nSection 2: Education", result.normalizedText());
    }

    @Test
    @DisplayName("Should produce deterministic and identical output on repeated runs")
    void testDeterministicRepeatability() {
        String input = "  Dr. Jane Doe, Ph.D.  \nC++ & .NET Lead\nEmail: jane@example.com\n\n\n• Point 1\u00A0\u200B\n";

        TextNormalizer.NormalizationResult run1 = normalizer.normalize(input);
        TextNormalizer.NormalizationResult run2 = normalizer.normalize(input);

        assertEquals(run1.normalizedText(), run2.normalizedText());
        assertEquals(run1.characterCount(), run2.characterCount());
        assertEquals(run1.wordCount(), run2.wordCount());
        assertEquals(run1.lineCount(), run2.lineCount());
    }

    @Test
    @DisplayName("Should handle empty or null string gracefully")
    void testHandleEmptyOrNull() {
        TextNormalizer.NormalizationResult emptyRes = normalizer.normalize("");
        assertEquals("", emptyRes.normalizedText());
        assertEquals(0, emptyRes.characterCount());

        TextNormalizer.NormalizationResult nullRes = normalizer.normalize(null);
        assertEquals("", nullRes.normalizedText());
        assertEquals(0, nullRes.characterCount());
    }
}

