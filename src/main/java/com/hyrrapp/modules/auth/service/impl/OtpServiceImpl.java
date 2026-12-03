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
        return sendOtp(email, com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION);
    }

    @Override
    public OtpResponse sendOtp(String email, com.hyrrapp.modules.auth.service.OtpPurpose purpose) {
        String cleanEmail = email.trim().toLowerCase(java.util.Locale.ROOT);

        // 1. Check resend cooldown
        boolean coolingDown = purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION
                ? otpStore.isCoolingDown(cleanEmail) : otpStore.isCoolingDown(purpose, cleanEmail);
        if (coolingDown) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Please wait 60 seconds before requesting another OTP.")
                    .build();
        }

        boolean cooldownReserved = purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION
                ? otpStore.setCooldown(cleanEmail, COOLDOWN_SECONDS)
                : otpStore.setCooldown(purpose, cleanEmail, COOLDOWN_SECONDS);
        if (!cooldownReserved) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Please wait 60 seconds before requesting another OTP.")
                    .build();
        }

        String code = String.format("%06d", secureRandom.nextInt(1000000));
        long ttlSeconds = (redisProperties != null && redisProperties.getTtl() != null)
                ? redisProperties.getTtl().getOtpSeconds() : 300;

        // Persist the challenge before emailing; fail closed if the store or cooldown is unavailable.
        boolean otpStored = purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION
                ? otpStore.storeOtp(cleanEmail, code, ttlSeconds)
                : otpStore.storeOtp(purpose, cleanEmail, code, ttlSeconds);
        if (!otpStored) {
            removeOtp(purpose, cleanEmail);
            clearCooldown(purpose, cleanEmail);
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Unable to start verification right now. Please retry shortly.")
                    .build();
        }

        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("code", code);
            vars.put("otpCode", code);
            vars.put("email", cleanEmail);

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(cleanEmail)
                    .recipientName(cleanEmail)
                    .subject("HYRRAPP Email Verification Code")
                    .emailType(EmailType.OTP)
                    .templateVariables(vars)
                    .build();

            emailCommunicationService.sendEmail(emailReq);
        } catch (Exception ex) {
            log.warn("OTP email delivery failed; sensitive recipient and message details were omitted.");
            removeOtp(purpose, cleanEmail);
            clearCooldown(purpose, cleanEmail);
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Unable to deliver the verification code. Please retry shortly.")
                    .build();
        }

        return OtpResponse.builder()
                .email(cleanEmail)
                .verified(false)
                .sent(true)
                .message("Verification OTP code sent to " + cleanEmail)
                .build();
    }

    @Override
    public OtpResponse verifyOtp(String email, String otpCode) {
        return verifyOtp(email, otpCode, com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION);
    }

    @Override
    public OtpResponse verifyOtp(String email, String otpCode, com.hyrrapp.modules.auth.service.OtpPurpose purpose) {
        String cleanEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        long ttlSeconds = (redisProperties != null && redisProperties.getTtl() != null)
                ? redisProperties.getTtl().getOtpSeconds() : 300;
        long verificationResult = purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION
                ? otpStore.verifyAndConsumeOtp(cleanEmail, otpCode.trim(), ttlSeconds, MAX_VERIFY_ATTEMPTS)
                : otpStore.verifyAndConsumeOtp(purpose, cleanEmail, otpCode.trim(), ttlSeconds, MAX_VERIFY_ATTEMPTS);

        if (verificationResult == -2L) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Too many failed attempts. This OTP has been invalidated. Please request a new code.")
                    .build();
        }

        if (verificationResult != 1L) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message(verificationResult == -1L
                            ? "No OTP request found for this email or OTP expired. Please request a new code."
                            : "Invalid OTP code. Please check your verification email and try again.")
                    .build();
        }

        return OtpResponse.builder()
                .email(cleanEmail)
                .verified(true)
                .message("Email verified successfully!")
                .build();
    }

    private void removeOtp(com.hyrrapp.modules.auth.service.OtpPurpose purpose, String email) {
        if (purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION) otpStore.removeOtp(email);
        else otpStore.removeOtp(purpose, email);
    }

    private void clearCooldown(com.hyrrapp.modules.auth.service.OtpPurpose purpose, String email) {
        if (purpose == com.hyrrapp.modules.auth.service.OtpPurpose.EMAIL_VERIFICATION) otpStore.clearCooldown(email);
        else otpStore.clearCooldown(purpose, email);
    }
}
