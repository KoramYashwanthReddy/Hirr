package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.controller.HiringActionRecommendationController;
import com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto;
import com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest;
import com.hyrrapp.modules.recommendation.dto.request.HiringActionFilterRequest;
import com.hyrrapp.modules.recommendation.entity.RecruiterTask;
import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 19: Hiring Action Recommendation Controller Tests")
class HiringActionRecommendationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private HiringActionRecommendationService actionService;

    private UserPrincipal recruiterPrincipal;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        HiringActionRecommendationController controller = new HiringActionRecommendationController(actionService);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(
                        new PageableHandlerMethodArgumentResolver(),
                        new HandlerMethodArgumentResolver() {
                            @Override
                            public boolean supportsParameter(MethodParameter parameter) {
                                return parameter.getParameterType().equals(UserPrincipal.class);
                            }

                            @Override
                            public Object resolveArgument(MethodParameter parameter,
                                                          ModelAndViewContainer mavContainer,
                                                          NativeWebRequest webRequest,
                                                          WebDataBinderFactory binderFactory) {
                                return recruiterPrincipal;
                            }
                        }
                )
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/hiring-actions - Should return paginated recommendations")
    void testGetRecommendedActions() throws Exception {
        HiringActionRecommendationDto dto = HiringActionRecommendationDto.builder()
                .id("app-rev:501")
                .targetId(501L)
                .actionCategory(HiringActionCategory.APPLICATION_REVIEW)
                .priority(HiringActionPriority.HIGH)
                .title("Review application: Rahul Kumar")
                .explanation("Application submitted 3 days ago.")
                .matchScore(85)
                .scoreType("ACTION_PRIORITY")
                .deepLinkUrl("/app/recruiter/application-details/application-details.html?id=501")
                .build();

        PageResponse<HiringActionRecommendationDto> pageResponse = PageResponse.of(
                new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1));

        when(actionService.getRecommendedHiringActions(any(UserPrincipal.class), any(HiringActionFilterRequest.class)))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/api/v1/recommendations/hiring-actions")
                        .param("priority", "HIGH")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value("app-rev:501"))
                .andExpect(jsonPath("$.data.content[0].actionCategory").value("APPLICATION_REVIEW"))
                .andExpect(jsonPath("$.data.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.data.content[0].scoreType").value("ACTION_PRIORITY"))
                .andExpect(jsonPath("$.data.content[0].matchScore").value(85));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/hiring-actions/overview - Should return overview statistics")
    void testGetActionOverview() throws Exception {
        HiringActionOverviewDto overview = HiringActionOverviewDto.builder()
                .companyId(10L)
                .companyName("Acme Corp")
                .totalPending(12)
                .criticalCount(3)
                .highCount(5)
                .pendingReviewsCount(4)
                .pendingFeedbackCount(3)
                .pendingSchedulingCount(2)
                .completedTodayCount(5)
                .calculatedAt(LocalDateTime.now())
                .build();

        when(actionService.getHiringActionOverview(any(UserPrincipal.class))).thenReturn(overview);

        mockMvc.perform(get("/api/v1/recommendations/hiring-actions/overview")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalPending").value(12))
                .andExpect(jsonPath("$.data.criticalCount").value(3))
                .andExpect(jsonPath("$.data.pendingFeedbackCount").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/recommendations/hiring-actions/{actionId} - Should return action detail")
    void testGetActionDetail() throws Exception {
        HiringActionRecommendationDto detail = HiringActionRecommendationDto.builder()
                .id("int-fb:701")
                .title("Submit interview feedback: Priya Sharma")
                .priority(HiringActionPriority.CRITICAL)
                .explanation("Interview concluded 50h ago.")
                .scoreType("ACTION_PRIORITY")
                .build();

        when(actionService.getHiringActionDetail(any(UserPrincipal.class), eq("int-fb:701"))).thenReturn(detail);

        mockMvc.perform(get("/api/v1/recommendations/hiring-actions/int-fb:701")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value("int-fb:701"))
                .andExpect(jsonPath("$.data.priority").value("CRITICAL"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/hiring-actions/{actionId}/dismiss - Should dismiss action")
    void testDismissAction() throws Exception {
        doNothing().when(actionService).dismissHiringAction(any(UserPrincipal.class), eq("app-rev:501"), any());

        mockMvc.perform(post("/api/v1/recommendations/hiring-actions/app-rev:501/dismiss")
                        .param("reason", "Not relevant now")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Hiring action recommendation dismissed successfully"));

        verify(actionService).dismissHiringAction(any(UserPrincipal.class), eq("app-rev:501"), eq("Not relevant now"));
    }

    @Test
    @DisplayName("POST /api/v1/recommendations/hiring-actions/tasks - Should create recruiter task")
    void testCreateTask() throws Exception {
        CreateRecruiterTaskRequest request = CreateRecruiterTaskRequest.builder()
                .title("Follow up on offer letter")
                .candidateName("Priya")
                .priority(HiringActionPriority.HIGH)
                .dueDate(LocalDate.now().plusDays(1))
                .notes("Check compensation package")
                .build();

        RecruiterTask created = RecruiterTask.builder()
                .id(950L)
                .title("Follow up on offer letter")
                .priority(HiringActionPriority.HIGH)
                .status(HiringActionStatus.RECOMMENDED)
                .build();

        when(actionService.createRecruiterTask(any(UserPrincipal.class), any(CreateRecruiterTaskRequest.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/recommendations/hiring-actions/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(950L))
                .andExpect(jsonPath("$.data.title").value("Follow up on offer letter"));
    }
}
