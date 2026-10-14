package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpSendResponse;
import com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpVerifyResponse;
import com.hyrrapp.modules.company.entity.CompanyRegistrationEmailVerificationSession;
import com.hyrrapp.modules.company.repository.CompanyRegistrationEmailVerificationSessionRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyRegistrationOtpService {

    private final CompanyRegistrationEmailVerificationSessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final EmailCommunicationService emailService;
    private final SecureRandom secureRandom = new SecureRandom();

    private static final int OTP_EXPIRE_MINUTES = 10;
    private static final int COOLDOWN_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;

    @Transactional
    public CompanyRegistrationEmailOtpSendResponse sendOtp(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new BadRequestException("Work email address is required");
        }

        String normalizedEmail = rawEmail.trim().toLowerCase();
        validateEmailFormat(normalizedEmail);

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("An account with this work email address (" + normalizedEmail + ") already exists. Please sign in instead.");
        }

        String emailHash = calculateSHA256(normalizedEmail);

        // Check if active pending session exists and enforce resend cooldown
        Optional<CompanyRegistrationEmailVerificationSession> latestOpt = sessionRepository.findTopByEmailHashAndStatusOrderByCreatedAtDesc(emailHash, "PENDING");
        if (latestOpt.isPresent()) {
            CompanyRegistrationEmailVerificationSession existing = latestOpt.get();
            if (existing.getLastResendAt() != null && existing.getLastResendAt().plusSeconds(COOLDOWN_SECONDS).isAfter(LocalDateTime.now())) {
                long waitSeconds = java.time.Duration.between(LocalDateTime.now(), existing.getLastResendAt().plusSeconds(COOLDOWN_SECONDS)).getSeconds();
                throw new BadRequestException("Please wait " + Math.max(1, waitSeconds) + " seconds before requesting a new verification code.");
            }
            // Cancel previous active session
            existing.setStatus("CANCELLED");
            sessionRepository.save(existing);
        }

        // Generate 6-digit cryptographically secure OTP
        String otpCode = String.format("%06d", secureRandom.nextInt(900000) + 100000);
        String otpHash = calculateSHA256(otpCode);

        // Determine email classification signal
        String emailSignal = classifyEmailDomain(normalizedEmail);

        CompanyRegistrationEmailVerificationSession session = CompanyRegistrationEmailVerificationSession.builder()
                .email(normalizedEmail)
                .emailHash(emailHash)
                .otpHash(otpHash)
                .status("PENDING")
                .verificationMethod("EMAIL_OTP")
                .attemptCount(0)
                .resendCount(latestOpt.map(s -> s.getResendCount() + 1).orElse(0))
                .lastResendAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRE_MINUTES))
                .build();

        sessionRepository.save(session);
        log.info("Generated company registration OTP for email [{}]", normalizedEmail);

        // Dispatch OTP email
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("code", otpCode);
            vars.put("otpCode", otpCode);
            vars.put("email", normalizedEmail);
            vars.put("expiresInMinutes", OTP_EXPIRE_MINUTES);

            SendEmailRequest emailReq = SendEmailRequest.builder()
                    .recipientEmail(normalizedEmail)
                    .recipientName(normalizedEmail)
                    .subject("HirrApp Company Registration — Verification Code: " + otpCode)
                    .emailType(EmailType.OTP)
                    .templateVariables(vars)
                    .build();

            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            log.warn("Failed to dispatch OTP email to {}: {}", normalizedEmail, e.getMessage());
        }

        return CompanyRegistrationEmailOtpSendResponse.builder()
                .email(normalizedEmail)
                .emailTypeSignal(emailSignal)
                .status("PENDING")
                .message("A 6-digit verification code has been sent to " + normalizedEmail)
                .cooldownSeconds(COOLDOWN_SECONDS)
                .expiresInSeconds(OTP_EXPIRE_MINUTES * 60)
                .build();
    }

    @Transactional
    public CompanyRegistrationEmailOtpVerifyResponse verifyOtp(String rawEmail, String otpCode) {
        if (rawEmail == null || rawEmail.isBlank() || otpCode == null || otpCode.isBlank()) {
            throw new BadRequestException("Email and 6-digit verification code are required");
        }

        String normalizedEmail = rawEmail.trim().toLowerCase();
        String emailHash = calculateSHA256(normalizedEmail);

        CompanyRegistrationEmailVerificationSession session = sessionRepository.findTopByEmailHashAndStatusOrderByCreatedAtDesc(emailHash, "PENDING")
                .orElseThrow(() -> new BadRequestException("No active verification request found for " + normalizedEmail + ". Please request a new verification code."));

        if (LocalDateTime.now().isAfter(session.getExpiresAt())) {
            session.setStatus("EXPIRED");
            sessionRepository.save(session);
            throw new BadRequestException("This verification code has expired. Please request a new code.");
        }

        if (session.getAttemptCount() >= MAX_ATTEMPTS) {
            session.setStatus("LOCKED");
            sessionRepository.save(session);
            throw new BadRequestException("Maximum verification attempts exceeded. Please request a new code.");
        }

        String inputHash = calculateSHA256(otpCode.trim());
        if (!session.getOtpHash().equals(inputHash)) {
            session.setAttemptCount(session.getAttemptCount() + 1);
            if (session.getAttemptCount() >= MAX_ATTEMPTS) {
                session.setStatus("LOCKED");
            }
            sessionRepository.save(session);
            throw new BadRequestException("Incorrect verification code. Please check your email and try again.");
        }

        // OTP verified successfully
        String sessionToken = UUID.randomUUID().toString();
        session.setStatus("VERIFIED");
        session.setVerifiedAt(LocalDateTime.now());
        session.setVerificationSessionToken(sessionToken);
        sessionRepository.save(session);

        log.info("Successfully verified company registration email OTP for [{}]", normalizedEmail);

        return CompanyRegistrationEmailOtpVerifyResponse.builder()
                .verified(true)
                .email(normalizedEmail)
                .verificationSessionToken(sessionToken)
                .verifiedAt(session.getVerifiedAt())
                .expiresAt(session.getExpiresAt().plusHours(24)) // Session valid for 24h to complete registration form
                .message("Email verified successfully!")
                .build();
    }

    @Transactional
    public void invalidateSession(String sessionToken) {
        if (sessionToken != null && !sessionToken.isBlank()) {
            sessionRepository.findByVerificationSessionToken(sessionToken).ifPresent(s -> {
                s.setStatus("CANCELLED");
                sessionRepository.save(s);
            });
        }
    }

    @Transactional(readOnly = true)
    public CompanyRegistrationEmailVerificationSession validateVerifiedSessionOrThrow(String sessionToken, String expectedEmail) {
        if (sessionToken == null || sessionToken.isBlank()) {
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Pre-registration email OTP verification token is missing.");
        }

        CompanyRegistrationEmailVerificationSession session = sessionRepository.findByVerificationSessionToken(sessionToken)
                .orElseThrow(() -> new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Invalid or expired pre-registration email verification session."));

        if (!"VERIFIED".equalsIgnoreCase(session.getStatus())) {
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Email has not been verified yet.");
        }

        if (session.getExpiresAt() != null && LocalDateTime.now().isAfter(session.getExpiresAt().plusHours(24))) {
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Verification session has expired. Please re-verify your business email.");
        }

        if (expectedEmail != null && !session.getEmail().equalsIgnoreCase(expectedEmail.trim())) {
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Submitted work email (" + expectedEmail + ") does not match verified session email (" + session.getEmail() + ").");
        }

        return session;
    }

    @Transactional
    public void consumeVerifiedSession(CompanyRegistrationEmailVerificationSession session) {
        if (session == null || !"VERIFIED".equalsIgnoreCase(session.getStatus())) {
            throw new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Registration email verification is no longer available.");
        }
        session.setStatus("COMPLETED");
        sessionRepository.save(session);
    }

    private String classifyEmailDomain(String email) {
        String domain = email.contains("@") ? email.substring(email.indexOf('@') + 1).toLowerCase() : "";
        Set<String> personalDomains = Set.of("gmail.com", "yahoo.com", "hotmail.com", "outlook.com", "icloud.com", "aol.com");
        Set<String> disposableDomains = Set.of("mailinator.com", "tempmail.com", "guerrillamail.com", "10minutemail.com");

        if (disposableDomains.contains(domain)) return "DISPOSABLE_EMAIL";
        if (personalDomains.contains(domain)) return "PERSONAL_EMAIL";
        if (!domain.isBlank() && domain.contains(".")) return "BUSINESS_EMAIL";
        return "UNKNOWN_EMAIL_TYPE";
    }

    private void validateEmailFormat(String email) {
        if (!email.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$")) {
            throw new BadRequestException("Please enter a valid work email address.");
        }
    }

    private String calculateSHA256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 calculation failed", e);
        }
    }
}
