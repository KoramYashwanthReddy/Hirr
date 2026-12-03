package com.hyrrapp.common.iam.explorer;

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

import static com.hyrrapp.common.iam.explorer.IamExplorerModels.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class IamExplorerControllerTest {

    @Mock private IamIdentityExplorerService identityService;
    @Mock private IamEffectiveAccessService effectiveAccessService;
    @Mock private IamAccessAssignmentGovernanceService assignmentService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(10L)
                .email("secadmin@hyrrapp.test")
                .role(Role.SECURITY_ADMIN)
                .enabled(true)
                .build();
        mockMvc = MockMvcBuilders.standaloneSetup(new IamExplorerController(identityService, effectiveAccessService, assignmentService))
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
    void exposesIdentityDirectoryAndAssignmentEndpoints() throws Exception {
        when(identityService.listIdentities(any(), any(), any(), any(), anyInt(), anyInt(), any()))
                .thenReturn(PageResponse.<IdentitySummary>builder()
                        .content(List.of())
                        .page(0)
                        .size(25)
                        .totalElements(0)
                        .totalPages(0)
                        .first(true)
                        .last(true)
                        .build());

        mockMvc.perform(get("/api/v1/iam/explorer/identities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void allAssignmentMutatingEndpointsBlockReadOnlyRoles() {
        for (Method m : IamExplorerController.class.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PostMapping.class)
                    && !m.getName().equals("simulateAccess")
                    && !m.getName().equals("previewAssignmentImpact")) {
                PreAuthorize pre = m.getAnnotation(PreAuthorize.class);
                assertNotNull(pre, "Missing @PreAuthorize on " + m.getName());
                assertTrue(pre.value().contains("AUDIT_ADMIN") && pre.value().contains("COMPLIANCE_ADMIN"),
                        "Mutating endpoint must block AUDIT_ADMIN and COMPLIANCE_ADMIN: " + m.getName());
            }
        }
    }

    @Test
    void validatesAssignmentRequestPayload() throws Exception {
        mockMvc.perform(post("/api/v1/iam/explorer/assignments/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
