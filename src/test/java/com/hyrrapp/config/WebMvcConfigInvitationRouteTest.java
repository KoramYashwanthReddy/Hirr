package com.hyrrapp.config;

import com.hyrrapp.common.versioning.ApiDeprecationInterceptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebMvcConfigInvitationRouteTest {

    @Mock
    private ApiDeprecationInterceptor apiDeprecationInterceptor;

    @Test
    void registersInvitationSpaRoutesToForwardToDistIndex() {
        WebMvcConfig config = new WebMvcConfig(apiDeprecationInterceptor);
        ViewControllerRegistry registry = mock(ViewControllerRegistry.class);
        ViewControllerRegistration defaultRegistration = mock(ViewControllerRegistration.class);
        when(registry.addViewController(org.mockito.ArgumentMatchers.anyString())).thenReturn(defaultRegistration);

        List<String> expectedPaths = List.of(
                "/auth/invitation",
                "/auth/invitation/",
                "/auth/invitation.html",
                "/auth/invitation/index.html",
                "/invitation",
                "/invitation/",
                "/invitation.html",
                "/auth/invitation-expired",
                "/auth/invitation-expired/",
                "/app/onboarding/role-activation.html",
                "/app/company-owner/organization/team-invitations/team-invitations.html"
        );

        java.util.Map<String, ViewControllerRegistration> pathRegistrations = new java.util.HashMap<>();
        for (String path : expectedPaths) {
            ViewControllerRegistration pathReg = mock(ViewControllerRegistration.class);
            pathRegistrations.put(path, pathReg);
            when(registry.addViewController(path)).thenReturn(pathReg);
        }

        config.addViewControllers(registry);

        for (String path : expectedPaths) {
            verify(registry).addViewController(path);
            verify(pathRegistrations.get(path)).setViewName("forward:/dist/index.html");
        }
    }
}
