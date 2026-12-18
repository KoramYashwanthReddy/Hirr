package com.hyrrapp.modules.auth.service;

import com.hyrrapp.mfa.JdbcFactors;
import com.hyrrapp.mfa.MfaPolicy;
import com.hyrrapp.modules.auth.security.TotpSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Only for a fresh, disposable local cluster. Never accepts a project datasource URL. */
@EnabledIfEnvironmentVariable(named = "PHASE5_DISPOSABLE_PORT", matches = "[0-9]{4,5}")
class FactorPostgresTest {
    @Test
    @SuppressWarnings("unchecked")
    void enrollmentReplayRotationAndRollback() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:postgresql://127.0.0.1:" +
                System.getenv("PHASE5_DISPOSABLE_PORT") + "/phase5_disposable", "phase5_test",
                System.getenv("PHASE5_DISPOSABLE_PASSWORD"));
        var jdbc = new JdbcTemplate(ds);
        var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        jdbc.execute("CREATE TABLE users(id BIGINT PRIMARY KEY)");
        jdbc.execute("INSERT INTO users VALUES (1),(2)");
        for (String migration : List.of("V1_65__authenticators_and_recovery_codes.sql", "V1_66__webauthn_attestation.sql"))
            jdbc.execute(Files.readString(Path.of("src/main/resources/db/migration", migration)));

        var encoder = mock(PasswordEncoder.class);
        when(encoder.matches("fixture", "hash")).thenReturn(true);
        var factors = new JdbcFactors(jdbc, encoder) {
            protected Owner lock(long id) {
                jdbc.queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE", Long.class, id);
                return new Owner("test@example.invalid", "hash", "USER", true, 1);
            }
            protected void activate(long id) {}
            protected void invalidateSessions(long id, String reason) {}
            protected void audit(String email, String event, String details) {}
        };
        ReflectionTestUtils.setField(factors, "enabled", true);
        ReflectionTestUtils.setField(factors, "policy", new MfaPolicy(jdbc, true, "", "", 3));
        ReflectionTestUtils.setField(factors, "keyId", "test");
        for (String field : List.of("encryptionKey", "recoveryKey")) {
            byte[] key = new byte[32];
            new java.security.SecureRandom().nextBytes(key);
            ReflectionTestUtils.setField(factors, field, Base64.getEncoder().encodeToString(key));
        }
        ObjectProvider<JavaMailSender> mail = mock(ObjectProvider.class);
        when(mail.getObject()).thenReturn(mock(JavaMailSender.class));
        ReflectionTestUtils.setField(factors, "mail", mail);
        var setup = tx.execute(s -> factors.beginTotp(1, "fixture", "App", "fixture"));
        byte[] secret = ReflectionTestUtils.invokeMethod(factors, "decrypt", (Object) jdbc.queryForObject(
                "SELECT totp_secret_ciphertext FROM authenticators WHERE user_id=1", byte[].class));
        long counter = Instant.now().getEpochSecond() / 30;
        String first = TotpSupport.code(secret, counter);
        tx.executeWithoutResult(s -> factors.confirmTotp(1, first));
        assertFalse(tx.execute(s -> factors.verifyTotpAndConsume(1, first)).booleanValue());
        String next = TotpSupport.code(secret, counter + 1);
        race(() -> tx.execute(s -> factors.verifyTotpAndConsume(1, next)));
        assertThrows(ResponseStatusException.class, () -> tx.executeWithoutResult(s ->
                factors.revoke(1, setup.credentialRef(), "fixture")));
        var old = tx.execute(s -> factors.regenerateRecoveryCodes(1, "fixture"));
        var codes = tx.execute(s -> factors.regenerateRecoveryCodes(1, "fixture"));
        assertFalse(tx.execute(s -> factors.consumeRecoveryCode(1, old.getFirst())).booleanValue());
        assertFalse(tx.execute(s -> factors.consumeRecoveryCode(2, codes.getFirst())).booleanValue());
        tx.executeWithoutResult(s -> {
            assertTrue(factors.consumeRecoveryCode(1, codes.getFirst()));
            s.setRollbackOnly();
        });
        race(() -> tx.execute(s -> factors.consumeRecoveryCode(1, codes.getFirst())));
    }

    private static void race(BooleanSupplier attempt) throws Exception {
        try (var pool = Executors.newFixedThreadPool(8)) {
            var start = new CyclicBarrier(8);
            var results = new java.util.ArrayList<Future<Boolean>>();
            for (int i = 0; i < 8; i++) results.add(pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return attempt.getAsBoolean();
            }));
            int success = 0;
            for (var result : results) if (result.get(20, TimeUnit.SECONDS)) success++;
            assertEquals(1, success);
        }
    }
}
