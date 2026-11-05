package com.hyrrapp.modules.search.highlight;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.*;
import com.hyrrapp.modules.search.suggestion.CanonicalJobTitleDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalLocationDictionary;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and Integration tests for HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization.
 */
class SearchHighlightServiceTest {

    private CanonicalSkillDictionary skillDictionary;
    private CanonicalJobTitleDictionary jobTitleDictionary;
    private CanonicalLocationDictionary locationDictionary;
    private DeterministicQueryTermExtractor termExtractor;
    private ContextualSnippetGenerator snippetGenerator;
    private SearchHighlightService highlightService;
    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        skillDictionary = new CanonicalSkillDictionary();
        jobTitleDictionary = new CanonicalJobTitleDictionary();
        locationDictionary = new CanonicalLocationDictionary();
        termExtractor = new DeterministicQueryTermExtractor(skillDictionary, jobTitleDictionary, locationDictionary);
        snippetGenerator = new ContextualSnippetGenerator();
        highlightService = new SearchHighlightServiceImpl(termExtractor, snippetGenerator);

        testUser = UserPrincipal.builder()
                .id(201L)
                .email("recruiter@careertrack.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
    }

    @Test
    void testExactKeywordHighlighting() {
        HighlightRequest request = HighlightRequest.builder()
                .query("Java")
                .domain("CANDIDATE")
                .resultId("cand_101")
                .fields(Map.of(
                        "headline", "Lead Java Developer with microservices expertise",
                        "summary", "Experienced engineer focusing on high-throughput backend systems."
                ))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        assertEquals("cand_101", evidence.getResultId());
        assertTrue(evidence.getTotalMatchCount() > 0);
        assertTrue(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Java")));
        assertFalse(evidence.getSnippets().isEmpty());

        SearchResultSnippetDto headlineSnippet = evidence.getSnippets().stream()
                .filter(s -> "headline".equals(s.getField()))
                .findFirst()
                .orElse(null);

        assertNotNull(headlineSnippet);
        assertTrue(headlineSnippet.getSnippetHtml().contains("<mark class=\"srch-hl srch-hl-keyword\">Java</mark>"));
        assertTrue(headlineSnippet.getSegments().stream().anyMatch(seg -> seg.isMatched() && seg.getText().equalsIgnoreCase("Java")));
    }

    @Test
    void testExactPhraseHighlighting() {
        HighlightRequest request = HighlightRequest.builder()
                .query("\"Senior Software Engineer\"")
                .domain("JOB")
                .resultId("job_202")
                .fields(Map.of(
                        "title", "Hiring a Senior Software Engineer for Core Banking",
                        "description", "We need a Senior Software Engineer with deep distributed systems background."
                ))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        assertTrue(evidence.getMatchedPhrases().stream().anyMatch(p -> p.equalsIgnoreCase("Senior Software Engineer")));
        assertFalse(evidence.getSnippets().isEmpty());

        for (SearchResultSnippetDto snippet : evidence.getSnippets()) {
            assertTrue(snippet.getSnippetHtml().contains("srch-hl-exact_phrase"));
            assertTrue(snippet.getSegments().stream()
                    .anyMatch(seg -> seg.isMatched() && seg.getText().equalsIgnoreCase("Senior Software Engineer")));
        }
    }

    @Test
    void testBooleanAndOrHandling() {
        HighlightRequest request = HighlightRequest.builder()
                .query("Java AND Spring OR Kubernetes")
                .domain("CANDIDATE")
                .resultId("cand_103")
                .fields(Map.of(
                        "skills", "Java, Spring Boot, Docker, Kubernetes, AWS",
                        "summary", "Passionate about cloud-native Java architectures."
                ))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        // AND / OR boolean operators should NOT be positive match terms
        assertFalse(evidence.getMatchedKeywords().contains("AND"));
        assertFalse(evidence.getMatchedKeywords().contains("OR"));
        assertTrue(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Java")));
        assertTrue(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Spring")));
        assertTrue(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Kubernetes")));
        assertTrue(evidence.getTotalMatchCount() >= 3);
    }

    @Test
    void testBooleanNotExclusion_NeverHighlighted() {
        // Query: "Java NOT Python" — Python must NOT be highlighted as a positive match!
        HighlightRequest request = HighlightRequest.builder()
                .query("Java NOT Python")
                .domain("CANDIDATE")
                .resultId("cand_104")
                .fields(Map.of(
                        "summary", "Java backend specialist. Former Python scripting enthusiast."
                ))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        // Excluded terms must NEVER appear in matched keywords/phrases
        assertFalse(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Python")));
        assertTrue(evidence.getMatchedKeywords().stream().anyMatch(k -> k.equalsIgnoreCase("Java")));

        SearchResultSnippetDto summarySnippet = evidence.getSnippets().get(0);
        assertTrue(summarySnippet.getSnippetHtml().contains("<mark class=\"srch-hl srch-hl-keyword\">Java</mark>"));
        assertFalse(summarySnippet.getSnippetHtml().contains("<mark class=\"srch-hl srch-hl-keyword\">Python</mark>"));
        assertFalse(summarySnippet.getSnippetHtml().contains("srch-hl-keyword\">Python"));

        // In segments, Python should NOT be marked matched
        boolean pythonHighlighted = summarySnippet.getSegments().stream()
                .anyMatch(seg -> seg.isMatched() && seg.getText().equalsIgnoreCase("Python"));
        assertFalse(pythonHighlighted, "Excluded term 'Python' must NEVER be marked as matched in segments!");
    }

    @Test
    void testFieldAwareIsolation_AuthorizedFieldsOnly() {
        // Restricted fields should be completely stripped
        HighlightRequest request = HighlightRequest.builder()
                .query("Java")
                .domain("CANDIDATE")
                .resultId("cand_105")
                .fields(Map.of(
                        "headline", "Java Architect",
                        "internalRecruiterNotes", "Candidate asked for $250k Java salary",
                        "confidentialFeedback", "Weak on algorithmic Java interviews"
                ))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        // Evidence should only contain authorized field matches
        assertFalse(evidence.getFieldMatches().containsKey("internalRecruiterNotes"));
        assertFalse(evidence.getFieldMatches().containsKey("confidentialFeedback"));
        assertTrue(evidence.getFieldMatches().containsKey("headline"));

        // No snippets generated for unauthorized fields
        assertTrue(evidence.getSnippets().stream().noneMatch(s -> "internalRecruiterNotes".equals(s.getField())));
        assertTrue(evidence.getSnippets().stream().noneMatch(s -> "confidentialFeedback".equals(s.getField())));
    }

    @Test
    void testSnippetLengthBoundingAndBoundarySnapping() {
        String longText = "CareerTrack is building next generation AI talent discovery engines. " +
                "We are seeking an exceptional Principal Engineer with deep Java expertise to design low-latency systems. " +
                "The ideal candidate will have at least eight years building distributed platforms in Java, " +
                "modern stream processing frameworks, and cloud-native Kubernetes architectures. " +
                "This role reports to the VP of Engineering and collaborates with product managers worldwide.";

        HighlightRequest request = HighlightRequest.builder()
                .query("Java")
                .domain("JOB")
                .resultId("job_301")
                .maxSnippetLength(120)
                .maxSnippets(2)
                .fields(Map.of("description", longText))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        assertFalse(evidence.getSnippets().isEmpty());
        SearchResultSnippetDto snippet = evidence.getSnippets().get(0);

        // Bounded length: snippetText should be within bounded range (~140 chars max + margin)
        String rawText = snippet.getSnippetText();
        assertTrue(rawText.length() <= 160, "Snippet length exceeded bounded limit: " + rawText.length());
        assertTrue(snippet.getSnippetHtml().contains("<mark class=\"srch-hl"));
    }

    @Test
    void testHtmlEntityEscaping_XssProtection() {
        String maliciousText = "Senior Developer <script>alert('XSS')</script> and <img src=x onerror=alert(1)> Java expert";

        HighlightRequest request = HighlightRequest.builder()
                .query("Java")
                .domain("CANDIDATE")
                .resultId("cand_malicious")
                .fields(Map.of("headline", maliciousText))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        SearchResultSnippetDto snippet = evidence.getSnippets().get(0);
        String html = snippet.getSnippetHtml();

        // Must NOT contain unescaped script tags
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("</script>"));
        assertFalse(html.contains("<img src=x onerror=alert(1)>"));

        // Must contain escaped entities
        assertTrue(html.contains("&lt;script&gt;") || html.contains("&lt;img"));
        // Must contain safe mark tags
        assertTrue(html.contains("<mark class=\"srch-hl srch-hl-keyword\">Java</mark>"));
    }

    @Test
    void testBatchGeneration() {
        HighlightBatchRequest batchRequest = HighlightBatchRequest.builder()
                .query("Java Kubernetes")
                .domain("CANDIDATE")
                .items(List.of(
                        Map.of("resultId", "cand_1", "fields", Map.of("headline", "Java Developer")),
                        Map.of("resultId", "cand_2", "fields", Map.of("skills", "Kubernetes, Docker, Go")),
                        Map.of("resultId", "cand_3", "fields", Map.of("headline", "Ruby on Rails Engineer"))
                ))
                .build();

        HighlightBatchResponse response = highlightService.generateBatchHighlights(batchRequest, testUser);

        assertNotNull(response);
        assertEquals("Java Kubernetes", response.getQuery());
        assertEquals(3, response.getTotalItems());
        assertEquals(3, response.getItems().size());

        HighlightEvidenceDto cand1 = response.getItems().stream()
                .filter(i -> "cand_1".equals(i.getResultId()))
                .findFirst()
                .orElse(null);
        assertNotNull(cand1);
        assertTrue(cand1.getTotalMatchCount() > 0);

        HighlightEvidenceDto cand2 = response.getItems().stream()
                .filter(i -> "cand_2".equals(i.getResultId()))
                .findFirst()
                .orElse(null);
        assertNotNull(cand2);
        assertTrue(cand2.getTotalMatchCount() > 0);

        HighlightEvidenceDto cand3 = response.getItems().stream()
                .filter(i -> "cand_3".equals(i.getResultId()))
                .findFirst()
                .orElse(null);
        assertNotNull(cand3);
        assertEquals(0, cand3.getTotalMatchCount());
    }

    @Test
    void testConfigurationDefaults() {
        SearchHighlightConfig config = highlightService.getConfiguration(testUser);

        assertNotNull(config);
        assertTrue(config.isBooleanAware());
        assertTrue(config.isExactPhraseEnabled());
        assertTrue(config.isFieldAuthorizationEnforced());
        assertEquals(140, config.getMaxSnippetLength());
        assertEquals(2, config.getMaxSnippetsPerField());
        assertNotNull(config.getHighlightFields());
        assertTrue(config.getHighlightFields().contains("headline"));
        assertTrue(config.getHighlightFields().contains("skills"));
    }

    @Test
    void testNoMatchFallback() {
        HighlightRequest request = HighlightRequest.builder()
                .query("Python Django")
                .domain("CANDIDATE")
                .resultId("cand_nomatch")
                .fields(Map.of("headline", "Java and Spring Boot Engineer"))
                .build();

        HighlightEvidenceDto evidence = highlightService.generateHighlights(request, testUser);

        assertNotNull(evidence);
        assertEquals(0, evidence.getTotalMatchCount());
        assertTrue(evidence.getMatchedKeywords().isEmpty());
    }
}
