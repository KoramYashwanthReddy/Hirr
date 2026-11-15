package com.hyrrapp.modules.support.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.notification.dto.*;
import com.hyrrapp.modules.support.notification.entity.*;
import com.hyrrapp.modules.support.notification.repository.*;
import com.hyrrapp.modules.support.notification.service.*;
import com.hyrrapp.modules.support.notification.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationGovernanceServiceTest {

    @Mock
    private NotificationTemplateRepository templateRepository;

    @Mock
    private NotificationTemplateVersionRepository versionRepository;

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @Mock
    private NotificationPolicyRepository policyRepository;

    @Mock
    private NotificationRecordRepository recordRepository;

    @Mock
    private NotificationDeliveryRepository deliveryRepository;

    @Mock
    private NotificationAuditEventRepository auditEventRepository;

    @Mock
    private com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService authorizationService;

    private TemplateRenderingEngine renderingEngine;
    private ObjectMapper objectMapper;

    private NotificationTemplateServiceImpl templateService;
    private NotificationPreferenceServiceImpl preferenceService;
    private NotificationDispatchServiceImpl dispatchService;
    private SupportSecurityEvaluator securityEvaluator;

    @BeforeEach
    void setUp() {
        renderingEngine = new TemplateRenderingEngine();
        objectMapper = new ObjectMapper();

        templateService = new NotificationTemplateServiceImpl(
                templateRepository,
                versionRepository,
                auditEventRepository,
                renderingEngine,
                objectMapper
        );

        preferenceService = new NotificationPreferenceServiceImpl(
                preferenceRepository,
                policyRepository
        );

        dispatchService = new NotificationDispatchServiceImpl(
                recordRepository,
                deliveryRepository,
                templateRepository,
                preferenceService,
                renderingEngine
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);
    }

    @Test
    @DisplayName("Rendering Engine: Safe interpolation and HTML escaping")
    void testTemplateRenderingEngine_SafeInterpolationAndHtmlEscaping() {
        String template = "Hello {{recipientName}}, ticket {{ticketReference}} has update: {{ticketSubject}}";
        Map<String, Object> vars = Map.of(
                "recipientName", "Alice & Bob",
                "ticketReference", "TCK-101",
                "ticketSubject", "<script>alert('xss')</script> & 'quotes'"
        );

        String result = renderingEngine.render(template, vars);

        assertTrue(result.contains("Alice &amp; Bob"));
        assertTrue(result.contains("TCK-101"));
        assertFalse(result.contains("<script>"));
        assertTrue(result.contains("&amp; &#39;quotes&#39;"));
    }

    @Test
    @DisplayName("Rendering Engine: Strips dangerous URI schemes and script tags")
    void testTemplateRenderingEngine_ScriptStrippingAndDangerousSchemes() {
        String template = "<script>stealCookies();</script>Click here: javascript:alert(1) for info.";
        String result = renderingEngine.render(template, Collections.emptyMap());

        assertFalse(result.contains("<script>"));
        assertFalse(result.contains("stealCookies()"));
        assertFalse(result.contains("javascript:alert(1)"));
        assertTrue(result.contains("[blocked-uri]"));
    }

    @Test
    @DisplayName("Rendering Engine: Validates template variables against allowlist")
    void testTemplateRenderingEngine_VariableValidation() {
        String template = "Ticket {{ticketReference}} with unauthorized {{unauthorizedField}}";
        List<String> violations = renderingEngine.validateVariables(template, List.of("ticketReference"));

        assertEquals(1, violations.size());
        assertTrue(violations.get(0).contains("unauthorizedField"));
    }

    @Test
    @DisplayName("Template Service: Create draft and publish immutable version")
    void testNotificationTemplateService_CreateAndPublishVersionSnapshot() {
        CreateTemplateRequest req = CreateTemplateRequest.builder()
                .templateKey("NOTIF-CUSTOM-1")
                .name("Custom Event")
                .category("TICKET_LIFECYCLE")
                .subjectTemplate("Notice: {{ticketReference}}")
                .titleTemplate("Ticket Update")
                .bodyTemplate("Details for {{ticketReference}}")
                .variableSchema(List.of("ticketReference"))
                .build();

        when(templateRepository.findByTemplateKey("NOTIF-CUSTOM-1")).thenReturn(Optional.empty());
        when(templateRepository.save(any(NotificationTemplateEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationTemplateDto created = templateService.createTemplate(req, "test-author@example.com");

        assertNotNull(created.getTemplateId());
        assertEquals("DRAFT", created.getStatus());
        assertEquals(1, created.getVersion());

        // Now publish
        NotificationTemplateEntity entity = NotificationTemplateEntity.builder()
                .templateId(created.getTemplateId())
                .templateKey("NOTIF-CUSTOM-1")
                .name("Custom Event")
                .category("TICKET_LIFECYCLE")
                .channel("MULTI_CHANNEL")
                .subjectTemplate("Notice: {{ticketReference}}")
                .titleTemplate("Ticket Update")
                .bodyTemplate("Details for {{ticketReference}}")
                .status("DRAFT")
                .version(1)
                .build();

        when(templateRepository.findById(created.getTemplateId())).thenReturn(Optional.of(entity));
        when(versionRepository.findByTemplateIdOrderByVersionNumberDesc(created.getTemplateId())).thenReturn(Collections.emptyList());

        NotificationTemplateDto published = templateService.publishTemplate(created.getTemplateId(),
                new PublishTemplateRequest("First publication"), "test-publisher@example.com");

        assertEquals("PUBLISHED", published.getStatus());
        assertEquals(2, published.getVersion());
        verify(versionRepository, times(1)).save(any(NotificationTemplateVersionEntity.class));
    }

    @Test
    @DisplayName("Template Service: Preview generates safe rendered output")
    void testNotificationTemplateService_Preview() {
        TemplatePreviewRequest req = TemplatePreviewRequest.builder()
                .subjectTemplate("Subject {{ticketReference}}")
                .titleTemplate("Title {{ticketReference}}")
                .bodyTemplate("Body for {{recipientName}} on {{ticketReference}}")
                .sampleVariables(Map.of("ticketReference", "TCK-550", "recipientName", "Sarah"))
                .build();

        TemplatePreviewResponse preview = templateService.previewTemplate(req);

        assertTrue(preview.isValid());
        assertEquals("Subject TCK-550", preview.getRenderedSubject());
        assertEquals("Title TCK-550", preview.getRenderedTitle());
        assertEquals("Body for Sarah on TCK-550", preview.getRenderedBody());
    }

    @Test
    @DisplayName("Preferences: Mandatory categories cannot be suppressed by user")
    void testNotificationPreferenceService_MandatoryCategoryCannotBeSuppressed() {
        Long userId = 42L;
        String category = "SECURITY_COMPLIANCE";

        NotificationPreferenceEntity existingPref = NotificationPreferenceEntity.builder()
                .preferenceId("SNP-101")
                .userId(userId)
                .category(category)
                .channelInApp(true)
                .channelEmail(true)
                .build();

        when(preferenceRepository.findByUserIdAndCategory(userId, category)).thenReturn(Optional.of(existingPref));

        UpdatePreferenceRequest suppressInApp = UpdatePreferenceRequest.builder()
                .category(category)
                .channelInApp(false)
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                preferenceService.updatePreference(userId, suppressInApp));
    }

    @Test
    @DisplayName("Preferences: Quiet hours calculation across overnight boundary")
    void testNotificationPreferenceService_QuietHoursEvaluation() {
        NotificationPreferenceEntity pref = NotificationPreferenceEntity.builder()
                .quietHoursEnabled(true)
                .quietHoursStart(LocalTime.of(22, 0))
                .quietHoursEnd(LocalTime.of(7, 0))
                .timezone("UTC")
                .build();

        // 23:30 UTC -> inside quiet hours
        Instant night = ZonedDateTime.of(2026, 11, 15, 23, 30, 0, 0, ZoneId.of("UTC")).toInstant();
        assertTrue(preferenceService.isQuietHoursActive(pref, night));

        // 03:00 UTC -> inside quiet hours
        Instant earlyMorning = ZonedDateTime.of(2026, 11, 15, 3, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertTrue(preferenceService.isQuietHoursActive(pref, earlyMorning));

        // 14:00 UTC -> outside quiet hours
        Instant afternoon = ZonedDateTime.of(2026, 11, 15, 14, 0, 0, 0, ZoneId.of("UTC")).toInstant();
        assertFalse(preferenceService.isQuietHoursActive(pref, afternoon));
    }

    @Test
    @DisplayName("Dispatch Service: Dispatches both In-App and Email successfully")
    void testNotificationDispatchService_InAppAndEmailDelivered() {
        Long recipientId = 99L;
        String email = "recipient@example.com";

        DispatchNotificationRequest request = DispatchNotificationRequest.builder()
                .recipientId(recipientId)
                .recipientEmail(email)
                .category("TICKET_LIFECYCLE")
                .title("Ticket Updated")
                .content("Your ticket has been updated.")
                .build();

        NotificationPreferenceEntity pref = NotificationPreferenceEntity.builder()
                .preferenceId("SNP-1")
                .userId(recipientId)
                .category("TICKET_LIFECYCLE")
                .channelInApp(true)
                .channelEmail(true)
                .quietHoursEnabled(false)
                .build();

        when(preferenceRepository.findByUserIdAndCategory(recipientId, "TICKET_LIFECYCLE")).thenReturn(Optional.of(pref));
        when(recordRepository.save(any(NotificationRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.save(any(NotificationDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationRecordDto dto = dispatchService.dispatchNotification(request);

        assertNotNull(dto.getRecordId());
        assertEquals("DISPATCHED", dto.getStatus());
        assertEquals(2, dto.getDeliveries().size());

        boolean hasInApp = dto.getDeliveries().stream().anyMatch(d -> "IN_APP".equals(d.getChannel()) && "DELIVERED".equals(d.getStatus()));
        boolean hasEmail = dto.getDeliveries().stream().anyMatch(d -> "EMAIL".equals(d.getChannel()) && "DELIVERED".equals(d.getStatus()));
        assertTrue(hasInApp, "In-App must be delivered");
        assertTrue(hasEmail, "Email must be delivered");
    }

    @Test
    @DisplayName("Dispatch Service: Missing recipient email records FAILED delivery")
    void testNotificationDispatchService_MissingEmailFailsChannel() {
        Long recipientId = 100L;

        DispatchNotificationRequest request = DispatchNotificationRequest.builder()
                .recipientId(recipientId)
                .recipientEmail(null) // missing
                .category("TICKET_LIFECYCLE")
                .title("Alert")
                .content("Notice")
                .build();

        NotificationPreferenceEntity pref = NotificationPreferenceEntity.builder()
                .preferenceId("SNP-2")
                .userId(recipientId)
                .category("TICKET_LIFECYCLE")
                .channelInApp(true)
                .channelEmail(true)
                .quietHoursEnabled(false)
                .build();

        when(preferenceRepository.findByUserIdAndCategory(recipientId, "TICKET_LIFECYCLE")).thenReturn(Optional.of(pref));
        when(recordRepository.save(any(NotificationRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.save(any(NotificationDeliveryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationRecordDto dto = dispatchService.dispatchNotification(request);

        Optional<NotificationDeliveryDto> emailDelivery = dto.getDeliveries().stream()
                .filter(d -> "EMAIL".equals(d.getChannel()))
                .findFirst();

        assertTrue(emailDelivery.isPresent());
        assertEquals("FAILED", emailDelivery.get().getStatus());
        assertEquals("INVALID_RECIPIENT", emailDelivery.get().getFailureCategory());
    }

    @Test
    @DisplayName("Dispatch Service: Recipient mark-as-read updates status and prevents unauthorized access")
    void testNotificationDispatchService_RecipientInboxMarkReadAndSecurity() {
        Long recipientId = 77L;
        String recordId = "SNR-TEST-001";

        NotificationRecordEntity record = NotificationRecordEntity.builder()
                .recordId(recordId)
                .recipientId(recipientId)
                .category("TICKET_LIFECYCLE")
                .title("Test")
                .content("Content")
                .isRead(false)
                .build();

        when(recordRepository.findById(recordId)).thenReturn(Optional.of(record));
        when(recordRepository.save(any(NotificationRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(deliveryRepository.findByNotificationRecordId(recordId)).thenReturn(Collections.emptyList());

        NotificationRecordDto updated = dispatchService.markAsRead(recordId, recipientId);
        assertTrue(updated.getIsRead());
        assertNotNull(updated.getReadAt());

        // Unauthorized user attempts to mark as read
        assertThrows(SecurityException.class, () ->
                dispatchService.markAsRead(recordId, 999L));
    }

    @Test
    @DisplayName("Security Evaluator: Auditor Zero-Mutation Guard blocks mutations")
    void testAuditorZeroMutationGuard_BlocksMutations() {
        UserPrincipal auditorPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("auditor@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        assertFalse(securityEvaluator.canManageNotificationTemplates(auditorPrincipal),
                "Auditor must not be able to manage notification templates");
        assertFalse(securityEvaluator.canPublishNotificationTemplate(auditorPrincipal),
                "Auditor must not be able to publish notification templates");
        assertFalse(securityEvaluator.canManageNotificationPolicies(auditorPrincipal),
                "Auditor must not be able to manage notification policies");
        assertFalse(securityEvaluator.canDispatchNotifications(auditorPrincipal),
                "Auditor must not be able to dispatch notifications");

        // Auditor CAN view delivery governance
        assertTrue(securityEvaluator.canViewDeliveryGovernance(auditorPrincipal),
                "Auditor must be able to view delivery governance");
    }

    @Test
    @DisplayName("Security Evaluator: Admin role permits template management and publication")
    void testSecurityEvaluator_AdminPermitted() {
        UserPrincipal adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_ADMIN")))
                .build();

        assertTrue(securityEvaluator.canManageNotificationTemplates(adminPrincipal));
        assertTrue(securityEvaluator.canPublishNotificationTemplate(adminPrincipal));
        assertTrue(securityEvaluator.canManageNotificationPolicies(adminPrincipal));
        assertTrue(securityEvaluator.canDispatchNotifications(adminPrincipal));
        assertTrue(securityEvaluator.canViewDeliveryGovernance(adminPrincipal));
    }
}
