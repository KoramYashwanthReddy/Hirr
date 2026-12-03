package com.hyrrapp.common.iam.temporal;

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

import java.time.Instant;
import java.util.List;

import static com.hyrrapp.common.iam.temporal.TemporalAccessModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TemporalAccessControllerTest {
    @Mock private TemporalAccessService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder().id(1L).email("sec@test.local").role(Role.SECURITY_ADMIN).enabled(true).build();
        mockMvc = MockMvcBuilders.standaloneSetup(new TemporalAccessController(service))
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
    void dashboardAndListReturnApiResponseEnvelopes() throws Exception {
        when(service.dashboard(any(), any())).thenReturn(new TemporalAccessDashboardResponse(
                1, 2, 1, 3, 4, 1, 0, false, List.of("DELEGATION_ACTIVATION_DISABLED_BY_POLICY_V1_0_0"), List.of()));
        when(service.list(any(), any(), any(), any(), any(Integer.class), any(Integer.class), any()))
                .thenReturn(PageResponse.<TemporalAccessResponse>builder().content(List.of()).page(0).size(25).totalElements(0).totalPages(0).build());

        mockMvc.perform(get("/api/v1/iam/temporal-access/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.delegationEnabled").value(false))
                .andExpect(jsonPath("$.data.activeCount").value(2));

        mockMvc.perform(get("/api/v1/iam/temporal-access"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createRejectsInvalidPayloadWith400() throws Exception {
        mockMvc.perform(post("/api/v1/iam/temporal-access")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"principalId\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mutatingEndpointsBlockAuditAndComplianceAdmins() throws Exception {
        for (String method : List.of("create", "approve", "reject", "renew", "revoke", "cancel")) {
            var m = java.util.Arrays.stream(TemporalAccessController.class.getDeclaredMethods())
                    .filter(it -> it.getName().equals(method))
                    .findFirst()
                    .orElseThrow();
            PreAuthorize auth = m.getAnnotation(PreAuthorize.class);
            assertNotNull(auth, method + " must declare @PreAuthorize");
            assertTrue(auth.value().contains("AUDIT_ADMIN") && auth.value().contains("COMPLIANCE_ADMIN"),
                    method + " must explicitly exclude AUDIT_ADMIN and COMPLIANCE_ADMIN");
        }
    }
}
