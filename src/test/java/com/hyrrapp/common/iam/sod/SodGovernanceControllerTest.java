package com.hyrrapp.common.iam.sod;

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
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static com.hyrrapp.common.iam.sod.SodModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class SodGovernanceControllerTest {
    @Mock private SodGovernanceService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder().id(1L).email("sec@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        mockMvc = MockMvcBuilders.standaloneSetup(new SodGovernanceController(service))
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
    void dashboardAndPhase09ReadinessReturnApiResponseEnvelopes() throws Exception {
        when(service.dashboard(any(), any())).thenReturn(new SodDashboardResponse(
                1, 0, 0, 1, 0, 0, 0, 0, false, List.of("DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0")));
        when(service.phase09Readiness(any())).thenReturn(new Phase09ReadinessResponse(
                "Phase 09 (Modules 41–45)", "GO", "NO_GO", false, false, List.of(), List.of()));
        when(service.listRequests(any(), any(), any(Integer.class), any(Integer.class), any()))
                .thenReturn(PageResponse.<DualControlRequestResponse>builder().content(List.of()).page(0).size(25).totalElements(0).totalPages(0).build());

        mockMvc.perform(get("/api/v1/iam/sod/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.delegationEnabled").value(false));

        mockMvc.perform(get("/api/v1/iam/sod/phase09-readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.implementationReadiness").value("GO"))
                .andExpect(jsonPath("$.data.productionActivationReadiness").value("NO_GO"));

        mockMvc.perform(get("/api/v1/iam/sod/requests"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createRequestRejectsInvalidPayloadWith400() throws Exception {
        mockMvc.perform(post("/api/v1/iam/sod/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionCode\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mutatingEndpointsBlockAuditAndComplianceAdmins() {
        for (String method : List.of("createRule", "createRequest", "approve", "execute", "remediate")) {
            var m = java.util.Arrays.stream(SodGovernanceController.class.getDeclaredMethods())
                    .filter(it -> it.getName().equals(method))
                    .findFirst()
                    .orElseThrow();
            PreAuthorize auth = m.getAnnotation(PreAuthorize.class);
            assertNotNull(auth, method + " must declare @PreAuthorize");
            assertTrue(auth.value().contains("AUDIT_ADMIN") && auth.value().contains("COMPLIANCE_ADMIN"),
                    method + " must exclude AUDIT_ADMIN and COMPLIANCE_ADMIN");
        }
    }
}
