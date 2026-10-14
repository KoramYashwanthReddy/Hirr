package com.hyrrapp.config.redis;

import org.springframework.stereotype.Service;

@Service
public class RedisKeyService {

    public String getOtpKey(String email) {
        return "hirr:otp:email:" + sanitize(email);
    }

    public String getOtpAttemptsKey(String email) {
        return "hirr:otp:attempts:" + sanitize(email);
    }

    public String getOtpCooldownKey(String email) {
        return "hirr:otp:cooldown:" + sanitize(email);
    }

    public String getPasswordResetTokenKey(String token) {
        return "hirr:token:pwd-reset:" + token;
    }

    public String getEmailVerificationTokenKey(String token) {
        return "hirr:token:email-verify:" + token;
    }

    public String getRateLimitKey(String type, String identifier) {
        return "hirr:rate:" + type + ":" + sanitize(identifier);
    }

    public String getJwtBlacklistKey(String token) {
        return "hirr:blacklist:jwt:" + sha256(token);
    }

    public String getUserSessionRevokedKey(String userId) {
        return "hirr:session:revoked:" + userId;
    }

    public String getUserDashboardKey(Long userId) {
        return "hirr:dashboard:user:" + userId;
    }

    public String getRecruiterDashboardKey(Long recruiterId) {
        return "hirr:dashboard:recruiter:" + recruiterId;
    }

    public String getInterviewerDashboardKey(Long interviewerId) {
        return "hirr:dashboard:interviewer:" + interviewerId;
    }

    public String getHiringManagerDashboardKey(Long managerId) {
        return "hirr:dashboard:hiringmanager:" + managerId;
    }

    public String getCompanyDashboardKey(Long companyId) {
        return "hirr:dashboard:company:" + companyId;
    }

    public String getSuperAdminDashboardKey() {
        return "hirr:dashboard:superadmin";
    }

    public String getCompanyJobKey(Long companyId, Long jobId) {
        return "hirr:company:" + companyId + ":job:" + jobId;
    }

    public String getCompanyCandidateKey(Long companyId, Long candidateId) {
        return "hirr:company:" + companyId + ":candidate:" + candidateId;
    }

    public String getCompanyApplicationKey(Long companyId, Long applicationId) {
        return "hirr:company:" + companyId + ":application:" + applicationId;
    }

    public String getInterviewerAvailabilityKey(Long interviewerId) {
        return "hirr:availability:interviewer:" + interviewerId;
    }

    public String getLockKey(String domain, String resourceId) {
        return "hirr:lock:" + domain + ":" + resourceId;
    }

    public String getNotificationUnreadKey(Long userId) {
        return "hirr:notification:unread:" + userId;
    }

    private String sanitize(String input) {
        if (input == null) return "unknown";
        return input.trim().toLowerCase();
    }

    private String sha256(String value) {
        if (value == null) return "unknown";
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
