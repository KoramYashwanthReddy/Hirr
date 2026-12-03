package com.hyrrapp.identity.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.identity.dto.OtpResponse;
import com.hyrrapp.identity.entity.IdentityOtpChallenge;
import com.hyrrapp.identity.entity.IdentityUser;
import com.hyrrapp.identity.repository.IdentityOtpChallengeRepository;
import com.hyrrapp.identity.repository.IdentityUserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdentityOtpService {

    private static final String EMAIL_VERIFICATION = "EMAIL_VERIFICATION";
    private static final String LOGIN_2FA = "LOGIN_2FA";
    private static final String ENROLLMENT_2FA = "ENROLLMENT_2FA";
    private static final String DISABLE_2FA = "DISABLE_2FA";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int MAX_RESENDS = 3;
    private static final long CODE_TTL_SECONDS = 300;
    private static final long RESEND_COOLDOWN_SECONDS = 60;
    private static final long CHALLENGE_TTL_SECONDS = 300;

    private final IdentityOtpChallengeRepository challengeRepository;
    private final IdentityUserRepository userRepository;
    private final JavaMailSender mailSender;
    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${hyrrapp.jwt.secret:${JWT_SECRET:}}")
    private String otpPepper;

    @Value("${hyrrapp.auth.mail-from:${spring.mail.username:noreply@hyrrapp.com}}")
    private String mailFrom;

    private byte[] hmacKey;
    private byte[] emailVerificationKey;

    @PostConstruct
    void initializeKey() {
        byte[] source = otpPepper == null ? new byte[0] : otpPepper.getBytes(StandardCharsets.UTF_8);
        if (source.length < 32) {
            throw new IllegalStateException("A minimum 256-bit JWT secret is required to derive the OTP hashing key");
        }
        hmacKey = hmac(source, "hyrrapp-identity-otp-hmac-key-v1");
        emailVerificationKey = hmac(source, "hyrrapp-email-verification-proof-v1");
    }

    @Transactional
    public OtpResponse sendEmailVerificationCode(String email) {
        String normalizedEmail = normalize(email);
        lockResendCooldownKey(normalizedEmail, EMAIL_VERIFICATION);
        enforceResendCooldown(normalizedEmail, EMAIL_VERIFICATION);
        createChallenge(normalizedEmail, EMAIL_VERIFICATION, null, null);
        return OtpResponse.builder().verified(false).message("If the address can receive a verification code, one has been sent.").build();
    }

    @Transactional
    public OtpResponse verifyEmailCode(String email, String submittedCode) {
        String normalizedEmail = normalize(email);
        IdentityOtpChallenge challenge = challengeRepository
                .findTopByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(normalizedEmail, EMAIL_VERIFICATION)
                .orElse(null);
        boolean verified = verify(challenge, normalizedEmail, EMAIL_VERIFICATION, submittedCode);
        return OtpResponse.builder().verified(verified)
                .verificationToken(verified ? issueEmailVerificationToken(normalizedEmail) : null)
                .message(verified ? "Email verification successful." : "Invalid or expired verification code.")
                .build();
    }

    public boolean isEmailVerificationTokenValid(String email, String token) {
        if (email == null || token == null || token.length() > 2048) return false;
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return false;
        try {
            byte[] signature = Base64.getUrlDecoder().decode(parts[1]);
            if (!MessageDigest.isEqual(hmac(emailVerificationKey, parts[0]), signature)) return false;
            String[] claims = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8)
                    .split("\\n", -1);
            return claims.length == 3 && normalize(email).equals(claims[0])
                    && Long.parseLong(claims[1]) > Instant.now().getEpochSecond()
                    && claims[2].matches("[0-9a-f]{32}");
        } catch (RuntimeException invalidToken) {
            return false;
        }
    }

    private String issueEmailVerificationToken(String email) {
        byte[] nonce = new byte[16];
        secureRandom.nextBytes(nonce);
        String payload = email + "\n" + Instant.now().plusSeconds(600).getEpochSecond()
                + "\n" + HexFormat.of().formatHex(nonce);
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encodedPayload + "." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(hmac(emailVerificationKey, encodedPayload));
    }

    @Transactional
    public LoginChallenge issueLoginChallenge(IdentityUser user) {
        IdentityUser lockedUser = userRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> new BadRequestException("Unable to start two-factor verification."));
        if (!lockedUser.isEnabled() || !lockedUser.isTwoFactorEnabled()) {
            throw new BadRequestException("Unable to start two-factor verification.");
        }
        String email = normalize(lockedUser.getEmail());
        lockResendCooldownKey(email, LOGIN_2FA);
        enforceResendCooldown(email, LOGIN_2FA);
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        createChallenge(email, LOGIN_2FA, rawToken, lockedUser);
        return new LoginChallenge(rawToken, maskEmail(email));
    }

    @Transactional
    public void sendTwoFactorEnrollmentCode(IdentityUser user) {
        if (user == null || !user.isEnabled() || user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor enrollment is unavailable for this account.");
        }
        String email = normalize(user.getEmail());
        lockResendCooldownKey(email, ENROLLMENT_2FA);
        enforceResendCooldown(email, ENROLLMENT_2FA);
        createChallenge(email, ENROLLMENT_2FA, null, user);
    }

    @Transactional
    public void sendTwoFactorDisableCode(IdentityUser user) {
        if (user == null || !user.isEnabled() || !user.isTwoFactorEnabled()) {
            throw new BadRequestException("Two-factor disable verification is unavailable for this account.");
        }
        String email = normalize(user.getEmail());
        lockResendCooldownKey(email, DISABLE_2FA);
        enforceResendCooldown(email, DISABLE_2FA);
        createChallenge(email, DISABLE_2FA, null, user);
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void verifyTwoFactorEnrollmentCode(IdentityUser user, String submittedCode) {
        if (user == null || !user.isEnabled() || user.isTwoFactorEnabled()) {
            throw new BadRequestException("Invalid or expired enrollment code.");
        }
        String email = normalize(user.getEmail());
        IdentityOtpChallenge challenge = challengeRepository
                .findTopByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(email, ENROLLMENT_2FA)
                .orElse(null);
        if (challenge == null || challenge.getUser() == null
                || !user.getId().equals(challenge.getUser().getId())
                || !verify(challenge, email, ENROLLMENT_2FA, submittedCode)) {
            throw new BadRequestException("Invalid or expired enrollment code.");
        }
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public void verifyTwoFactorDisableCode(IdentityUser user, String submittedCode) {
        if (user == null || !user.isEnabled() || !user.isTwoFactorEnabled()) {
            throw new BadRequestException("Invalid or expired disable code.");
        }
        String email = normalize(user.getEmail());
        IdentityOtpChallenge challenge = challengeRepository
                .findTopByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(email, DISABLE_2FA)
                .orElse(null);
        if (challenge == null || challenge.getUser() == null
                || !user.getId().equals(challenge.getUser().getId())
                || !verify(challenge, email, DISABLE_2FA, submittedCode)) {
            throw new BadRequestException("Invalid or expired disable code.");
        }
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public IdentityUser verifyLoginChallenge(String rawToken, String submittedCode) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128) {
            throw new BadRequestException("Invalid or expired verification challenge.");
        }
        IdentityOtpChallenge challenge = challengeRepository
                .findByChallengeTokenHashForUpdate(hashToken(rawToken.trim()))
                .orElse(null);
        if (!verify(challenge, null, LOGIN_2FA, submittedCode) || challenge.getUser() == null) {
            throw new BadRequestException("Invalid or expired verification challenge.");
        }
        IdentityUser user = challenge.getUser();
        if (!user.isEnabled() || !user.isTwoFactorEnabled()) {
            throw new BadRequestException("Invalid or expired verification challenge.");
        }
        return user;
    }

    @Transactional
    public void resendLoginChallenge(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 128) {
            throw new BadRequestException("Invalid or expired verification challenge.");
        }
        IdentityOtpChallenge challenge = challengeRepository
                .findByChallengeTokenHashForUpdate(hashToken(rawToken.trim()))
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification challenge."));
        Instant now = Instant.now();
        if (!isActive(challenge, now) || !LOGIN_2FA.equals(challenge.getPurpose()) || challenge.getUser() == null) {
            throw new BadRequestException("Invalid or expired verification challenge.");
        }
        if (challenge.getResendCount() >= MAX_RESENDS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Resend limit reached. Please sign in again.");
        }
        if (Duration.between(challenge.getLastSentAt(), now).getSeconds() < RESEND_COOLDOWN_SECONDS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait before requesting another code.");
        }
        String code = generateCode();
        challenge.setCodeHash(hashCode(challenge.getEmail(), LOGIN_2FA, code));
        challenge.setLastSentAt(now);
        challenge.setResendCount(challenge.getResendCount() + 1);
        challengeRepository.save(challenge);
        deliverCode(challenge.getEmail(), code);
    }

    @Scheduled(cron = "${hyrrapp.auth.otp-cleanup-cron:0 17 3 * * ?}")
    @Transactional
    public void cleanupOldChallenges() {
        challengeRepository.deleteExpiredOrConsumedBefore(Instant.now().minus(2, ChronoUnit.DAYS));
    }

    private void enforceResendCooldown(String email, String purpose) {
        challengeRepository.findTopByEmailAndPurposeOrderByCreatedAtDesc(email, purpose).ifPresent(previous -> {
            if (Duration.between(previous.getLastSentAt(), Instant.now()).getSeconds() < RESEND_COOLDOWN_SECONDS) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Please wait before requesting another code.");
            }
        });
    }

    /**
     * Serializes cooldown checks and challenge creation across service instances.
     * PostgreSQL transaction-scoped advisory locks require no schema state and are
     * automatically released when the enclosing @Transactional method completes.
     */
    private void lockResendCooldownKey(String email, String purpose) {
        if (datasourceUrl == null || !datasourceUrl.startsWith("jdbc:postgresql:")) {
            return;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(("hirr-otp-resend-v1\n" + purpose + "\n" + email)
                            .getBytes(StandardCharsets.UTF_8));
            long lockKey = ByteBuffer.wrap(digest).getLong();
            jdbcTemplate.query("SELECT pg_advisory_xact_lock(?)", statement -> statement.setLong(1, lockKey), resultSet -> {
                if (!resultSet.next()) {
                    throw new IllegalStateException("OTP resend lock could not be acquired");
                }
                return null;
            });
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is required by the JVM", ex);
        }
    }

    private IdentityOtpChallenge createChallenge(String email, String purpose, String rawToken, IdentityUser user) {
        Instant now = Instant.now();
        String code = generateCode();
        IdentityOtpChallenge challenge = new IdentityOtpChallenge();
        challenge.setUser(user);
        challenge.setEmail(email);
        challenge.setPurpose(purpose);
        challenge.setChallengeTokenHash(rawToken == null ? null : hashToken(rawToken));
        challenge.setCodeHash(hashCode(email, purpose, code));
        challenge.setCreatedAt(now);
        challenge.setLastSentAt(now);
        challenge.setExpiresAt(now.plusSeconds(purpose.equals(LOGIN_2FA) ? CHALLENGE_TTL_SECONDS : CODE_TTL_SECONDS));
        challengeRepository.save(challenge);
        deliverCode(email, code);
        return challenge;
    }

    private boolean verify(IdentityOtpChallenge challenge, String email, String purpose, String submittedCode) {
        Instant now = Instant.now();
        if (!isActive(challenge, now) || !purpose.equals(challenge.getPurpose())
                || (email != null && !email.equals(challenge.getEmail()))) {
            return false;
        }
        if (challenge.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            challenge.setConsumedAt(now);
            challengeRepository.save(challenge);
            return false;
        }
        challenge.setFailedAttempts(challenge.getFailedAttempts() + 1);
        boolean matches = submittedCode != null && submittedCode.matches("[0-9]{6}")
                && MessageDigest.isEqual(
                        HexFormat.of().parseHex(challenge.getCodeHash()),
                        HexFormat.of().parseHex(hashCode(challenge.getEmail(), purpose, submittedCode)));
        if (matches) {
            challenge.setConsumedAt(now);
        } else if (challenge.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            challenge.setConsumedAt(now);
        }
        challengeRepository.save(challenge);
        return matches;
    }

    private boolean isActive(IdentityOtpChallenge challenge, Instant now) {
        return challenge != null && challenge.getConsumedAt() == null && now.isBefore(challenge.getExpiresAt());
    }

    private void deliverCode(String email, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom);
        message.setTo(email);
        message.setSubject("Your HirrApp verification code");
        message.setText("Your verification code is " + code + ". It expires shortly and can be used only once. If you did not request it, ignore this email.");
        try {
            mailSender.send(message);
        } catch (RuntimeException failure) {
            log.warn("OTP email delivery failed; recipient and code were omitted from logs.");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Verification email could not be delivered.");
        }
    }

    private String generateCode() {
        return String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
    }

    private String hashCode(String email, String purpose, String code) {
        return HexFormat.of().formatHex(hmac(hmacKey, "otp:v1:" + purpose + ":" + email + ":" + code));
    }

    private String hashToken(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception failure) {
            throw new IllegalStateException("SHA-256 is required by the JVM", failure);
        }
    }

    private byte[] hmac(byte[] key, String value) {
        return hmac(key, value.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] hmac(byte[] key, byte[] value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(value);
        } catch (Exception failure) {
            throw new IllegalStateException("HmacSHA256 is required by the JVM", failure);
        }
    }

    private String normalize(String email) {
        if (email == null || email.isBlank()) throw new BadRequestException("Email is required.");
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) return "your registered email";
        String local = email.substring(0, at);
        String masked = local.length() < 3 ? "*" : local.charAt(0) + "***" + local.charAt(local.length() - 1);
        return masked + email.substring(at);
    }

    public record LoginChallenge(String tempToken, String maskedEmail) {}
}
