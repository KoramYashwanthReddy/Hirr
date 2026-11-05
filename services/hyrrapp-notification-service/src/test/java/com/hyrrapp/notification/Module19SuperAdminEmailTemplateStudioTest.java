package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.EmailStudioDraftRequest;
import com.hyrrapp.notification.dto.EmailStudioPublishRequest;
import com.hyrrapp.notification.dto.EmailStudioTestSendRequest;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.EmailStudioAuditEvent;
import com.hyrrapp.notification.repository.EmailStudioAuditEventRepository;
import com.hyrrapp.notification.repository.EmailStudioTemplateRepository;
import com.hyrrapp.notification.repository.EmailStudioTemplateVersionRepository;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.service.EmailTemplateStudioService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 19: Super Admin Email Template Studio, Preview, Test Sending, Publishing & Version Rollback Suite")
class Module19SuperAdminEmailTemplateStudioTest {

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmailTemplateStudioService studioService;

    @Autowired
    private EmailStudioTemplateRepository templateRepository;

    @Autowired
    private EmailStudioTemplateVersionRepository versionRepository;

    @Autowired
    private EmailStudioAuditEventRepository auditRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private String superAdminToken;
    private String readOnlyAdminToken;
    private String companyAdminToken;
    private String candidateUserToken;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        auditRepository.deleteAll();
        versionRepository.deleteAll();
        templateRepository.deleteAll();
        deliveryRecordRepository.deleteAll();
        studioService.resetRateLimitAndIdempotencyCacheForTests();
        studioService.ensureBaselineTemplatesSeeded();

        superAdminToken = generateJwt(1L, "superadmin@hyrrapp.com", "SUPERADMIN", null);
        readOnlyAdminToken = generateJwt(2L, "auditor@hyrrapp.com", "ADMIN_READONLY", null);
        companyAdminToken = generateJwt(101L, "companyadmin@acme.com", "COMPANY_ADMIN", 10L);
        candidateUserToken = generateJwt(201L, "candidate@hyrrapp.com", "USER", null);
    }

    private String generateJwt(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600_000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return builder.signWith(key).compact();
    }

    @Test
    @DisplayName("1. Template Library Seeding, Search & Filtering: seeds Module 18 canonical templates and supports filtering")
    void templateLibrarySeedsAndFiltersCorrectly() throws Exception {
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(greaterThanOrEqualTo(8)));

        // Filter by Arabic locale
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates")
                        .param("locale", "ar")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].templateKey")
                        .value(EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW));
    }

    @Test
    @DisplayName("2. Authorization Enforcement: unauthenticated -> 401, USER -> 403, COMPANY_ADMIN -> 403, ADMIN_READONLY -> read-only")
    void authorizationEnforcedStrictlyAcrossRoles() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates"))
                .andExpect(status().isUnauthorized());

        // Standard USER -> 403
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates")
                        .header("Authorization", "Bearer " + candidateUserToken))
                .andExpect(status().isForbidden());

        // COMPANY_ADMIN -> 403 on global template studio read and write
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates")
                        .header("Authorization", "Bearer " + companyAdminToken))
                .andExpect(status().isForbidden());

        EmailStudioDraftRequest draftReq = EmailStudioDraftRequest.builder()
                .locale("en")
                .subjectTemplate("Attempted Company Admin Edit")
                .titleTemplate("Heading")
                .bodyMessageTemplate("Body message")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/"
                        + EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE + "/locales/en/drafts")
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isForbidden());

        // ADMIN_READONLY can inspect (200 OK) but cannot save drafts, publish, rollback, or test-send (403 Forbidden)
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates/"
                        + EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE + "/locales/en")
                        .header("Authorization", "Bearer " + readOnlyAdminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/"
                        + EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE + "/locales/en/drafts")
                        .header("Authorization", "Bearer " + readOnlyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(draftReq)))
                .andExpect(status().isForbidden());

        EmailStudioPublishRequest pubReq = EmailStudioPublishRequest.builder()
                .targetVersionNumber(1)
                .changeReason("Readonly attempt")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/"
                        + EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE + "/locales/en/publish")
                        .header("Authorization", "Bearer " + readOnlyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pubReq)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/"
                        + EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE + "/locales/en/rollback/1")
                        .header("Authorization", "Bearer " + readOnlyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pubReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("3. Draft Lifecycle & Active Version Isolation: saving a draft creates v2 without altering active v1")
    void savingDraftDoesNotChangeActivePublishedVersion() throws Exception {
        String tplKey = EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE;

        EmailStudioDraftRequest v2Draft = EmailStudioDraftRequest.builder()
                .locale("en")
                .subjectTemplate("HirrApp: Updated Interview Panel Confirmation")
                .titleTemplate("Updated Technical Interview Schedule")
                .preheaderTemplate("Updated interview details inside.")
                .bodyMessageTemplate("Your panel interview schedule has been updated with new preparation notes.")
                .statusBadgeLabel("CONFIRMED V2")
                .statusBadgeTone("SUCCESS")
                .primaryCtaLabel("Join Interview Portal")
                .primaryCtaUrl("/candidate/interviews")
                .changeReason("Add preparation notes to interview email")
                .expectedLockVersion(0L)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/drafts")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(v2Draft)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.savedVersion.versionNumber").value(2))
                .andExpect(jsonPath("$.data.savedVersion.status").value("VALIDATED"))
                .andExpect(jsonPath("$.data.template.activeVersionNumber").value(1))
                .andExpect(jsonPath("$.data.template.draftVersionNumber").value(2))
                .andExpect(jsonPath("$.data.template.hasUnpublishedDraft").value(true));

        // Verify active template subject is still v1's subject until v2 is explicitly published
        Map<String, Object> detail = studioService.getTemplateDetail(tplKey, "en");
        assertThat(detail.get("activeVersionNumber")).isEqualTo(1);
        assertThat(detail.get("subjectTemplate")).isEqualTo("HirrApp: Technical Interview Schedule Confirmation");
    }

    @Test
    @DisplayName("4. Immutable Publication, Concurrency Conflict Protection & Auditable Rollback")
    void publishConcurrencyAndRollbackPreserveCompleteHistory() throws Exception {
        String tplKey = EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE;

        // 1. Save validated draft v2
        EmailStudioDraftRequest v2Draft = EmailStudioDraftRequest.builder()
                .locale("en")
                .subjectTemplate("HirrApp: Application Advanced to Stage 2")
                .titleTemplate("Your Application Advanced")
                .bodyMessageTemplate("Congratulations, your application has advanced to the next stage.")
                .statusBadgeLabel("ADVANCED")
                .statusBadgeTone("SUCCESS")
                .primaryCtaLabel("View Application Status")
                .primaryCtaUrl("/candidate/applications")
                .changeReason("Clearer stage progression copy")
                .expectedLockVersion(0L)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/drafts")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(v2Draft)))
                .andExpect(status().isCreated());

        // 2. Stale lockVersion on publish -> 409 Conflict
        EmailStudioPublishRequest stalePublish = EmailStudioPublishRequest.builder()
                .targetVersionNumber(2)
                .expectedLockVersion(0L) // Stale! Saving draft incremented lockVersion to 1
                .changeReason("Attempt publish with stale lock")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/publish")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(stalePublish)))
                .andExpect(status().isConflict());

        // 3. Publish v2 with current lockVersion (1L) -> 200 OK, activeVersionNumber becomes 2
        EmailStudioPublishRequest validPublish = EmailStudioPublishRequest.builder()
                .targetVersionNumber(2)
                .expectedLockVersion(1L)
                .changeReason("Approved v2 copy for production")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/publish")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validPublish)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.previousActiveVersionNumber").value(1))
                .andExpect(jsonPath("$.data.newActiveVersionNumber").value(2))
                .andExpect(jsonPath("$.data.publishedVersion.status").value("PUBLISHED"));

        // 4. Compare v1 vs v2 via compare endpoint
        mockMvc.perform(get("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/compare")
                        .param("baseVersion", "1")
                        .param("targetVersion", "2")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.changedFieldCount").value(greaterThanOrEqualTo(3)));

        // 5. Roll back to historical version v1 -> creates new immutable v3 derived from v1
        EmailStudioPublishRequest rollbackReq = EmailStudioPublishRequest.builder()
                .expectedLockVersion(2L)
                .changeReason("Reverting to v1 baseline after copy review")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/rollback/1")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rollbackReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.restoredFromVersionNumber").value(1))
                .andExpect(jsonPath("$.data.previousActiveVersionNumber").value(2))
                .andExpect(jsonPath("$.data.newActiveVersionNumber").value(3))
                .andExpect(jsonPath("$.data.activatedVersion.subjectTemplate")
                        .value("HirrApp: Your Application Status Has Been Updated"));

        // Verify all 3 versions (v1, v2, v3) are preserved in version history
        List<Map<String, Object>> history = studioService.getVersionHistory(tplKey, "en");
        assertThat(history).hasSize(3);
    }

    @Test
    @DisplayName("5. Validation & Security Gates: blocks XSS markup, unsafe URLs, unresolved placeholders, and publishing failed drafts")
    void validationBlocksXssAndUnsafeUrlsAndPreventsPublishingInvalidDrafts() throws Exception {
        String tplKey = EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE;

        // Draft with XSS <script>, unresolved {{token}}, and javascript: URL
        EmailStudioDraftRequest maliciousDraft = EmailStudioDraftRequest.builder()
                .locale("en")
                .subjectTemplate("Alert {{unresolvedToken}}")
                .titleTemplate("Title <script>alert(1)</script>")
                .bodyMessageTemplate("Body with <img src=x onerror=alert(1)>")
                .primaryCtaLabel("Click")
                .primaryCtaUrl("javascript:alert(document.cookie)")
                .changeReason("Testing validation failure")
                .build();

        // Save draft records it as VALIDATION_FAILED (v2)
        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/drafts")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousDraft)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.savedVersion.versionNumber").value(2))
                .andExpect(jsonPath("$.data.savedVersion.status").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.data.validation.valid").value(false))
                .andExpect(jsonPath("$.data.validation.errorCount").value(greaterThanOrEqualTo(3)));

        // Attempting to publish v2 (VALIDATION_FAILED) must be rejected with 400 Bad Request!
        EmailStudioPublishRequest pubInvalid = EmailStudioPublishRequest.builder()
                .targetVersionNumber(2)
                .changeReason("Attempt to publish invalid draft")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/publish")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pubInvalid)))
                .andExpect(status().isBadRequest());

        // Active version remains v1
        Map<String, Object> detail = studioService.getTemplateDetail(tplKey, "en");
        assertThat(detail.get("activeVersionNumber")).isEqualTo(1);
    }

    @Test
    @DisplayName("6. Controlled Test-Send Safety: enforces recipient allowlist, blocks unvalidated versions, reports truthful blocked state, and enforces idempotency & rate limits")
    void controlledTestSendEnforcesAllowlistTruthfulBlockedStateAndRateLimits() throws Exception {
        String tplKey = EmailTemplateRenderingEngine.TPL_COMPANY_INVITATION;

        // 1. Disallowed external recipient -> 400 Bad Request
        EmailStudioTestSendRequest disallowedReq = EmailStudioTestSendRequest.builder()
                .versionNumber(1)
                .recipientEmail("external-user@untrusted-domain.example.com")
                .confirmed(true)
                .reason("Test disallowed recipient")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/test-send")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(disallowedReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("DISALLOWED_TEST_RECIPIENT")));

        // 2. Allowlisted recipient in default safe environment (hyrrapp.email.enabled=false) ->
        // returns sent=false, deliveryStatus=BLOCKED_SMTP_PROVIDER_DISABLED, and records audit event
        EmailStudioTestSendRequest allowedReq = EmailStudioTestSendRequest.builder()
                .versionNumber(1)
                .recipientEmail("superadmin@hyrrapp.com")
                .confirmed(true)
                .idempotencyKey("idem-test-send-001")
                .reason("Verify template layout")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/test-send")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(allowedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sent").value(false))
                .andExpect(jsonPath("$.data.deliveryStatus").value("BLOCKED_SMTP_PROVIDER_DISABLED"))
                .andExpect(jsonPath("$.data.duplicateSubmissionReplayed").value(false))
                .andExpect(jsonPath("$.data.maskedRecipient").value("su***@hyrrapp.com"));

        // 3. Duplicate submission with same idempotencyKey -> replayed without counting against rate limit
        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/test-send")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(allowedReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.duplicateSubmissionReplayed").value(true));

        // 4. Exhaust rate limit (5 requests/min) -> 6th distinct request returns 409 Conflict (RATE_LIMIT_EXCEEDED)
        for (int i = 2; i <= 5; i++) {
            EmailStudioTestSendRequest req = EmailStudioTestSendRequest.builder()
                    .versionNumber(1)
                    .recipientEmail("qa-sandbox@hyrrapp.com")
                    .confirmed(true)
                    .idempotencyKey("idem-rate-" + i)
                    .reason("Rate limit check " + i)
                    .build();
            mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/test-send")
                            .header("Authorization", "Bearer " + superAdminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk());
        }

        EmailStudioTestSendRequest sixthReq = EmailStudioTestSendRequest.builder()
                .versionNumber(1)
                .recipientEmail("qa-sandbox@hyrrapp.com")
                .confirmed(true)
                .idempotencyKey("idem-rate-6")
                .reason("Exceed rate limit")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-template-studio/templates/" + tplKey + "/locales/en/test-send")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sixthReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("RATE_LIMIT_EXCEEDED")));

        // Verify audit trail recorded both rejected and blocked test sends
        List<EmailStudioAuditEvent> audits = studioService.getAuditHistory(tplKey, "en");
        assertThat(audits).extracting(EmailStudioAuditEvent::getOperation)
                .contains("TEST_SEND_REJECTED", "TEST_SEND_BLOCKED");
    }
}

