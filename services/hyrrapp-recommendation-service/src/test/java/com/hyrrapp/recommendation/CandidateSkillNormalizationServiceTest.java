package com.hyrrapp.recommendation;

import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.service.CandidateSkillNormalizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 38 — Candidate Skill Normalization Unit Tests")
class CandidateSkillNormalizationServiceTest {

    private CandidateSkillNormalizationService normalizationService;

    @BeforeEach
    void setUp() {
        normalizationService = new CandidateSkillNormalizationService();
    }

    @Test
    @DisplayName("Should normalize common aliases and variations to canonical forms")
    void testNormalizeAliases() {
        assertEquals("kubernetes", normalizationService.normalize("k8s"));
        assertEquals("kubernetes", normalizationService.normalize("  KUBERNETES  "));
        assertEquals("docker", normalizationService.normalize("Docker"));
        assertEquals("apache kafka", normalizationService.normalize("kafka"));
        assertEquals("apache kafka", normalizationService.normalize("Apache Kafka"));
        assertEquals("react", normalizationService.normalize("reactjs"));
        assertEquals("react", normalizationService.normalize("React.js"));
        assertEquals("postgresql", normalizationService.normalize("postgres"));
        assertEquals("spring boot", normalizationService.normalize("springboot"));
        assertEquals("spring boot", normalizationService.normalize("spring-boot"));
        assertEquals("aws", normalizationService.normalize("amazon web services"));
        assertEquals("ci/cd", normalizationService.normalize("cicd"));
    }

    @Test
    @DisplayName("Should convert to clean canonical display names")
    void testToCanonicalDisplayName() {
        assertEquals("Kubernetes", normalizationService.toCanonicalDisplayName("k8s"));
        assertEquals("Apache Kafka", normalizationService.toCanonicalDisplayName("kafka"));
        assertEquals("Spring Boot", normalizationService.toCanonicalDisplayName("springboot"));
        assertEquals("PostgreSQL", normalizationService.toCanonicalDisplayName("postgres"));
        assertEquals("AWS", normalizationService.toCanonicalDisplayName("aws"));
        assertEquals("GraphQL", normalizationService.toCanonicalDisplayName("graphql"));
    }

    @Test
    @DisplayName("Should infer appropriate skill categories accurately")
    void testInferCategory() {
        assertEquals(SkillCategory.CLOUD_DEVOPS, normalizationService.inferCategory("Kubernetes"));
        assertEquals(SkillCategory.CLOUD_DEVOPS, normalizationService.inferCategory("Docker"));
        assertEquals(SkillCategory.CLOUD_DEVOPS, normalizationService.inferCategory("AWS"));
        assertEquals(SkillCategory.DATABASE, normalizationService.inferCategory("PostgreSQL"));
        assertEquals(SkillCategory.DATABASE, normalizationService.inferCategory("Redis"));
        assertEquals(SkillCategory.FRAMEWORK, normalizationService.inferCategory("Spring Boot"));
        assertEquals(SkillCategory.FRAMEWORK, normalizationService.inferCategory("React"));
        assertEquals(SkillCategory.ARCHITECTURE, normalizationService.inferCategory("Distributed Systems"));
        assertEquals(SkillCategory.METHODOLOGY, normalizationService.inferCategory("Agile Scrum"));
        assertEquals(SkillCategory.SOFT_SKILL, normalizationService.inferCategory("Team Leadership"));
    }

    @Test
    @DisplayName("Should handle empty or null input gracefully")
    void testHandleNullAndEmpty() {
        assertEquals("", normalizationService.normalize(null));
        assertEquals("", normalizationService.normalize("   "));
        assertEquals("", normalizationService.toCanonicalDisplayName(null));
        assertEquals("", normalizationService.toCanonicalDisplayName("   "));
        assertEquals(SkillCategory.TECHNICAL, normalizationService.inferCategory(null));
    }
}
