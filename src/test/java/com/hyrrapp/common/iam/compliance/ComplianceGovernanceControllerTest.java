package com.hyrrapp.common.iam.compliance;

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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.lang.reflect.Method;
import java.util.List;

import static com.hyrrapp.common.iam.compliance.ComplianceGovernanceModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ComplianceGovernanceControllerTest {
    @Mock private ComplianceGovernanceService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder().id(1L).email("comp@test.local").role(Role.COMPLIANCE_ADMIN).enabled(true).build();
        mockMvc = MockMvcBuilders.standaloneSetup(new ComplianceGovernanceController(service))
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
    void dashboardAndControlsReturnApiResponseEnvelopes() throws Exception {
        when(service.dashboard(any(), any())).thenReturn(new ComplianceDashboardResponse(
                1, 1, 0, 1, 0, 1, 1, 0, 0, false, false, List.of("IAM_R1_ROLE_REGISTRY_UNVERIFIED")));
        when(service.listControls(any(), any(), any(), any(Integer.class), any(Integer.class), any()))
                .thenReturn(PageResponse.<ControlResponse>builder().content(List.of()).page(0).size(25).totalElements(0).totalPages(0).build());

        mockMvc.perform(get("/api/v1/iam/compliance/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.delegationEnabled").value(false))
                .andExpect(jsonPath("$.data.redisEnabled").value(false));

        mockMvc.perform(get("/api/v1/iam/compliance/controls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void createControlValidatesRequiredFields() throws Exception {
        mockMvc.perform(post("/api/v1/iam/compliance/controls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"controlCode\":\"\",\"frameworkCode\":\"ISO_27001\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void allMutatingEndpointsBlockReadOnlyAuditAdmin() {
        for (Method method : ComplianceGovernanceController.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(PostMapping.class) || method.isAnnotationPresent(DeleteMapping.class)) {
                PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
                assertNotNull(preAuthorize, "Missing @PreAuthorize on " + method.getName());
                assertEquals("!hasRole('AUDIT_ADMIN')", preAuthorize.value(),
                        "Unexpected @PreAuthorize on " + method.getName());
            }
        }
    }
}
