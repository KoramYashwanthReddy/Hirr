package com.hyrrapp.common.iam.matrix;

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

import static com.hyrrapp.common.iam.matrix.IamMatrixModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IamMatrixControllerTest {

    @Mock private IamPermissionCatalogService catalogService;
    @Mock private IamRoleHierarchyExplorerService hierarchyService;
    @Mock private IamRolePermissionMatrixService matrixService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(10L)
                .email("secadmin@hyrrapp.test")
                .role(Role.SECURITY_ADMIN)
                .enabled(true)
                .build();
        mockMvc = MockMvcBuilders.standaloneSetup(new IamMatrixController(catalogService, hierarchyService, matrixService))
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
    void exposesCatalogSummaryAndMatrixGridEndpoints() throws Exception {
        when(catalogService.getCatalogSummary(any(), any())).thenReturn(
                new CatalogSummary(10, 2, 5, 0, 1, Map.of("IAM", 5L), Map.of("REGISTERED", 10L), "BLOCKED")
        );
        when(matrixService.getMatrix(any(), any(), any(), any(), anyInt(), anyInt(), any())).thenReturn(
                new RolePermissionMatrixResponse(List.of("CORE_SYSTEM:USER"), List.of(), 0, 25, 0, 0, "Notice", true)
        );

        mockMvc.perform(get("/api/v1/iam/matrix/catalog/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalPermissions").value(10));

        mockMvc.perform(get("/api/v1/iam/matrix/grid"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.mutationsBlockedByNoGo").value(true));
    }

    @Test
    void allMutatingEndpointsBlockReadOnlyRoles() {
        for (Method m : IamMatrixController.class.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PostMapping.class) && !m.getName().equals("previewImpact")) {
                PreAuthorize pre = m.getAnnotation(PreAuthorize.class);
                assertNotNull(pre, "Missing @PreAuthorize on " + m.getName());
                assertTrue(pre.value().contains("AUDIT_ADMIN") && pre.value().contains("COMPLIANCE_ADMIN"),
                        "Mutating endpoint must block AUDIT_ADMIN and COMPLIANCE_ADMIN: " + m.getName());
            }
        }
    }

    @Test
    void validatesBulkMappingRequestPayload() throws Exception {
        mockMvc.perform(post("/api/v1/iam/matrix/requests/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
