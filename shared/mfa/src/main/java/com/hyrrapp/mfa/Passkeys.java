package com.hyrrapp.mfa;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.webauthn.api.*;
import org.springframework.security.web.webauthn.management.*;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class Passkeys {
    private final JsonMapper mapper = JsonMapper.builder().addModule(new WebauthnJacksonModule()).build();
    private final JdbcTemplate jdbc;
    private final org.springframework.beans.factory.ObjectProvider<StringRedisTemplate> redis;
    private final String rp;
    private final String origin;
    private final boolean enabled;

    public Passkeys(JdbcTemplate jdbc, org.springframework.beans.factory.ObjectProvider<StringRedisTemplate> redis,
                    @Value("${hyrrapp.auth.webauthn.rp-id:}") String rp,
                    @Value("${hyrrapp.auth.webauthn.origin:}") String origin,
                    @Value("${hyrrapp.auth.authenticator-storage-enabled:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.redis = redis;
        this.rp = rp;
        this.origin = origin;
        this.enabled = enabled;
    }

    public record Ceremony(String id, JsonNode publicKey) {}
    public record Account(long id, long version) {}

    private String key(Account user, String binding, String id) {
        if (id == null || !id.matches("[a-zA-Z0-9_-]{32,128}")) throw invalid();
        return "hirr:auth:webauthn:" + user.id + ":" + user.version + ":" + digest(binding) + ":" + id;
    }

    public static String digest(String value) {
        try {
            return new Bytes(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)))
                    .toBase64UrlString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void checkOrigin(String supplied) {
        if (!enabled || rp.isBlank() || origin.isBlank() || redis.getIfAvailable() == null)
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        URI uri = URI.create(origin);
        if (!origin.equals(supplied) || !"https".equals(uri.getScheme()) || uri.getHost() == null
                || !origin.equals("https://" + uri.getRawAuthority()) || uri.getUserInfo() != null
                || !(uri.getHost().equals(rp) || uri.getHost().endsWith("." + rp))) throw invalid();
    }

    public Ceremony begin(Account user, String binding, String supplied) {
        checkOrigin(supplied);
        Bytes challenge = Bytes.random();
        String id = Bytes.random().toBase64UrlString();
        Context context = new Context(user, challenge);
        Object options = binding.startsWith("register:") ? context.creation() : context.request();
        if (!Boolean.TRUE.equals(redis.getObject().opsForValue().setIfAbsent(key(user, binding, id),
                challenge.toBase64UrlString(), Duration.ofMinutes(3)))) throw invalid();
        return new Ceremony(id, mapper.readTree(mapper.writeValueAsString(options)));
    }

    // Called with the account row locked in the enclosing transaction. Redis consumption
    // intentionally survives SQL rollback, including failed signature verification.
    public void finish(Account user, String binding, String supplied, String id, JsonNode credential) {
        checkOrigin(supplied);
        String challenge = redis.getObject().opsForValue().getAndDelete(key(user, binding, id));
        if (challenge == null || credential == null || credential.toString().length() > 65536) throw invalid();
        Context context = new Context(user, Bytes.fromBase64(challenge));
        CredentialRecord record;
        boolean register = binding.startsWith("register:");
        try {
            if (register) {
                PublicKeyCredential<AuthenticatorAttestationResponse> pk = mapper.convertValue(credential,
                        new TypeReference<PublicKeyCredential<AuthenticatorAttestationResponse>>() {});
                validateClient(pk.getResponse().getClientDataJSON());
                record = context.ops.registerCredential(new ImmutableRelyingPartyRegistrationRequest(
                        context.creation(), new RelyingPartyPublicKey(pk, "Passkey or security key")));
                byte[] attestedId = new com.webauthn4j.converter.util.ObjectConverter().getCborConverter()
                        .readValue(record.getAttestationObject().getBytes(), com.webauthn4j.data.attestation.AttestationObject.class)
                        .getAuthenticatorData().getAttestedCredentialData().getCredentialId();
                if (!record.isUvInitialized() || !Arrays.equals(attestedId, pk.getRawId().getBytes())) throw invalid();
            } else {
                PublicKeyCredential<AuthenticatorAssertionResponse> pk = mapper.convertValue(credential,
                        new TypeReference<PublicKeyCredential<AuthenticatorAssertionResponse>>() {});
                validateClient(pk.getResponse().getClientDataJSON());
                Bytes handle = pk.getResponse().getUserHandle();
                if (handle != null && !handle.equals(context.handle)) throw invalid();
                context.ops.authenticate(new RelyingPartyAuthenticationRequest(context.request(), pk));
                record = context.records.findByCredentialId(pk.getRawId());
            }
        } catch (RuntimeException rejected) {
            throw invalid();
        }
        if (register) {
            jdbc.update("""
                    INSERT INTO authenticators (credential_ref,user_id,factor_type,display_name,status,rp_id,
                    webauthn_credential_id,public_key_cose,webauthn_attestation,signature_counter,backup_eligible,backup_state)
                    VALUES (?,?,'WEBAUTHN',?,'ACTIVE',?,?,?,?,?,?,?)
                    """, UUID.randomUUID(), user.id, record.getLabel(), rp, record.getCredentialId().getBytes(),
                    record.getPublicKey().getBytes(), record.getAttestationObject().getBytes(),
                    record.getSignatureCount(), record.isBackupEligible(), record.isBackupState());
        } else if (jdbc.update("""
                UPDATE authenticators SET signature_counter=?,last_used_at=CURRENT_TIMESTAMP
                WHERE user_id=? AND rp_id=? AND webauthn_credential_id=? AND status='ACTIVE'
                AND (signature_counter < ? OR (signature_counter=0 AND ?=0))
                """, record.getSignatureCount(), user.id, rp, record.getCredentialId().getBytes(),
                record.getSignatureCount(), record.getSignatureCount()) != 1) throw invalid();
    }

    private void validateClient(Bytes data) {
        JsonNode client = mapper.readTree(data.getBytes());
        if (!origin.equals(client.path("origin").asString("")) || client.path("crossOrigin").asBoolean(false))
            throw invalid();
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passkey verification failed. Start again.");
    }

    // Rebuild server options from the saved nonce and current account-scoped records.
    private final class Context {
        final MapUserCredentialRepository records = new MapUserCredentialRepository();
        final Webauthn4JRelyingPartyOperations ops;
        final UsernamePasswordAuthenticationToken auth;
        final Bytes handle;

        Context(Account user, Bytes challenge) {
            String name = "account-" + user.id;
            handle = Bytes.fromBase64(digest(rp + ":" + name));
            auth = UsernamePasswordAuthenticationToken.authenticated(name, null, List.of());
            var entities = new MapPublicKeyCredentialUserEntityRepository();
            entities.save(ImmutablePublicKeyCredentialUserEntity.builder().id(handle).name(name).displayName(name).build());
            jdbc.query("""
                    SELECT webauthn_credential_id,public_key_cose,webauthn_attestation,signature_counter,
                           backup_eligible,backup_state,display_name
                    FROM authenticators WHERE user_id=? AND rp_id=? AND factor_type='WEBAUTHN' AND status='ACTIVE'
                    """, rs -> {
                records.save(ImmutableCredentialRecord.builder().userEntityUserId(handle)
                        .credentialId(new Bytes(rs.getBytes(1))).publicKey(new ImmutablePublicKeyCose(rs.getBytes(2)))
                        .attestationObject(new Bytes(rs.getBytes(3))).signatureCount(rs.getLong(4))
                        .backupEligible(rs.getBoolean(5)).backupState(rs.getBoolean(6)).label(rs.getString(7))
                        .credentialType(PublicKeyCredentialType.PUBLIC_KEY).uvInitialized(true).transports(Set.of()).build());
            }, user.id, rp);
            ops = new Webauthn4JRelyingPartyOperations(entities, records,
                    PublicKeyCredentialRpEntity.builder().id(rp).name("HirrApp").build(), Set.of(origin));
            ops.setCustomizeCreationOptions(b -> b.challenge(challenge).timeout(Duration.ofMinutes(2))
                    .authenticatorSelection(AuthenticatorSelectionCriteria.builder()
                            .residentKey(ResidentKeyRequirement.PREFERRED)
                            .userVerification(UserVerificationRequirement.REQUIRED).build()));
            ops.setCustomizeRequestOptions(b -> b.challenge(challenge).timeout(Duration.ofMinutes(2))
                    .userVerification(UserVerificationRequirement.REQUIRED));
        }

        PublicKeyCredentialCreationOptions creation() {
            return ops.createPublicKeyCredentialCreationOptions(new ImmutablePublicKeyCredentialCreationOptionsRequest(auth));
        }

        PublicKeyCredentialRequestOptions request() {
            if (records.findByUserId(handle).isEmpty()) throw invalid();
            return ops.createCredentialRequestOptions(new ImmutablePublicKeyCredentialRequestOptionsRequest(auth));
        }
    }
}
