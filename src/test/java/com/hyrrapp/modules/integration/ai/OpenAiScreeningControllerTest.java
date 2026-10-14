package com.hyrrapp.modules.integration.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.adapter.core.AdapterOperationResult;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.ai.dto.AiScreeningRequest;
import com.hyrrapp.modules.integration.dto.IntegrationInstanceDto;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.*;
import org.springframework.security.access.AccessDeniedException;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpenAiScreeningControllerTest {
    @Mock IntegrationInstanceService instanceService;
    @Mock IntegrationAdapterRegistry adapterRegistry;
    @Mock IntegrationCredentialVaultService vaultService;
    @Mock IntegrationAdapter adapter;
    @Mock UserPrincipal principal;
    @InjectMocks OpenAiScreeningController controller;

    @Test
    void authorizationFailureHappensBeforeVaultAccess() {
        when(instanceService.getInstanceById(principal, 55L)).thenThrow(new AccessDeniedException("not authorized"));
        assertThatThrownBy(() -> controller.screen(principal, 55L, request("safe")))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(vaultService, adapterRegistry);
    }

    @Test
    void disabledInstanceCannotScreenAndDoesNotReadVault() {
        when(instanceService.getInstanceById(principal, 55L)).thenReturn(IntegrationInstanceDto.builder()
                .id(55L).providerId("openai-screening").enabled(false).status(IntegrationLifecycleState.CONNECTED).build());
        assertThatThrownBy(() -> controller.screen(principal, 55L, request("safe")))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(vaultService);
    }

    @Test
    void connectedOpenAiInstanceReadsVaultOnlyAfterOwnershipCheck() {
        when(principal.getUsername()).thenReturn("security-test@example.test");
        when(instanceService.getInstanceById(principal, 55L)).thenReturn(IntegrationInstanceDto.builder()
                .id(55L).providerId("openai-screening").name("AI").enabled(true).status(IntegrationLifecycleState.CONNECTED).build());
        when(vaultService.getDecryptedCredentials(principal, 55L)).thenReturn(Map.of("apiKey", "test-key"));
        when(adapterRegistry.getRequiredAdapter("openai-screening")).thenReturn(adapter);
        when(adapter.executeOperation(eq("AI_SCREENING"), any(), any())).thenReturn(AdapterOperationResult.success("AI_SCREENING", "ok", Map.of("content", "advisory"), 1));
        controller.screen(principal, 55L, request("safe"));
        verify(vaultService).getDecryptedCredentials(principal, 55L);
        verify(adapter).executeOperation(eq("AI_SCREENING"), any(), argThat(p -> "safe".equals(p.get("prompt"))));
    }

    private AiScreeningRequest request(String prompt) { AiScreeningRequest request = new AiScreeningRequest(); request.setPrompt(prompt); return request; }
}
