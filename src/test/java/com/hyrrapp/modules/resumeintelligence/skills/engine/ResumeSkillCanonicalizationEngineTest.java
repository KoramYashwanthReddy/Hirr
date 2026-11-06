package com.hyrrapp.modules.resumeintelligence.skills.engine;

import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedProjectRecord;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.skills.entity.SkillReviewItemEntity;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillCanonicalizationStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchMethod;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import com.hyrrapp.modules.resumeintelligence.skills.model.AmbiguousSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.CanonicalSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.ResumeSkillCanonicalizationProfile;
import com.hyrrapp.modules.resumeintelligence.skills.repository.SkillReviewItemRepository;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.user.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Deterministic Resume Skill Canonicalization Engine Tests")
class ResumeSkillCanonicalizationEngineTest {

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private SkillAliasRepository skillAliasRepository;

    @Mock
    private SkillReviewItemRepository reviewItemRepository;

    private CanonicalSkillDictionary dictionary;
    private ResumeSkillCanonicalizationEngine engine;

    @BeforeEach
    void setUp() {
        dictionary = new CanonicalSkillDictionary();
        lenient().when(skillRepository.findAll()).thenReturn(List.of());
        lenient().when(skillAliasRepository.findAll()).thenReturn(List.of());
        lenient().when(reviewItemRepository.save(any(SkillReviewItemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        engine = new ResumeSkillCanonicalizationEngineImpl(skillRepository, skillAliasRepository, dictionary, reviewItemRepository);
    }

    private RecognizedSection buildSkillsSection(String content) {
        return RecognizedSection.builder()
                .sectionType(SectionType.SKILLS)
                .originalHeading("Skills & Technologies")
                .normalizedHeading("skills & technologies")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .confidenceReason("Exact heading match")
                .orderIndex(1)
                .startLine(1)
                .endLine(10)
                .content(content)
                .lineCount(content.split("\\r?\\n").length)
                .build();
    }

    @Test
    @DisplayName("1. Exact Canonical Matching: directly matches canonical skills with high confidence")
    void testExactCanonicalMatching() {
        String skillsText = "Skills: Java, Python, Docker, Kubernetes, PostgreSQL";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        assertEquals(SkillCanonicalizationStatus.COMPLETED, profile.getStatus());
        assertTrue(profile.getCanonicalSkills().size() >= 5);

        List<String> canonicalNames = profile.getCanonicalSkills().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        assertTrue(canonicalNames.contains("Java"));
        assertTrue(canonicalNames.contains("Python"));
        assertTrue(canonicalNames.contains("Docker"));
        assertTrue(canonicalNames.contains("Kubernetes"));
        assertTrue(canonicalNames.contains("PostgreSQL"));

        // Match method should be EXACT_CANONICAL
        CanonicalSkillMatch javaMatch = profile.getCanonicalSkills().stream()
                .filter(m -> "Java".equalsIgnoreCase(m.getCanonicalName()))
                .findFirst()
                .orElse(null);

        assertNotNull(javaMatch);
        assertEquals(SkillMatchMethod.EXACT_CANONICAL, javaMatch.getMatchMethod());
        assertEquals(1.0, javaMatch.getConfidenceScore());
    }

    @Test
    @DisplayName("2. Exact Alias Matching: maps synonyms and acronyms to canonical terms")
    void testExactAliasMatching() {
        String skillsText = "Technologies: k8s, postgres, js, reactjs, golang, aws";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        List<String> canonicalNames = profile.getCanonicalSkills().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        assertTrue(canonicalNames.contains("Kubernetes"), "k8s should resolve to Kubernetes");
        assertTrue(canonicalNames.contains("PostgreSQL"), "postgres should resolve to PostgreSQL");
        assertTrue(canonicalNames.contains("JavaScript"), "js should resolve to JavaScript");
        assertTrue(canonicalNames.contains("React"), "reactjs should resolve to React");
        assertTrue(canonicalNames.contains("Go"), "golang should resolve to Go");

        CanonicalSkillMatch k8sMatch = profile.getCanonicalSkills().stream()
                .filter(m -> "Kubernetes".equalsIgnoreCase(m.getCanonicalName()))
                .findFirst()
                .orElse(null);

        assertNotNull(k8sMatch);
        assertEquals(SkillMatchMethod.EXACT_ALIAS, k8sMatch.getMatchMethod());
        assertEquals("k8s", k8sMatch.getOriginalTerm());
    }

    @Test
    @DisplayName("3. Normalized Rule Matching: strips version numbers and suffixes deterministically")
    void testNormalizedRuleMatching() {
        String skillsText = "Skills: Java 21, Python 3.12, SpringBoot 3, Angular 17";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        List<String> canonicalNames = profile.getCanonicalSkills().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        assertTrue(canonicalNames.contains("Java"));
        assertTrue(canonicalNames.contains("Python"));
        assertTrue(canonicalNames.contains("Spring Boot"));
        assertTrue(canonicalNames.contains("Angular"));

        CanonicalSkillMatch javaMatch = profile.getCanonicalSkills().stream()
                .filter(m -> "Java".equalsIgnoreCase(m.getCanonicalName()))
                .findFirst()
                .orElse(null);

        assertNotNull(javaMatch);
        assertEquals(SkillMatchMethod.NORMALIZED_RULE, javaMatch.getMatchMethod());
        assertTrue(javaMatch.getConfidenceScore() >= 0.90);
    }

    @Test
    @DisplayName("4. Homonym Boundary Protection: strictly distinguishes Java/JavaScript, C/C++/C#, React/React Native, SQL/PostgreSQL")
    void testHomonymBoundaryProtection() {
        String skillsText = "Core: Java, JavaScript, C, C++, C#, React, React Native, SQL, PostgreSQL, Spring, Spring Boot, .NET";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        List<String> canonicalNames = profile.getCanonicalSkills().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        // 1. Java vs JavaScript
        assertTrue(canonicalNames.contains("Java"));
        assertTrue(canonicalNames.contains("JavaScript"));

        // 2. C vs C++ vs C#
        assertTrue(canonicalNames.contains("C"));
        assertTrue(canonicalNames.contains("C++"));
        assertTrue(canonicalNames.contains("C#"));

        // 3. React vs React Native
        assertTrue(canonicalNames.contains("React"));
        assertTrue(canonicalNames.contains("React Native"));

        // 4. SQL vs PostgreSQL
        assertTrue(canonicalNames.contains("SQL"));
        assertTrue(canonicalNames.contains("PostgreSQL"));

        // 5. Spring vs Spring Boot
        assertTrue(canonicalNames.contains("Spring"));
        assertTrue(canonicalNames.contains("Spring Boot"));

        // 6. .NET
        assertTrue(canonicalNames.contains(".NET"));
    }

    @Test
    @DisplayName("5. Ambiguous Term Detection: identifies collision terms and routes them to triage queue")
    void testAmbiguousTermDetection() {
        String skillsText = "Tools: ES, TF, net";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        assertTrue(profile.getAmbiguousSkills().size() >= 2);

        List<String> rawAmbiguous = profile.getAmbiguousSkills().stream()
                .map(AmbiguousSkillMatch::getOriginalTerm)
                .toList();

        assertTrue(rawAmbiguous.contains("ES"));
        assertTrue(rawAmbiguous.contains("TF"));

        AmbiguousSkillMatch esMatch = profile.getAmbiguousSkills().stream()
                .filter(m -> "ES".equalsIgnoreCase(m.getOriginalTerm()))
                .findFirst()
                .orElse(null);

        assertNotNull(esMatch);
        List<String> candidateNames = esMatch.getCandidateMatches().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        assertTrue(candidateNames.contains("Elasticsearch"));
        assertTrue(candidateNames.contains("ECMAScript"));

        // Verify review items persisted
        verify(reviewItemRepository, atLeastOnce()).save(argThat(entity ->
                entity.getReviewType() == SkillReviewType.AMBIGUOUS
        ));
    }

    @Test
    @DisplayName("6. Unrecognized Term Capture: captures novel terms without polluting taxonomy")
    void testUnrecognizedTermCapture() {
        String skillsText = "Technologies: UltraCustomProprietaryFramework99, Java";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertNotNull(profile);
        assertTrue(profile.getUnrecognizedSkills().size() >= 1);

        boolean found = profile.getUnrecognizedSkills().stream()
                .anyMatch(u -> u.getOriginalTerm().contains("UltraCustomProprietaryFramework99"));

        assertTrue(found, "Novel term must be captured as unrecognized");

        // Verify review item queued
        verify(reviewItemRepository, atLeastOnce()).save(argThat(entity ->
                entity.getReviewType() == SkillReviewType.UNRECOGNIZED &&
                entity.getTerm().contains("UltraCustomProprietaryFramework99")
        ));
    }

    @Test
    @DisplayName("7. Project Technologies Ingestion: integrates extracted technologies from Module 09")
    void testProjectTechnologiesIngestion() {
        String skillsText = "Skills: Java, Spring Boot";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ExtractedProjectRecord project1 = ExtractedProjectRecord.builder()
                .name("Streaming Pipeline")
                .description("High performance ingestion engine")
                .technologies(List.of("Apache Kafka", "Redis", "Java"))
                .build();

        ExtractedQualificationsProfile qualifications = ExtractedQualificationsProfile.builder()
                .projects(List.of(project1))
                .build();

        ResumeSkillCanonicalizationProfile profile = engine.canonicalizeSkills(skillsText, sections, qualifications, 1L, 10L, 5L);

        assertNotNull(profile);
        List<String> canonicalNames = profile.getCanonicalSkills().stream()
                .map(CanonicalSkillMatch::getCanonicalName)
                .toList();

        assertTrue(canonicalNames.contains("Java"));
        assertTrue(canonicalNames.contains("Spring Boot"));
        assertTrue(canonicalNames.contains("Apache Kafka") || canonicalNames.contains("Kafka"));
        assertTrue(canonicalNames.contains("Redis"));

        // No duplicates: Java should appear only once
        long javaCount = profile.getCanonicalSkills().stream()
                .filter(m -> "Java".equalsIgnoreCase(m.getCanonicalName()))
                .count();

        assertEquals(1, javaCount, "Canonical skills must be de-duplicated");
    }

    @Test
    @DisplayName("8. Deterministic Output Contract: identical input runs produce identical canonical results (Zero-AI)")
    void testDeterministicOutputContract() {
        String skillsText = "Skills: Java, Kotlin, Docker, Kubernetes, PostgreSQL, TypeScript, React, Python";
        List<RecognizedSection> sections = List.of(buildSkillsSection(skillsText));

        ResumeSkillCanonicalizationProfile run1 = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);
        ResumeSkillCanonicalizationProfile run2 = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);
        ResumeSkillCanonicalizationProfile run3 = engine.canonicalizeSkills(skillsText, sections, null, 1L, 10L, 5L);

        assertEquals(run1.getCanonicalSkills().size(), run2.getCanonicalSkills().size());
        assertEquals(run2.getCanonicalSkills().size(), run3.getCanonicalSkills().size());

        List<String> list1 = run1.getCanonicalSkills().stream().map(CanonicalSkillMatch::getCanonicalName).sorted().toList();
        List<String> list2 = run2.getCanonicalSkills().stream().map(CanonicalSkillMatch::getCanonicalName).sorted().toList();
        List<String> list3 = run3.getCanonicalSkills().stream().map(CanonicalSkillMatch::getCanonicalName).sorted().toList();

        assertEquals(list1, list2);
        assertEquals(list2, list3);
    }
}
