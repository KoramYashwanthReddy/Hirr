package com.hyrrapp.config.redis;

import org.springframework.stereotype.Service;
import com.hyrrapp.modules.auth.service.OtpPurpose;

@Service
public class RedisKeyService {

    public String getOtpKey(String email) {
        return getOtpKey(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    public String getOtpKey(OtpPurpose purpose, String email) {
        return "hirr:otp:" + purpose.name().toLowerCase(java.util.Locale.ROOT) + ":email:" + emailHash(email);
    }

    public String getOtpAttemptsKey(String email) {
        return getOtpAttemptsKey(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    public String getOtpAttemptsKey(OtpPurpose purpose, String email) {
        return "hirr:otp:" + purpose.name().toLowerCase(java.util.Locale.ROOT) + ":attempts:" + emailHash(email);
    }

    public String getOtpCooldownKey(String email) {
        return getOtpCooldownKey(OtpPurpose.EMAIL_VERIFICATION, email);
    }

    public String getOtpCooldownKey(OtpPurpose purpose, String email) {
        return "hirr:otp:" + purpose.name().toLowerCase(java.util.Locale.ROOT) + ":cooldown:" + emailHash(email);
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

    public String getTwoFactorChallengeKey(String tempToken) {
        return "hirr:auth:2fa:challenge:" + sha256(tempToken);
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

    public String getCompanyHiringIntelligenceKey(Long companyId, String role) {
        return "hirr:company:" + companyId + ":intelligence:" + (role != null ? sanitize(role) : "all");
    }

    public String getCompanyVerificationKey(Long companyId) {
        return "hirr:company:verification:" + companyId;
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

    public String getUserInterestProfileKey(Long userId) {
        return "hirr:rec:profile:user:" + userId;
    }

    public String getRecommendationSuppressedKey(Long userId, String category) {
        return "hirr:rec:suppressed:" + userId + ":" + sanitize(category);
    }

    public String getJobRecommendationFeedKey(Long userId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        return "hirr:rec:jobs:" + userId + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getCompanyRecommendationFeedKey(Long userId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        return "hirr:rec:companies:" + userId + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getPeopleRecommendationFeedKey(Long userId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        return "hirr:rec:people:" + userId + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getSimilarJobsKey(Long jobId, int page, int size) {
        return "hirr:rec:similar:job:" + (jobId != null ? jobId : 0) + ":p" + page + ":s" + size;
    }

    public String getAlternativeOpportunitiesKey(Long jobId, Long userId, String reason, int page, int size) {
        String cleanReason = (reason != null && !reason.isBlank()) ? sanitize(reason) : "default";
        String userPart = (userId != null) ? "u:" + userId : "anon";
        String jobPart = (jobId != null) ? "j:" + jobId : "noj";
        return "hirr:rec:alt:" + jobPart + ":" + userPart + ":r:" + cleanReason + ":p" + page + ":s" + size;
    }

    public String getSkillGapAnalysisKey(Long userId, String targetRole) {
        String cleanRole = (targetRole != null && !targetRole.isBlank()) ? sha256(targetRole) : "default";
        return "hirr:rec:skills:" + userId + ":gap:" + cleanRole;
    }

    public String getSkillRecommendationsKey(Long userId, String targetRole, int limit) {
        String cleanRole = (targetRole != null && !targetRole.isBlank()) ? sha256(targetRole) : "default";
        return "hirr:rec:skills:" + userId + ":list:" + cleanRole + ":lim:" + limit;
    }

    public String getCandidateJobCompatibilityKey(Long userId, Long jobId) {
        return "hirr:rec:match:u:" + userId + ":j:" + jobId;
    }

    public String getJobCandidatesMatchKey(Long jobId, int page, int size) {
        return "hirr:rec:match:j:" + jobId + ":p:" + page + ":s:" + size;
    }

    public String getCandidateDiscoveryKey(Long recruiterId, Long companyId, Long jobId, String filterHash, int page, int size) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        String jPart = (jobId != null) ? "j:" + jobId : "j:none";
        return "hirr:rec:cand:disc:" + cPart + ":" + rPart + ":" + jPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getSimilarCandidatesKey(Long recruiterId, Long referenceCandidateId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        String refPart = (referenceCandidateId != null) ? "ref:" + referenceCandidateId : "ref:none";
        return "hirr:rec:cand:sim:" + rPart + ":" + refPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getTalentPoolCandidatesKey(Long recruiterId, Long companyId, String poolId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        String pPart = (poolId != null && !poolId.isBlank()) ? "p:" + sanitize(poolId) : "p:all";
        return "hirr:rec:pool:" + cPart + ":" + rPart + ":" + pPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getTalentPoolArchetypesKey(Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        return "hirr:rec:pool:archetypes:" + cPart;
    }

    public String getHiringActionsKey(Long recruiterId, Long companyId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        return "hirr:rec:act:" + cPart + ":" + rPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getHiringActionOverviewKey(Long recruiterId, Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String rPart = (recruiterId != null) ? "r:" + recruiterId : "r:none";
        return "hirr:rec:act:ovw:" + cPart + ":" + rPart;
    }

    public String getInterviewPrepRecommendationsKey(Long userId, Long companyId, int page, int size, String filterHash) {
        String cleanHash = (filterHash != null && !filterHash.isBlank()) ? sha256(filterHash) : "default";
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        return "hirr:rec:iprep:" + cPart + ":" + uPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getInterviewPreparationDossierKey(Long interviewId, Long userId) {
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        return "hirr:rec:iprep:dossier:i:" + (interviewId != null ? interviewId : 0) + ":" + uPart;
    }

    public String getInterviewPrepOverviewKey(Long userId, Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        return "hirr:rec:iprep:ovw:" + cPart + ":" + uPart;
    }

    public String getHiringManagerDecisionsKey(Long userId, Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "c:none";
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        return "hirr:rec:iprep:hmdec:" + cPart + ":" + uPart;
    }

    public String getRankingConfigKey(Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "global";
        return "hirr:rec:ranking:config:" + cPart;
    }

    public String getRankingEvaluationKey(Long userId, String family, int page, int size, String hash) {
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        String fPart = (family != null) ? "f:" + sanitize(family) : "f:all";
        String cleanHash = (hash != null && !hash.isBlank()) ? sha256(hash) : "default";
        return "hirr:rec:ranking:eval:" + uPart + ":" + fPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getDiversityConfigKey(Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "global";
        return "hirr:rec:div:config:" + cPart;
    }

    public String getDiversityEvaluationKey(Long userId, String family, int page, int size, String hash) {
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        String fPart = (family != null) ? "f:" + sanitize(family) : "f:all";
        String cleanHash = (hash != null && !hash.isBlank()) ? sha256(hash) : "default";
        return "hirr:rec:div:eval:" + uPart + ":" + fPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getExplanationKey(Long userId, String category, Long targetId) {
        String uPart = (userId != null) ? "u:" + userId : "u:none";
        String catPart = (category != null) ? "cat:" + sanitize(category) : "cat:all";
        String tPart = (targetId != null) ? "t:" + targetId : "t:none";
        return "hirr:rec:expl:" + uPart + ":" + catPart + ":" + tPart;
    }

    public String getRecommendationAnalyticsKey(String scope, String category, String window, String metricType) {
        String sPart = (scope != null) ? sanitize(scope) : "global";
        String catPart = (category != null) ? sanitize(category) : "all";
        String wPart = (window != null) ? sanitize(window) : "default";
        String mPart = (metricType != null) ? sanitize(metricType) : "all";
        return "hirr:rec:analytics:" + sPart + ":" + catPart + ":" + wPart + ":" + mPart;
    }

    public String getExperimentKey(Long experimentId) {
        return "hirr:rec:exp:e:" + (experimentId != null ? experimentId : 0);
    }

    public String getExperimentKeyByKey(String experimentKey) {
        return "hirr:rec:exp:k:" + sanitize(experimentKey);
    }

    public String getExperimentAssignmentKey(Long experimentId, String unitId) {
        return "hirr:rec:exp:asgn:e:" + (experimentId != null ? experimentId : 0) + ":u:" + sanitize(unitId);
    }

    public String getActiveExperimentsKey(String category, Long companyId) {
        String cPart = (companyId != null) ? "c:" + companyId : "global";
        String catPart = (category != null) ? "cat:" + sanitize(category) : "cat:all";
        return "hirr:rec:exp:active:" + cPart + ":" + catPart;
    }

    public String getUnifiedFeedKey(Long userId, String role, int page, int size, String hash) {
        String uPart = (userId != null) ? "u:" + userId : "u:anon";
        String rPart = (role != null) ? "r:" + sanitize(role) : "r:user";
        String cleanHash = (hash != null && !hash.isBlank()) ? sha256(hash) : "default";
        return "hirr:rec:unified:feed:" + uPart + ":" + rPart + ":p" + page + ":s" + size + ":" + cleanHash;
    }

    public String getUnifiedOverviewKey(Long userId, String role) {
        String uPart = (userId != null) ? "u:" + userId : "u:anon";
        String rPart = (role != null) ? "r:" + sanitize(role) : "r:user";
        return "hirr:rec:unified:ovw:" + uPart + ":" + rPart;
    }

    public String getRecommendationEventProcessedKey(String eventId) {
        return "hirr:rec:event:processed:" + (eventId != null ? eventId.trim() : "unknown");
    }

    public String getTenantScopedKey(Long tenantId, String domain, String entity, Object identifier) {
        String tPart = (tenantId != null) ? "t:" + tenantId : "t:global";
        String dPart = sanitize(domain);
        String ePart = sanitize(entity);
        String idPart = (identifier != null) ? String.valueOf(identifier).trim() : "none";
        return "hirr:tenant:" + tPart + ":" + dPart + ":" + ePart + ":" + idPart + ":v1";
    }

    public String getTenantPattern(Long tenantId, String domain) {
        String tPart = (tenantId != null) ? "t:" + tenantId : "t:global";
        String dPart = sanitize(domain);
        return "hirr:tenant:" + tPart + ":" + dPart + ":*";
    }

    public String getSubscriptionCatalogKey(String audience) {
        String aud = (audience != null && !audience.isBlank()) ? sanitize(audience) : "all";
        return "hirr:subscription:catalog:" + aud + ":v1";
    }

    public String getSubscriptionPlanKey(Long planId) {
        return "hirr:subscription:plan:" + (planId != null ? planId : 0) + ":v1";
    }

    public String getTenantEntitlementKey(Long tenantId, String feature) {
        String tPart = (tenantId != null) ? "t:" + tenantId : "t:none";
        String fPart = sanitize(feature);
        return "hirr:entitlement:" + tPart + ":" + fPart + ":v1";
    }

    public String getPublicJobKey(Long jobId) {
        return "hirr:jobs:detail:" + (jobId != null ? jobId : 0);
    }

    public String getJobSearchQueryKey(String queryFingerprint) {
        return "hirr:jobs:search:q:" + (queryFingerprint != null ? sanitize(queryFingerprint) : "default");
    }

    public String getJobSearchFiltersKey(Long companyId) {
        return "hirr:jobs:search:filters:" + (companyId != null ? companyId : "all");
    }

    public String getPublicCompanyKey(Long companyId) {
        return "hirr:companies:public:" + (companyId != null ? companyId : 0);
    }

    public String getPublicProfileKey(Long userId) {
        return "hirr:profiles:public:" + (userId != null ? userId : 0);
    }

    public String formatVersionedKey(String environment, String domain, String entity, String scope, String identifier, int version) {
        String env = sanitize(environment);
        String dom = sanitize(domain);
        String ent = sanitize(entity);
        String scp = sanitize(scope);
        String id = (identifier != null) ? sanitize(identifier) : "none";
        return "hirr:" + env + ":" + dom + ":" + ent + ":" + scp + ":" + id + ":v" + version;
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

    private String emailHash(String email) {
        return sha256(email != null ? email.trim().toLowerCase(java.util.Locale.ROOT) : null);
    }
}
