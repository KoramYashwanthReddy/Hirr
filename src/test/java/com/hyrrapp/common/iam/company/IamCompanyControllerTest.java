package com.hyrrapp.common.iam.company;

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
import java.util.Map;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IamCompanyControllerTest {

    @Mock private IamCompanyAccessService accessService;
    @Mock private IamCompanyCustomRoleService customRoleService;
    @Mock private IamCompanyOrgGovernanceService orgService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(10L)
                .email("owner@company.test")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .build();
        mockMvc = MockMvcBuilders.standaloneSetup(new IamCompanyController(accessService, customRoleService, orgService))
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
    void exposesCompanyDashboardAndOrgEndpoints() throws Exception {
        when(accessService.getDashboard(eq(42L), any())).thenReturn(
                new CompanyAccessDashboard(42L, "Acme", false, true, 5, 5, 0, 0, 1, 2, 0, 0, Map.of(), List.of(), List.of())
        );
        when(orgService.listOrgUnits(eq(42L), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/iam/company/42/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tenantId").value(42));

        mockMvc.perform(get("/api/v1/iam/company/42/org-units"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void allMutatingEndpointsBlockReadOnlyRoles() {
        for (Method m : IamCompanyController.class.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PostMapping.class)) {
                PreAuthorize pre = m.getAnnotation(PreAuthorize.class);
                assertNotNull(pre, "Missing @PreAuthorize on " + m.getName());
                assertTrue(pre.value().contains("AUDIT_ADMIN") && pre.value().contains("COMPLIANCE_ADMIN"),
                        "Mutating endpoint must block AUDIT_ADMIN and COMPLIANCE_ADMIN: " + m.getName());
            }
        }
    }

    @Test
    void validatesOwnershipTransferPayload() throws Exception {
        mockMvc.perform(post("/api/v1/iam/company/42/ownership-transfer-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
