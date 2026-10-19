package com.hyrrapp.modules.recommendation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.SimilarCandidateDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.impl.SimilarCandidateServiceImpl;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Recommendation Engine - Module 18: Similar Candidate Service Tests")
class SimilarCandidateServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private UserCareerGoalRepository careerGoalRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private SimilarCandidateServiceImpl similarCandidateService;

    private UserPrincipal recruiterPrincipal;
    private User refCandidate;
    private User similarCandidate1;
    private User similarCandidate2;
    private User privateCandidate;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("recruiter@techcorp.com")
                .role(Role.RECRUITER)
                .build();

        refCandidate = User.builder()
                .id(100L)
                .firstName("Arjun")
                .lastName("Verma")
                .email("arjun@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        similarCandidate1 = User.builder()
                .id(101L)
                .firstName("Kavya")
                .lastName("Iyer")
                .email("kavya@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        similarCandidate2 = User.builder()
                .id(102L)
                .firstName("Rohan")
                .lastName("Mehta")
                .email("rohan@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        privateCandidate = User.builder()
                .id(103L)
                .firstName("Sneha")
                .lastName("Gupta")
                .email("sneha@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        when(configService.isEngineEnabled(any())).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.CANDIDATES), any())).thenReturn(true);
        when(redisKeyService.getSimilarCandidatesKey(anyLong(), anyLong(), anyInt(), anyInt(), any()))
                .thenReturn("rec:cand:sim:test");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Calculates candidate similarity excluding self and private profiles with scoreType = 'SIMILARITY'")
    void getSimilarCandidates_CalculatesSimilarityCorrectly() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(refCandidate));

        when(userRepository.findByRoleInAndActiveTrue(any(), any()))
                .thenReturn(new PageImpl<>(List.of(refCandidate, similarCandidate1, similarCandidate2, privateCandidate)));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        Skill springSkill = Skill.builder().id(2L).name("Spring Boot").build();
        Skill reactSkill = Skill.builder().id(3L).name("React").build();

        // Reference candidate skills
        when(userSkillRepository.findByUserIdWithSkill(100L))
                .thenReturn(List.of(
                        UserSkill.builder().user(refCandidate).skill(javaSkill).primary(true).build(),
                        UserSkill.builder().user(refCandidate).skill(springSkill).primary(true).build()
                ));

        // Comparison candidates skills
        when(userSkillRepository.findByUserIdInWithSkill(any()))
                .thenReturn(List.of(
                        UserSkill.builder().user(similarCandidate1).skill(javaSkill).primary(true).build(),
                        UserSkill.builder().user(similarCandidate1).skill(springSkill).primary(true).build(),
                        UserSkill.builder().user(similarCandidate2).skill(reactSkill).primary(true).build()
                ));

        // Profiles
        UserProfile refProfile = UserProfile.builder().user(refCandidate).headline("Senior Java Engineer").publicVisibility(true).city("Bengaluru").build();
        UserProfile p1 = UserProfile.builder().user(similarCandidate1).headline("Java Backend Developer").publicVisibility(true).city("Bengaluru").build();
        UserProfile p2 = UserProfile.builder().user(similarCandidate2).headline("Frontend Specialist").publicVisibility(true).city("Delhi").build();
        UserProfile privProfile = UserProfile.builder().user(privateCandidate).headline("Secret Profile").publicVisibility(false).build();

        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(refProfile));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(p1, p2, privProfile));

        // Experiences
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(userEducationRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());
        when(jobPreferenceRepository.findByUserId(100L)).thenReturn(Optional.empty());
        when(jobPreferenceRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());
        when(careerGoalRepository.findByUserId(100L)).thenReturn(Collections.emptyList());

        PageResponse<SimilarCandidateDto> result = similarCandidateService.getSimilarCandidates(
                recruiterPrincipal, 100L, PageRequest.of(0, 10)
        );

        assertThat(result).isNotNull();
        assertThat(result.getContent()).isNotEmpty();

        // Assert self-exclusion: reference candidate #100 must NEVER appear in results
        assertThat(result.getContent()).noneMatch(c -> c.getCandidateId().equals(100L));

        // Assert privacy: private candidate #103 must NEVER appear in results
        assertThat(result.getContent()).noneMatch(c -> c.getCandidateId().equals(103L));

        // Assert similar candidate 1 (#101 with Java & Spring Boot) is ranked first
        SimilarCandidateDto topMatch = result.getContent().get(0);
        assertThat(topMatch.getCandidateId()).isEqualTo(101L);
        assertThat(topMatch.getScoreType()).isEqualTo("SIMILARITY");
        assertThat(topMatch.getSharedSkills()).contains("Java", "Spring Boot");
        assertThat(topMatch.getSimilarityScore()).isGreaterThan(50.0);
    }

    @Test
    @DisplayName("Compares two candidates side-by-side with complete 7-dimension breakdown")
    void compareCandidates_Success() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(refCandidate));
        when(userRepository.findById(101L)).thenReturn(Optional.of(similarCandidate1));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        Skill dockerSkill = Skill.builder().id(4L).name("Docker").build();

        when(userSkillRepository.findByUserIdWithSkill(100L)).thenReturn(List.of(
                UserSkill.builder().user(refCandidate).skill(javaSkill).primary(true).build()
        ));
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(List.of(
                UserSkill.builder().user(similarCandidate1).skill(javaSkill).primary(true).build(),
                UserSkill.builder().user(similarCandidate1).skill(dockerSkill).primary(false).build()
        ));

        UserProfile pRef = UserProfile.builder().user(refCandidate).headline("Backend Lead").publicVisibility(true).build();
        UserProfile pTarget = UserProfile.builder().user(similarCandidate1).headline("Senior Backend").publicVisibility(true).build();
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(pRef));
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(pTarget));

        SimilarCandidateDto comparison = similarCandidateService.compareCandidates(recruiterPrincipal, 100L, 101L);

        assertThat(comparison).isNotNull();
        assertThat(comparison.getCandidateId()).isEqualTo(101L);
        assertThat(comparison.getReferenceCandidateId()).isEqualTo(100L);
        assertThat(comparison.getScoreType()).isEqualTo("SIMILARITY");
        assertThat(comparison.getSharedSkills()).contains("Java");
        assertThat(comparison.getDimensionBreakdown()).isNotEmpty();
    }
}
