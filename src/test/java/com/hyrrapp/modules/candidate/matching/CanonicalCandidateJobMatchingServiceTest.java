package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CanonicalCandidateJobMatchingServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService> matchingServiceProvider;

    @Mock
    private ObjectProvider<CandidateJobMatchingInputService> matchingInputServiceProvider;

    @Mock
    private CandidateJobMatchingInputService matchingInputService;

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
    @DisplayName("Should return unavailable score when candidate is unauthenticated")
    void shouldReturnUnavailableWhenUnauthenticated() {
        CanonicalMatchResultDto result = service.evaluateJobMatch((UserPrincipal) null, 100L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isFalse();
        assertThat(result.getMatchScore()).isNull();
        assertThat(result.getUnavailableReason()).isEqualTo("UNAUTHENTICATED");
        assertThat(result.getCompatibilityTier()).isEqualTo("INSUFFICIENT_DATA");
    }

    @Test
    @DisplayName("Should return unavailable score when job posting is inactive or expired")
    void shouldReturnUnavailableWhenJobInactive() {
        JobPosting inactiveJob = JobPosting.builder()
                .id(200L)
                .title("Inactive Job")
                .status("INACTIVE")
                .build();

        when(jobPostingRepository.findById(200L)).thenReturn(Optional.of(inactiveJob));

        CanonicalMatchResultDto result = service.evaluateJobMatch(1001L, 200L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isFalse();
        assertThat(result.getMatchScore()).isNull();
        assertThat(result.getUnavailableReason()).isEqualTo("INACTIVE_JOB");
    }

    @Test
    @DisplayName("Should return unavailable score when candidate profile is incomplete")
    void shouldReturnUnavailableWhenProfileIncomplete() {
        JobPosting activeJob = JobPosting.builder()
                .id(300L)
                .title("Senior Backend Engineer")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findById(300L)).thenReturn(Optional.of(activeJob));

        CandidateMatchingProfileDto emptyProfile = CandidateMatchingProfileDto.builder()
                .userId(1002L)
                .canonicalSkills(Collections.emptyList())
                .hasExperienceData(false)
                .hasEducationData(false)
                .build();

        when(matchingInputService.buildCandidateMatchingProfile(1002L)).thenReturn(emptyProfile);

        CanonicalMatchResultDto result = service.evaluateJobMatch(1002L, 300L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isFalse();
        assertThat(result.getMatchScore()).isNull();
        assertThat(result.getUnavailableReason()).isEqualTo("PROFILE_INCOMPLETE");
    }

    @Test
    @DisplayName("Should calculate standardized canonical match result with required vs preferred skills distinction")
    void shouldCalculateCanonicalMatchWithDistinction() {
        JobPosting activeJob = JobPosting.builder()
                .id(400L)
                .title("Staff Java Engineer")
                .status("ACTIVE")
                .requiredSkills("Java, Spring Boot")
                .preferredSkills("Docker, Kubernetes")
                .build();

        when(jobPostingRepository.findById(400L)).thenReturn(Optional.of(activeJob));

        CandidateMatchingProfileDto profile = CandidateMatchingProfileDto.builder()
                .userId(1003L)
                .canonicalSkills(List.of("java", "spring boot", "docker"))
                .hasExperienceData(true)
                .totalExperienceYears(5.0)
                .build();

        when(matchingInputService.buildCandidateMatchingProfile(1003L)).thenReturn(profile);

        CandidateJobMatchingInputDto inputDto = CandidateJobMatchingInputDto.builder()
                .candidateId(1003L)
                .jobId(400L)
                .matchingMandatorySkills(List.of("Java", "Spring Boot"))
                .missingMandatorySkills(List.of())
                .matchingPreferredSkills(List.of("Docker"))
                .missingPreferredSkills(List.of("Kubernetes"))
                .candidateExperienceYears(5.0)
                .jobMinExperienceYears(3)
                .jobMaxExperienceYears(7)
                .meetsMinExperience(true)
                .build();

        when(matchingInputService.prepareMatchingInput(profile, activeJob)).thenReturn(inputDto);

        CanonicalMatchResultDto result = service.evaluateJobMatch(1003L, 400L);

        assertThat(result).isNotNull();
        assertThat(result.isScoreAvailable()).isTrue();
        assertThat(result.getMatchScore()).isNotNull();
        assertThat(result.getMatchScore()).isBetween(0.0, 100.0);
        assertThat(result.getRequiredSkillsCoverage()).isEqualTo(100.0);
        assertThat(result.getPreferredSkillsCoverage()).isEqualTo(50.0);
        assertThat(result.getMatchedRequiredSkills()).containsExactly("Java", "Spring Boot");
        assertThat(result.getMatchedPreferredSkills()).containsExactly("Docker");
        assertThat(result.getMissingPreferredSkills()).containsExactly("Kubernetes");
        // Non-rejection invariant: missing preferred skill does not make score unavailable or zero
        assertThat(result.getMatchScore()).isGreaterThan(70.0);
        assertThat(result.getScoreInterpretation()).isEqualTo(CanonicalMatchResultDto.DEFAULT_INTERPRETATION);
    }

    @Test
    @DisplayName("Should batch evaluate job matches for multiple jobs without errors")
    void shouldBatchEvaluateMatches() {
        JobPosting job1 = JobPosting.builder().id(501L).title("Job 1").status("ACTIVE").build();
        JobPosting job2 = JobPosting.builder().id(502L).title("Job 2").status("ACTIVE").build();

        CandidateMatchingProfileDto profile = CandidateMatchingProfileDto.builder()
                .userId(1004L)
                .canonicalSkills(List.of("java"))
                .hasExperienceData(true)
                .totalExperienceYears(3.0)
                .build();

        when(matchingInputService.buildCandidateMatchingProfile(1004L)).thenReturn(profile);

        CandidateJobMatchingInputDto input1 = CandidateJobMatchingInputDto.builder()
                .candidateId(1004L)
                .jobId(501L)
                .matchingMandatorySkills(List.of("Java"))
                .missingMandatorySkills(List.of())
                .matchingPreferredSkills(List.of())
                .missingPreferredSkills(List.of())
                .meetsMinExperience(true)
                .build();

        CandidateJobMatchingInputDto input2 = CandidateJobMatchingInputDto.builder()
                .candidateId(1004L)
                .jobId(502L)
                .matchingMandatorySkills(List.of())
                .missingMandatorySkills(List.of("Python"))
                .matchingPreferredSkills(List.of())
                .missingPreferredSkills(List.of())
                .meetsMinExperience(false)
                .build();

        when(matchingInputService.prepareMatchingInput(profile, job1)).thenReturn(input1);
        when(matchingInputService.prepareMatchingInput(profile, job2)).thenReturn(input2);

        Map<Long, CanonicalMatchResultDto> batchMap = service.batchEvaluateJobMatches(1004L, List.of(job1, job2));

        assertThat(batchMap).hasSize(2);
        assertThat(batchMap.get(501L).isScoreAvailable()).isTrue();
        assertThat(batchMap.get(502L).isScoreAvailable()).isTrue();
        assertThat(batchMap.get(501L).getMatchScore()).isGreaterThan(batchMap.get(502L).getMatchScore());
    }
}
