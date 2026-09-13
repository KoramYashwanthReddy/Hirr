package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.company.entity.RiskLevel;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class RiskEvaluationService {

    private static final Set<String> DISPOSABLE_EMAIL_DOMAINS = Set.of(
            "mailinator.com", "tempmail.com", "10minutemail.com", "yopmail.com",
            "trashmail.com", "dispostable.com", "guerrillamail.com", "sharklasers.com",
            "getnada.com", "tempail.com", "throwawaymail.com", "fakeinbox.com"
    );

    private static final Set<String> PUBLIC_WEBMAIL_DOMAINS = Set.of(
            "gmail.com", "yahoo.com", "hotmail.com", "outlook.com", "icloud.com", "aol.com", "protonmail.com"
    );

    @Data
    @Builder
    public static class RiskEvaluationResult {
        private int score;
        private RiskLevel level;
        private List<String> reasons;
    }

    public RiskEvaluationResult evaluateRisk(
            String ownerEmail,
            String websiteUrl,
            boolean domainMatched,
            DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult,
            String phone,
            String taxId,
            String registrationNo,
            String description) {

        int score = 0;
        List<String> reasons = new ArrayList<>();

        String emailDomain = extractDomainFromEmail(ownerEmail);

        // 1. Disposable Email Check (High Risk: +50)
        if (DISPOSABLE_EMAIL_DOMAINS.contains(emailDomain)) {
            score += 50;
            reasons.add("Owner email uses disposable domain (" + emailDomain + ")");
        }

        // 2. Domain Mismatch & Webmail Check (+25)
        if (!domainMatched) {
            score += 25;
            if (PUBLIC_WEBMAIL_DOMAINS.contains(emailDomain)) {
                reasons.add("Owner registered using generic public webmail (" + emailDomain + ") instead of company domain");
            } else {
                reasons.add("Owner email domain (" + emailDomain + ") does not match company domain/website");
            }
        }

        // 3. Duplicate Detection Signals
        if (duplicateResult != null) {
            if (duplicateResult.getStatus() == DuplicateCheckStatus.CONFIRMED_MATCH) {
                score += 50;
                reasons.add("Confirmed duplicate match detected: " + duplicateResult.getMatchedDetails());
            } else if (duplicateResult.getStatus() == DuplicateCheckStatus.POSSIBLE_MATCH) {
                score += 25;
                reasons.add("Possible duplicate match detected: " + duplicateResult.getMatchedDetails());
            }
        }

        // 4. Missing Incomplete Information Signals (+10 each)
        if (phone == null || phone.isBlank()) {
            score += 10;
            reasons.add("Phone number was not provided");
        }
        if (taxId == null || taxId.isBlank()) {
            score += 10;
            reasons.add("Tax / EIN Number was not provided");
        }
        if (registrationNo == null || registrationNo.isBlank()) {
            score += 10;
            reasons.add("Business Registration Number was not provided");
        }
        if (description == null || description.length() < 20) {
            score += 5;
            reasons.add("Company description is brief or incomplete");
        }

        // Cap score at 100
        score = Math.min(score, 100);

        RiskLevel level;
        if (score >= 80) {
            level = RiskLevel.CRITICAL;
        } else if (score >= 50) {
            level = RiskLevel.HIGH;
        } else if (score >= 25) {
            level = RiskLevel.MEDIUM;
        } else {
            level = RiskLevel.LOW;
        }

        return RiskEvaluationResult.builder()
                .score(score)
                .level(level)
                .reasons(reasons)
                .build();
    }

    private String extractDomainFromEmail(String email) {
        if (email == null || !email.contains("@")) return "";
        return email.substring(email.indexOf('@') + 1).toLowerCase().trim();
    }
}
