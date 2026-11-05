package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.email.EmailDesignTokens;
import com.hyrrapp.notification.email.EmailRenderErrorCode;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailRenderingException;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailNotificationService;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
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
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 18: Premium Minimal Email Design System, Accessible Templates, Localization & Rendering Engine Suite")
class Module18EmailDesignSystemAndRenderingEngineTest {

    private static final String TEST_JWT_SECRET =
            "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private static final String TEST_INTERNAL_KEY =
            "internal-service-secret-key-min-32-chars-long";

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EmailTemplateRenderingEngine renderingEngine;

    @Autowired
    private EmailNotificationService emailNotificationService;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        deliveryRecordRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    @DisplayName("1. Design System Tokens meet WCAG 2.1 AA contrast ratio (>= 4.5:1) across all text/surface pairs")
    void designSystemTokensMeetWcagAaContrastThresholds() {
        double headerContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_HEADER_TEXT, EmailDesignTokens.COLOR_SURFACE_BG);
        double bodyContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_BODY_TEXT, EmailDesignTokens.COLOR_SURFACE_BG);
        double mutedContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_MUTED_TEXT, EmailDesignTokens.COLOR_SURFACE_BG);
        double ctaContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_PRIMARY_CTA_TEXT, EmailDesignTokens.COLOR_PRIMARY_CTA_BG);
        double linkContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_LINK_TEXT, EmailDesignTokens.COLOR_SURFACE_BG);
        double successBadgeContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_SUCCESS_TEXT, EmailDesignTokens.COLOR_SUCCESS_BG);
        double warningBadgeContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_WARNING_TEXT, EmailDesignTokens.COLOR_WARNING_BG);
        double dangerBadgeContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_DANGER_TEXT, EmailDesignTokens.COLOR_DANGER_BG);
        double infoBadgeContrast = EmailDesignTokens.calculateContrastRatio(
                EmailDesignTokens.COLOR_INFO_TEXT, EmailDesignTokens.COLOR_INFO_BG);

        assertThat(headerContrast).isGreaterThanOrEqualTo(15.0);
        assertThat(bodyContrast).isGreaterThanOrEqualTo(12.0);
        assertThat(mutedContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(ctaContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(linkContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(successBadgeContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(warningBadgeContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(dangerBadgeContrast).isGreaterThanOrEqualTo(4.5);
        assertThat(infoBadgeContrast).isGreaterThanOrEqualTo(4.5);
    }

    @Test
    @DisplayName("2. All NotificationType values map deterministically to registered Module 18 canonical templates")
    void allNotificationTypesMapToCanonicalTemplates() {
        for (NotificationType type : NotificationType.values()) {
            String templateId = renderingEngine.resolveTemplateIdForType(type);
            assertThat(renderingEngine.getTemplateRegistry()).containsKey(templateId);

            Notification notification = Notification.builder()
                    .id(100L)
                    .userId(42L)
                    .type(type)
                    .priority(NotificationPriority.NORMAL)
                    .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                    .title("Update for " + type.name())
                    .message("Detailed status notification for " + type.name())
                    .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(900L)
                    .build();

            EmailRenderResult r1 = renderingEngine.renderForNotification(notification, "en");
            EmailRenderResult r2 = renderingEngine.renderForNotification(notification, "en");

            // Deterministic output guarantee: identical inputs produce identical SHA-256 and markup
            assertThat(r1.getContentSha256()).isEqualTo(r2.getContentSha256());
            assertThat(r1.getHtmlBody()).isEqualTo(r2.getHtmlBody());
            assertThat(r1.getPlainTextBody()).isEqualTo(r2.getPlainTextBody());
            assertThat(r1.getHtmlBody()).contains("<!DOCTYPE html>");
            assertThat(r1.getHtmlBody()).contains("role=\"presentation\"");
            assertThat(r1.getPlainTextBody()).contains("HIRRAPP");
        }
    }

    @Test
    @DisplayName("3. Reusable components render accessible HTML5 structure, non-color-only status badge, metadata panel, and visible fallback link")
    void reusableComponentsRenderAccessibleHtmlAndStructuredPlainText() {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("Company", "Acme Robotics");
        metadata.put("Role", "Principal Distributed Systems Architect");
        metadata.put("Format", "Live Architecture Review");

        EmailRenderRequest request = EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE)
                .templateVersion("v1")
                .locale("en")
                .timeZone("UTC")
                .recipientName("Dr. Maya Lin")
                .subject("Interview Confirmed: Principal Distributed Systems Architect")
                .title("Your Technical Interview is Confirmed")
                .message("Your panel interview with Acme Robotics has been scheduled.")
                .statusBadgeLabel("Confirmed")
                .statusBadgeTone("SUCCESS")
                .metadataItems(metadata)
                .primaryCtaLabel("Join Interview Room")
                .primaryCtaUrl("https://app.hirrapp.com/candidate/interviews/774")
                .secondaryLinkLabel("Reschedule Request")
                .secondaryLinkUrl("/candidate/interviews/774/reschedule")
                .referenceCode("INT-774")
                .eventTimestamp(Instant.parse("2026-11-15T14:30:00Z"))
                .build();

        EmailRenderResult result = renderingEngine.render(request);

        assertThat(result.getComponentsUsed()).contains(
                "shell-container", "brand-header", "heading-block", "body-copy",
                "status-badge", "metadata-panel", "primary-cta-button", "secondary-link",
                "divider", "purpose-aware-footer"
        );
        // Non-color-only status indicator: symbol + text
        assertThat(result.getHtmlBody()).contains("[OK] Confirmed");
        assertThat(result.getPlainTextBody()).contains("[[OK] Confirmed]");
        // Metadata key-value panel in both HTML and plain text
        assertThat(result.getHtmlBody()).contains("Acme Robotics");
        assertThat(result.getHtmlBody()).contains("Principal Distributed Systems Architect");
        assertThat(result.getPlainTextBody()).contains("* Company: Acme Robotics");
        // Visible fallback URL for email clients that block button styling
        assertThat(result.getHtmlBody()).contains("https://app.hirrapp.com/candidate/interviews/774");
        assertThat(result.getPlainTextBody()).contains("Join Interview Room: https://app.hirrapp.com/candidate/interviews/774");
        assertThat(result.getPlainTextBody()).contains("Reschedule Request: https://app.hirrapp.com/candidate/interviews/774/reschedule");
        assertThat(result.getPlainTextBody()).contains("Reference: INT-774");
    }

    @Test
    @DisplayName("4. Purpose-aware footer omits unsubscribe links on ESSENTIAL_SECURITY_AND_COMPLIANCE and includes them on optional/transactional emails")
    void purposeAwareFooterEnforcesComplianceRules() {
        EmailRenderResult securityEmail = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_SECURITY_ALERT)
                .title("Critical Verification Action Required")
                .message("Immediate compliance verification action is required on your company profile.")
                .communicationPurpose(CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE)
                .build());

        assertThat(securityEmail.isIncludesUnsubscribeFooter()).isFalse();
        assertThat(securityEmail.getHtmlBody()).doesNotContain("unsubscribe=true");
        assertThat(securityEmail.getHtmlBody()).contains("cannot be unsubscribed from");
        assertThat(securityEmail.getPlainTextBody()).contains("cannot be unsubscribed from");

        EmailRenderResult transactionalEmail = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE)
                .title("Application Status Updated")
                .message("Your application moved to the technical screening stage.")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .build());

        assertThat(transactionalEmail.isIncludesUnsubscribeFooter()).isTrue();
        assertThat(transactionalEmail.getHtmlBody()).contains("unsubscribe=true");
        assertThat(transactionalEmail.getHtmlBody()).contains("Manage notification preferences");
        assertThat(transactionalEmail.getPlainTextBody()).contains("Manage notification preferences:");
    }

    @Test
    @DisplayName("5. Variable validation rejects missing required variables, unresolved placeholders, unknown templates, and unsupported versions")
    void variableValidationRejectsInvalidRequestsExplicitly() {
        // Missing required title
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .message("Body without title")
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE));

        // Unresolved {{placeholder}} in message
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .title("Hello")
                .message("Welcome {{candidateName}} to the platform")
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.INVALID_VARIABLE_VALUE));

        // Unknown template ID
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId("tpl-non-existent-v99")
                .title("Hello")
                .message("World")
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.UNKNOWN_TEMPLATE));

        // Unsupported template version
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .templateVersion("v99")
                .title("Hello")
                .message("World")
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.UNSUPPORTED_VERSION));
    }

    @Test
    @DisplayName("6. Security: HTML/attribute XSS payloads are escaped, raw HTML variables are rejected, and leaked secrets/JWTs are redacted")
    void securityEscapesHtmlAndRejectsRawMarkupAndRedactsSecrets() {
        EmailRenderResult escaped = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .recipientName("<script>alert('xss')</script>")
                .title("Alert \"onclick=\"steal()\" <img src=x onerror=alert(1)>")
                .message(" Body with <b>bold</b> & 'single' quotes and Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig123 and api_key=sk_live_999888777 ")
                .build());

        assertThat(escaped.getHtmlBody()).doesNotContain("<script>");
        assertThat(escaped.getHtmlBody()).doesNotContain("<img src=x");
        assertThat(escaped.getHtmlBody()).contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;");
        assertThat(escaped.getHtmlBody()).contains("[REDACTED_TOKEN]");
        assertThat(escaped.getHtmlBody()).contains("api_key=[REDACTED_SECRET]");
        assertThat(escaped.getHtmlBody()).doesNotContain("sk_live_999888777");

        // Legacy monolith vulnerability regression check: variables ending in 'Html' or 'rawContent' must be rejected!
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .title("Safe Title")
                .message("Safe Message")
                .variables(Map.of("customBodyHtml", "<iframe src='https://evil.example'></iframe>"))
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.UNTRUSTED_MARKUP_REJECTED));
    }

    @Test
    @DisplayName("7. URL validation rejects javascript:, data:, vbscript:, protocol-relative //, and untrusted external redirect hosts")
    void urlValidationBlocksUnsafeSchemesAndUntrustedHosts() {
        List<String> maliciousUrls = List.of(
                "javascript:alert(document.cookie)",
                "JAVASCRIPT:evil()",
                "data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==",
                "vbscript:msgbox(1)",
                "file:///etc/passwd",
                "//evil-phishing.example.com/login",
                "https://evil-phishing.example.com/steal-token",
                "https://app.hirrapp.com/path\r\nX-Injected: true"
        );

        for (String unsafeUrl : maliciousUrls) {
            assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                    .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                    .title("Action")
                    .message("Click below")
                    .primaryCtaUrl(unsafeUrl)
                    .build()))
                    .as("Expected URL '%s' to be rejected", unsafeUrl)
                    .isInstanceOf(EmailRenderingException.class)
                    .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                            .isEqualTo(EmailRenderErrorCode.UNSAFE_URL_REJECTED));
        }
    }

    @Test
    @DisplayName("8. Subject header validation blocks CR/LF injection and bounds overlong subjects to <= 180 characters")
    void subjectValidationBlocksCrLfInjectionAndBoundsLength() {
        assertThatThrownBy(() -> renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .subject("Legit Subject\r\nBcc: attacker@evil.example.com")
                .title("Title")
                .message("Message")
                .build()))
                .isInstanceOf(EmailRenderingException.class)
                .satisfies(ex -> assertThat(((EmailRenderingException) ex).getErrorCode())
                        .isEqualTo(EmailRenderErrorCode.HEADER_INJECTION_DETECTED));

        String longSubject = "A".repeat(240);
        EmailRenderResult bounded = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .subject(longSubject)
                .title("Title")
                .message("Message")
                .build());

        assertThat(bounded.getSubject()).hasSize(EmailTemplateRenderingEngine.MAX_SUBJECT_LENGTH);
        assertThat(bounded.getSubject()).endsWith("...");
    }

    @Test
    @DisplayName("9. Localization & RTL support renders en, es, fr, de, hi, ar (dir=rtl) and applies deterministic fallback")
    void localizationAndRtlAndDeterministicFallbackWorkCorrectly() {
        // Arabic RTL
        EmailRenderResult arabicResult = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW)
                .locale("ar-AE")
                .title("تحديث حالة التحقق")
                .message("تمت الموافقة على المرحلة الأولى من التحقق.")
                .build());

        assertThat(arabicResult.getResolvedLocale()).isEqualTo("ar");
        assertThat(arabicResult.isLocaleFallbackApplied()).isTrue();
        assertThat(arabicResult.getTextDirection()).isEqualTo("rtl");
        assertThat(arabicResult.getHtmlBody()).contains("lang=\"ar\" dir=\"rtl\"");
        assertThat(arabicResult.getHtmlBody()).contains("text-align:right");

        // Spanish regional -> es
        EmailRenderResult spanishResult = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE)
                .locale("es-MX")
                .title("Actualizacion de solicitud")
                .message("Su solicitud ha avanzado.")
                .build());

        assertThat(spanishResult.getResolvedLocale()).isEqualTo("es");
        assertThat(spanishResult.isLocaleFallbackApplied()).isTrue();
        assertThat(spanishResult.getTextDirection()).isEqualTo("ltr");
        assertThat(spanishResult.getHtmlBody()).contains("Administrar preferencias de notificaciones");

        // Unsupported locale -> deterministic fallback to 'en'
        EmailRenderResult fallbackResult = renderingEngine.render(EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .locale("ja-JP")
                .title("Platform Update")
                .message("Your settings were updated.")
                .build());

        assertThat(fallbackResult.getResolvedLocale()).isEqualTo("en");
        assertThat(fallbackResult.isLocaleFallbackApplied()).isTrue();
        assertThat(fallbackResult.getTextDirection()).isEqualTo("ltr");
    }

    @Test
    @DisplayName("10. EmailNotificationService dispatches notifications using Module 18 rendering engine")
    void emailNotificationServiceIntegratesWithRenderingEngine() {
        Notification saved = notificationRepository.save(Notification.builder()
                .userId(501L)
                .tenantId(10L)
                .type(NotificationType.INTERVIEW_CREATED)
                .priority(NotificationPriority.HIGH)
                .lifecycleStatus(NotificationLifecycleStatus.ACCEPTED)
                .title("Interview Scheduled: Senior Backend Engineer")
                .message("Your interview is scheduled for Monday at 10:00 UTC.")
                .relatedResourceType(RelatedResourceType.INTERVIEW)
                .relatedResourceId(88L)
                .idempotencyKey("m18-email-dispatch-test-1")
                .build());

        NotificationDeliveryRecord record = emailNotificationService.dispatchEmail(
                501L, "candidate@example.com", saved);

        assertThat(record).isNotNull();
        assertThat(record.getStatus()).isEqualTo(NotificationDeliveryRecord.DeliveryStatus.DELIVERED);
        assertThat(record.getChannel()).isEqualTo(NotificationChannel.EMAIL);
        assertThat(record.getSubject()).isEqualTo("Interview Scheduled: Senior Backend Engineer");
    }

    @Test
    @DisplayName("11. Admin & Internal Email Design System preview endpoints return tokens, templates, and side-effect-free previews")
    void adminAndInternalPreviewEndpointsOperateWithZeroDeliverySideEffects() throws Exception {
        String adminToken = generateJwtToken(1L, "superadmin@hirrapp.com", "SUPERADMIN", null);

        // 1. GET /api/v1/admin/email-design-system/tokens
        mockMvc.perform(get("/api/v1/admin/email-design-system/tokens")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.maxContainerWidthPx").value(600))
                .andExpect(jsonPath("$.data.wcagContrastRatios.mutedOnSurface").exists());

        // 2. GET /api/v1/admin/email-design-system/templates
        mockMvc.perform(get("/api/v1/admin/email-design-system/templates")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.templateCount").value(7));

        // 3. POST /api/v1/admin/email-design-system/preview
        EmailRenderRequest previewReq = EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_COMPANY_INVITATION)
                .locale("fr")
                .recipientName("Claire")
                .title("Invitation a rejoindre l'equipe")
                .message("Vous avez ete invite a rejoindre l'espace entreprise.")
                .primaryCtaLabel("Accepter l'invitation")
                .primaryCtaUrl("/app/invitations/accept")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-design-system/preview")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.resolvedLocale").value("fr"))
                .andExpect(jsonPath("$.data.templateId").value(EmailTemplateRenderingEngine.TPL_COMPANY_INVITATION));

        // 4. POST /internal/v1/notifications/email-render-preview
        mockMvc.perform(post("/internal/v1/notifications/email-render-preview")
                        .header("X-Internal-Service-Key", TEST_INTERNAL_KEY)
                        .header("X-Internal-Service-Name", "hyrrapp-recruitment-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.contentSha256").isNotEmpty());

        // Verify zero delivery records were persisted by preview calls
        assertThat(deliveryRecordRepository.count()).isZero();
    }

    @Test
    @DisplayName("12. Preview endpoint returns structured 400 error code when unsafe URL or missing variable is submitted")
    void previewEndpointReturnsStructured400OnValidationOrSecurityFailure() throws Exception {
        String adminToken = generateJwtToken(1L, "superadmin@hirrapp.com", "SUPERADMIN", null);

        EmailRenderRequest badUrlReq = EmailRenderRequest.builder()
                .templateId(EmailTemplateRenderingEngine.TPL_GENERAL_NOTICE)
                .title("Test")
                .message("Test body")
                .primaryCtaUrl("javascript:alert(1)")
                .build();

        mockMvc.perform(post("/api/v1/admin/email-design-system/preview")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badUrlReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNSAFE_URL_REJECTED"))
                .andExpect(jsonPath("$.data.errorCode").value("UNSAFE_URL_REJECTED"));
    }

    private String generateJwtToken(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_JWT_SECRET.getBytes(StandardCharsets.UTF_8));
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
}
