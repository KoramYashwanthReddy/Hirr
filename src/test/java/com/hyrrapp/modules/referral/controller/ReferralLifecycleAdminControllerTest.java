package com.hyrrapp.modules.referral.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.lifecycle.controller.ReferralLifecycleAdminController;
import com.hyrrapp.modules.referral.lifecycle.dto.AdminLifecycleOverrideRequest;
import com.hyrrapp.modules.referral.lifecycle.dto.ReferralTransitionResultDto;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 31: Referral Lifecycle Admin Controller Tests")
class ReferralLifecycleAdminControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ReferralLifecycleService lifecycleService;

    @InjectMocks
    private ReferralLifecycleAdminController adminController;

    private ObjectMapper objectMapper;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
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
                return adminPrincipal;
            }
        };

        mockMvc = MockMvcBuilders.standaloneSetup(adminController)
                .setCustomArgumentResolvers(userPrincipalResolver)
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/admin/referral-lifecycle/{id}/override successfully executes admin override")
    void testExecuteAdminOverride() throws Exception {
        AdminLifecycleOverrideRequest request = AdminLifecycleOverrideRequest.builder()
                .targetState(ReferralLifecycleState.ELIGIBLE)
                .reason("Administrative reinstatement after compliance check")
                .expectedVersion(2L)
                .build();

        ReferralTransitionResultDto result = ReferralTransitionResultDto.builder()
                .submissionId(101L)
                .previousState(ReferralLifecycleState.DISQUALIFIED)
                .newState(ReferralLifecycleState.ELIGIBLE)
                .transitionId(ReferralTransitionId.TR_ADMIN_OVERRIDE)
                .version(3L)
                .success(true)
                .message("Administrative lifecycle override applied successfully")
                .build();

        when(lifecycleService.executeAdminOverride(eq(101L), any(AdminLifecycleOverrideRequest.class), any()))
                .thenReturn(result);

        mockMvc.perform(post("/api/v1/admin/referral-lifecycle/101/override")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.previousState").value("DISQUALIFIED"))
                .andExpect(jsonPath("$.data.newState").value("ELIGIBLE"))
                .andExpect(jsonPath("$.data.transitionId").value("TR_ADMIN_OVERRIDE"))
                .andExpect(jsonPath("$.data.version").value(3));
    }
}

