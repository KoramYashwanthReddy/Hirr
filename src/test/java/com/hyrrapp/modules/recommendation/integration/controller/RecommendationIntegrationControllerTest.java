package com.hyrrapp.modules.recommendation.integration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.CandidateRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.JobRecommendationDto;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.integration.dto.*;
import com.hyrrapp.modules.recommendation.integration.service.RecommendationIntegrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.core.MethodParameter;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class RecommendationIntegrationControllerTest {

    @Mock
    private RecommendationIntegrationService integrationService;

    @Mock
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @InjectMocks
    private RecommendationIntegrationController controller;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("user@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new com.hyrrapp.common.exception.GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return testPrincipal;
                    }
                })
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/feed - Returns 200 with composite recommendations")
    void testGetUnifiedFeed() throws Exception {
        UnifiedRecommendationItemDto item = UnifiedRecommendationItemDto.builder()
                .id("JOB-101")
                .targetId(101L)
                .category(RecommendationCategory.JOBS)
                .title("Staff Cloud Engineer")
                .finalRankScore(91.5)
                .rank(1)
                .build();

        UnifiedRecommendationFeedResponse response = UnifiedRecommendationFeedResponse.builder()
                .totalElements(1)
                .totalPages(1)
                .page(0)
                .size(20)
                .items(List.of(item))
                .activeExperimentId(500L)
                .activeExperimentVariantKey("VARIANT_A")
                .build();

        when(integrationService.getUnifiedFeed(any(), any(UnifiedRecommendationFeedRequest.class)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/recommendations/unified/feed")
                        .param("query", "Cloud")
                        .param("page", "0")
                        .param("size", "20")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value("JOB-101"))
                .andExpect(jsonPath("$.data.items[0].title").value("Staff Cloud Engineer"))
                .andExpect(jsonPath("$.data.activeExperimentId").value(500))
                .andExpect(jsonPath("$.data.activeExperimentVariantKey").value("VARIANT_A"));

        verify(integrationService).getUnifiedFeed(any(), any(UnifiedRecommendationFeedRequest.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/overview - Returns 200 with role-aware executive summary")
    void testGetUnifiedOverview() throws Exception {
        UnifiedRecommendationOverviewDto overview = UnifiedRecommendationOverviewDto.builder()
                .userId(42L)
                .userRole("USER")
                .topJobs(List.of(JobRecommendationDto.builder().jobId(101L).title("Java Dev").build()))
                .build();

        when(integrationService.getUnifiedOverview(any())).thenReturn(overview);

        mockMvc.perform(get("/api/v1/recommendations/unified/overview")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(42))
                .andExpect(jsonPath("$.data.userRole").value("USER"))
                .andExpect(jsonPath("$.data.topJobs[0].jobId").value(101));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/hiring-manager - Scoped candidate matches and interview prep")
    void testGetHiringManagerOverview() throws Exception {
        HiringManagerRecommendationOverviewDto hmOverview = HiringManagerRecommendationOverviewDto.builder()
                .companyId(10L)
                .managerUserId(42L)
                .totalAuthorizedJobs(3L)
                .prioritizedCandidates(List.of(CandidateRecommendationDto.builder().candidateId(77L).fullName("Alice Smith").build()))
                .build();

        when(integrationService.getHiringManagerOverview(any(), eq(10L), eq(200L)))
                .thenReturn(hmOverview);

        mockMvc.perform(get("/api/v1/recommendations/unified/hiring-manager")
                        .param("companyId", "10")
                        .param("jobId", "200")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(10))
                .andExpect(jsonPath("$.data.prioritizedCandidates[0].candidateId").value(77));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/interviewer - Returns dossiers and assigned interviews")
    void testGetInterviewerOverview() throws Exception {
        InterviewerRecommendationOverviewDto intOverview = InterviewerRecommendationOverviewDto.builder()
                .interviewerUserId(42L)
                .upcomingInterviewsCount(2L)
                .assignedInterviews(List.of(InterviewPrepRecommendationDto.builder().id("PREP-1").candidateName("Bob").build()))
                .build();

        when(integrationService.getInterviewerOverview(any())).thenReturn(intOverview);

        mockMvc.perform(get("/api/v1/recommendations/unified/interviewer")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.interviewerUserId").value(42))
                .andExpect(jsonPath("$.data.upcomingInterviewsCount").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/company/{companyId} - Tenant isolated overview")
    void testGetCompanyOverview() throws Exception {
        UnifiedRecommendationOverviewDto overview = UnifiedRecommendationOverviewDto.builder()
                .userId(42L)
                .userRole("COMPANY_ADMIN")
                .topCandidates(List.of(CandidateRecommendationDto.builder().candidateId(55L).fullName("Carol").build()))
                .build();

        when(integrationService.getCompanyRecommendationOverview(any(), eq(99L))).thenReturn(overview);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/99")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userRole").value("COMPANY_ADMIN"))
                .andExpect(jsonPath("$.data.topCandidates[0].candidateId").value(55));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/catalog - Returns full OpenAPI recommendation registry")
    void testGetApiCatalog() throws Exception {
        RecommendationApiCatalogDto catalog = RecommendationApiCatalogDto.builder()
                .apiVersion("v1.0")
                .totalEndpoints(17)
                .supportedCategories(List.of("JOBS", "CANDIDATES", "HIRING_ACTIONS"))
                .build();

        when(integrationService.getApiCatalog()).thenReturn(catalog);

        mockMvc.perform(get("/api/v1/recommendations/unified/catalog")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.apiVersion").value("v1.0"))
                .andExpect(jsonPath("$.data.totalEndpoints").value(17));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/company/{companyId}/intelligence - Returns CompanyHiringIntelligenceDto")
    void testGetCompanyHiringIntelligence() throws Exception {
        CompanyHiringIntelligenceDto intelligence = CompanyHiringIntelligenceDto.builder()
                .companyId(99L)
                .companyName("Acme Corp")
                .activeJobs(5L)
                .totalApplications(42L)
                .averageMatchScore(89.4)
                .freshnessStatus("LIVE")
                .build();

        when(integrationService.getCompanyHiringIntelligence(any(), eq(99L))).thenReturn(intelligence);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/99/intelligence")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(99))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corp"))
                .andExpect(jsonPath("$.data.activeJobs").value(5))
                .andExpect(jsonPath("$.data.totalApplications").value(42))
                .andExpect(jsonPath("$.data.averageMatchScore").value(89.4));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/company/intelligence - Returns intelligence with query param")
    void testGetCompanyHiringIntelligenceByParam() throws Exception {
        CompanyHiringIntelligenceDto intelligence = CompanyHiringIntelligenceDto.builder()
                .companyId(99L)
                .companyName("Acme Corp")
                .activeJobs(3L)
                .build();

        when(integrationService.getCompanyHiringIntelligence(any(), eq(99L))).thenReturn(intelligence);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/intelligence?companyId=99")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(99))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corp"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/company/intelligence - Resolves from active membership when param omitted")
    void testGetCompanyHiringIntelligenceResolvesFromMembership() throws Exception {
        com.hyrrapp.modules.superadmin.entity.Company company = com.hyrrapp.modules.superadmin.entity.Company.builder()
                .id(77L)
                .name("Stark Enterprises")
                .build();

        com.hyrrapp.modules.company.entity.CompanyMember member = com.hyrrapp.modules.company.entity.CompanyMember.builder()
                .id(1L)
                .company(company)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                .build();

        when(companyMemberRepository.findByUserId(42L)).thenReturn(List.of(member));

        CompanyHiringIntelligenceDto intelligence = CompanyHiringIntelligenceDto.builder()
                .companyId(77L)
                .companyName("Stark Enterprises")
                .activeJobs(4L)
                .build();

        when(integrationService.getCompanyHiringIntelligence(any(), eq(77L))).thenReturn(intelligence);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/intelligence")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(77))
                .andExpect(jsonPath("$.data.companyName").value("Stark Enterprises"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/unified/company/intelligence - Returns 400 when company cannot be resolved")
    void testGetCompanyHiringIntelligenceUnresolvableThrows400() throws Exception {
        when(companyMemberRepository.findByUserId(42L)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/recommendations/unified/company/intelligence")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }
}
