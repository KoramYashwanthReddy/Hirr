package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigInteger;
import java.net.URI;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Provider allow-list adapter. Login identity comes only from a validated OIDC ID token. */
@Slf4j
@Component
public class IdentitySocialOAuthProviderClient {
    private static final Duration JWKS_CACHE_TTL = Duration.ofMinutes(30);
    private final IdentityOAuthProperties properties;
    private final RestTemplate http;
    private final Map<String, CachedJwks> jwksCache = new ConcurrentHashMap<>();

    public IdentitySocialOAuthProviderClient(IdentityOAuthProperties properties) {
        this.properties = properties;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(10000);
        this.http = new RestTemplate(factory);
    }

    public boolean enabled(String provider) { return config(provider).isEnabled(); }

    public String authorizationUrl(String provider, String state, String challenge, String nonce) {
        String name = normalize(provider);
        IdentityOAuthProperties.Provider config = config(name);
        validate(config, name);
        String endpoint = switch (name) {
            case "GOOGLE" -> "https://accounts.google.com/o/oauth2/v2/auth";
            case "MICROSOFT" -> "https://login.microsoftonline.com/" + tenant(config) + "/oauth2/v2.0/authorize";
            case "APPLE" -> "https://appleid.apple.com/auth/authorize";
            default -> throw new BadRequestException("OAuth provider is invalid");
        };
        String scope = "APPLE".equals(name) ? "email name" : "openid profile email";
        return UriComponentsBuilder.fromUriString(endpoint).queryParam("response_type", "code")
                .queryParam("response_mode", "APPLE".equals(name) ? "form_post" : "query")
                .queryParam("client_id", config.getClientId())
                .queryParam("redirect_uri", redirectUri(config)).queryParam("scope", scope)
                .queryParam("state", state).queryParam("nonce", nonce)
                .queryParam("code_challenge", challenge).queryParam("code_challenge_method", "S256")
                .build().encode().toUriString();
    }

    @SuppressWarnings("rawtypes")
    public ProviderProfile exchange(String provider, String code, String verifier, String expectedNonce) {
        String name = normalize(provider);
        IdentityOAuthProperties.Provider config = config(name);
        validate(config, name);
        if (code == null || code.isBlank() || code.length() > 2048 || verifier == null || verifier.isBlank()
                || expectedNonce == null || expectedNonce.isBlank()) throw new BadRequestException("OAuth authorization data is invalid");
        String endpoint = switch (name) {
            case "GOOGLE" -> "https://oauth2.googleapis.com/token";
            case "MICROSOFT" -> "https://login.microsoftonline.com/" + tenant(config) + "/oauth2/v2.0/token";
            case "APPLE" -> "https://appleid.apple.com/auth/token";
            default -> throw new BadRequestException("OAuth provider is invalid");
        };
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", config.getClientId());
        form.add("client_secret", config.getClientSecret());
        form.add("code", code);
        form.add("grant_type", "authorization_code");
        form.add("redirect_uri", redirectUri(config));
        form.add("code_verifier", verifier);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        try {
            ResponseEntity<Map> response = http.postForEntity(endpoint, new HttpEntity<>(form, headers), Map.class);
            String jwt = value(response.getBody(), "id_token");
            if (jwt == null) throw new BadRequestException("Provider did not return an OIDC ID token");
            Claims claims = validateIdToken(name, config, jwt, expectedNonce);
            String subject = claims.getSubject();
            String email = claims.get("email", String.class);
            boolean verified = verified(claims.get("email_verified"));
            String first = claims.get("given_name", String.class);
            String last = claims.get("family_name", String.class);
            String issuer = claims.getIssuer();
            return new ProviderProfile(name, issuer, subject, email, verified,
                    first == null ? "" : first, last == null ? "" : last);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("{} OIDC request rejected; failureType={}", name, ex.getClass().getSimpleName());
            throw new BadRequestException("Social sign-in could not be completed. Please try again.");
        }
    }

    @SuppressWarnings("rawtypes")
    private Claims validateIdToken(String provider, IdentityOAuthProperties.Provider config, String jwt, String nonce) {
        if (jwt.length() > 16384) throw new BadRequestException("Provider ID token is invalid");
        Map header = decodePart(jwt, 0);
        Object algorithm = header.get("alg");
        Object keyId = header.get("kid");
        if (!"RS256".equals(algorithm) || !(keyId instanceof String kid)) throw new BadRequestException("Provider ID token algorithm is not allowed");
        String keysUri = switch (provider) {
            case "GOOGLE" -> "https://www.googleapis.com/oauth2/v3/certs";
            case "MICROSOFT" -> "https://login.microsoftonline.com/" + tenant(config) + "/discovery/v2.0/keys";
            case "APPLE" -> "https://appleid.apple.com/auth/keys";
            default -> throw new BadRequestException("OAuth provider is invalid");
        };
        List<?> keys = signingKeys(keysUri, kid);
        PublicKey signingKey = keys.stream().filter(Map.class::isInstance).map(Map.class::cast)
                .filter(key -> kid.equals(key.get("kid")) && "RSA".equals(key.get("kty")))
                .findFirst().map(this::rsaKey).orElseThrow(() -> new BadRequestException("Provider signing key is unknown"));
        Jws<Claims> verified = Jwts.parser().verifyWith(signingKey).requireAudience(config.getClientId())
                .build().parseSignedClaims(jwt);
        Claims claims = verified.getPayload();
        if (!issuerAllowed(provider, config, claims.getIssuer())) throw new BadRequestException("Provider issuer is invalid");
        String authorizedParty = claims.get("azp", String.class);
        if ((authorizedParty != null && !authorizedParty.equals(config.getClientId()))
                || (claims.getAudience() != null && claims.getAudience().size() > 1 && authorizedParty == null))
            throw new BadRequestException("Provider authorized-party claim is invalid");
        if ("MICROSOFT".equals(provider)) {
            String tenantId = claims.get("tid", String.class);
            if (tenantId == null || !claims.getIssuer().equalsIgnoreCase(
                    "https://login.microsoftonline.com/" + tenantId + "/v2.0"))
                throw new BadRequestException("Provider tenant claim is invalid");
        }
        Instant now = Instant.now();
        if (claims.getExpiration() == null || !claims.getExpiration().toInstant().isAfter(now)
                || claims.getIssuedAt() == null || claims.getIssuedAt().toInstant().isAfter(now.plusSeconds(60))
                || !nonce.equals(claims.get("nonce", String.class)) || claims.getSubject() == null || claims.getSubject().isBlank())
            throw new BadRequestException("Provider ID token claims are invalid");
        return claims;
    }

    @SuppressWarnings("rawtypes")
    private List<?> signingKeys(String uri, String kid) {
        CachedJwks cached = jwksCache.get(uri);
        if (usable(cached, kid)) return cached.keys();
        synchronized (jwksCache) {
            cached = jwksCache.get(uri);
            if (usable(cached, kid)) return cached.keys();
            Map jwks = http.getForObject(URI.create(uri), Map.class);
            Object raw = jwks == null ? null : jwks.get("keys");
            if (!(raw instanceof List<?> keys) || keys.isEmpty()) throw new BadRequestException("Provider signing keys are unavailable");
            Instant fetchedAt = Instant.now();
            jwksCache.put(uri, new CachedJwks(List.copyOf(keys), fetchedAt, fetchedAt.plus(JWKS_CACHE_TTL)));
            return keys;
        }
    }

    private boolean usable(CachedJwks cached, String kid) {
        if (cached == null || !cached.expiresAt().isAfter(Instant.now())) return false;
        return containsKid(cached.keys(), kid) || cached.fetchedAt().plusSeconds(60).isAfter(Instant.now());
    }

    private boolean containsKid(List<?> keys, String kid) {
        return keys.stream().filter(Map.class::isInstance).map(Map.class::cast)
                .anyMatch(key -> kid.equals(key.get("kid")) && "RSA".equals(key.get("kty")));
    }
    private record CachedJwks(List<?> keys, Instant fetchedAt, Instant expiresAt) {}

    @SuppressWarnings("rawtypes")
    private Map decodePart(String jwt, int part) {
        try { return new com.fasterxml.jackson.databind.ObjectMapper().readValue(Base64.getUrlDecoder().decode(jwt.split("\\.")[part]), Map.class); }
        catch (Exception ex) { throw new BadRequestException("Provider ID token is malformed"); }
    }

    @SuppressWarnings("rawtypes")
    private PublicKey rsaKey(Map key) {
        try {
            BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode((String) key.get("n")));
            BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode((String) key.get("e")));
            return KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(modulus, exponent));
        } catch (Exception ex) { throw new BadRequestException("Provider signing key is invalid"); }
    }

    private boolean issuerAllowed(String provider, IdentityOAuthProperties.Provider config, String issuer) {
        return switch (provider) {
            case "GOOGLE" -> "https://accounts.google.com".equals(issuer) || "accounts.google.com".equals(issuer);
            case "APPLE" -> "https://appleid.apple.com".equals(issuer);
            case "MICROSOFT" -> issuer != null && issuer.matches("https://login\\.microsoftonline\\.com/[0-9a-fA-F-]{36}/v2\\.0")
                    && ("common".equalsIgnoreCase(tenant(config)) || issuer.equalsIgnoreCase("https://login.microsoftonline.com/" + tenant(config) + "/v2.0"));
            default -> false;
        };
    }

    private boolean verified(Object value) {
        return Boolean.TRUE.equals(value) || (value instanceof String text && "true".equalsIgnoreCase(text));
    }
    private String value(Map<?, ?> map, String key) { Object value = map == null ? null : map.get(key); return value instanceof String s ? s : null; }
    private String tenant(IdentityOAuthProperties.Provider config) { return config.getTenant() == null || config.getTenant().isBlank() ? "common" : config.getTenant().trim(); }
    private IdentityOAuthProperties.Provider config(String name) {
        return switch (normalize(name)) {
            case "GOOGLE" -> properties.getGoogle();
            case "MICROSOFT" -> properties.getMicrosoft();
            case "APPLE" -> properties.getApple();
            default -> throw new BadRequestException("OAuth provider is invalid");
        };
    }
    private String normalize(String provider) {
        if (provider == null || provider.isBlank() || provider.length() > 32) throw new BadRequestException("OAuth provider is invalid");
        String value = provider.trim().toUpperCase(Locale.ROOT);
        if (!List.of("GOOGLE", "MICROSOFT", "APPLE").contains(value)) throw new BadRequestException("OAuth provider is invalid");
        return value;
    }
    private void validate(IdentityOAuthProperties.Provider config, String provider) {
        if (!config.isEnabled() || config.getClientId() == null || config.getClientId().isBlank()
                || config.getClientSecret() == null || config.getClientSecret().isBlank())
            throw new BadRequestException(provider + " OAuth is not enabled or configured");
        try {
            URI uri = URI.create(redirectUri(config));
            boolean local = "localhost".equalsIgnoreCase(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
            if (uri.getHost() == null || !"https".equalsIgnoreCase(uri.getScheme())
                    && !( !"APPLE".equals(provider) && local && "http".equalsIgnoreCase(uri.getScheme()))) throw new IllegalArgumentException();
        } catch (IllegalArgumentException ex) { throw new BadRequestException(provider + " OAuth redirect URI is invalid"); }
    }
    private String redirectUri(IdentityOAuthProperties.Provider config) { return config.getRedirectUri() == null || config.getRedirectUri().isBlank() ? "http://localhost:8080/auth/oauth-callback" : config.getRedirectUri().trim(); }

    public record ProviderProfile(String provider, String issuer, String subject, String email,
                                  boolean emailVerified, String firstName, String lastName) {}
}
