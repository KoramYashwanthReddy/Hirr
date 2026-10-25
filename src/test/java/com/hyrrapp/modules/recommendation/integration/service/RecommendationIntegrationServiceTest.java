package com.hyrrapp.modules.recommendation.integration.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.*;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.service.RecommendationExperimentService;
import com.hyrrapp.modules.recommendation.integration.dto.*;
import com.hyrrapp.modules.recommendation.integration.service.impl.RecommendationIntegrationServiceImpl;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecommendationIntegrationServiceTest {

    @Mock
    private JobRecommendationService jobRecommendationService;

    @Mock
    private CompanyRecommendationService companyRecommendationService;

    @Mock
    private PeopleRecommendationService peopleRecommendationService;

    @Mock
    private SkillGapRecommendationService skillGapService;

    @Mock
    private CandidateDiscoveryService candidateDiscoveryService;

    @Mock
    private HiringActionRecommendationService hiringActionService;

    @Mock
    private InterviewPrepRecommendationService interviewPrepService;

    @Mock
    private RecommendationExperimentService experimentService;

    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private RecommendationConfigProperties configProperties;

    @Mock
    private RedisKeyService redisKeyService;

    @Mock
    private CacheService cacheService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;

    @Mock
    private com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;

    @Mock
    private com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;

    @Mock
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Mock
    private com.hyrrapp.modules.interview.repository.InterviewRepository interviewRepository;

    @Mock
    private com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository interviewEvaluationRepository;

    @InjectMocks
    private RecommendationIntegrationServiceImpl integrationService;

    private UserPrincipal jobSeekerPrincipal;
    private UserPrincipal recruiterPrincipal;

    @BeforeEach
    void setUp() {
        jobSeekerPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("seeker@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(20L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        lenient().when(configProperties.getRankingStrategy()).thenReturn("BALANCED");
        lenient().when(configProperties.getRankingFreshnessWeight()).thenReturn(0.15);
        lenient().when(configProperties.getRankingPreferenceWeight()).thenReturn(0.20);
        lenient().when(configProperties.getRankingMinScoreThreshold()).thenReturn(0.0);
        lenient().when(configProperties.getRankingCandidatePoolLimit()).thenReturn(200);

        lenient().when(redisKeyService.getUnifiedFeedKey(any(), any(), anyInt(), anyInt(), any()))
                .thenReturn("hirr:rec:unified:feed:test");
        lenient().when(redisKeyService.getUnifiedOverviewKey(any(), any()))
                .thenReturn("hirr:rec:unified:ovw:test");
    }

    @Test
    @DisplayName("Unified feed for Job Seeker aggregates and ranks jobs, companies, and skills")
    void getUnifiedFeed_jobSeeker_returnsCompositeItems() {
        JobRecommendationDto sampleJob = JobRecommendationDto.builder()
                .jobId(101L)
                .title("Senior Java Engineer")
                .companyName("Acme Corp")
                .location("Remote")
                .matchScore(88)
                .explanation("Strong Java 21 alignment")
                .matchHighlights(List.of("Strong Java 21 alignment"))
                .build();

        CompanyRecommendationDto sampleComp = CompanyRecommendationDto.builder()
                .companyId(201L)
                .name("Tech Corp")
                .industry("Software")
                .location("San Francisco")
                .matchScore(75)
                .explanation("Hiring engineers in your domain")
                .build();

        SkillGapRecommendationDto sampleSkill = SkillGapRecommendationDto.builder()
                .skillId(301L)
                .skillName("Kubernetes")
                .marketDemandScore(82)
                .skillGapDescription("Critical skill for cloud roles")
                .build();

        when(jobRecommendationService.getRecommendedJobs(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleJob), PageRequest.of(0, 20), 1)));

        when(companyRecommendationService.getRecommendedCompanies(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleComp), PageRequest.of(0, 10), 1)));

        when(skillGapService.getPrioritizedSkillRecommendations(any(), any(), anyInt()))
                .thenReturn(List.of(sampleSkill));

        when(experimentService.enrichRankingContextWithExperiment(any(), any(), any(), any()))
                .thenAnswer(i -> i.getArgument(0));

        UnifiedRecommendationFeedRequest request = UnifiedRecommendationFeedRequest.builder()
                .page(0)
                .size(20)
                .build();

        UnifiedRecommendationFeedResponse feed = integrationService.getUnifiedFeed(jobSeekerPrincipal, request);

        assertNotNull(feed);
        assertEquals(3, feed.getTotalElements());
        assertEquals(3, feed.getItems().size());

        // Verify sorted descending by final rank score: 88 (Job) > 82 (Skill) > 75 (Company)
        assertEquals("JOB-101", feed.getItems().get(0).getId());
        assertEquals(1, feed.getItems().get(0).getRank());
        assertEquals(88.0, feed.getItems().get(0).getFinalRankScore());

        assertEquals("SKILL-301", feed.getItems().get(1).getId());
        assertEquals(2, feed.getItems().get(1).getRank());
        assertEquals(82.0, feed.getItems().get(1).getFinalRankScore());

        assertEquals("COMPANY-201", feed.getItems().get(2).getId());
        assertEquals(3, feed.getItems().get(2).getRank());
        assertEquals(75.0, feed.getItems().get(2).getFinalRankScore());

        verify(cacheService).set(eq("hirr:rec:unified:feed:test"), any(), eq(300L));
    }

    @Test
    @DisplayName("Unified feed for Recruiter returns candidates and hiring actions")
    void getUnifiedFeed_recruiter_returnsRecruiterItems() {
        CandidateRecommendationDto sampleCand = CandidateRecommendationDto.builder()
                .candidateId(401L)
                .fullName("Jane Doe")
                .headline("Lead Architect")
                .compatibilityScore(92.0)
                .matchedSkills(List.of("Java", "Spring Boot"))
                .build();

        HiringActionRecommendationDto sampleAction = HiringActionRecommendationDto.builder()
                .id("501")
                .targetId(501L)
                .title("Review 5 New Applicants")
                .matchScore(95)
                .summary("Candidates awaiting screening for 3+ days")
                .actionCategory(com.hyrrapp.modules.recommendation.enums.HiringActionCategory.APPLICATION_REVIEW)
                .build();

        when(candidateDiscoveryService.discoverCandidates(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleCand), PageRequest.of(0, 20), 1)));

        when(hiringActionService.getRecommendedHiringActions(any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleAction), PageRequest.of(0, 10), 1)));

        when(experimentService.enrichRankingContextWithExperiment(any(), any(), any(), any()))
                .thenAnswer(i -> i.getArgument(0));

        UnifiedRecommendationFeedRequest request = UnifiedRecommendationFeedRequest.builder()
                .page(0)
                .size(20)
                .build();

        UnifiedRecommendationFeedResponse feed = integrationService.getUnifiedFeed(recruiterPrincipal, request);

        assertNotNull(feed);
        assertEquals(2, feed.getTotalElements());

        // Score 95.0 (Action) > 92.0 (Candidate)
        assertEquals("ACTION-501", feed.getItems().get(0).getId());
        assertEquals("CAND-401", feed.getItems().get(1).getId());
    }

    @Test
    @DisplayName("Unified feed enriches items with active Module 25 experiment tags")
    void getUnifiedFeed_enrichesActiveExperimentMetadata() {
        JobRecommendationDto sampleJob = JobRecommendationDto.builder()
                .jobId(101L)
                .title("Backend Engineer")
                .matchScore(85)
                .build();

        when(jobRecommendationService.getRecommendedJobs(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleJob), PageRequest.of(0, 20), 1)));

        RankingContext enrichedContext = RankingContext.builder()
                .experimentId(999L)
                .variantId(1001L)
                .variantKey("VARIANT_A")
                .freshnessWeight(0.35)
                .build();

        when(experimentService.enrichRankingContextWithExperiment(any(), any(), any(), any()))
                .thenReturn(enrichedContext);

        UnifiedRecommendationFeedRequest request = UnifiedRecommendationFeedRequest.builder()
                .categories(List.of(RecommendationCategory.JOBS))
                .page(0)
                .size(10)
                .build();

        UnifiedRecommendationFeedResponse feed = integrationService.getUnifiedFeed(jobSeekerPrincipal, request);

        assertNotNull(feed);
        assertEquals(999L, feed.getActiveExperimentId());
        assertEquals("VARIANT_A", feed.getActiveExperimentVariantKey());
        assertEquals(999L, feed.getItems().get(0).getExperimentId());
        assertEquals("VARIANT_A", feed.getItems().get(0).getVariantKey());
    }

    @Test
    @DisplayName("Unified overview returns role-aware categories for Job Seeker")
    void getUnifiedOverview_jobSeeker() {
        JobRecommendationDto sampleJob = JobRecommendationDto.builder().jobId(101L).title("Java Dev").build();
        when(jobRecommendationService.getRecommendedJobs(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(sampleJob))));

        UnifiedRecommendationOverviewDto overview = integrationService.getUnifiedOverview(jobSeekerPrincipal);

        assertNotNull(overview);
        assertEquals("USER", overview.getUserRole());
        assertEquals(1, overview.getTopJobs().size());
        verify(cacheService).set(eq("hirr:rec:unified:ovw:test"), any(), eq(600L));
    }

    @Test
    @DisplayName("Hiring Manager overview validates tenant security and scopes candidate matches")
    void getHiringManagerOverview_enforcesSecurity() {
        UserPrincipal hmPrincipal = UserPrincipal.builder()
                .id(30L)
                .role(Role.HIRING_MANAGER)
                .build();

        CandidateRecommendationDto cand = CandidateRecommendationDto.builder().candidateId(50L).fullName("John Doe").build();
        when(candidateDiscoveryService.discoverCandidates(any(), any(), any()))
                .thenReturn(PageResponse.of(new PageImpl<>(List.of(cand))));

        HiringManagerRecommendationOverviewDto overview = integrationService.getHiringManagerOverview(hmPrincipal, 100L, 500L);

        assertNotNull(overview);
        assertEquals(100L, overview.getCompanyId());
        assertEquals(30L, overview.getManagerUserId());
        assertEquals(1, overview.getPrioritizedCandidates().size());
        verify(securityValidator).assertCompanyRecruiterAccess(hmPrincipal, 100L);
    }

    @Test
    @DisplayName("Company recommendation overview throws exception when companyId is null")
    void getCompanyRecommendationOverview_missingCompanyId_throwsException() {
        assertThrows(IllegalArgumentException.class, () ->
                integrationService.getCompanyRecommendationOverview(recruiterPrincipal, null)
        );
    }

    @Test
    @DisplayName("API Catalog returns authoritative registry of integrated recommendation endpoints")
    void getApiCatalog_returnsCompleteRegistry() {
        RecommendationApiCatalogDto catalog = integrationService.getApiCatalog();

        assertNotNull(catalog);
        assertEquals("v1.0", catalog.getApiVersion());
        assertTrue(catalog.getTotalEndpoints() >= 15);
        assertTrue(catalog.getSupportedCategories().contains("JOBS"));
        assertTrue(catalog.getSupportedCategories().contains("CANDIDATES"));
        assertTrue(catalog.getCachingMechanisms().contains("Redis L2 Cache"));
    }

    @Test
    @DisplayName("Company hiring intelligence throws exception when companyId is null")
    void getCompanyHiringIntelligence_missingCompanyId_throwsException() {
        assertThrows(IllegalArgumentException.class, () ->
                integrationService.getCompanyHiringIntelligence(recruiterPrincipal, null)
        );
    }

    @Test
    @DisplayName("Company hiring intelligence returns live computed metrics when not cached")
    void getCompanyHiringIntelligence_computesLiveMetrics() {
        String expectedKey = "hirr:company:100:intelligence:recruiter";
        when(redisKeyService.getCompanyHiringIntelligenceKey(anyLong(), any())).thenReturn(expectedKey);
        when(cacheService.get(eq(expectedKey), eq(CompanyHiringIntelligenceDto.class))).thenReturn(Optional.empty());

        com.hyrrapp.modules.superadmin.entity.Company company = com.hyrrapp.modules.superadmin.entity.Company.builder()
                .id(100L)
                .name("Acme Corp")
                .build();
        when(companyRepository.findById(100L)).thenReturn(Optional.of(company));
        when(jobPostingRepository.countByCompanyIdAndStatus(100L, "ACTIVE")).thenReturn(4L);
        when(jobPostingRepository.findByCompanyId(100L)).thenReturn(Collections.emptyList());

        CompanyHiringIntelligenceDto dto = integrationService.getCompanyHiringIntelligence(recruiterPrincipal, 100L);

        assertNotNull(dto);
        assertEquals(100L, dto.getCompanyId());
        assertEquals("Acme Corp", dto.getCompanyName());
        assertEquals(4L, dto.getActiveJobs());
        verify(securityValidator).assertCompanyTenantAccess(recruiterPrincipal, 100L);
        verify(cacheService).set(eq(expectedKey), any(CompanyHiringIntelligenceDto.class), anyLong());
    }

    @Test
    @DisplayName("Company hiring intelligence returns cached DTO when present")
    void getCompanyHiringIntelligence_returnsCachedDto() {
        String expectedKey = "hirr:company:100:intelligence:recruiter";
        CompanyHiringIntelligenceDto cached = CompanyHiringIntelligenceDto.builder()
                .companyId(100L)
                .companyName("Cached Corp")
                .activeJobs(10L)
                .freshnessStatus("LIVE")
                .build();

        when(redisKeyService.getCompanyHiringIntelligenceKey(anyLong(), any())).thenReturn(expectedKey);
        when(cacheService.get(eq(expectedKey), eq(CompanyHiringIntelligenceDto.class))).thenReturn(Optional.of(cached));

        CompanyHiringIntelligenceDto result = integrationService.getCompanyHiringIntelligence(recruiterPrincipal, 100L);

        assertNotNull(result);
        assertEquals("Cached Corp", result.getCompanyName());
        assertEquals("CACHED", result.getFreshnessStatus());
        verify(companyRepository, never()).findById(anyLong());
    }
}
