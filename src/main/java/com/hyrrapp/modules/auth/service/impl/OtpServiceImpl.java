package com.hyrrapp.modules.auth.service.impl;

import com.hyrrapp.modules.auth.dto.OtpResponse;
import com.hyrrapp.modules.auth.service.OtpService;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpServiceImpl implements OtpService {

    private final EmailCommunicationService emailCommunicationService;
    private final SecureRandom secureRandom = new SecureRandom();

    private static class OtpEntry {
        final String code;
        final Instant expiresAt;

        OtpEntry(String code, Instant expiresAt) {
            this.code = code;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, OtpEntry> otpCache = new ConcurrentHashMap<>();

    @Override
    public OtpResponse sendOtp(String email) {
        String cleanEmail = email.trim().toLowerCase();
        String code = String.format("%06d", secureRandom.nextInt(1000000));
        Instant expiresAt = Instant.now().plusSeconds(300); // 5 minutes expiration

        otpCache.put(cleanEmail, new OtpEntry(code, expiresAt));
        log.info("Generated 6-digit OTP verification code [{}] for email [{}]", code, cleanEmail);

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
            log.warn("SMTP email sending failed or email service disabled. OTP code is available in development mode: {}", ex.getMessage());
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
        OtpEntry entry = otpCache.get(cleanEmail);

        if (entry == null) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("No OTP request found for this email. Please request a new code.")
                    .build();
        }

        if (Instant.now().isAfter(entry.expiresAt)) {
            otpCache.remove(cleanEmail);
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("OTP verification code has expired. Please request a new code.")
                    .build();
        }

        if (!entry.code.equals(otpCode.trim())) {
            return OtpResponse.builder()
                    .email(cleanEmail)
                    .verified(false)
                    .message("Invalid OTP code. Please check your verification email and try again.")
                    .build();
        }

        otpCache.remove(cleanEmail);
        return OtpResponse.builder()
                .email(cleanEmail)
                .verified(true)
                .message("Email verified successfully!")
                .build();
    }
}
