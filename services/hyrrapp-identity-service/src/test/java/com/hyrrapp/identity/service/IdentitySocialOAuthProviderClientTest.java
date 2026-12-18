package com.hyrrapp.identity.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class IdentitySocialOAuthProviderClientTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void appleAuthorizationUsesRequiredFormPostScopesAndNonce() {
        IdentityOAuthProperties properties = new IdentityOAuthProperties();
        properties.getApple().setEnabled(true);
        properties.getApple().setClientId("com.example.web");
        properties.getApple().setClientSecret("deployment-signed-client-secret-jwt");
        properties.getApple().setRedirectUri("https://auth.example.test/api/auth/oauth/apple/callback");
        String url = new IdentitySocialOAuthProviderClient(properties)
                .authorizationUrl("apple", "state123", "challenge123", "nonce123");
        assertTrue(url.contains("response_mode=form_post"));
        assertTrue(url.contains("scope=email%20name"));
        assertTrue(url.contains("nonce=nonce123"));
        assertTrue(url.contains("code_challenge_method=S256"));
    }

    @Test
    void validatesProviderSignatureAudienceIssuerExpiryAndNonceBeforeReturningIdentity() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        IdentityOAuthProperties properties = new IdentityOAuthProperties();
        properties.getGoogle().setEnabled(true);
        properties.getGoogle().setClientId("client-id");
        properties.getGoogle().setClientSecret("client-secret");
        properties.getGoogle().setRedirectUri("https://app.example.test/oauth/callback");
        IdentitySocialOAuthProviderClient client = new IdentitySocialOAuthProviderClient(properties);
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        ReflectionTestUtils.setField(client, "http", http);

        String token = Jwts.builder().header().keyId("test-key").and()
                .issuer("https://accounts.google.com").subject("provider-subject")
                .audience().add("client-id").and().claim("nonce", "expected-nonce")
                .claim("email", "person@example.test").claim("email_verified", true)
                .issuedAt(Date.from(Instant.now().minusSeconds(10))).expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(pair.getPrivate(), Jwts.SIG.RS256).compact();
        RSAPublicKey publicKey = (RSAPublicKey) pair.getPublic();
        String jwks = JSON.writeValueAsString(Map.of("keys", new Object[]{Map.of(
                "kid", "test-key", "kty", "RSA", "n", b64(publicKey.getModulus()), "e", b64(publicKey.getPublicExponent()))}));

        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andRespond(withSuccess(JSON.writeValueAsString(Map.of("id_token", token)), MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/oauth2/v3/certs"))
                .andRespond(withSuccess(jwks, MediaType.APPLICATION_JSON));

        var profile = client.exchange("google", "authorization-code", "pkce-verifier", "expected-nonce");
        assertEquals("GOOGLE", profile.provider());
        assertEquals("provider-subject", profile.subject());
        assertEquals("person@example.test", profile.email());
        assertTrue(profile.emailVerified());
        server.verify();
    }

    @Test
    void rejectsNonceMismatchAfterSuccessfulSignatureVerification() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        IdentityOAuthProperties properties = new IdentityOAuthProperties();
        properties.getGoogle().setEnabled(true);
        properties.getGoogle().setClientId("client-id");
        properties.getGoogle().setClientSecret("client-secret");
        properties.getGoogle().setRedirectUri("https://app.example.test/oauth/callback");
        IdentitySocialOAuthProviderClient client = new IdentitySocialOAuthProviderClient(properties);
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        ReflectionTestUtils.setField(client, "http", http);
        String token = Jwts.builder().header().keyId("test-key").and().issuer("https://accounts.google.com")
                .subject("provider-subject").audience().add("client-id").and().claim("nonce", "wrong-nonce")
                .issuedAt(new Date()).expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(pair.getPrivate(), Jwts.SIG.RS256).compact();
        RSAPublicKey key = (RSAPublicKey) pair.getPublic();
        String jwks = JSON.writeValueAsString(Map.of("keys", new Object[]{Map.of("kid", "test-key", "kty", "RSA",
                "n", b64(key.getModulus()), "e", b64(key.getPublicExponent()))}));
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess(JSON.writeValueAsString(Map.of("id_token", token)), MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/oauth2/v3/certs"))
                .andRespond(withSuccess(jwks, MediaType.APPLICATION_JSON));
        assertThrows(RuntimeException.class, () -> client.exchange("google", "authorization-code", "pkce", "expected-nonce"));
        server.verify();
    }

    private String b64(BigInteger value) {
        byte[] raw = value.toByteArray();
        if (raw.length > 1 && raw[0] == 0) raw = java.util.Arrays.copyOfRange(raw, 1, raw.length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }
}
