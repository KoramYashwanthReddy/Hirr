package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.lifecycle.controller.ReferralLifecycleController;
import com.hyrrapp.modules.referral.lifecycle.dto.*;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 31: Referral Lifecycle Controller Tests")
class ReferralLifecycleControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralLifecycleService lifecycleService;

    @InjectMocks
    private ReferralLifecycleController controller;

    private ObjectMapper objectMapper;
    private UserPrincipal testPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("user@example.com")
                .build();

        HandlerMethodArgumentResolver userPrincipalResolver = new HandlerMethodArgumentResolver() {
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
        };

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(userPrincipalResolver, new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/referral/lifecycle/{id} returns state successfully")
    void testGetLifecycleState() throws Exception {
        ReferralLifecycleStateDto dto = ReferralLifecycleStateDto.builder()
                .submissionId(101L)
                .companyId(5L)
                .currentState(ReferralLifecycleState.SUBMITTED)
                .isTerminal(false)
                .version(1L)
                .build();

        when(lifecycleService.getLifecycleState(eq(101L), any())).thenReturn(dto);

        mockMvc.perform(get("/api/v1/referral/lifecycle/101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.submissionId").value(101))
                .andExpect(jsonPath("$.data.currentState").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.isTerminal").value(false));
    }

    @Test
    @DisplayName("GET /api/v1/referral/lifecycle/{id}/available-transitions returns list")
    void testGetAvailableTransitions() throws Exception {
        AvailableTransitionDto t1 = AvailableTransitionDto.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .targetState(ReferralLifecycleState.CANDIDATE_ACCEPTED)
                .description("Candidate accepts")
                .prerequisitesSatisfied(true)
                .build();

        when(lifecycleService.getAvailableTransitions(eq(101L), any())).thenReturn(List.of(t1));

        mockMvc.perform(get("/api/v1/referral/lifecycle/101/available-transitions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].transitionId").value("TR_CANDIDATE_ACCEPT"))
                .andExpect(jsonPath("$.data[0].targetState").value("CANDIDATE_ACCEPTED"));
    }

    @Test
    @DisplayName("POST /api/v1/referral/lifecycle/{id}/transition executes transition")
    void testExecuteTransition() throws Exception {
        ExecuteTransitionRequest request = ExecuteTransitionRequest.builder()
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .expectedVersion(1L)
                .reason("Candidate consent confirmed")
                .build();

        ReferralTransitionResultDto result = ReferralTransitionResultDto.builder()
                .submissionId(101L)
                .previousState(ReferralLifecycleState.SUBMITTED)
                .newState(ReferralLifecycleState.CANDIDATE_ACCEPTED)
                .transitionId(ReferralTransitionId.TR_CANDIDATE_ACCEPT)
                .version(2L)
                .success(true)
                .message("Transitioned to CANDIDATE_ACCEPTED")
                .build();

        when(lifecycleService.executeTransition(eq(101L), any(ExecuteTransitionRequest.class), any()))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/referral/lifecycle/101/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.previousState").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.newState").value("CANDIDATE_ACCEPTED"))
                .andExpect(jsonPath("$.data.version").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/referral/lifecycle/{id}/history returns paginated history")
    void testGetTransitionHistory() throws Exception {
        ReferralLifecycleHistoryDto h1 = ReferralLifecycleHistoryDto.builder()
                .id(1L)
                .referralSubmissionId(101L)
                .transitionId(ReferralTransitionId.TR_SUBMIT)
                .fromState(ReferralLifecycleState.DRAFT)
                .toState(ReferralLifecycleState.SUBMITTED)
                .actorRole("REFERRER")
                .occurredAt(LocalDateTime.now())
                .build();

        when(lifecycleService.getTransitionHistory(eq(101L), any(), any()))
                .thenReturn(new PageImpl<>(List.of(h1), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/referral/lifecycle/101/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].transitionId").value("TR_SUBMIT"))
                .andExpect(jsonPath("$.data.content[0].toState").value("SUBMITTED"));
    }
}

