package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.NetworkDiscoveryService;
import com.hyrrapp.modules.recommendation.controller.RecommendationFeedController;
import com.hyrrapp.modules.recommendation.dto.CompanyRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.PeopleRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CompanyRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.JobRecommendationRequest;
import com.hyrrapp.modules.recommendation.dto.request.PeopleRecommendationRequest;
import com.hyrrapp.modules.recommendation.service.CompanyRecommendationService;
import com.hyrrapp.modules.recommendation.service.JobRecommendationService;
import com.hyrrapp.modules.recommendation.service.PeopleRecommendationService;
import com.hyrrapp.modules.recommendation.service.SkillGapRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 11: Recommendation Feed Controller Tests")
class RecommendationFeedControllerTest {

    private MockMvc mockMvc;

    @Mock
    private JobRecommendationService jobRecommendationService;

    @Mock
    private NetworkDiscoveryService networkDiscoveryService;

    @Mock
    private com.hyrrapp.modules.recommendation.service.SimilarJobRecommendationService similarJobRecommendationService;

    @Mock
    private CompanyRecommendationService companyRecommendationService;

    @Mock
    private PeopleRecommendationService peopleRecommendationService;

    @Mock
    private SkillGapRecommendationService skillGapService;

    @Mock
    private com.hyrrapp.modules.recommendation.service.RecommendationPersistenceService persistenceService;

    @Mock
    private com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;

    @Mock
    private com.hyrrapp.modules.recommendation.mapper.RecommendationMapper recommendationMapper;

    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("jobseeker@hyrrapp.com")
                .role(Role.USER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return testPrincipal;
            }
        };

        RecommendationFeedController controller = new RecommendationFeedController(
                jobRecommendationService,
                networkDiscoveryService,
                similarJobRecommendationService,
                companyRecommendationService,
                peopleRecommendationService,
                skillGapService,
                new com.hyrrapp.modules.recommendation.criteria.RecommendationSearchFilterValidator(),
                persistenceService,
                jobPostingRepository,
                recommendationMapper
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver, new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs - Should return personalized job recommendation feed")
    void shouldReturnJobRecommendations() throws Exception {
        JobRecommendationDto dto = JobRecommendationDto.builder()
                .jobId(101L)
                .title("Staff Java Engineer")
                .companyName("Uber")
                .location("Hyderabad")
                .matchScore(88)
                .explanation("Recommended based on 4 matching skills")
                .matchHighlights(List.of("4 matching skills", "Preferred Location"))
                .build();

        PageResponse<JobRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1));

        when(jobRecommendationService.getRecommendedJobs(eq(testPrincipal), any(JobRecommendationRequest.class), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("page", "0")
                        .param("size", "20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(101))
                .andExpect(jsonPath("$.data.content[0].title").value("Staff Java Engineer"))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(88))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Uber"));

        verify(jobRecommendationService).getRecommendedJobs(eq(testPrincipal), any(JobRecommendationRequest.class), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs - Should pass search and filter parameters to service")
    void shouldPassFiltersToService() throws Exception {
        PageResponse<JobRecommendationDto> emptyResponse = PageResponse.of(
                new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        when(jobRecommendationService.getRecommendedJobs(eq(testPrincipal), any(JobRecommendationRequest.class), any(Pageable.class)))
                .thenReturn(emptyResponse);

        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .param("query", "Spring")
                        .param("location", "Bangalore")
                        .param("employmentType", "FULL_TIME")
                        .param("workArrangement", "REMOTE")
                        .param("minimumSalary", "150000")
                        .param("minScore", "75")
                        .param("excludeApplied", "true")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());

        verify(jobRecommendationService).getRecommendedJobs(
                eq(testPrincipal),
                argThat(req -> "Spring".equals(req.getQuery())
                        && "Bangalore".equals(req.getLocation())
                        && "FULL_TIME".equals(req.getEmploymentType())
                        && req.getWorkModes().contains("REMOTE")
                        && Integer.valueOf(75).equals(req.getCriteria().getMinMatchScore())),
                any(Pageable.class)
        );
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs/{jobId}/similar - Should return similar jobs")
    void shouldReturnSimilarJobs() throws Exception {
        com.hyrrapp.modules.recommendation.dto.SimilarJobDto similarDto =
                com.hyrrapp.modules.recommendation.dto.SimilarJobDto.builder()
                        .jobId(202L)
                        .title("Senior Backend Engineer")
                        .companyName("Stripe")
                        .location("Remote")
                        .similarityScore(84)
                        .commonSkills(List.of("Java", "Spring Boot", "SQL"))
                        .similarityReason("Shares 3 matching skills with comparable Senior seniority")
                        .build();

        PageResponse<com.hyrrapp.modules.recommendation.dto.SimilarJobDto> response = PageResponse.of(
                new PageImpl<>(List.of(similarDto), PageRequest.of(0, 10), 1));

        when(similarJobRecommendationService.getSimilarJobs(eq(101L), eq(testPrincipal), any(Pageable.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/recommendations/jobs/101/similar")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(202))
                .andExpect(jsonPath("$.data.content[0].similarityScore").value(84))
                .andExpect(jsonPath("$.data.content[0].commonSkills[0]").value("Java"));

        verify(similarJobRecommendationService).getSimilarJobs(eq(101L), eq(testPrincipal), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs/{jobId}/alternatives - Should return personalized alternatives for closed job")
    void shouldReturnAlternativeOpportunitiesForJob() throws Exception {
        JobRecommendationDto altDto = JobRecommendationDto.builder()
                .jobId(303L)
                .title("Staff Platform Engineer")
                .companyName("Netflix")
                .location("Remote")
                .matchScore(89)
                .explanation("Active alternative position matching your Java & Spring Boot skills")
                .build();

        PageResponse<JobRecommendationDto> response = PageResponse.of(
                new PageImpl<>(List.of(altDto), PageRequest.of(0, 10), 1));

        when(similarJobRecommendationService.getAlternativeOpportunities(eq(101L), eq("CLOSED"), eq(testPrincipal), any(Pageable.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/recommendations/jobs/101/alternatives")
                        .param("reason", "CLOSED")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(303))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(89))
                .andExpect(jsonPath("$.data.content[0].companyName").value("Netflix"));

        verify(similarJobRecommendationService).getAlternativeOpportunities(eq(101L), eq("CLOSED"), eq(testPrincipal), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs/alternatives - Should return general alternative opportunities feed")
    void shouldReturnGeneralAlternativeOpportunities() throws Exception {
        JobRecommendationDto altDto = JobRecommendationDto.builder()
                .jobId(404L)
                .title("Lead Cloud Developer")
                .companyName("Amazon")
                .matchScore(86)
                .explanation("Fresh alternative aligned with your core technical competencies")
                .build();

        PageResponse<JobRecommendationDto> response = PageResponse.of(
                new PageImpl<>(List.of(altDto), PageRequest.of(0, 10), 1));

        when(similarJobRecommendationService.getAlternativeOpportunities(isNull(), eq("EXPERIENCE_MISMATCH"), eq(testPrincipal), any(Pageable.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/recommendations/jobs/alternatives")
                        .param("reason", "EXPERIENCE_MISMATCH")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(404))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(86));

        verify(similarJobRecommendationService).getAlternativeOpportunities(isNull(), eq("EXPERIENCE_MISMATCH"), eq(testPrincipal), any(Pageable.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/companies - Should return personalized company recommendations")
    void shouldReturnCompanyRecommendations() throws Exception {
        CompanyRecommendationDto compDto = CompanyRecommendationDto.builder()
                .companyId(10L)
                .name("Acme Tech")
                .industry("Technology")
                .location("Hyderabad, India")
                .matchScore(92)
                .openRolesCount(3L)
                .explanation("Actively hiring for 3 matching roles")
                .matchHighlights(List.of("Aligned with your industry preference (Technology)"))
                .isFollowing(false)
                .followerCount(150L)
                .build();

        PageResponse<CompanyRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(compDto), PageRequest.of(0, 20), 1));

        when(companyRecommendationService.getRecommendedCompanies(eq(testPrincipal), any(CompanyRecommendationRequest.class), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/companies")
                        .param("industry", "Technology")
                        .param("location", "Hyderabad")
                        .param("hasMatchingJobs", "true")
                        .param("minScore", "80")
                        .param("page", "0")
                        .param("size", "20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].companyId").value(10))
                .andExpect(jsonPath("$.data.content[0].name").value("Acme Tech"))
                .andExpect(jsonPath("$.data.content[0].industry").value("Technology"))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(92))
                .andExpect(jsonPath("$.data.content[0].openRolesCount").value(3));

        verify(companyRecommendationService).getRecommendedCompanies(
                eq(testPrincipal),
                argThat(req -> "Technology".equals(req.getIndustry())
                        && "Hyderabad".equals(req.getLocation())
                        && Boolean.TRUE.equals(req.getHasMatchingJobs())
                        && Integer.valueOf(80).equals(req.getMinScore())),
                any(Pageable.class)
        );
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/people - Should return personalized professional people recommendations")
    void shouldReturnPeopleRecommendations() throws Exception {
        PeopleRecommendationDto personDto = PeopleRecommendationDto.builder()
                .userId(88L)
                .name("Elena Rostova")
                .headline("Staff Backend Engineer")
                .location("Bangalore, India")
                .industry("Technology")
                .role("USER")
                .companyName("TechCorp")
                .matchScore(94)
                .explanation("Professional peer sharing 3 key skills (Java, Spring Boot, Microservices)")
                .matchHighlights(List.of("Shares skills: Java, Spring Boot, Microservices"))
                .sharedSkills(List.of("Java", "Spring Boot", "Microservices"))
                .isFollowing(false)
                .followerCount(230L)
                .build();

        PageResponse<PeopleRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(personDto), PageRequest.of(0, 20), 1));

        when(peopleRecommendationService.getRecommendedPeople(eq(testPrincipal), any(PeopleRecommendationRequest.class), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/people")
                        .param("skill", "Java")
                        .param("industry", "Technology")
                        .param("categoryFilter", "PROFESSIONALS")
                        .param("minScore", "85")
                        .param("page", "0")
                        .param("size", "20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].userId").value(88))
                .andExpect(jsonPath("$.data.content[0].name").value("Elena Rostova"))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(94))
                .andExpect(jsonPath("$.data.content[0].role").value("USER"))
                .andExpect(jsonPath("$.data.content[0].sharedSkills[0]").value("Java"));

        verify(peopleRecommendationService).getRecommendedPeople(
                eq(testPrincipal),
                argThat(req -> "Java".equals(req.getSkill())
                        && "Technology".equals(req.getIndustry())
                        && "PROFESSIONALS".equals(req.getCategoryFilter())
                        && Integer.valueOf(85).equals(req.getMinScore())),
                any(Pageable.class)
        );
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/skills - Should return prioritized skill recommendations feed")
    void shouldReturnSkillRecommendationsFeed() throws Exception {
        com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto skillDto =
                com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto.builder()
                        .skillId(55L)
                        .skillName("Docker")
                        .skillCategory("Cloud & DevOps")
                        .marketDemandScore(80)
                        .openJobsRequiringSkill(12L)
                        .targetRoleTitle("Java Backend Engineer")
                        .priority(com.hyrrapp.modules.recommendation.enums.SkillPriority.HIGH)
                        .gapStatus(com.hyrrapp.modules.recommendation.enums.SkillGapStatus.MISSING_SKILL)
                        .actionableAdvice("High-demand core requirement (80% of target roles).")
                        .build();

        when(skillGapService.getPrioritizedSkillRecommendations(eq(testPrincipal), eq("Java Backend Engineer"), eq(10)))
                .thenReturn(List.of(skillDto));

        mockMvc.perform(get("/api/v1/recommendations/skills")
                        .param("targetRole", "Java Backend Engineer")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].skillName").value("Docker"))
                .andExpect(jsonPath("$.data.content[0].marketDemandScore").value(80))
                .andExpect(jsonPath("$.data.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.data.content[0].gapStatus").value("MISSING_SKILL"));

        verify(skillGapService).getPrioritizedSkillRecommendations(eq(testPrincipal), eq("Java Backend Engineer"), eq(10));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/jobs/{jobId}/save - Should save job bookmark")
    void shouldSaveJobRecommendation() throws Exception {
        com.hyrrapp.modules.recommendation.entity.UserSavedJob savedJob = com.hyrrapp.modules.recommendation.entity.UserSavedJob.builder()
                .id(999L)
                .userId(42L)
                .jobId(101L)
                .build();

        when(persistenceService.saveJob(eq(testPrincipal), eq(101L))).thenReturn(savedJob);

        mockMvc.perform(post("/api/v1/recommendations/jobs/101/save")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved").value(true))
                .andExpect(jsonPath("$.data.jobId").value(101))
                .andExpect(jsonPath("$.data.id").value(999));

        verify(persistenceService).saveJob(eq(testPrincipal), eq(101L));
    }

    @Test
    @DisplayName("DELETE /api/v1/recommendations/jobs/{jobId}/save - Should unsave job bookmark")
    void shouldUnsaveJobRecommendation() throws Exception {
        doNothing().when(persistenceService).unsaveJob(eq(testPrincipal), eq(101L));

        mockMvc.perform(delete("/api/v1/recommendations/jobs/101/save")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.saved").value(false))
                .andExpect(jsonPath("$.data.jobId").value(101));

        verify(persistenceService).unsaveJob(eq(testPrincipal), eq(101L));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/jobs/saved - Should return paginated saved jobs")
    void shouldReturnSavedJobsFeed() throws Exception {
        com.hyrrapp.modules.recommendation.entity.UserSavedJob savedJob = com.hyrrapp.modules.recommendation.entity.UserSavedJob.builder()
                .id(999L)
                .userId(42L)
                .jobId(101L)
                .build();

        org.springframework.data.domain.Page<com.hyrrapp.modules.recommendation.entity.UserSavedJob> page =
                new org.springframework.data.domain.PageImpl<>(List.of(savedJob));

        when(persistenceService.getSavedJobs(eq(testPrincipal), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(page);

        com.hyrrapp.modules.superadmin.entity.JobPosting posting = new com.hyrrapp.modules.superadmin.entity.JobPosting();
        posting.setId(101L);
        posting.setTitle("Principal Architect");
        posting.setCompany("HirrApp Tech");

        when(jobPostingRepository.findAllById(any())).thenReturn(List.of(posting));

        JobRecommendationDto dto = JobRecommendationDto.builder()
                .jobId(101L)
                .title("Principal Architect")
                .companyName("HirrApp Tech")
                .isSaved(true)
                .matchScore(95)
                .explanation("Saved opportunity in your bookmarked collection")
                .build();

        when(recommendationMapper.toJobRecommendationDto(eq(posting), eq(95), anyString(), anyList(), anyList(), eq(true), eq(false)))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/recommendations/jobs/saved")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].jobId").value(101))
                .andExpect(jsonPath("$.data.content[0].title").value("Principal Architect"))
                .andExpect(jsonPath("$.data.content[0].isSaved").value(true));

        verify(persistenceService).getSavedJobs(eq(testPrincipal), any(org.springframework.data.domain.Pageable.class));
    }
}

