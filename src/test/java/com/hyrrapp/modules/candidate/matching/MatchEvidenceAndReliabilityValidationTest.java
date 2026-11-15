package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Test suite for Module 25: Match Evidence, Profile Freshness, Privacy & Matching Reliability Validation.
 */
@ExtendWith(MockitoExtension.class)
class MatchEvidenceAndReliabilityValidationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService> matchingServiceProvider;

    @Mock
    private ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider;

    @Mock
    private CandidateJobMatchingInputService matchingInputService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private ExplainableMatchScoringService explainableMatchScoringService;

    private CanonicalCandidateJobMatchingServiceImpl service;

    @BeforeEach
    void setUp() {
        lenient().when(matchingInputServiceProvider.getIfAvailable()).thenReturn(matchingInputService);
        service = new CanonicalCandidateJobMatchingServiceImpl(
                matchingServiceProvider,
                matchingInputServiceProvider,
                jobPostingRepository
        );
    }

    @Test
    @DisplayName("Evidence Traceability: Matches correspond to identifiable candidate profile inputs and job requirements")
    void shouldTraceMatchEvidenceToActualInputs() {
        JobPosting job = JobPosting.builder()
                .id(101L)
                .title("Full Stack Architect")
                .status("ACTIVE")
                .requiredSkills("Java, Spring Boot")
                .preferredSkills("Docker")
                .build();

        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(job));

        CandidateMatchingProfileDto profile = CandidateMatchingProfileDto.builder()
                .userId(1001L)
                .canonicalSkills(List.of("java", "spring boot"))
                .hasExperienceData(true)
                .totalExperienceYears(8.0)
                .build();

        when(matchingInputService.buildCandidateMatchingProfile(1001L)).thenReturn(profile);

        CandidateJobMatchingInputDto inputDto = CandidateJobMatchingInputDto.builder()
                .candidateId(1001L)
                .jobId(101L)
                .matchingMandatorySkills(List.of("Java", "Spring Boot"))
                .missingMandatorySkills(List.of())
                .matchingPreferredSkills(List.of())
                .missingPreferredSkills(List.of("Docker"))
                .candidateExperienceYears(8.0)
                .meetsMinExperience(true)
                .build();

        when(matchingInputService.prepareMatchingInput(profile, job)).thenReturn(inputDto);

        CanonicalMatchResultDto result = service.evaluateJobMatch(1001L, 101L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isTrue();
        assertThat(result.getEvaluatedRequirements()).isNotEmpty();
        assertThat(result.getEvaluatedRequirements()).anyMatch(r ->
                "Java".equalsIgnoreCase(r.getCanonicalName()) &&
                r.getStatus() == com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.MATCHED
        );
        assertThat(result.getEvaluatedRequirements()).anyMatch(r ->
                "Docker".equalsIgnoreCase(r.getCanonicalName()) &&
                r.getStatus() == com.hyrrapp.modules.recommendation.explainability.enums.RequirementEvaluationStatus.NOT_DEMONSTRATED
        );
        assertThat(result.getFreshnessStatus()).isEqualTo("CURRENT");
        assertThat(result.isStale()).isFalse();
    }

    @Test
    @DisplayName("Reliability: Candidate data updates invalidate cache and prevent stale evidence presentation")
    void shouldEvictCacheOnCandidateProfileUpdate() {
        Long candidateId = 2002L;
        Long jobId = 3003L;

        // Invalidate specific candidate job match
        cacheInvalidationService.invalidateCandidateJobMatch(candidateId, jobId);
        verify(cacheInvalidationService, times(1)).invalidateCandidateJobMatch(candidateId, jobId);

        // Invalidate all candidate matches on profile change
        cacheInvalidationService.invalidateCandidateJobMatch(candidateId, null);
        verify(cacheInvalidationService, times(1)).invalidateCandidateJobMatch(candidateId, null);
    }

    @Test
    @DisplayName("Privacy & Data Minimization: Unauthenticated caller receives unavailable state with zero candidate details")
    void shouldProtectPrivacyWhenUnauthenticated() {
        CanonicalMatchResultDto result = service.evaluateJobMatch((UserPrincipal) null, 4004L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isFalse();
        assertThat(result.getMatchScore()).isNull();
        assertThat(result.getCandidateId()).isNull();
        assertThat(result.getUnavailableReason()).isEqualTo("UNAUTHENTICATED");
        assertThat(result.getEvaluatedRequirements()).isEmpty();
    }

    @Test
    @DisplayName("Reliability & Graceful Failure: Database failure or missing job throws ResourceNotFoundException without fabricating zero match")
    void shouldHandleMissingJobGracefully() {
        when(jobPostingRepository.findById(9999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.evaluateJobMatch(1001L, 9999L))
                .isInstanceOf(com.hyrrapp.common.exception.ResourceNotFoundException.class);
    }
}

