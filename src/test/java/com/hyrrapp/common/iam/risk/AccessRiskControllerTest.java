package com.hyrrapp.common.iam.risk;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.lang.reflect.Method;
import java.util.List;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AccessRiskControllerTest {
    @Mock private AccessRiskService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder().id(1L).email("sec@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        mockMvc = MockMvcBuilders.standaloneSetup(new AccessRiskController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override public boolean supportsParameter(MethodParameter p) {
                        return UserPrincipal.class.isAssignableFrom(p.getParameterType());
                    }
                    @Override public Object resolveArgument(MethodParameter p, ModelAndViewContainer m, NativeWebRequest r, WebDataBinderFactory f) {
                        return principal;
                    }
                })
                .build();
    }

    @Test
    void dashboardAndFindingsReturnApiResponseEnvelopes() throws Exception {
        when(service.dashboard(any(), any())).thenReturn(new RiskDashboardResponse(
                2, 1, 1, 0, 0, 3, 1, 1, false, List.of("DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0")));
        when(service.listFindings(any(), any(), any(), any(Integer.class), any(Integer.class), any()))
                .thenReturn(PageResponse.<FindingResponse>builder().content(List.of()).page(0).size(25).totalElements(0).totalPages(0).build());

        mockMvc.perform(get("/api/v1/iam/risk/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.activePoliciesCount").value(2))
                .andExpect(jsonPath("$.data.delegationEnabled").value(false));

        mockMvc.perform(get("/api/v1/iam/risk/findings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createPolicyRejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/v1/iam/risk/policies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyCode\":\"\",\"riskCategory\":\"EXCESSIVE_PRIVILEGE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void allMutatingEndpointsBlockReadOnlyAuditAndComplianceAdmins() {
        for (Method method : AccessRiskController.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(PostMapping.class)) {
                PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
                assertNotNull(preAuthorize, "Missing @PreAuthorize on " + method.getName());
                assertEquals("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')", preAuthorize.value(),
                        "Unexpected @PreAuthorize on " + method.getName());
            }
        }
    }
}
