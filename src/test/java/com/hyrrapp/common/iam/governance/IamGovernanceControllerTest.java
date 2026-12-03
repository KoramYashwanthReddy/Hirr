package com.hyrrapp.common.iam.governance;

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

import static com.hyrrapp.common.iam.governance.IamGovernanceModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IamGovernanceControllerTest {

    @Mock private IamGovernanceHubService hubService;
    @Mock private IamPolicyGovernanceService policyService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(11L)
                .email("sec@hyrr.test")
                .role(Role.SECURITY_ADMIN)
                .enabled(true)
                .build();
        mockMvc = MockMvcBuilders.standaloneSetup(new IamGovernanceController(hubService, policyService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.getParameterType().equals(UserPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(
                            MethodParameter parameter,
                            ModelAndViewContainer mavContainer,
                            NativeWebRequest webRequest,
                            WebDataBinderFactory binderFactory
                    ) {
                        return principal;
                    }
                })
                .build();
    }

    @Test
    void exposesDashboardInboxAndIsolatedSimulationEndpoints() throws Exception {
        when(hubService.getDashboard(any(), any())).thenReturn(
                new GovernanceHubDashboard(
                        null, false, true, 1, 2, 1, 4, 0, 0, 1, 0, 0,
                        "READY", "NO_GO", List.of("IAM-R1..IAM-R6 NO-GO")
                )
        );
        when(hubService.listUnifiedInbox(any(), any())).thenReturn(List.of());
        when(policyService.simulatePolicy(any(), any())).thenReturn(
                new PolicySimulationResponse(
                        "HIR_IAM_BASELINE_POLICY", "V1.1.0", true,
                        "SIMULATED_SHADOW_ONLY", List.of(), List.of("Isolated")
                )
        );

        mockMvc.perform(get("/api/v1/iam/governance/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.phase11ImplementationReadiness").value("READY"))
                .andExpect(jsonPath("$.data.phase11ProductionReadiness").value("NO_GO"));

        mockMvc.perform(get("/api/v1/iam/governance/inbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/v1/iam/governance/policies/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyKey": "HIR_IAM_BASELINE_POLICY",
                                  "candidateVersion": "V1.1.0",
                                  "subjectRole": "RECRUITER",
                                  "targetPermission": "jobs:read"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isolatedFromLiveRuntime").value(true));
    }

    @Test
    void mutatingEndpointsExplicitlyBlockReadOnlyAuditAndComplianceAdmins() {
        int postCount = 0;
        for (Method m : IamGovernanceController.class.getDeclaredMethods()) {
            PostMapping post = m.getAnnotation(PostMapping.class);
            if (post != null && !List.of(post.value()).contains("/policies/simulate")) {
                postCount++;
                PreAuthorize auth = m.getAnnotation(PreAuthorize.class);
                assertNotNull(auth, "Missing @PreAuthorize on " + m.getName());
                assertTrue(
                        auth.value().contains("!hasAnyRole('AUDIT_ADMIN','COMPLIANCE_ADMIN')"),
                        "Read-only admin exclusion missing on " + m.getName()
                );
            }
        }
        assertEquals(4, postCount);
    }
}
