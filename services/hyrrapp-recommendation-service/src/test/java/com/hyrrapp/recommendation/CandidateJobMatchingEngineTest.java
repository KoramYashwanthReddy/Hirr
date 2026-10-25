package com.hyrrapp.recommendation;

import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.service.CandidateJobMatchingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class CandidateJobMatchingEngineTest {

    private CandidateJobMatchingEngine engine;

    @BeforeEach
    void setUp() {
        engine = new CandidateJobMatchingEngine();
    }

    @Test
    @DisplayName("Evaluate: Excellent match with 100% required skills and senior experience")
    void testExcellentMatch() {
        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(101L)
                .title("Senior Java Engineer")
                .company("Acme Global")
                .companyDomain("acme.com")
                .location("Bangalore, India")
                .department("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .parsedRequiredSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .parsedPreferredSkills(List.of("Kafka", "Docker"))
                .build();

        CandidateQualificationView candidate = CandidateQualificationView.builder()
                .candidateId(1L)
                .fullName("Alex Developer")
                .headline("Senior Java Engineer | Microservices Specialist")
                .location("Bangalore, India")
                .yearsOfExperience(6.5)
                .allSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Kafka", "Docker", "Git"))
                .verifiedSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .proficientSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Kafka"))
                .degrees(List.of("B.Tech in Computer Science"))
                .preferredWorkModes(List.of("HYBRID", "REMOTE"))
                .preferredEmploymentTypes(List.of("FULL_TIME"))
                .build();

        JobCompatibilityResponseDto result = engine.evaluate(job, candidate, false);

        assertNotNull(result);
        assertEquals(101L, result.getJobId());
        assertTrue(result.getCompatibilityScore() >= 85.0, "Score should be >= 85 for excellent match, was: " + result.getCompatibilityScore());
        assertEquals("EXCELLENT_MATCH", result.getCompatibilityLevel());
        assertEquals(3, result.getMatchedRequiredSkills().size());
        assertTrue(result.getMissingRequiredSkills().isEmpty());
        assertFalse(result.getKeyStrengths().isEmpty());
        assertNotNull(result.getOverallExplanation());
        assertEquals(7, result.getDimensionScores().size());
    }

    @Test
    @DisplayName("Evaluate: Moderate match with partial skills and tenure deficit")
    void testModerateMatch() {
        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(102L)
                .title("Principal Cloud Architect")
                .company("CloudWorks")
                .experienceLevel("LEAD")
                .parsedRequiredSkills(List.of("Kubernetes", "AWS", "Terraform", "Go"))
                .parsedPreferredSkills(List.of("Kafka", "Istio"))
                .build();

        CandidateQualificationView candidate = CandidateQualificationView.builder()
                .candidateId(2L)
                .fullName("Junior Engineer")
                .headline("Software Engineer")
                .yearsOfExperience(2.0)
                .allSkills(List.of("AWS", "Docker"))
                .verifiedSkills(List.of("AWS"))
                .proficientSkills(List.of("AWS"))
                .degrees(List.of("B.Sc"))
                .build();

        JobCompatibilityResponseDto result = engine.evaluate(job, candidate, false);

        assertNotNull(result);
        assertTrue(result.getCompatibilityScore() < 70.0, "Score should be moderate/developing fit for junior against lead role");
        assertFalse(result.getMissingRequiredSkills().isEmpty());
        assertFalse(result.getSkillGapsToAddress().isEmpty());
    }

    @Test
    @DisplayName("Evaluate: Remote job gives maximum location compatibility score")
    void testRemoteJobLocationCompatibility() {
        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(103L)
                .title("Remote Backend Dev")
                .department("FULL_REMOTE")
                .parsedRequiredSkills(List.of("Java"))
                .build();

        CandidateQualificationView candidate = CandidateQualificationView.builder()
                .candidateId(3L)
                .allSkills(List.of("Java"))
                .preferredWorkModes(List.of("ON_SITE")) // Even if preference differs, full remote gives 5.0
                .build();

        JobCompatibilityResponseDto result = engine.evaluate(job, candidate, false);

        var locDim = result.getDimensionScores().stream()
                .filter(d -> d.getDimensionName().contains("Location"))
                .findFirst()
                .orElse(null);

        assertNotNull(locDim);
        assertEquals(5.0, locDim.getScore(), "Remote jobs must score 5.0 in location compatibility");
    }
}
