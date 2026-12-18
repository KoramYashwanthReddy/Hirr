package com.hyrrapp.mfa;

import java.nio.ByteBuffer;
import java.security.*;
import java.sql.ResultSet;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.*;
import org.springframework.jdbc.core.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasskeysTest {
    private static final String ORIGIN = "https://login.example.org";
    private final Passkeys.Account user = new Passkeys.Account(25, 4);
    private final Map<String,String> cache = new ConcurrentHashMap<>();
    private final JsonMapper json = new JsonMapper();
    private final byte[] id = new byte[32];
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Passkeys service;
    private final KeyPair pair;

    @SuppressWarnings("unchecked")
    PasskeysTest() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));
        pair = generator.generateKeyPair();
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String,String> values = mock(ValueOperations.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(provider.getObject()).thenReturn(redis);
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))).thenAnswer(call ->
                cache.putIfAbsent(call.getArgument(0), call.getArgument(1)) == null);
        when(values.getAndDelete(anyString())).thenAnswer(call -> cache.remove((String) call.getArgument(0)));
        service = new Passkeys(jdbc, provider, "example.org", ORIGIN, true);
    }

    private static byte[] hash(byte[] input) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(input);
    }

    private String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private byte[] hex(String value) { return HexFormat.of().parseHex(value); }

    private JsonNode credential(Passkeys.Ceremony ceremony, boolean create, int flags, String origin) throws Exception {
        byte[] client = json.writeValueAsBytes(Map.of("type", create ? "webauthn.create" : "webauthn.get",
                "challenge", ceremony.publicKey().get("challenge").asString(), "origin", origin));
        var auth = ByteBuffer.allocate(512).put(hash("example.org".getBytes())).put((byte) flags).putInt(create ? 0 : 1);
        Map<String,Object> response = new HashMap<>();
        response.put("clientDataJSON", encode(client));
        if (create) {
            byte[] pub = pair.getPublic().getEncoded();
            auth.put(new byte[16]).putShort((short) id.length).put(id)
                    .put(hex("a5010203262001215820")).put(pub, pub.length - 64, 32)
                    .put(hex("225820")).put(pub, pub.length - 32, 32);
            // CBOR {fmt: none, attStmt: {}, authData: bytes}
            var cbor = ByteBuffer.allocate(512).put(hex("a363666d74646e6f6e656761747453746d74a068617574684461746158"))
                    .put((byte) auth.position()).put(auth.flip());
            response.put("attestationObject", encode(Arrays.copyOf(cbor.array(), cbor.position())));
            response.put("transports", List.of("usb"));
        } else {
            byte[] data = Arrays.copyOf(auth.array(), auth.position());
            Signature signature = Signature.getInstance("SHA256withECDSA");
            signature.initSign(pair.getPrivate());
            signature.update(data);
            signature.update(hash(client));
            response.put("signature", encode(signature.sign()));
            response.put("authenticatorData", encode(data));
        }
        return json.valueToTree(Map.of("id", encode(id), "rawId", encode(id), "type", "public-key",
                "response", response, "clientExtensionResults", Map.of()));
    }

    @Test void verifiedRegistrationAndConcurrentAssertion() throws Exception {
        var registration = service.begin(user, "register:session", ORIGIN);
        ResultSet row = mock(ResultSet.class);
        when(jdbc.update(startsWith("INSERT"), any(Object[].class))).thenAnswer(call -> {
            Object[] args = call.getArguments();
            when(row.getBytes(1)).thenReturn((byte[]) args[5]);
            when(row.getBytes(2)).thenReturn((byte[]) args[6]);
            when(row.getBytes(3)).thenReturn((byte[]) args[7]);
            when(row.getString(7)).thenReturn("Key");
            return 1;
        });
        service.finish(user, "register:session", ORIGIN, registration.id(), credential(registration, true, 69, ORIGIN));
        doAnswer(call -> {
            call.<RowCallbackHandler>getArgument(1).processRow(row);
            return null;
        }).when(jdbc).query(anyString(), any(RowCallbackHandler.class), any(Object[].class));
        when(jdbc.update(startsWith("UPDATE"), any(Object[].class))).thenReturn(1);
        var rejected = service.begin(user, "login:session", ORIGIN);
        var other = service.begin(user, "login:other", ORIGIN);
        assertThrows(ResponseStatusException.class, () -> service.finish(user, "login:session", ORIGIN,
                rejected.id(), credential(other, false, 5, ORIGIN)));
        var login = service.begin(user, "login:session", ORIGIN);
        var assertion = credential(login, false, 5, ORIGIN);
        var accepted = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(4)) {
            for (int n=0; n<8; n++) pool.submit(() -> {
                try {
                    service.finish(user, "login:session", ORIGIN, login.id(), assertion);
                    accepted.incrementAndGet();
                } catch (ResponseStatusException replay) { /* single-use */ }
            });
        }
        assertEquals(1, accepted.get());
    }

    @Test void rejectsWrongOriginMissingUvAndReplay() throws Exception {
        assertThrows(ResponseStatusException.class, () -> service.begin(user, "register:session", "https://evil.example.org"));
        for (int flags : List.of(65, 69)) {
            var options = service.begin(user, "register:session", ORIGIN);
            var bad = credential(options, true, flags, flags == 65 ? ORIGIN : "https://evil.example.org");
            assertThrows(ResponseStatusException.class, () -> service.finish(user, "register:session", ORIGIN, options.id(), bad));
            assertThrows(ResponseStatusException.class, () -> service.finish(user, "register:session", ORIGIN, options.id(),
                    credential(options, true, 69, ORIGIN)));
        }
    }

    @Test void mandatoryPolicyCannotDowngrade() {
        var policy = new MfaPolicy(jdbc, false, "role:ADMIN", "user:25", 3);
        assertThrows(ResponseStatusException.class, () -> policy.challenge(25, "USER", true, 0));
        assertThrows(ResponseStatusException.class, () -> policy.guardFallback(25, "USER", false));
        assertThrows(ResponseStatusException.class, () -> policy.guardFallback(26, "ADMIN", true));
        assertThrows(ResponseStatusException.class, () -> policy.guardDisable(26, "ADMIN"));
        assertTrue(policy.challenge(26, "USER", true, 3));
        assertFalse(policy.challenge(26, "USER", true, 0));
    }

    @Test void enrolledEnterpriseUsersCannotDowngradeOrTrustDevices() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(25L), eq("WEBAUTHN"))).thenReturn(true);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(25L))).thenReturn(1);
        var policy = new MfaPolicy(jdbc, true, "role:ADMIN", "user:25", 3);
        assertTrue(policy.challenge(25, "USER", true, 0));
        assertFalse(policy.allowTrust(25, "USER"));
        assertThrows(ResponseStatusException.class, () -> policy.guardFallback(25, "USER", true));
        assertThrows(ResponseStatusException.class, () -> policy.guardFallback(25, "USER", false));
        assertThrows(ResponseStatusException.class, () -> policy.guardRemoval(25, "USER", "WEBAUTHN"));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(26L), eq("TOTP"))).thenReturn(true);
        assertTrue(policy.challenge(26, "ADMIN", true, 0));
        assertDoesNotThrow(() -> policy.guardFallback(26, "ADMIN", false));
        assertThrows(ResponseStatusException.class, () -> policy.guardFallback(26, "ADMIN", true));
        assertFalse(policy.allowTrust(26, "ADMIN"));
    }
}
