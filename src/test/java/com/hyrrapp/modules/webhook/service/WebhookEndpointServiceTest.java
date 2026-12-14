package com.hyrrapp.modules.webhook.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.superadmin.entity.IntegrationLog;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.IntegrationLogRepository;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.dto.CreateWebhookEndpointRequest;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import com.hyrrapp.modules.webhook.service.impl.WebhookEndpointServiceImpl;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Set;
import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WebhookEndpointServiceTest {
    @Test void createsOwnerScopedEndpointAndOnlyReturnsSecretOnce() {
        WebhookConfigRepository repository = mock(WebhookConfigRepository.class);
        when(repository.save(any(WebhookConfig.class))).thenAnswer(invocation -> {
            WebhookConfig value = invocation.getArgument(0);
            if (value.getId() == null) value.setId(42L);
            if (value.getConfigVersion() == null) value.setConfigVersion(1);
            return value;
        });
        VaultEncryptionService vault = mock(VaultEncryptionService.class);
        when(vault.encrypt(any(), any())).thenReturn(new com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload("cipher", "nonce", "v1", "AES/GCM/NoPadding"));
        WebhookDestinationValidator validator = new WebhookDestinationValidator(false,
                new OutboundNetworkSecurityService(false, host -> new InetAddress[]{
                        InetAddress.getByAddress(new byte[]{8, 8, 8, 8})
                }));
        WebhookEndpointService service = new WebhookEndpointServiceImpl(repository, mock(IntegrationLogRepository.class), validator, vault);
        UserPrincipal principal = UserPrincipal.builder().id(7L).email("owner@example.com").build();

        var result = service.create(principal, new CreateWebhookEndpointRequest("Orders", "desc", "https://example.com/hooks", Set.of("APPLICATION_CREATED")));

        assertEquals(42L, result.id());
        assertNotNull(result.signingSecret());
        assertTrue(result.secretConfigured());
        verify(vault).encrypt(any(), eq("webhook:42"));
        ArgumentCaptor<WebhookConfig> captor = ArgumentCaptor.forClass(WebhookConfig.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals(7L, captor.getAllValues().get(0).getOwnerUserId());
    }
}
