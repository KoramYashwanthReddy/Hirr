package com.hyrrapp.recommendation;

import com.hyrrapp.recommendation.dto.*;
import com.hyrrapp.recommendation.entity.CareerReadinessSnapshot;
import com.hyrrapp.recommendation.enums.ReadinessLevel;
import com.hyrrapp.recommendation.enums.SkillCategory;
import com.hyrrapp.recommendation.enums.SkillProficiencyLevel;
import com.hyrrapp.recommendation.enums.SkillVerificationStatus;
import com.hyrrapp.recommendation.repository.CareerReadinessSnapshotRepository;
import com.hyrrapp.recommendation.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 38 — Career Intelligence & Skill Gap Service Unit Tests")
class CareerIntelligenceServiceUnitTest {

    @Mock
    private CandidateSkillInventoryService inventoryService;

    @Mock
    private CandidateJobMatchingService matchingService;

    @Mock
    private CareerReadinessSnapshotRepository snapshotRepository;

    private CandidateSkillNormalizationService normalizationService;
    private CareerIntelligenceServiceImpl careerIntelligenceService;

    @BeforeEach
    void setUp() {
        normalizationService = new CandidateSkillNormalizationService();
        careerIntelligenceService = new CareerIntelligenceServiceImpl(
                inventoryService,
                matchingService,
                normalizationService,
                snapshotRepository
        );
    }

    @Test
    @DisplayName("Should evaluate 100% skill match when candidate satisfies all required and preferred skills")
    void testSkillGapCalculationPerfectMatch() {
        Long candidateId = 101L;
        Long jobId = 201L;

        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(jobId)
                .title("Senior Backend Engineer")
                .company("Acme Cloud Corp")
                .parsedRequiredSkills(List.of("Java", "Spring Boot"))
                .parsedPreferredSkills(List.of("PostgreSQL"))
                .build();
        when(matchingService.getJobPosting(jobId)).thenReturn(job);

        List<CandidateSkillDto> userSkills = List.of(
                CandidateSkillDto.builder().skillName("Java").proficiencyLevel(SkillProficiencyLevel.EXPERT).build(),
                CandidateSkillDto.builder().skillName("Spring Boot").proficiencyLevel(SkillProficiencyLevel.ADVANCED).build(),
                CandidateSkillDto.builder().skillName("PostgreSQL").proficiencyLevel(SkillProficiencyLevel.INTERMEDIATE).build()
        );
        when(inventoryService.getCandidateSkills(candidateId)).thenReturn(userSkills);
        when(snapshotRepository.save(any(CareerReadinessSnapshot.class))).thenAnswer(inv -> inv.getArgument(0));

        JobSkillGapAnalysisDto result = careerIntelligenceService.analyzeJobSkillGap(candidateId, jobId);

        assertNotNull(result);
        assertEquals(2, result.getMatchedRequiredSkills().size());
        assertEquals(1, result.getMatchedPreferredSkills().size());
        assertTrue(result.getMissingRequiredSkills().isEmpty());
        assertTrue(result.getMissingPreferredSkills().isEmpty());
        assertEquals(100.0, result.getRequiredSkillsCoverage());
        assertEquals(100.0, result.getPreferredSkillsCoverage());
        assertEquals(ReadinessLevel.EXCELLENT, result.getReadinessLevel());
        verify(snapshotRepository, times(1)).save(any(CareerReadinessSnapshot.class));
    }

    @Test
    @DisplayName("Should identify missing required, missing preferred, and partially supported skills")
    void testSkillGapCalculationPartialAndMissing() {
        Long candidateId = 102L;
        Long jobId = 202L;

        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(jobId)
                .title("Platform Engineer")
                .company("CloudOps Global")
                .parsedRequiredSkills(List.of("Java", "Kubernetes"))
                .parsedPreferredSkills(List.of("AWS", "Terraform"))
                .build();
        when(matchingService.getJobPosting(jobId)).thenReturn(job);

        List<CandidateSkillDto> userSkills = List.of(
                CandidateSkillDto.builder().skillName("Java").proficiencyLevel(SkillProficiencyLevel.BEGINNER).build()
        );
        when(inventoryService.getCandidateSkills(candidateId)).thenReturn(userSkills);
        when(snapshotRepository.save(any(CareerReadinessSnapshot.class))).thenAnswer(inv -> inv.getArgument(0));

        JobSkillGapAnalysisDto result = careerIntelligenceService.analyzeJobSkillGap(candidateId, jobId);

        assertNotNull(result);
        assertEquals(1, result.getMatchedRequiredSkills().size());
        assertEquals(1, result.getMissingRequiredSkills().size());
        assertTrue(result.getMissingRequiredSkills().contains("Kubernetes"));
        assertEquals(2, result.getMissingPreferredSkills().size());
        assertTrue(result.getMissingPreferredSkills().contains("AWS"));
        assertTrue(result.getMissingPreferredSkills().contains("Terraform"));
        assertFalse(result.getPartiallySupportedSkills().isEmpty());
        assertTrue(result.getReadinessScore() < 70.0);
    }

    @Test
    @DisplayName("Should return INSUFFICIENT_DATA when job posting has zero structured skills")
    void testZeroSkillsJobBoundary() {
        Long candidateId = 103L;
        Long jobId = 203L;

        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(jobId)
                .title("Generalist Lead")
                .company("Stealth Startup")
                .parsedRequiredSkills(Collections.emptyList())
                .parsedPreferredSkills(Collections.emptyList())
                .build();
        when(matchingService.getJobPosting(jobId)).thenReturn(job);
        when(inventoryService.getCandidateSkills(candidateId)).thenReturn(List.of(
                CandidateSkillDto.builder().skillName("Java").build()
        ));

        JobSkillGapAnalysisDto result = careerIntelligenceService.analyzeJobSkillGap(candidateId, jobId);

        assertNotNull(result);
        assertEquals(ReadinessLevel.INSUFFICIENT_DATA, result.getReadinessLevel());
        assertEquals(0.0, result.getReadinessScore());
        assertTrue(result.getExplanation().contains("no structured skill requirements specified"));
    }

    @Test
    @DisplayName("Should handle empty candidate skill inventory with actionable guidance")
    void testEmptyCandidateSkillsBoundary() {
        Long candidateId = 104L;
        when(inventoryService.getCandidateSkills(candidateId)).thenReturn(Collections.emptyList());

        CareerReadinessResponseDto result = careerIntelligenceService.evaluateCareerReadiness(candidateId, null, "Software Engineer");

        assertNotNull(result);
        assertEquals(ReadinessLevel.INSUFFICIENT_DATA, result.getReadinessLevel());
        assertEquals(0.0, result.getOverallReadinessScore());
        assertTrue(result.getActionableAdvice().contains("No candidate skills recorded"));
    }

    @Test
    @DisplayName("Should generate prioritized skill development recommendations excluding candidate existing skills")
    void testPersonalizedSkillRecommendations() {
        Long candidateId = 105L;
        when(inventoryService.getCandidateSkills(candidateId)).thenReturn(List.of(
                CandidateSkillDto.builder().skillName("Kubernetes").build()
        ));

        List<SkillRecommendationDto> recommendations = careerIntelligenceService.getPersonalizedSkillRecommendations(
                candidateId, "Senior Software Engineer", 5);

        assertNotNull(recommendations);
        assertFalse(recommendations.isEmpty());
        // Candidate already has Kubernetes, so it must not be recommended
        assertTrue(recommendations.stream().noneMatch(r -> r.getSkillName().equalsIgnoreCase("Kubernetes")));
        assertTrue(recommendations.stream().anyMatch(r -> r.getSkillName().equalsIgnoreCase("Apache Kafka")));
        recommendations.forEach(r -> {
            assertNotNull(r.getPrerequisites());
            assertNotNull(r.getPracticalProjectIdeas());
        });
    }
}
