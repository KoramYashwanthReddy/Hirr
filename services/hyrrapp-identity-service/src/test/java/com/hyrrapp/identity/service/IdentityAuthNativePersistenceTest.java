package com.hyrrapp.identity.service;

import com.hyrrapp.identity.entity.IdentityExternalIdentity;
import com.hyrrapp.identity.entity.IdentityTrustedDevice;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityExternalIdentityRepository;
import com.hyrrapp.identity.repository.IdentityTrustedDeviceRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class IdentityAuthNativePersistenceTest {
    @Test
    void nativeOAuthConsumesBoundStateAndPassesVerifiedIssuerToIdentityWriter() {
        IdentityOAuthStateStore states = mock(IdentityOAuthStateStore.class);
        IdentitySocialOAuthProviderClient providers = mock(IdentitySocialOAuthProviderClient.class);
        IdentityExternalIdentityService external = mock(IdentityExternalIdentityService.class);
        IdentityExternalIdentityRepository identities = mock(IdentityExternalIdentityRepository.class);
        IdentityEnterpriseSsoPolicyClient sso = mock(IdentityEnterpriseSsoPolicyClient.class);
        IdentityOAuthService service = new IdentityOAuthService(states, providers, external, identities, sso);
        IdentityUser expected = IdentityUser.builder().id(23L).email("oauth@example.test").build();
        when(states.consumeTransaction("state-1", "google", "binding-1"))
                .thenReturn(new IdentityOAuthStateStore.ConsumedTransaction("pkce-verifier", "nonce-1"));
        when(providers.exchange("google", "code-1", "pkce-verifier", "nonce-1")).thenReturn(
                new IdentitySocialOAuthProviderClient.ProviderProfile("GOOGLE", "https://accounts.google.com",
                        "subject-1", "oauth@example.test", true, "OAuth", "User"));
        when(identities.findByProviderAndProviderSubject("GOOGLE", "subject-1")).thenReturn(Optional.empty());
        when(sso.isRequired("oauth@example.test")).thenReturn(false);
        when(external.resolveOrRegisterVerifiedIdentityUser("GOOGLE", "https://accounts.google.com", "subject-1",
                "oauth@example.test", true, "OAuth", "User")).thenReturn(expected);

        IdentityUser actual = service.authenticate("google", "code-1", "state-1", "binding-1");

        assertSame(expected, actual);
        verify(states).consumeTransaction("state-1", "google", "binding-1");
        verify(external).resolveOrRegisterVerifiedIdentityUser("GOOGLE", "https://accounts.google.com", "subject-1",
                "oauth@example.test", true, "OAuth", "User");
    }

    @Test
    void nativeOAuthBlocksAccountsCoveredByRequiredEnterpriseSso() {
        IdentityOAuthStateStore states = mock(IdentityOAuthStateStore.class);
        IdentitySocialOAuthProviderClient providers = mock(IdentitySocialOAuthProviderClient.class);
        IdentityExternalIdentityService external = mock(IdentityExternalIdentityService.class);
        IdentityExternalIdentityRepository identities = mock(IdentityExternalIdentityRepository.class);
        IdentityEnterpriseSsoPolicyClient sso = mock(IdentityEnterpriseSsoPolicyClient.class);
        IdentityOAuthService service = new IdentityOAuthService(states, providers, external, identities, sso);
        when(states.consumeTransaction("state", "microsoft", "binding"))
                .thenReturn(new IdentityOAuthStateStore.ConsumedTransaction("verifier", "nonce"));
        when(providers.exchange("microsoft", "code", "verifier", "nonce")).thenReturn(
                new IdentitySocialOAuthProviderClient.ProviderProfile("MICROSOFT", "https://login.microsoftonline.com/tenant/v2.0",
                        "subject", "person@example.test", false, "", ""));
        when(identities.findByProviderAndProviderSubject("MICROSOFT", "subject")).thenReturn(Optional.empty());
        when(sso.isRequired("person@example.test")).thenReturn(true);

        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.authenticate("microsoft", "code", "state", "binding"));
        verifyNoInteractions(external);
    }

    @Test
    void identityLinkingRequiresTheUserBoundLinkIntentAndAcceptsProviderProofWithoutEmailTrust() {
        IdentityOAuthStateStore states = mock(IdentityOAuthStateStore.class);
        IdentitySocialOAuthProviderClient providers = mock(IdentitySocialOAuthProviderClient.class);
        IdentityExternalIdentityService external = mock(IdentityExternalIdentityService.class);
        IdentityOAuthService service = new IdentityOAuthService(states, providers, external,
                mock(IdentityExternalIdentityRepository.class), mock(IdentityEnterpriseSsoPolicyClient.class));
        when(states.consumeTransaction("state", "microsoft", "binding"))
                .thenReturn(new IdentityOAuthStateStore.ConsumedTransaction("verifier", "nonce", "LINK", 19L));
        when(providers.exchange("microsoft", "code", "verifier", "nonce")).thenReturn(
                new IdentitySocialOAuthProviderClient.ProviderProfile("MICROSOFT", "https://login.microsoftonline.com/tenant/v2.0",
                        "subject", "person@example.test", false, "", ""));

        service.link(19L, "microsoft", "code", "state", "binding");

        verify(external).linkVerifiedIdentity(19L, "MICROSOFT", "https://login.microsoftonline.com/tenant/v2.0",
                "subject", "person@example.test", false);
        assertThrows(com.hyrrapp.common.exception.BadRequestException.class,
                () -> service.link(20L, "microsoft", "code", "state", "binding"));
    }

    @Test
    void trustedDeviceStoresOnlyHashAndIssuesHttpOnlyStrictCookie() {
        IdentityTrustedDeviceRepository devices = mock(IdentityTrustedDeviceRepository.class);
        IdentityUserRepository users = mock(IdentityUserRepository.class);
        IdentityAuditRecorder audit = mock(IdentityAuditRecorder.class);
        IdentityUser user = IdentityUser.builder().id(19L).email("person@example.test").build();
        when(users.findById(19L)).thenReturn(Optional.of(user));
        when(devices.save(any())).thenAnswer(call -> {
            IdentityTrustedDevice device = call.getArgument(0);
            device.setId(7L);
            return device;
        });
        IdentityTrustedDeviceService service = new IdentityTrustedDeviceService(devices, users, audit);
        ReflectionTestUtils.setField(service, "secureCookie", true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("User-Agent", "Test Browser");
        MockHttpServletResponse response = new MockHttpServletResponse();

        var result = service.trust(19L, "TRUST", 30, request, response);

        var saved = org.mockito.ArgumentCaptor.forClass(IdentityTrustedDevice.class);
        verify(devices).save(saved.capture());
        assertNotNull(saved.getValue().getTokenHash());
        String cookie = response.getHeader("Set-Cookie");
        assertNotNull(cookie);
        assertTrue(cookie.startsWith("HYRR_TRUSTED_DEVICE="));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("Secure"));
        assertTrue(cookie.contains("SameSite=Strict"));
        assertNotEquals(cookie.substring("HYRR_TRUSTED_DEVICE=".length(), cookie.indexOf(';')),
                saved.getValue().getTokenHash());
        assertEquals("device-7", result.get("deviceId"));
    }

    @Test
    void providerLinkRequiresProofOfProviderSubjectAndAllowsUnverifiedEmailMetadata() {
        IdentityExternalIdentityRepository identities = mock(IdentityExternalIdentityRepository.class);
        IdentityUserRepository users = mock(IdentityUserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        IdentityRegistrationOutboxWriter outbox = mock(IdentityRegistrationOutboxWriter.class);
        IdentityExternalIdentityService service = new IdentityExternalIdentityService(identities, users, encoder, outbox);
        IdentityUser user = IdentityUser.builder().id(19L).email("person@example.test").build();
        when(users.findById(19L)).thenReturn(Optional.of(user));
        when(identities.findByProviderAndProviderSubject("OIDC", "subject-1")).thenReturn(Optional.empty());
        when(outbox.registrationProvisioningReady()).thenReturn(true);
        when(identities.save(any())).thenAnswer(call -> call.getArgument(0));

        IdentityExternalIdentity linked = service.linkVerifiedIdentity(19L, "oidc", "https://issuer.example.test",
                "subject-1", "PERSON@example.test", false);

        assertEquals("OIDC", linked.getProvider());
        assertEquals("https://issuer.example.test", linked.getIssuer());
        assertEquals("person@example.test", linked.getProviderEmail());
        assertSame(user, linked.getUser());
    }
}
