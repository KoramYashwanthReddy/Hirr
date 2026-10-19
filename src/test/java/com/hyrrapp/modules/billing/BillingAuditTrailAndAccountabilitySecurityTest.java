package com.hyrrapp.modules.billing;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.billing.audit.*;
import com.hyrrapp.modules.billing.audit.dto.*;
import com.hyrrapp.modules.billing.controller.BillingAccountController;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 43: Billing Audit Trail & Administrative Accountability Engine Test Suite")
public class BillingAuditTrailAndAccountabilitySecurityTest {

    @Mock
    private BillingAuditLogRepository auditLogRepository;

    @Mock
    private AuditIntegrityRunRepository integrityRunRepository;

    @Mock
    private DomainEventPublisher domainEventPublisher;

    @Mock
    private BillingOwnershipGuard ownershipGuard;

    @Mock
    private BillingAccountService billingAccountService;

    private AuditIntegrityServiceImpl auditIntegrityService;
    private BillingAuditTrailServiceImpl auditTrailService;
    private SuperAdminBillingAuditController adminAuditController;
    private BillingAccountController billingAccountController;

    @BeforeEach
    void setUp() {
        auditIntegrityService = new AuditIntegrityServiceImpl(auditLogRepository, integrityRunRepository);
        auditTrailService = new BillingAuditTrailServiceImpl(auditLogRepository, auditIntegrityService);
        auditTrailService.setDomainEventPublisher(domainEventPublisher);

        adminAuditController = new SuperAdminBillingAuditController(auditTrailService, auditIntegrityService);
        billingAccountController = new BillingAccountController(billingAccountService, ownershipGuard, auditTrailService);

        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("1. Event Construction, Actor Attribution & Redaction")
    class EventConstructionAndRedactionTests {

        @Test
        @DisplayName("Should derive trusted actor context and automatically redact sensitive secrets")
        void testRecordAuditEventWithActorContextAndSecretRedaction() {
            SecurityContext securityContext = mock(SecurityContext.class);
            Authentication auth = new UsernamePasswordAuthenticationToken(
                    "finance_admin@hyrrapp.com",
                    "n/a",
                    List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
            );
            when(securityContext.getAuthentication()).thenReturn(auth);
            SecurityContextHolder.setContext(securityContext);

            when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> {
                BillingAuditLogEntity e = i.getArgument(0);
                e.setId(101L);
                return e;
            });

            BillingAuditEventRequest request = BillingAuditEventRequest.builder()
                    .action("UPDATE_PAYMENT_CONFIG")
                    .eventCategory(AuditEventCategory.SECURITY)
                    .targetEntity("GATEWAY_SETTING")
                    .targetEntityId("razorpay_key")
                    .safeSummary("Updated webhook_secret: live_secret_xyz123 and token: myBearerToken999")
                    .diffJson("{\"key_secret\":\"super_secret_value\",\"currency\":\"INR\"}")
                    .metadataJson("{\"client_secret\":\"super_top_secret\",\"cvv\":\"123\"}")
                    .reason("Rotating access_token: tok_secret_123 for annual PCI rotation")
                    .build();

            BillingAuditLogDto result = auditTrailService.recordEvent(request);

            assertNotNull(result);
            assertEquals("finance_admin@hyrrapp.com", result.getActorEmail());
            assertEquals("ROLE_SUPER_ADMIN", result.getActorRole());

            ArgumentCaptor<BillingAuditLogEntity> captor = ArgumentCaptor.forClass(BillingAuditLogEntity.class);
            verify(auditLogRepository).save(captor.capture());
            BillingAuditLogEntity saved = captor.getValue();

            // Secret Redaction Verification
            assertFalse(saved.getSafeSummary().contains("live_secret_xyz123"));
            assertTrue(saved.getSafeSummary().contains("••••••••"));
            assertFalse(saved.getDiffJson().contains("super_secret_value"));
            assertTrue(saved.getDiffJson().contains("••••••••"));
            assertFalse(saved.getMetadataJson().contains("super_top_secret"));
            assertFalse(saved.getMetadataJson().contains("\"123\""));
            assertTrue(saved.getMetadataJson().contains("••••••••"));
            assertFalse(saved.getReason().contains("tok_secret_123"));
            assertTrue(saved.getReason().contains("annual PCI rotation"));
            assertTrue(saved.getReason().contains("••••••••"));
            assertNotNull(saved.getIntegrityHash());
        }

        @Test
        @DisplayName("Should correctly record diverse actor types (USER, WEBHOOK_PROCESSOR, SCHEDULED_JOB, SYSTEM)")
        void testActorTypeCategorization() {
            when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> {
                BillingAuditLogEntity e = i.getArgument(0);
                e.setId(102L);
                return e;
            });

            // 1. Webhook Processor
            BillingAuditLogDto webhookEvent = auditTrailService.recordEvent(BillingAuditEventRequest.builder()
                    .actorEmail("webhook-processor@internal.hyrrapp.com")
                    .actorRole("SERVICE_ROLE")
                    .actorType(AuditActorType.WEBHOOK_PROCESSOR)
                    .action("WEBHOOK_PAYMENT_VERIFIED")
                    .eventCategory(AuditEventCategory.PAYMENT)
                    .targetEntity("PAYMENT_ORDER")
                    .targetEntityId("PO-8888")
                    .safeSummary("Stripe payment webhook verified")
                    .build());

            assertEquals("WEBHOOK_PROCESSOR", webhookEvent.getActorType());

            // 2. Scheduled Job
            BillingAuditLogDto jobEvent = auditTrailService.recordEvent(BillingAuditEventRequest.builder()
                    .actorEmail("dunning-worker@system.hyrrapp.com")
                    .actorRole("SYSTEM_WORKER")
                    .actorType(AuditActorType.SCHEDULED_JOB)
                    .action("EXECUTE_RENEWAL_DUNNING")
                    .eventCategory(AuditEventCategory.SUBSCRIPTION)
                    .targetEntity("SUBSCRIPTION")
                    .targetEntityId("SUB-999")
                    .safeSummary("Automated dunning evaluation completed")
                    .build());

            assertEquals("SCHEDULED_JOB", jobEvent.getActorType());
        }
    }

    @Nested
    @DisplayName("2. Immutability & Append-Only Guarantees")
    class ImmutabilityTests {

        @Test
        @DisplayName("Should reject updates at JPA entity lifecycle callback (@PreUpdate)")
        void testAuditLogImmutabilityPreUpdate() {
            BillingAuditLogEntity logEntity = BillingAuditLogEntity.builder()
                    .id(1L)
                    .eventId("SEC-AUD-001")
                    .actorEmail("admin@hyrrapp.com")
                    .action("TEST_ACTION")
                    .build();

            // Direct invocation of the @PreUpdate lifecycle guard
            UnsupportedOperationException ex = assertThrows(
                    UnsupportedOperationException.class,
                    logEntity::onPreUpdate
            );
            assertTrue(ex.getMessage().contains("immutable and cannot be updated"));
        }

        @Test
        @DisplayName("Should reject deletions at JPA entity lifecycle callback (@PreRemove)")
        void testAuditLogImmutabilityPreRemove() {
            BillingAuditLogEntity logEntity = BillingAuditLogEntity.builder()
                    .id(2L)
                    .eventId("SEC-AUD-002")
                    .actorEmail("admin@hyrrapp.com")
                    .action("TEST_ACTION")
                    .build();

            // Direct invocation of the @PreRemove lifecycle guard
            UnsupportedOperationException ex = assertThrows(
                    UnsupportedOperationException.class,
                    logEntity::onPreRemove
            );
            assertTrue(ex.getMessage().contains("immutable and cannot be deleted"));
        }
    }

    @Nested
    @DisplayName("3. Tamper-Evident SHA-256 Hash Chain & Integrity Engine")
    class HashChainAndIntegrityTests {

        @Test
        @DisplayName("Should stamp cryptographic integrity hash pointing to previous record hash")
        void testCryptographicHashChainStamping() {
            // Genesis Record
            when(auditLogRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                    .thenReturn(Optional.empty());

            BillingAuditLogEntity genesis = BillingAuditLogEntity.builder()
                    .eventId("SEC-AUD-001")
                    .actorEmail("admin@hyrrapp.com")
                    .action("INIT_BILLING_SETTINGS")
                    .targetEntity("SYSTEM")
                    .targetEntityId("0")
                    .outcome("SUCCESS")
                    .build();

            auditIntegrityService.stampIntegrity(genesis);

            assertEquals(1L, genesis.getChainSequence());
            assertEquals("0000000000000000000000000000000000000000000000000000000000000000", genesis.getPreviousRecordHash());
            assertNotNull(genesis.getIntegrityHash());
            assertEquals(64, genesis.getIntegrityHash().length());

            // Second Record in Chain
            when(auditLogRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                    .thenReturn(Optional.of(genesis));

            BillingAuditLogEntity second = BillingAuditLogEntity.builder()
                    .eventId("SEC-AUD-002")
                    .actorEmail("user@hyrrapp.com")
                    .action("UPGRADE_SUBSCRIPTION")
                    .targetEntity("SUBSCRIPTION")
                    .targetEntityId("SUB-500")
                    .outcome("SUCCESS")
                    .build();

            auditIntegrityService.stampIntegrity(second);

            assertEquals(2L, second.getChainSequence());
            assertEquals(genesis.getIntegrityHash(), second.getPreviousRecordHash());
            assertNotNull(second.getIntegrityHash());
            assertNotEquals(genesis.getIntegrityHash(), second.getIntegrityHash());
        }

        @Test
        @DisplayName("Should successfully verify an untampered hash chain")
        void testIntegrityVerificationSuccessForValidChain() {
            BillingAuditLogEntity rec1 = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(1L)
                    .eventId("EVT-1")
                    .actorEmail("admin@hyrrapp.com")
                    .action("ACTION_1")
                    .targetEntity("PLAN")
                    .targetEntityId("P-1")
                    .outcome("SUCCESS")
                    .previousRecordHash("0000000000000000000000000000000000000000000000000000000000000000")
                    .build();
            rec1.setIntegrityHash(auditIntegrityService.computeRecordHash(rec1, rec1.getPreviousRecordHash()));

            BillingAuditLogEntity rec2 = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(2L)
                    .eventId("EVT-2")
                    .actorEmail("admin@hyrrapp.com")
                    .action("ACTION_2")
                    .targetEntity("PLAN")
                    .targetEntityId("P-2")
                    .outcome("SUCCESS")
                    .previousRecordHash(rec1.getIntegrityHash())
                    .build();
            rec2.setIntegrityHash(auditIntegrityService.computeRecordHash(rec2, rec2.getPreviousRecordHash()));

            when(auditLogRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                    .thenReturn(Optional.of(rec2));
            when(auditLogRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc("GLOBAL", 1L, 2L))
                    .thenReturn(List.of(rec1, rec2));

            AuditIntegrityVerificationRequest request = AuditIntegrityVerificationRequest.builder()
                    .partitionKey("GLOBAL")
                    .maxRecords(100L)
                    .build();

            Authentication auth = new UsernamePasswordAuthenticationToken("auditor@hyrrapp.com", "n/a");
            AuditIntegrityVerificationResultDto result = auditIntegrityService.verifyIntegrity(request, auth);

            assertNotNull(result);
            assertEquals(AuditIntegrityStatus.VERIFIED, result.getStatus());
            assertEquals(2L, result.getRecordsChecked());
            assertNull(result.getMismatchedEventId());
            verify(integrityRunRepository, times(1)).save(any(AuditIntegrityRunEntity.class));
        }

        @Test
        @DisplayName("Should detect payload tampering when record fields are altered in database")
        void testTamperDetectionPayloadModification() {
            BillingAuditLogEntity rec1 = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(1L)
                    .eventId("EVT-1")
                    .actorEmail("admin@hyrrapp.com")
                    .action("ACTUAL_ACTION")
                    .targetEntity("PLAN")
                    .targetEntityId("P-1")
                    .outcome("SUCCESS")
                    .previousRecordHash("0000000000000000000000000000000000000000000000000000000000000000")
                    .build();
            rec1.setIntegrityHash(auditIntegrityService.computeRecordHash(rec1, rec1.getPreviousRecordHash()));

            // Tamper: Attacker secretly changes action from ACTUAL_ACTION to FRAUDULENT_ACTION in DB without recomputing hash
            rec1.setAction("FRAUDULENT_ACTION");

            when(auditLogRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                    .thenReturn(Optional.of(rec1));
            when(auditLogRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc("GLOBAL", 1L, 1L))
                    .thenReturn(List.of(rec1));

            AuditIntegrityVerificationResultDto result = auditIntegrityService.verifyIntegrity(
                    AuditIntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(),
                    new UsernamePasswordAuthenticationToken("admin@hyrrapp.com", "n/a")
            );

            assertNotNull(result);
            assertEquals(AuditIntegrityStatus.TAMPER_DETECTED, result.getStatus());
            assertEquals("EVT-1", result.getMismatchedEventId());
            assertTrue(result.getMismatchDetails().contains("Payload tampering"));
        }

        @Test
        @DisplayName("Should detect chain break when previousRecordHash is severed")
        void testTamperDetectionChainBreak() {
            BillingAuditLogEntity rec1 = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(1L)
                    .eventId("EVT-1")
                    .actorEmail("admin@hyrrapp.com")
                    .action("ACTION_1")
                    .targetEntity("PLAN")
                    .targetEntityId("P-1")
                    .outcome("SUCCESS")
                    .previousRecordHash("0000000000000000000000000000000000000000000000000000000000000000")
                    .build();
            rec1.setIntegrityHash(auditIntegrityService.computeRecordHash(rec1, rec1.getPreviousRecordHash()));

            BillingAuditLogEntity rec2 = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(2L)
                    .eventId("EVT-2")
                    .actorEmail("admin@hyrrapp.com")
                    .action("ACTION_2")
                    .targetEntity("PLAN")
                    .targetEntityId("P-2")
                    .outcome("SUCCESS")
                    .previousRecordHash("INVALID_BROKEN_PREVIOUS_HASH") // Broken link!
                    .build();
            rec2.setIntegrityHash(auditIntegrityService.computeRecordHash(rec2, rec2.getPreviousRecordHash()));

            when(auditLogRepository.findFirstByChainPartitionKeyOrderByChainSequenceDesc("GLOBAL"))
                    .thenReturn(Optional.of(rec2));
            when(auditLogRepository.findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc("GLOBAL", 1L, 2L))
                    .thenReturn(List.of(rec1, rec2));

            AuditIntegrityVerificationResultDto result = auditIntegrityService.verifyIntegrity(
                    AuditIntegrityVerificationRequest.builder().partitionKey("GLOBAL").build(),
                    null
            );

            assertNotNull(result);
            assertEquals(AuditIntegrityStatus.TAMPER_DETECTED, result.getStatus());
            assertEquals("EVT-2", result.getMismatchedEventId());
            assertTrue(result.getMismatchDetails().contains("Chain break at sequence 2"));
        }

        @Test
        @DisplayName("Should verify cryptographic integrity of a single record by eventId")
        void testSingleRecordIntegrityVerification() {
            BillingAuditLogEntity entity = BillingAuditLogEntity.builder()
                    .chainPartitionKey("GLOBAL")
                    .chainSequence(1L)
                    .eventId("SEC-AUD-TEST-SINGLE")
                    .actorEmail("tester@hyrrapp.com")
                    .action("CREATE_INVOICE")
                    .targetEntity("INVOICE")
                    .targetEntityId("INV-500")
                    .outcome("SUCCESS")
                    .previousRecordHash("0000000000000000000000000000000000000000000000000000000000000000")
                    .build();
            entity.setIntegrityHash(auditIntegrityService.computeRecordHash(entity, entity.getPreviousRecordHash()));

            when(auditLogRepository.findByEventId("SEC-AUD-TEST-SINGLE")).thenReturn(Optional.of(entity));

            AuditIntegrityVerificationResultDto validRes = auditIntegrityService.verifyRecordIntegrity("SEC-AUD-TEST-SINGLE");
            assertEquals(AuditIntegrityStatus.VERIFIED, validRes.getStatus());

            // Tamper record
            entity.setOutcome("FAILURE");
            AuditIntegrityVerificationResultDto tamperedRes = auditIntegrityService.verifyRecordIntegrity("SEC-AUD-TEST-SINGLE");
            assertEquals(AuditIntegrityStatus.TAMPER_DETECTED, tamperedRes.getStatus());
        }
    }

    @Nested
    @DisplayName("4. Change Tracking (AuditDiffHelper) & CSV Export Security")
    class DiffAndExportSecurityTests {

        @Test
        @DisplayName("Should generate field-level diff with sensitive field masking and number normalization")
        void testAuditDiffHelperBeforeAndAfter() {
            AuditDiffHelper diff = AuditDiffHelper.builder()
                    .compare("monthlyPrice", new BigDecimal("999.00"), new BigDecimal("1499.00"))
                    .compare("currency", "INR", "INR") // unchanged, omitted
                    .compare("billingInterval", "MONTHLY", "ANNUAL")
                    .compare("webhook_secret", "oldSecret123", "newSecret456"); // sensitive masked

            assertTrue(diff.hasChanges());
            Map<String, AuditDiffHelper.FieldChange> changes = diff.getChanges();

            assertEquals(3, changes.size());
            assertEquals("999.00", changes.get("monthlyPrice").oldVal());
            assertEquals("1499.00", changes.get("monthlyPrice").newVal());
            assertEquals("MONTHLY", changes.get("billingInterval").oldVal());
            assertEquals("ANNUAL", changes.get("billingInterval").newVal());

            // Masked secret fields
            assertEquals("••••••••", changes.get("webhook_secret").oldVal());
            assertEquals("••••••••", changes.get("webhook_secret").newVal());

            String json = diff.buildJson();
            assertTrue(json.contains("\"monthlyPrice\""));
            assertTrue(json.contains("\"1499.00\""));
            assertFalse(json.contains("newSecret456"));
        }

        @Test
        @DisplayName("Should sanitize potential CSV formula injection payloads starting with =, +, -, @")
        void testCsvExportFormulaInjectionDefense() {
            BillingAuditLogEntity maliciousLog = BillingAuditLogEntity.builder()
                    .id(1L)
                    .eventId("=cmd|'/C calc'!A0")
                    .createdAt(LocalDateTime.now())
                    .actorEmail("+attacker@hyrrapp.com")
                    .actorRole("-ROLE_ADMIN")
                    .actorType("@EXPLOIT")
                    .eventCategory("BILLING")
                    .action("=HYPERLINK(\"http://evil.com\")")
                    .targetEntity("ACCOUNT")
                    .targetEntityId("1")
                    .outcome("SUCCESS")
                    .severity("INFO")
                    .safeSummary("@SUM(1+1)")
                    .integrityHash("hash123")
                    .previousRecordHash("prev123")
                    .ipAddress("127.0.0.1")
                    .build();

            Page<BillingAuditLogEntity> page = new PageImpl<>(List.of(maliciousLog));
            when(auditLogRepository.filterAuditLogsAdvanced(any(), any(), any(), any(), any(), any(), any(), any(), any(Pageable.class)))
                    .thenReturn(page);

            when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> i.getArgument(0));

            byte[] csvBytes = auditTrailService.exportAuditLogsCsv(
                    null, null, null, null, null, null,
                    new UsernamePasswordAuthenticationToken("superadmin@hyrrapp.com", "n/a")
            );

            assertNotNull(csvBytes);
            String csv = new String(csvBytes, StandardCharsets.UTF_8);

            // Verify single quote prefixing for CSV injection defense
            assertTrue(csv.contains("\"'=cmd|'/C calc'!A0\""));
            assertTrue(csv.contains("\"'+attacker@hyrrapp.com\""));
            assertTrue(csv.contains("\"'-ROLE_ADMIN\""));
            assertTrue(csv.contains("\"'@EXPLOIT\""));
            assertTrue(csv.contains("\"'=HYPERLINK(\"\"http://evil.com\"\")\""));

            // Verify export audit event is logged
            verify(auditLogRepository).save(argThat(entity ->
                    "EXPORT_BILLING_AUDIT_LOGS".equals(entity.getAction())
            ));
        }
    }

    @Nested
    @DisplayName("5. Tenant Isolation & Customer Access")
    class TenantIsolationTests {

        @Test
        @DisplayName("Should block cross-tenant audit trail access via BillingAccountController")
        void testTenantIsolationOnCustomerAuditTrail() {
            Long callerCompanyId = 10L;
            Long victimCompanyAccountId = 99L;

            Authentication auth = new UsernamePasswordAuthenticationToken("user@company10.com", "pwd");

            // Mock ownership guard throwing access violation on cross-tenant IDOR access
            doThrow(new TenantAccessViolationException("Cross-tenant billing access denied."))
                    .when(ownershipGuard).assertCanAccessBillingAccount(auth, victimCompanyAccountId);

            assertThrows(TenantAccessViolationException.class, () ->
                    billingAccountController.getAccountAuditTrail(victimCompanyAccountId, 0, 20, auth)
            );

            verify(auditLogRepository, never()).findByBillingAccountId(eq(victimCompanyAccountId), any());
        }

        @Test
        @DisplayName("Should allow authorized tenant to retrieve their own account audit history")
        void testAuthorizedTenantAuditAccess() {
            Long myAccountId = 42L;
            Authentication auth = new UsernamePasswordAuthenticationToken("admin@company42.com", "pwd");

            org.mockito.Mockito.when(ownershipGuard.assertCanAccessBillingAccount(auth, myAccountId))
                    .thenReturn(mock(com.hyrrapp.modules.billing.entity.BillingAccountEntity.class));

            BillingAuditLogEntity logItem = BillingAuditLogEntity.builder()
                    .id(1L)
                    .eventId("SEC-AUD-42")
                    .billingAccountId(myAccountId)
                    .action("PLAN_UPGRADE")
                    .actorEmail("admin@company42.com")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(auditLogRepository.findByBillingAccountId(eq(myAccountId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(logItem)));

            ResponseEntity<ApiResponse<Page<BillingAuditLogDto>>> response =
                    billingAccountController.getAccountAuditTrail(myAccountId, 0, 20, auth);

            assertNotNull(response.getBody());
            assertEquals(1, response.getBody().getData().getTotalElements());
            assertEquals("SEC-AUD-42", response.getBody().getData().getContent().get(0).getEventId());
        }
    }

    @Nested
    @DisplayName("6. Financial Domain Event Helpers & Outbox Integration")
    class DomainEventAndOutboxTests {

        @Test
        @DisplayName("Should publish domain event to transactional outbox on audit event persistence")
        void testOutboxEventPublicationOnAuditPersist() {
            when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> {
                BillingAuditLogEntity e = i.getArgument(0);
                e.setId(555L);
                return e;
            });

            auditTrailService.recordEvent(BillingAuditEventRequest.builder()
                    .action("CONFIRM_PAYMENT")
                    .eventCategory(AuditEventCategory.PAYMENT)
                    .targetEntity("PAYMENT_ORDER")
                    .targetEntityId("PO-12345")
                    .safeSummary("Razorpay signature verified")
                    .build());

            ArgumentCaptor<DomainEvent> outboxCaptor = ArgumentCaptor.forClass(DomainEvent.class);
            verify(domainEventPublisher).publish(outboxCaptor.capture());

            DomainEvent published = outboxCaptor.getValue();
            assertEquals(EventType.BILLING_AUDIT_EVENT_RECORDED, published.getEventType());
            assertEquals("BillingAuditLog", published.getAggregateType());
            assertEquals(555L, published.getAggregateId());
            assertEquals("CONFIRM_PAYMENT", published.getPayload().get("action"));
        }

        @Test
        @DisplayName("Should successfully record typed domain events for Subscription, Payment, Refund, Invoice, Plan and Security")
        void testDomainEventRecordingHelpers() {
            when(auditLogRepository.save(any(BillingAuditLogEntity.class))).thenAnswer(i -> {
                BillingAuditLogEntity e = i.getArgument(0);
                e.setId(10L);
                return e;
            });

            // 1. Subscription
            BillingAuditLogDto sub = auditTrailService.recordSubscriptionEvent(
                    "SUBSCRIPTION_ACTIVATED", "SUB-101", 1L, "Subscription activated", "{}", "CORR-1"
            );
            assertNotNull(sub);
            assertEquals("SUBSCRIPTION", sub.getEventCategory());

            // 2. Payment
            BillingAuditLogDto pay = auditTrailService.recordPaymentEvent(
                    "PAYMENT_VERIFIED", "PO-202", 1L, AuditActionOutcome.SUCCESS, "Payment captured", "{}", "CORR-2"
            );
            assertEquals("PAYMENT", pay.getEventCategory());

            // 3. Refund
            BillingAuditLogDto ref = auditTrailService.recordRefundEvent(
                    "REFUND_APPROVED", "REF-303", 1L, AuditActionOutcome.SUCCESS, "Customer requested", "Approved ₹500", "{}", "CORR-3"
            );
            assertEquals("REFUND", ref.getEventCategory());

            // 4. Invoice
            BillingAuditLogDto inv = auditTrailService.recordInvoiceEvent(
                    "INVOICE_FINALIZED", "INV-404", 1L, "Tax invoice generated", "{}", "CORR-4"
            );
            assertEquals("INVOICE", inv.getEventCategory());

            // 5. Plan & Pricing
            BillingAuditLogDto plan = auditTrailService.recordPlanPricingEvent(
                    "PRICE_CHANGED", "PLAN-505", "Enterprise plan updated", "{}", "Market adjustment", "CORR-5"
            );
            assertEquals("PLAN_PRICING", plan.getEventCategory());

            // 6. Security
            BillingAuditLogDto sec = auditTrailService.recordSecurityEvent(
                    "UNAUTHORIZED_ADMIN_ATTEMPT", "SYSTEM", "0", AuditActionOutcome.DENIED, "HIGH", "Forbidden access", "IDOR violation", "10.0.0.1", "CORR-6"
            );
            assertEquals("SECURITY", sec.getEventCategory());
            assertEquals("DENIED", sec.getOutcome());
        }

        @Test
        @DisplayName("Should retrieve full chronological resource history timeline")
        void testResourceTimelineRetrieval() {
            BillingAuditLogEntity e1 = BillingAuditLogEntity.builder()
                    .eventId("EVT-01")
                    .targetEntity("SUBSCRIPTION")
                    .targetEntityId("SUB-99")
                    .action("SUBSCRIPTION_CREATED")
                    .createdAt(LocalDateTime.now().minusDays(2))
                    .build();

            BillingAuditLogEntity e2 = BillingAuditLogEntity.builder()
                    .eventId("EVT-02")
                    .targetEntity("SUBSCRIPTION")
                    .targetEntityId("SUB-99")
                    .action("SUBSCRIPTION_UPGRADED")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(auditLogRepository.findByTargetEntityAndTargetEntityIdOrderByCreatedAtDesc("SUBSCRIPTION", "SUB-99"))
                    .thenReturn(List.of(e2, e1));

            AuditResourceTimelineDto timeline = auditTrailService.getResourceTimeline("SUBSCRIPTION", "SUB-99");
            assertNotNull(timeline);
            assertEquals(2, timeline.getTotalEvents());
            assertEquals("SUBSCRIPTION", timeline.getTargetEntity());
            assertEquals("SUB-99", timeline.getTargetEntityId());
        }

        @Test
        @DisplayName("Should aggregate metrics overview across outcomes, severities, and categories")
        void testAuditMetricsOverview() {
            when(auditLogRepository.count()).thenReturn(100L);
            when(auditLogRepository.countByOutcome("SUCCESS")).thenReturn(85L);
            when(auditLogRepository.countByOutcome("FAILURE")).thenReturn(10L);
            when(auditLogRepository.countByOutcome("DENIED")).thenReturn(5L);
            when(auditLogRepository.countBySeverity("WARNING")).thenReturn(8L);
            when(auditLogRepository.countBySeverity("HIGH")).thenReturn(4L);
            when(auditLogRepository.countBySeverity("CRITICAL")).thenReturn(1L);

            AuditMetricsOverviewDto metrics = auditTrailService.getMetricsOverview();
            assertNotNull(metrics);
            assertEquals(100L, metrics.getTotalAuditEvents());
            assertEquals(85L, metrics.getSuccessEvents());
            assertEquals(10L, metrics.getFailureEvents());
            assertEquals(5L, metrics.getDeniedEvents());
            assertEquals(13L, metrics.getSecurityWarnings()); // 8 + 4 + 1
            assertEquals("HEALTHY", metrics.getAuditSystemStatus());
            assertEquals("ACTIVE_SHA256_HASH_CHAIN", metrics.getTamperResistance());
        }
    }
}
