package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.config.redis.RedisProperties;
import com.hyrrapp.modules.auth.dto.OtpResponse;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.auth.service.OtpStore;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpServiceImpl implements OtpService {

    private final EmailCommunicationService emailCommunicationService;
    private final OtpStore otpStore;
    private final RedisProperties redisProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    private static final int MAX_VERIFY_ATTEMPTS = 5;
    private static final long COOLDOWN_SECONDS = 60;

    @Override
    public OtpResponse sendOtp(String email) {
        String cleanEmail = email.trim().toLowerCase();

        // 1. Check resend cooldown
        if (otpStore.isCoolingDown(cleanEmail)) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Please wait 60 seconds before requesting another OTP.")
                    .build();
        }

        String code = String.format("%06d", secureRandom.nextInt(1000000));
        long ttlSeconds = (redisProperties != null && redisProperties.getTtl() != null) 
                ? redisProperties.getTtl().getOtpSeconds() : 300;

        // 2. Store OTP via OtpStore abstraction (Redis or In-Memory Development Store)
        otpStore.storeOtp(cleanEmail, code, ttlSeconds);
        otpStore.setCooldown(cleanEmail, COOLDOWN_SECONDS);

        log.info("Generated 6-digit OTP verification code [***{}] for email [{}]", code.substring(4), cleanEmail);

        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("code", code);
            vars.put("otpCode", code);
            vars.put("email", cleanEmail);

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(cleanEmail)
                    .recipientName(cleanEmail)
                    .subject("HYRRAPP Email Verification Code: " + code)
                    .emailType(EmailType.OTP)
                    .templateVariables(vars)
                    .build();

            emailCommunicationService.sendEmail(emailReq);
        } catch (Exception ex) {
            log.warn("SMTP email sending failed or email service disabled: {}", ex.getMessage());
        }

        return OtpResponse.builder()
                .email(cleanEmail)
                .verified(false)
                .message("Verification OTP code sent to " + cleanEmail)
                .generatedCode(code)
                .build();
    }

    @Override
    public OtpResponse verifyOtp(String email, String otpCode) {
        String cleanEmail = email.trim().toLowerCase();
        Optional<String> cachedCodeOpt = otpStore.getOtp(cleanEmail);

        if (cachedCodeOpt.isEmpty()) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("No OTP request found for this email or OTP expired. Please request a new code.")
                    .build();
        }

        long ttlSeconds = (redisProperties != null && redisProperties.getTtl() != null) 
                ? redisProperties.getTtl().getOtpSeconds() : 300;
        Long attempts = otpStore.incrementAttempts(cleanEmail, ttlSeconds);

        if (attempts != null && attempts > MAX_VERIFY_ATTEMPTS) {
            otpStore.removeOtp(cleanEmail);
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Too many failed attempts. This OTP has been invalidated. Please request a new code.")
                    .build();
        }

        if (!cachedCodeOpt.get().equals(otpCode.trim())) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Invalid OTP code. Please check your verification email and try again.")
                    .build();
        }

        // Success -> Clear OTP
        otpStore.removeOtp(cleanEmail);

        return OtpResponse.builder()
                .email(cleanEmail)
                .verified(true)
                .message("Email verified successfully!")
                .build();
    }
}
