package com.hyrrapp.modules.referral.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.entity.CompanyReferralPolicyEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralLinkEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Enforces explicit allowlists and sensitive-field redaction when building audit state snapshots
 * and metadata JSON payloads (Module 07).
 *
 * CRITICAL SECURITY INVARIANT:
 * Never records passwords, JWTs, refresh tokens, session secrets, API keys, payment credentials,
 * raw resume contents, or sensitive authentication headers.
 */
@Slf4j
@Component
public class ReferralAuditSnapshotSanitizer {

    private static final Set<String> FORBIDDEN_KEY_SUBSTRINGS = Set.of(
            "password", "passwd", "pwd", "secret", "token", "jwt", "bearer",
            "apikey", "api_key", "authorization", "cookie", "session",
            "creditcard", "cardnumber", "cvv", "cvc", "bankaccount", "iban",
            "routingnumber", "ssn", "taxid", "pan_number", "resumetext",
            "resumecontent", "resumebytes", "rawbody", "privatekey"
    );

    private static final Set<String> ALLOWED_SNAPSHOT_KEYS = Set.of(
            "id", "companyId", "campaignId", "referralLinkId", "referrerUserId",
            "candidateUserId", "candidateEmailMasked", "jobId", "jobApplicationId",
            "submissionStatus", "eligibilityStatus", "disqualificationReason",
            "campaignCode", "name", "referralType", "status", "bountyAmount",
            "currency", "maxBountyCap", "startDate", "endDate", "cancellationReason",
            "ownerUserId", "adminNotes", "coolingOffPeriodDays", "attributionWindowDays",
            "probationPeriodDays", "attributionModel", "allowExternalSourcers",
            "requireEmailDomainMatch", "maxAnnualBountyPayout", "channel",
            "active", "clickCount", "adminReason", "assignedOwner", "permission",
            "scope", "decision"
    );

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Builds an allowlisted map snapshot for a ReferralSubmissionEntity.
     */
    public Map<String, Object> snapshotSubmission(ReferralSubmissionEntity entity) {
        if (entity == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("campaignId", entity.getCampaignId());
        if (entity.getReferralLinkId() != null) {
            map.put("referralLinkId", entity.getReferralLinkId());
        }
        map.put("referrerUserId", entity.getReferrerUserId());
        if (entity.getCandidateUserId() != null) {
            map.put("candidateUserId", entity.getCandidateUserId());
        }
        map.put("candidateEmailMasked", maskEmail(entity.getCandidateEmail()));
        map.put("jobId", entity.getJobId());
        if (entity.getJobApplicationId() != null) {
            map.put("jobApplicationId", entity.getJobApplicationId());
        }
        map.put("submissionStatus", entity.getSubmissionStatus() != null ? entity.getSubmissionStatus().name() : null);
        map.put("eligibilityStatus", entity.getEligibilityStatus() != null ? entity.getEligibilityStatus().name() : null);
        if (entity.getDisqualificationReason() != null) {
            map.put("disqualificationReason", entity.getDisqualificationReason());
        }
        return map;
    }

    /**
     * Builds an allowlisted map snapshot for a ReferralCampaignEntity.
     */
    public Map<String, Object> snapshotCampaign(ReferralCampaignEntity entity) {
        if (entity == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("campaignCode", entity.getCampaignCode());
        map.put("name", entity.getName());
        map.put("referralType", entity.getReferralType() != null ? entity.getReferralType().name() : null);
        map.put("status", entity.getStatus() != null ? entity.getStatus().name() : null);
        map.put("bountyAmount", entity.getBountyAmount());
        map.put("currency", entity.getCurrency());
        if (entity.getMaxBountyCap() != null) {
            map.put("maxBountyCap", entity.getMaxBountyCap());
        }
        if (entity.getStartDate() != null) {
            map.put("startDate", entity.getStartDate().toString());
        }
        if (entity.getEndDate() != null) {
            map.put("endDate", entity.getEndDate().toString());
        }
        if (entity.getCancellationReason() != null) {
            map.put("cancellationReason", entity.getCancellationReason());
        }
        return map;
    }

    /**
     * Builds an allowlisted map snapshot for a CompanyReferralPolicyEntity.
     */
    public Map<String, Object> snapshotPolicy(CompanyReferralPolicyEntity entity) {
        if (entity == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("coolingOffPeriodDays", entity.getCoolingOffPeriodDays());
        map.put("attributionWindowDays", entity.getAttributionWindowDays());
        map.put("probationPeriodDays", entity.getProbationPeriodDays());
        map.put("attributionModel", entity.getAttributionModel());
        map.put("allowExternalSourcers", entity.getAllowExternalSourcers());
        map.put("requireEmailDomainMatch", entity.getRequireEmailDomainMatch());
        if (entity.getMaxAnnualBountyPayout() != null) {
            map.put("maxAnnualBountyPayout", entity.getMaxAnnualBountyPayout());
        }
        return map;
    }

    /**
     * Builds an allowlisted map snapshot for a ReferralLinkEntity (excluding raw token secret).
     */
    public Map<String, Object> snapshotLink(ReferralLinkEntity entity) {
        if (entity == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", entity.getId());
        map.put("companyId", entity.getCompanyId());
        map.put("campaignId", entity.getCampaignId());
        map.put("referrerUserId", entity.getReferrerUserId());
        map.put("jobId", entity.getJobId());
        map.put("channel", entity.getAttributionType() != null ? entity.getAttributionType().name() : null);
        map.put("status", entity.getStatus());
        return map;
    }

    /**
     * Sanitizes an arbitrary map by removing any forbidden/sensitive keys and keeping only safe values.
     */
    public Map<String, Object> sanitizeMap(Map<String, Object> input, boolean enforceSnapshotAllowlist) {
        if (input == null || input.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Object> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            String key = entry.getKey();
            if (key == null || key.isBlank()) {
                continue;
            }
            if (isSensitiveKey(key)) {
                continue;
            }
            if (enforceSnapshotAllowlist && !ALLOWED_SNAPSHOT_KEYS.contains(key)) {
                continue;
            }
            Object val = entry.getValue();
            if (val instanceof String strVal) {
                if (looksLikeJwtOrSecret(strVal)) {
                    continue;
                }
                if (key.toLowerCase().contains("email")) {
                    clean.put(key, maskEmail(strVal));
                } else {
                    clean.put(key, strVal.length() > 500 ? strVal.substring(0, 500) : strVal);
                }
            } else if (val instanceof Number || val instanceof Boolean || val == null) {
                clean.put(key, val);
            } else if (val instanceof Enum<?> enumVal) {
                clean.put(key, enumVal.name());
            } else {
                String str = String.valueOf(val);
                if (!looksLikeJwtOrSecret(str)) {
                    clean.put(key, str.length() > 300 ? str.substring(0, 300) : str);
                }
            }
        }
        return clean;
    }

    public String toSanitizedJson(Map<String, Object> rawMap, boolean enforceSnapshotAllowlist) {
        if (rawMap == null || rawMap.isEmpty()) {
            return null;
        }
        Map<String, Object> sanitized = sanitizeMap(rawMap, enforceSnapshotAllowlist);
        if (sanitized.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(sanitized);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize sanitized audit snapshot: {}", e.getMessage());
            return null;
        }
    }

    public boolean isSensitiveKey(String key) {
        if (key == null) return true;
        String normalized = key.trim().toLowerCase().replace("-", "").replace("_", "");
        for (String forbidden : FORBIDDEN_KEY_SUBSTRINGS) {
            String cleanForbidden = forbidden.replace("_", "");
            if (normalized.contains(cleanForbidden)) {
                return true;
            }
        }
        return false;
    }

    public String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String clean = email.trim();
        int atIndex = clean.indexOf('@');
        if (atIndex > 1) {
            return clean.charAt(0) + "***" + clean.substring(atIndex);
        }
        return "***";
    }

    private boolean looksLikeJwtOrSecret(String value) {
        if (value == null) return false;
        String trimmed = value.trim();
        if (trimmed.startsWith("eyJ") && trimmed.chars().filter(ch -> ch == '.').count() == 2) {
            return true;
        }
        String lower = trimmed.toLowerCase();
        return lower.startsWith("bearer ") || lower.startsWith("sk_live_") || lower.startsWith("rk_live_");
    }
}
