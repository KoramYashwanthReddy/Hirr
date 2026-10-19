package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.TalentPoolRecommendationController;
import com.hyrrapp.modules.recommendation.dto.TalentPoolCandidateDto;
import com.hyrrapp.modules.recommendation.dto.TalentPoolSummaryDto;
import com.hyrrapp.modules.recommendation.dto.request.TalentPoolFilterRequest;
import com.hyrrapp.modules.recommendation.service.TalentPoolRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 18: Talent Pool Controller Tests")
class TalentPoolRecommendationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private TalentPoolRecommendationService talentPoolService;

    private UserPrincipal recruiterPrincipal;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        HandlerMethodArgumentResolver authPrincipalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter,
                                          ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest,
                                          WebDataBinderFactory binderFactory) {
                return recruiterPrincipal;
            }
        };

        TalentPoolRecommendationController controller = new TalentPoolRecommendationController(talentPoolService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(authPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/talent-pools - Retrieves talent pool summaries")
    void getTalentPools_Success() throws Exception {
        TalentPoolSummaryDto p1 = TalentPoolSummaryDto.builder()
                .poolId("java-backend")
                .poolName("Java & Spring Enterprise Engineers")
                .category("Backend Engineering")
                .candidateCount(42L)
                .avgExperienceYears(5.4)
                .activeApplicantsCount(8L)
                .primarySkills(List.of("Java", "Spring Boot", "Microservices"))
                .build();

        when(talentPoolService.getTalentPools(any(UserPrincipal.class)))
                .thenReturn(List.of(p1));

        mockMvc.perform(get("/api/v1/recommendations/talent-pools")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].poolId").value("java-backend"))
                .andExpect(jsonPath("$.data[0].candidateCount").value(42));

        verify(talentPoolService).getTalentPools(any(UserPrincipal.class));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/talent-pools/{poolId} - Retrieves talent pool detail")
    void getTalentPoolDetail_Success() throws Exception {
        TalentPoolSummaryDto p1 = TalentPoolSummaryDto.builder()
                .poolId("java-backend")
                .poolName("Java & Spring Enterprise Engineers")
                .category("Backend Engineering")
                .candidateCount(42L)
                .build();

        when(talentPoolService.getTalentPoolDetail(any(UserPrincipal.class), eq("java-backend")))
                .thenReturn(p1);

        mockMvc.perform(get("/api/v1/recommendations/talent-pools/java-backend")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.poolId").value("java-backend"));

        verify(talentPoolService).getTalentPoolDetail(any(UserPrincipal.class), eq("java-backend"));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/talent-pools/candidates - Discovers talent pool candidates")
    void discoverTalentPoolCandidates_Success() throws Exception {
        TalentPoolCandidateDto cand = TalentPoolCandidateDto.builder()
                .id("c-301")
                .candidateId(301L)
                .fullName("Vikram Malhotra")
                .headline("Lead Backend Architect")
                .relevanceScore(92.0)
                .relevanceLevel("HIGH_RELEVANCE")
                .scoreType("TALENT_POOL_RELEVANCE")
                .poolId("java-backend")
                .poolName("Java & Spring Enterprise Engineers")
                .matchedSkills(List.of("Java", "Spring Boot", "Docker"))
                .build();

        PageResponse<TalentPoolCandidateDto> pageResponse = PageResponse.<TalentPoolCandidateDto>builder()
                .content(List.of(cand))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        when(talentPoolService.discoverTalentPoolCandidates(any(UserPrincipal.class), any(TalentPoolFilterRequest.class), any(Pageable.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/talent-pools/candidates")
                        .param("poolId", "java-backend")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].candidateId").value(301))
                .andExpect(jsonPath("$.data.content[0].relevanceScore").value(92.0))
                .andExpect(jsonPath("$.data.content[0].scoreType").value("TALENT_POOL_RELEVANCE"));

        verify(talentPoolService).discoverTalentPoolCandidates(any(UserPrincipal.class), any(TalentPoolFilterRequest.class), any(Pageable.class));
    }
}
