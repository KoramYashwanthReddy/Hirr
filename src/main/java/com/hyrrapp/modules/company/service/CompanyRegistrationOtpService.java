package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpSendResponse;
import com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpVerifyResponse;
import com.hyrrapp.modules.company.entity.CompanyRegistrationEmailVerificationSession;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyRegistrationOtpService {
    private static final String PREFIX = "hirr:auth:reg_otp:";
    private static final int TTL_SECONDS = 600;
    private static final int VERIFIED_SECONDS = 86_400;
    private static final int COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;
    private static final RedisScript<Long> SEND = new DefaultRedisScript<>(
            "local raw=redis.call('GET',KEYS[1]); local count=0; " +
            "if raw then local old=cjson.decode(raw); " +
            "if tonumber(ARGV[2])-tonumber(old.lastResendAt)<60000 then return -1 end; " +
            "count=tonumber(old.resendCount or 0)+1 end; " +
            "local data=cjson.decode(ARGV[1]); data.resendCount=count; " +
            "redis.call('SET',KEYS[1],cjson.encode(data),'EX',600); return count", Long.class);
    private static final RedisScript<String> VERIFY = new DefaultRedisScript<>(
            "local raw=redis.call('GET',KEYS[1]); if not raw then return 'MISSING' end; " +
            "local data=cjson.decode(raw); if tonumber(data.attemptCount)>=5 then redis.call('DEL',KEYS[1]); return 'LOCKED' end; " +
            "if data.otpHash~=ARGV[1] then data.attemptCount=tonumber(data.attemptCount)+1; " +
            "if data.attemptCount>=5 then redis.call('DEL',KEYS[1]); return 'LOCKED' end; " +
            "redis.call('SET',KEYS[1],cjson.encode(data),'KEEPTTL'); return 'INVALID' end; " +
            "data.verified=true; data.verifiedAt=ARGV[2]; data.sessionToken=ARGV[3]; " +
            "redis.call('SET',KEYS[2],cjson.encode(data),'EX',86400); redis.call('DEL',KEYS[1]); return 'VERIFIED'", String.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final UserRepository userRepository;
    private final EmailCommunicationService emailService;
    private final SecureRandom random = new SecureRandom();

    public CompanyRegistrationEmailOtpSendResponse sendOtp(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) throw new BadRequestException("Work email address is required");
        String email = rawEmail.trim().toLowerCase(java.util.Locale.ROOT);
        validateEmailFormat(email);
        if (userRepository.existsByEmail(email)) throw new DuplicateResourceException(
                "An account with this work email address (" + email + ") already exists. Please sign in instead.");

        String code = String.format("%06d", random.nextInt(900000) + 100000);
        String payload = json(Map.of("email", email, "otpHash", sha256(code), "verificationMethod", "EMAIL_OTP",
                "attemptCount", 0, "resendCount", 0, "lastResendAt", System.currentTimeMillis(), "verified", false));
        Long count = execute(SEND, List.of(pendingKey(email)), payload, String.valueOf(System.currentTimeMillis()));
        if (count == null) throw new ServiceUnavailableException("Registration OTP storage is unavailable");
        if (count < 0) throw new BadRequestException("Please wait before requesting a new verification code.");

        try {
            SendEmailRequest message = SendEmailRequest.builder().recipientEmail(email).recipientName(email)
                    .subject("HirrApp Company Registration — Verification Code: " + code).emailType(EmailType.OTP)
                    .templateVariables(Map.of("code", code, "otpCode", code, "email", email,
                            "expiresInMinutes", 10)).build();
            emailService.sendEmail(message);
        } catch (RuntimeException ex) {
            redis.delete(pendingKey(email));
            throw new BusinessException("Verification email could not be delivered");
        }
        return CompanyRegistrationEmailOtpSendResponse.builder().email(email).emailTypeSignal(classifyEmailDomain(email))
                .status("PENDING").message("A 6-digit verification code has been sent to " + email)
                .cooldownSeconds(COOLDOWN_SECONDS).expiresInSeconds(TTL_SECONDS).build();
    }

    public CompanyRegistrationEmailOtpVerifyResponse verifyOtp(String rawEmail, String code) {
        if (rawEmail == null || rawEmail.isBlank() || code == null || code.isBlank())
            throw new BadRequestException("Email and 6-digit verification code are required");
        String email = rawEmail.trim().toLowerCase(java.util.Locale.ROOT);
        String token = UUID.randomUUID().toString();
        String result = execute(VERIFY, List.of(pendingKey(email), verifiedKey(token)),
                sha256(code.trim()), String.valueOf(System.currentTimeMillis()), token);
        if ("MISSING".equals(result)) throw new BadRequestException("No active verification request found. Please request a new verification code.");
        if ("LOCKED".equals(result)) throw new BadRequestException("Maximum verification attempts exceeded. Please request a new code.");
        if ("INVALID".equals(result)) throw new BadRequestException("Incorrect verification code. Please check your email and try again.");
        if (!"VERIFIED".equals(result)) throw new ServiceUnavailableException("Registration OTP storage is unavailable");
        LocalDateTime now = LocalDateTime.now();
        return CompanyRegistrationEmailOtpVerifyResponse.builder().verified(true).email(email)
                .verificationSessionToken(token).verifiedAt(now).expiresAt(now.plusSeconds(VERIFIED_SECONDS))
                .message("Email verified successfully!").build();
    }

    public void invalidateSession(String token) {
        if (token != null && !token.isBlank()) {
            try { redis.delete(verifiedKey(token)); }
            catch (RuntimeException ex) { throw new ServiceUnavailableException("Registration OTP storage is unavailable", ex); }
        }
    }

    public CompanyRegistrationEmailVerificationSession validateVerifiedSessionOrThrow(String token, String expectedEmail) {
        if (token == null || token.isBlank()) throw new BadRequestException(
                "EMAIL_VERIFICATION_REQUIRED: Pre-registration email OTP verification token is missing.");
        String raw;
        try { raw = redis.opsForValue().get(verifiedKey(token)); }
        catch (RuntimeException ex) { throw new ServiceUnavailableException("Registration OTP storage is unavailable", ex); }
        if (raw == null) throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Invalid or expired pre-registration email verification session.");
        JsonNode data = parse(raw);
        String email = data.path("email").asText();
        if (!data.path("verified").asBoolean(false)) throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Email has not been verified yet.");
        if (expectedEmail != null && !email.equalsIgnoreCase(expectedEmail.trim()))
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Submitted work email does not match verified session email.");
        return CompanyRegistrationEmailVerificationSession.builder().email(email).emailHash(sha256(email))
                .status("VERIFIED").verificationMethod("EMAIL_OTP").verificationSessionToken(token)
                .verifiedAt(LocalDateTime.ofEpochSecond(data.path("verifiedAt").asLong() / 1000, 0, ZoneOffset.UTC))
                .expiresAt(LocalDateTime.now().plusSeconds(VERIFIED_SECONDS)).build();
    }

    public void consumeVerifiedSession(CompanyRegistrationEmailVerificationSession session) {
        if (session == null || !"VERIFIED".equals(session.getStatus()))
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Registration email verification is no longer available.");
        String raw;
        try { raw = redis.opsForValue().getAndDelete(verifiedKey(session.getVerificationSessionToken())); }
        catch (RuntimeException ex) { throw new ServiceUnavailableException("Registration OTP storage is unavailable", ex); }
        if (raw == null) throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Registration email verification is no longer available.");
    }

    private <T> T execute(RedisScript<T> script, List<String> keys, String... args) {
        try { return redis.execute(script, keys, (Object[]) args); }
        catch (RuntimeException ex) { throw new ServiceUnavailableException("Registration OTP storage is unavailable", ex); }
    }

    private String pendingKey(String email) { return PREFIX + sha256(email); }
    private String verifiedKey(String token) { return PREFIX + "verified:" + sha256(token); }
    private JsonNode parse(String raw) {
        try { return mapper.readTree(raw); }
        catch (Exception ex) { throw new BusinessException("Registration OTP data is invalid"); }
    }
    private String json(Map<String, Object> data) {
        try { return mapper.writeValueAsString(data); }
        catch (Exception ex) { throw new IllegalStateException("Cannot encode registration OTP", ex); }
    }
    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("SHA-256 is unavailable", ex); }
    }
    private String classifyEmailDomain(String email) {
        String domain = email.substring(email.indexOf('@') + 1);
        if (Set.of("mailinator.com", "tempmail.com", "guerrillamail.com", "10minutemail.com").contains(domain)) return "DISPOSABLE_EMAIL";
        if (Set.of("gmail.com", "yahoo.com", "hotmail.com", "outlook.com", "icloud.com", "aol.com").contains(domain)) return "PERSONAL_EMAIL";
        return "BUSINESS_EMAIL";
    }
    private void validateEmailFormat(String email) {
        if (!email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$"))
            throw new BadRequestException("Please enter a valid work email address.");
    }
}
