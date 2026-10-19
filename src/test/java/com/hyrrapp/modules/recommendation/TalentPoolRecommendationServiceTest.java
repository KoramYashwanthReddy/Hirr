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
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolSummaryDto;
import com.hyrrapp.modules.recommendation.dto.request.TalentPoolFilterRequest;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CandidateJobMatchingService;
import com.hyrrapp.modules.recommendation.service.RecommendationConfigService;
import com.hyrrapp.modules.recommendation.service.SimilarCandidateService;
import com.hyrrapp.modules.recommendation.service.impl.TalentPoolRecommendationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Recommendation Engine - Module 18: Talent Pool Service Tests")
class TalentPoolRecommendationServiceTest {

    @Mock
    private RecommendationSecurityValidator securityValidator;
    @Mock
    private RecommendationConfigService configService;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserJobPreferenceRepository jobPreferenceRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private CandidateJobMatchingService matchingService;
    @Mock
    private SimilarCandidateService similarCandidateService;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @InjectMocks
    private TalentPoolRecommendationServiceImpl talentPoolService;

    private UserPrincipal recruiterPrincipal;
    private Company company;
    private CompanyMember companyMember;
    private User candidate1;
    private User candidate2;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(500L)
                .email("recruiter@enterprise.com")
                .role(Role.RECRUITER)
                .build();

        company = Company.builder()
                .id(10L)
                .name("Enterprise Corp")
                .build();

        companyMember = CompanyMember.builder()
                .id(1L)
                .user(User.builder().id(500L).build())
                .company(company)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        candidate1 = User.builder()
                .id(201L)
                .firstName("Aditya")
                .lastName("Kumar")
                .email("aditya@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        candidate2 = User.builder()
                .id(202L)
                .firstName("Meera")
                .lastName("Nair")
                .email("meera@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        when(configService.isEngineEnabled(any())).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.CANDIDATES), any())).thenReturn(true);
        when(companyMemberRepository.findByUserId(500L)).thenReturn(List.of(companyMember));
        when(redisKeyService.getTalentPoolArchetypesKey(anyLong())).thenReturn("rec:tp:archetypes:10");
        when(redisKeyService.getTalentPoolCandidatesKey(anyLong(), any(), any(), anyInt(), anyInt(), anyString()))
                .thenReturn("rec:tp:cand:test");
        when(cacheService.get(anyString(), any())).thenReturn(Optional.empty());
    }

    @Test
    @DisplayName("Retrieves dynamic talent pool archetypes with live candidate metrics")
    void getTalentPools_ReturnsDynamicArchetypes() {
        when(userRepository.findByRoleInAndActiveTrue(any(), any()))
                .thenReturn(new PageImpl<>(List.of(candidate1, candidate2)));

        Skill javaSkill = Skill.builder().id(1L).name("Java").build();
        when(userSkillRepository.findByUserIdInWithSkill(any()))
                .thenReturn(List.of(
                        UserSkill.builder().user(candidate1).skill(javaSkill).primary(true).verifiedStatus("VERIFIED").build()
                ));

        UserProfile p1 = UserProfile.builder().user(candidate1).headline("Java Architect").publicVisibility(true).build();
        UserProfile p2 = UserProfile.builder().user(candidate2).headline("UX Designer").publicVisibility(true).build();
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(p1, p2));
        when(userExperienceRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());

        List<TalentPoolSummaryDto> pools = talentPoolService.getTalentPools(recruiterPrincipal);

        assertThat(pools).isNotEmpty();
        assertThat(pools).anyMatch(p -> "java-backend".equalsIgnoreCase(p.getPoolId()));

        TalentPoolSummaryDto javaPool = pools.stream()
                .filter(p -> "java-backend".equalsIgnoreCase(p.getPoolId()))
                .findFirst()
                .orElse(null);
        assertThat(javaPool).isNotNull();
        assertThat(javaPool.getCandidateCount()).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @DisplayName("Discovers candidates in a Job Requisition Talent Pool using Module 16 matching")
    void discoverTalentPoolCandidates_JobRequisitionMode() {
        JobPosting job = JobPosting.builder()
                .id(55L)
                .companyId(10L)
                .title("Senior Backend Engineer")
                .skills("Java,Spring Boot,PostgreSQL")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findById(55L)).thenReturn(Optional.of(job));
        when(userRepository.findByRoleInAndActiveTrue(any(), any()))
                .thenReturn(new PageImpl<>(List.of(candidate1)));

        UserProfile p1 = UserProfile.builder().user(candidate1).headline("Senior Backend").publicVisibility(true).city("Pune").build();
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(p1));
        when(userSkillRepository.findByUserIdInWithSkill(any())).thenReturn(Collections.emptyList());
        when(userExperienceRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());
        when(jobPreferenceRepository.findByUserIdIn(any())).thenReturn(Collections.emptyList());

        CandidateRecommendationDto matchingDto = CandidateRecommendationDto.builder()
                .candidateId(201L)
                .compatibilityScore(91.5)
                .matchedSkills(List.of("Java", "Spring Boot"))
                .missingSkills(List.of("PostgreSQL"))
                .matchExplanation("Strong skill match")
                .build();

        when(matchingService.evaluateCandidateForJob(eq(recruiterPrincipal), eq(55L), eq(201L)))
                .thenReturn(matchingDto);

        TalentPoolFilterRequest filter = TalentPoolFilterRequest.builder()
                .jobId(55L)
                .build();

        PageResponse<TalentPoolCandidateDto> result = talentPoolService.discoverTalentPoolCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        TalentPoolCandidateDto matched = result.getContent().get(0);
        assertThat(matched.getCandidateId()).isEqualTo(201L);
        assertThat(matched.getScoreType()).isEqualTo("TALENT_POOL_RELEVANCE");
        assertThat(matched.getRelevanceScore()).isEqualTo(91.5);
        assertThat(matched.getMatchedSkills()).contains("Java", "Spring Boot");
        assertThat(matched.getTargetJobId()).isEqualTo(55L);
    }
}
