package com.hyrrapp.common.iam.admin;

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
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static com.hyrrapp.common.iam.admin.IamAdminModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IamAdminControllerTest {

    @Mock private IamAdminDashboardService dashboardService;
    @Mock private IamAdminRoleService roleService;
    @Mock private IamAdminSecurityService securityService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(10L)
                .email("secadmin@hyrrapp.test")
                .role(Role.SECURITY_ADMIN)
                .enabled(true)
                .build();
        mockMvc = MockMvcBuilders.standaloneSetup(new IamAdminController(dashboardService, roleService, securityService))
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
    void exposesDashboardAndRoleDirectoryEndpoints() throws Exception {
        when(securityService.capabilities(any())).thenReturn(new RoleCapabilitySummary(
                "SECURITY_ADMIN", true, true, true, true, false, false, true, List.of("NO-GO"), Map.of()
        ));
        when(roleService.listRoles(any(), any(), any(), any(), any(), any(), anyString(), anyString(), anyInt(), anyInt(), any()))
                .thenReturn(PageResponse.<SystemRoleSummary>builder()
                        .content(List.of())
                        .page(0)
                        .size(25)
                        .totalElements(0)
                        .totalPages(0)
                        .first(true)
                        .last(true)
                        .build());

        mockMvc.perform(get("/api/v1/iam/admin/capabilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("SECURITY_ADMIN"))
                .andExpect(jsonPath("$.data.mutationsBlockedByNoGo").value(true));

        mockMvc.perform(get("/api/v1/iam/admin/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void allMutatingEndpointsBlockReadOnlyAuditAndComplianceRoles() {
        for (Method m : IamAdminController.class.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PostMapping.class)) {
                PreAuthorize pre = m.getAnnotation(PreAuthorize.class);
                assertNotNull(pre, "Missing @PreAuthorize on " + m.getName());
                assertTrue(pre.value().contains("AUDIT_ADMIN") && pre.value().contains("COMPLIANCE_ADMIN"),
                        "Mutating endpoint must block AUDIT_ADMIN and COMPLIANCE_ADMIN: " + m.getName());
            }
        }
    }

    @Test
    void validatesCreateRoleRequestPayload() throws Exception {
        mockMvc.perform(post("/api/v1/iam/admin/role-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
