package com.hyrrapp.modules.recommendation.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CandidateDiscoveryFilterRequest;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.impl.CandidateDiscoveryServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 20: Recruiter Candidate Search, Skill Filtering & Matching Integration Tests")
class RecruiterCandidateSearchModule20Test {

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
    private RecommendationFeedbackRepository feedbackRepository;
    @Mock
    private CandidateJobMatchingService matchingService;
    @Mock
    private CacheService cacheService;
    @Mock
    private RedisKeyService redisKeyService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private JobTaxonomyService taxonomyService;
    @Mock
    private SkillRepository skillRepository;
    @Mock
    private ExplainableMatchScoringService explainableMatchScoringService;
    @Mock
    private UserProfilePrivacyRepository userProfilePrivacyRepository;

    private CandidateDiscoveryServiceImpl discoveryService;
    private UserPrincipal recruiterPrincipal;
    private Company company;
    private JobPosting testJob;

    private User candidateUser1;
    private User candidateUser2;
    private UserProfile profile1;
    private UserProfile profile2;

    @BeforeEach
    void setUp() {
        discoveryService = new CandidateDiscoveryServiceImpl(
                securityValidator,
                configService,
                companyMemberRepository,
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                feedbackRepository,
                matchingService,
                cacheService,
                redisKeyService,
                cacheInvalidationService
        );

        discoveryService.setTaxonomyService(taxonomyService);
        discoveryService.setSkillRepository(skillRepository);
        discoveryService.setExplainableMatchScoringService(explainableMatchScoringService);
        discoveryService.setUserProfilePrivacyRepository(userProfilePrivacyRepository);

        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        company = Company.builder().id(10L).name("Acme Corp").build();

        CompanyMember membership = CompanyMember.builder()
                .id(1L)
                .user(User.builder().id(100L).build())
                .company(company)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByUserId(100L)).thenReturn(List.of(membership));
        when(configService.isEngineEnabled(10L)).thenReturn(true);
        when(configService.isCategoryEnabled(eq(RecommendationCategory.CANDIDATES), eq(10L))).thenReturn(true);

        testJob = JobPosting.builder()
                .id(501L)
                .companyId(10L)
                .title("Senior Backend Engineer")
                .status("ACTIVE")
                .skills("Java, Spring Boot, PostgreSQL")
                .build();

        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(testJob));

        candidateUser1 = User.builder()
                .id(201L)
                .name("Arjun Verma")
                .email("arjun@example.com")
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build();

        candidateUser2 = User.builder()
                .id(202L)
                .name("Priya Sharma")
                .email("priya@example.com")
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build();

        profile1 = UserProfile.builder()
                .id(1L)
                .user(candidateUser1)
                .headline("Senior Java Architect")
                .city("Bengaluru")
                .country("India")
                .publicVisibility(true)
                .build();

        profile2 = UserProfile.builder()
                .id(2L)
                .user(candidateUser2)
                .headline("Frontend Specialist")
                .city("Hyderabad")
                .country("India")
                .publicVisibility(true)
                .build();

        when(userRepository.findByRoleInAndActiveTrue(any(), any()))
                .thenReturn(new PageImpl<>(List.of(candidateUser1, candidateUser2)));

        when(userProfileRepository.findByUserIdIn(anySet()))
                .thenReturn(List.of(profile1, profile2));

        when(matchingService.evaluateCandidateForJob(any(), anyLong(), eq(201L)))
                .thenReturn(CandidateRecommendationDto.builder()
                        .candidateId(201L)
                        .fullName("Arjun Verma")
                        .headline("Senior Java Architect")
                        .location("Bengaluru, India")
                        .yearsOfExperience(7.5)
                        .verifiedSkills(List.of("Java", "Spring Boot", "Microservices"))
                        .matchedSkills(List.of("Java", "Spring Boot"))
                        .qualificationSummary("Bachelors in Computer Science")
                        .compatibilityScore(88.0)
                        .compatibilityLevel("STRONG_MATCH")
                        .build());

        when(matchingService.evaluateCandidateForJob(any(), anyLong(), eq(202L)))
                .thenReturn(CandidateRecommendationDto.builder()
                        .candidateId(202L)
                        .fullName("Priya Sharma")
                        .headline("Frontend Specialist")
                        .location("Hyderabad, India")
                        .yearsOfExperience(4.0)
                        .verifiedSkills(List.of("React", "TypeScript", "CSS"))
                        .matchedSkills(List.of())
                        .qualificationSummary("Masters in Software Engineering")
                        .compatibilityScore(55.0)
                        .compatibilityLevel("DEVELOPING_FIT")
                        .build());

        when(taxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> {
            String s = inv.getArgument(0);
            if ("SpringBoot".equalsIgnoreCase(s)) return "Spring Boot";
            if ("ReactJS".equalsIgnoreCase(s)) return "React";
            return s;
        });
    }

    @Test
    @DisplayName("1. Canonical Skill Filter: MATCH ALL (AND) mode filters candidates accurately")
    void testSkillFiltering_MatchAllMode() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .skills(List.of("Java", "Spring Boot"))
                .skillMatchingMode("ALL")
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCandidateId()).isEqualTo(201L);
        assertThat(result.getContent().get(0).getFullName()).isEqualTo("Arjun Verma");
    }

    @Test
    @DisplayName("2. Canonical Skill Filter: MATCH ANY (OR) mode returns candidates having any skill")
    void testSkillFiltering_MatchAnyMode() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .skills(List.of("Java", "React"))
                .skillMatchingMode("ANY")
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(2);
    }

    @Test
    @DisplayName("3. Canonical Skill Filter: REQUIRED_AND_OPTIONAL mode requires required skills")
    void testSkillFiltering_RequiredAndOptionalMode() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .skillMatchingMode("REQUIRED_AND_OPTIONAL")
                .requiredSkills(List.of("Java"))
                .optionalSkills(List.of("Kubernetes"))
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCandidateId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("4. Canonical Skill Filter: canonicalSkillIds resolves skill names via SkillRepository")
    void testSkillFiltering_CanonicalSkillIds() {
        Skill skillJava = Skill.builder().id(11L).name("Java").build();
        when(skillRepository.findAllById(List.of(11L))).thenReturn(List.of(skillJava));

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .canonicalSkillIds(List.of(11L))
                .skillMatchingMode("ALL")
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCandidateId()).isEqualTo(201L);
    }

    @Test
    @DisplayName("5. Education Level Filter: filters candidates by qualification summary")
    void testEducationLevelFilter() {
        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .educationLevel("Masters")
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCandidateId()).isEqualTo(202L);
        assertThat(result.getContent().get(0).getFullName()).isEqualTo("Priya Sharma");
    }

    @Test
    @DisplayName("6. Module 18 Integration: Enriches candidate with explainable match result and headline")
    void testModule18ExplainableMatchEnrichment() {
        ExplainableMatchResultDto explainableMatch = ExplainableMatchResultDto.builder()
                .candidateId(201L)
                .jobId(501L)
                .score(92.5)
                .compatibilityLevel("EXCELLENT_MATCH")
                .summaryExplanation("Strong requirement overlap with 2 core skills matched")
                .build();

        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(501L), eq(201L), eq(false)))
                .thenReturn(explainableMatch);

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        CandidateRecommendationDto arjun = result.getContent().stream()
                .filter(c -> c.getCandidateId().equals(201L))
                .findFirst().orElseThrow();

        assertThat(arjun.getCompatibilityScore()).isEqualTo(92.5);
        assertThat(arjun.getCompatibilityLevel()).isEqualTo("EXCELLENT_MATCH");
        assertThat(arjun.getMatchExplanation()).isEqualTo("Strong requirement overlap with 2 core skills matched");
    }

    @Test
    @DisplayName("7. Privacy Defense: Excludes private candidate profiles from recruiter discovery")
    void testCandidatePrivacyDefense() {
        UserProfilePrivacy privateSettings = UserProfilePrivacy.builder()
                .user(candidateUser1)
                .visibilityMode(ProfileVisibilityMode.PRIVATE)
                .recruiterSignal(false)
                .build();

        when(userProfilePrivacyRepository.findByUserIdIn(anySet()))
                .thenReturn(List.of(privateSettings));

        CandidateDiscoveryFilterRequest filter = CandidateDiscoveryFilterRequest.builder()
                .jobId(501L)
                .build();

        PageResponse<CandidateRecommendationDto> result = discoveryService.discoverCandidates(
                recruiterPrincipal, filter, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).noneMatch(c -> c.getCandidateId().equals(201L));
    }
}

