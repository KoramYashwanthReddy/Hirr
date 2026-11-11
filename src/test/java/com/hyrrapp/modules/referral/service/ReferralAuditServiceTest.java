package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.security.ReferralAuditSnapshotSanitizer;
import com.hyrrapp.modules.referral.service.impl.ReferralAuditServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Referral Audit Logging & Administrative Action History Service Tests")
class ReferralAuditServiceTest {

    @Mock
    private ReferralAuditEventRepository auditRepository;

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private ReferralAuditSnapshotSanitizer snapshotSanitizer;
    private ReferralAuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        snapshotSanitizer = new ReferralAuditSnapshotSanitizer();
        auditService = new ReferralAuditServiceImpl(
                auditRepository,
                submissionRepository,
                authorizationService,
                tenantIsolationService,
                companyMemberRepository,
                snapshotSanitizer
        );
    }

    private Authentication createAuth(Long userId, String email, String firstName, String lastName, Role role) {
        UserPrincipal principal = new UserPrincipal(
                userId,
                email,
                "hashed-pwd",
                firstName,
                lastName,
                role,
                true,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        );
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("Should return all canonical audit event types across categories")
    void shouldReturnCompleteEventCatalogue() {
        List<ReferralAuditEventTypeDto> allEvents = auditService.getEventCatalogue(null);
        assertThat(allEvents).hasSize(64);

        List<ReferralAuditEventTypeDto> lifecycleEvents = auditService.getEventCatalogue(ReferralAuditEventCategory.REFERRAL_LIFECYCLE);
        assertThat(lifecycleEvents).hasSize(6);

        List<ReferralAuditEventTypeDto> campaignEvents = auditService.getEventCatalogue(ReferralAuditEventCategory.CAMPAIGN_AND_POLICY);
        assertThat(campaignEvents).hasSize(13);

        List<ReferralAuditEventTypeDto> adminEvents = auditService.getEventCatalogue(ReferralAuditEventCategory.ADMINISTRATIVE_ACTION);
        assertThat(adminEvents).hasSize(7);

        List<ReferralAuditEventTypeDto> securityEvents = auditService.getEventCatalogue(ReferralAuditEventCategory.SECURITY_AND_ACCESS);
        assertThat(securityEvents).hasSize(4);

        assertThat(allEvents)
                .filteredOn(e -> e.getEventType().equals("REFERRAL_ADMIN_CORRECTED"))
                .first()
                .satisfies(e -> {
                    assertThat(e.isRequiresAdminReason()).isTrue();
                    assertThat(e.isCapturesStateChange()).isTrue();
                });
    }

    @Test
    @DisplayName("ReferralAuditSnapshotSanitizer should strip sensitive fields and mask emails while keeping allowlisted fields")
    void sanitizerShouldStripSensitiveFieldsAndMaskEmails() {
        Map<String, Object> rawState = new LinkedHashMap<>();
        rawState.put("id", 501L);
        rawState.put("companyId", 101L);
        rawState.put("status", "SUBMITTED");
        rawState.put("candidateEmailMasked", snapshotSanitizer.maskEmail("alice.candidate@example.com"));
        rawState.put("password", "SuperSecret123!");
        rawState.put("jwt", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.secret");
        rawState.put("authorizationHeader", "Bearer eyJhbGciOiJIUzI1NiJ9.token");
        rawState.put("bankAccount", "9988776655");
        rawState.put("resumeText", "Full raw curriculum vitae content...");
        rawState.put("unlistedInternalField", "Should be dropped by allowlist");

        Map<String, Object> sanitized = snapshotSanitizer.sanitizeMap(rawState, true);

        assertThat(sanitized)
                .containsEntry("id", 501L)
                .containsEntry("companyId", 101L)
                .containsEntry("status", "SUBMITTED")
                .containsEntry("candidateEmailMasked", "a***@example.com")
                .doesNotContainKeys(
                        "password",
                        "jwt",
                        "authorizationHeader",
                        "bankAccount",
                        "resumeText",
                        "unlistedInternalField"
                );

        String json = snapshotSanitizer.toSanitizedJson(rawState, true);
        assertThat(json)
                .contains("\"status\":\"SUBMITTED\"")
                .contains("\"candidateEmailMasked\":\"a***@example.com\"")
                .doesNotContain("SuperSecret123!")
                .doesNotContain("eyJhbGciOiJIUzI1Ni")
                .doesNotContain("9988776655")
                .doesNotContain("curriculum vitae");
    }

    @Test
    @DisplayName("ReferralAuditEventEntity @PreUpdate and @PreRemove callbacks should throw UnsupportedOperationException")
    void entityShouldEnforceAppendOnlyImmutabilityCallbacks() {
        ReferralAuditEventEntity entity = ReferralAuditEventEntity.builder()
                .id(1L)
                .eventType(ReferralAuditEventType.REFERRAL_SUBMITTED)
                .build();

        assertThatThrownBy(entity::onUpdate)
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("immutable");

        assertThatThrownBy(entity::onRemove)
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("immutable");
    }

    @Test
    @DisplayName("submitReferralWithAudit should persist submission and record REFERRAL_SUBMITTED with sanitized snapshot")
    void shouldSubmitReferralAndRecordAuditEvent() {
        Authentication auth = createAuth(10L, "referrer@company101.com", "Alex", "Referrer", Role.USER);

        ReferralSubmissionEntity payload = ReferralSubmissionEntity.builder()
                .campaignId(55L)
                .jobId(200L)
                .candidateUserId(25L)
                .candidateFirstName("Jordan")
                .candidateLastName("Candidate")
                .candidateEmail("jordan.candidate@example.com")
                .notes("Strong distributed systems background")
                .idempotencyKey("idem-sub-001")
                .build();

        when(submissionRepository.findByCompanyIdAndIdempotencyKey(101L, "idem-sub-001"))
                .thenReturn(Optional.empty());
        when(submissionRepository.save(any(ReferralSubmissionEntity.class))).thenAnswer(inv -> {
            ReferralSubmissionEntity s = inv.getArgument(0);
            s.setId(901L);
            return s;
        });
        when(auditRepository.findByIdempotencyKey("sub-create:101:idem-sub-001"))
                .thenReturn(Optional.empty());
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> {
            ReferralAuditEventEntity e = inv.getArgument(0);
            e.setId(7001L);
            return e;
        });

        ReferralSubmissionEntity result = auditService.submitReferralWithAudit(auth, 101L, payload, "WEB_PORTAL");

        assertThat(result.getId()).isEqualTo(901L);
        assertThat(result.getCompanyId()).isEqualTo(101L);
        assertThat(result.getSubmissionStatus()).isEqualTo(ReferralStatus.SUBMITTED);

        ArgumentCaptor<ReferralAuditEventEntity> captor = ArgumentCaptor.forClass(ReferralAuditEventEntity.class);
        verify(auditRepository).save(captor.capture());

        ReferralAuditEventEntity recorded = captor.getValue();
        assertThat(recorded.getEventType()).isEqualTo(ReferralAuditEventType.REFERRAL_SUBMITTED);
        assertThat(recorded.getActionCategory()).isEqualTo(ReferralAuditEventCategory.REFERRAL_LIFECYCLE);
        assertThat(recorded.getReferralId()).isEqualTo(901L);
        assertThat(recorded.getCompanyId()).isEqualTo(101L);
        assertThat(recorded.getActorUserId()).isEqualTo(10L);
        assertThat(recorded.getOutcome()).isEqualTo(ReferralAuditOutcome.SUCCESS);
        assertThat(recorded.getPreviousStateSnapshot()).isNull();
        assertThat(recorded.getResultingStateSnapshot())
                .contains("\"submissionStatus\":\"SUBMITTED\"")
                .contains("\"candidateEmailMasked\":\"j***@example.com\"");
    }

    @Test
    @DisplayName("submitReferralWithAudit should deduplicate idempotent retries without recording duplicate audit events")
    void shouldDeduplicateIdempotentSubmissionRetry() {
        Authentication auth = createAuth(10L, "referrer@company101.com", "Alex", "Referrer", Role.USER);

        ReferralSubmissionEntity existing = ReferralSubmissionEntity.builder()
                .id(901L)
                .companyId(101L)
                .campaignId(55L)
                .jobId(200L)
                .referrerUserId(10L)
                .candidateUserId(25L)
                .submissionStatus(ReferralStatus.SUBMITTED)
                .idempotencyKey("idem-sub-001")
                .build();

        when(submissionRepository.findByCompanyIdAndIdempotencyKey(101L, "idem-sub-001"))
                .thenReturn(Optional.of(existing));

        ReferralSubmissionEntity retryPayload = ReferralSubmissionEntity.builder()
                .campaignId(55L)
                .jobId(200L)
                .candidateUserId(25L)
                .idempotencyKey("idem-sub-001")
                .build();

        ReferralSubmissionEntity result = auditService.submitReferralWithAudit(auth, 101L, retryPayload, "WEB_PORTAL");

        assertThat(result.getId()).isEqualTo(901L);
        verify(submissionRepository, never()).save(any());
        verify(auditRepository, never()).save(any());
    }

    @Test
    @DisplayName("submitReferralWithAudit should reject self-referral (REF-DOM-010) and record REFERRAL_OPERATION_REJECTED")
    void shouldRejectSelfReferralAndRecordAuditRejection() {
        Authentication auth = createAuth(10L, "self@company101.com", "Alex", "Self", Role.USER);

        ReferralSubmissionEntity selfPayload = ReferralSubmissionEntity.builder()
                .campaignId(55L)
                .jobId(200L)
                .referrerUserId(10L)
                .candidateUserId(10L)
                .candidateEmail("self@company101.com")
                .build();

        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> auditService.submitReferralWithAudit(auth, 101L, selfPayload, "WEB_PORTAL"))
                .isInstanceOf(ReferralDomainException.class)
                .satisfies(ex -> {
                    ReferralDomainException rde = (ReferralDomainException) ex;
                    assertThat(rde.getRuleId()).isEqualTo("REF-DOM-010");
                });

        ArgumentCaptor<ReferralAuditEventEntity> captor = ArgumentCaptor.forClass(ReferralAuditEventEntity.class);
        verify(auditRepository).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(ReferralAuditEventType.REFERRAL_OPERATION_REJECTED);
        assertThat(captor.getValue().getOutcome()).isEqualTo(ReferralAuditOutcome.REJECTED);
    }

    @Test
    @DisplayName("executeReferralActionWithAudit should transition status and capture before-and-after state snapshots")
    void shouldExecuteStatusTransitionWithBeforeAndAfterSnapshots() {
        Authentication recruiterAuth = createAuth(20L, "recruiter@company101.com", "Sam", "Recruiter", Role.RECRUITER);

        ReferralSubmissionEntity existing = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(101L)
                .campaignId(55L)
                .jobId(200L)
                .referrerUserId(10L)
                .candidateFirstName("Jordan")
                .candidateLastName("Candidate")
                .candidateEmail("jordan@example.com")
                .submissionStatus(ReferralStatus.SUBMITTED)
                .eligibilityStatus(ReferralEligibilityStatus.ELIGIBLE)
                .build();

        when(tenantIsolationService.resolveTrustedTenantContext(recruiterAuth, 101L))
                .thenReturn(TenantContextDescriptor.builder()
                        .tenantId(101L)
                        .userId(20L)
                        .build());
        when(submissionRepository.findByIdAndCompanyId(501L, 101L)).thenReturn(Optional.of(existing));
        when(submissionRepository.save(any(ReferralSubmissionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(companyMemberRepository.findByCompanyIdAndUserId(101L, 20L))
                .thenReturn(Optional.of(CompanyMember.builder()
                        .companyId(101L)
                        .userId(20L)
                        .role(CompanyRole.RECRUITER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .build()));
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> {
            ReferralAuditEventEntity e = inv.getArgument(0);
            e.setId(8001L);
            return e;
        });

        ReferralAdminActionRequest request = ReferralAdminActionRequest.builder()
                .companyId(101L)
                .actionType("STATUS_TRANSITION")
                .targetStatus("ACCEPTED")
                .adminReason("Passed technical and hiring manager interviews")
                .build();

        ReferralAuditEventDto eventDto = auditService.executeReferralActionWithAudit(recruiterAuth, 501L, request);

        assertThat(eventDto.getId()).isEqualTo(8001L);
        assertThat(eventDto.getEventType()).isEqualTo("REFERRAL_STATUS_CHANGED");
        assertThat(eventDto.getActorRole()).isEqualTo("RECRUITER");
        assertThat(eventDto.getPreviousStateSnapshot()).contains("\"submissionStatus\":\"SUBMITTED\"");
        assertThat(eventDto.getResultingStateSnapshot()).contains("\"submissionStatus\":\"ACCEPTED\"");
        assertThat(eventDto.getAdminReason()).isEqualTo("Passed technical and hiring manager interviews");
    }

    @Test
    @DisplayName("executeReferralActionWithAudit for ADMIN_CORRECTION should require non-blank adminReason")
    void shouldRequireAdminReasonForAdminCorrection() {
        Authentication adminAuth = createAuth(30L, "owner@company101.com", "Dana", "Owner", Role.RECRUITER);

        ReferralSubmissionEntity existing = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(101L)
                .campaignId(55L)
                .jobId(200L)
                .referrerUserId(10L)
                .submissionStatus(ReferralStatus.DISQUALIFIED)
                .eligibilityStatus(ReferralEligibilityStatus.INELIGIBLE_EXISTING_CANDIDATE)
                .build();

        when(tenantIsolationService.resolveTrustedTenantContext(adminAuth, 101L))
                .thenReturn(TenantContextDescriptor.builder()
                        .tenantId(101L)
                        .userId(30L)
                        .build());
        when(submissionRepository.findByIdAndCompanyId(501L, 101L)).thenReturn(Optional.of(existing));

        ReferralAdminActionRequest missingReasonReq = ReferralAdminActionRequest.builder()
                .companyId(101L)
                .actionType("ADMIN_CORRECTION")
                .targetStatus("UNDER_REVIEW")
                .targetEligibilityStatus("ELIGIBLE")
                .adminReason("   ")
                .build();

        assertThatThrownBy(() -> auditService.executeReferralActionWithAudit(adminAuth, 501L, missingReasonReq))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Administrative reason is required");

        // Now provide valid justification
        when(submissionRepository.save(any(ReferralSubmissionEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> {
            ReferralAuditEventEntity e = inv.getArgument(0);
            e.setId(8002L);
            return e;
        });

        ReferralAdminActionRequest validReq = ReferralAdminActionRequest.builder()
                .companyId(101L)
                .actionType("ADMIN_CORRECTION")
                .targetStatus("UNDER_REVIEW")
                .targetEligibilityStatus("ELIGIBLE")
                .adminReason("Verified candidate was not previously employed at Company 101")
                .build();

        ReferralAuditEventDto correctedEvent = auditService.executeReferralActionWithAudit(adminAuth, 501L, validReq);
        assertThat(correctedEvent.getEventType()).isEqualTo("REFERRAL_ADMIN_CORRECTED");
        assertThat(correctedEvent.getAdminReason()).isEqualTo("Verified candidate was not previously employed at Company 101");
        assertThat(correctedEvent.getPreviousStateSnapshot()).contains("\"eligibilityStatus\":\"INELIGIBLE_EXISTING_CANDIDATE\"");
        assertThat(correctedEvent.getResultingStateSnapshot()).contains("\"eligibilityStatus\":\"ELIGIBLE\"");
    }

    @Test
    @DisplayName("getReferralAuditHistory should isolate tenants and redact internal admin details for personal referrer viewers")
    void shouldIsolateTenantsAndRedactInternalDetailsForPersonalReferrer() {
        ReferralSubmissionEntity company101Referral = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(101L)
                .referrerUserId(10L)
                .candidateUserId(25L)
                .submissionStatus(ReferralStatus.UNDER_REVIEW)
                .build();

        when(submissionRepository.findById(501L)).thenReturn(Optional.of(company101Referral));

        ReferralAuditEventEntity sampleEvent = ReferralAuditEventEntity.builder()
                .id(9001L)
                .eventUuid("rae-9001")
                .eventType(ReferralAuditEventType.REFERRAL_ADMIN_CORRECTED)
                .actionCategory(ReferralAuditEventCategory.ADMINISTRATIVE_ACTION)
                .referralId(501L)
                .companyId(101L)
                .actorUserId(30L)
                .actorDisplayName("Dana Owner")
                .actorEmailMasked("da***@company101.com")
                .actorRole("COMPANY_ADMIN")
                .outcome(ReferralAuditOutcome.SUCCESS)
                .changeSummary("Authorized status correction")
                .adminReason("Internal HR compliance note - confidential")
                .metadataJson("{\"internalTicket\":\"HR-402\"}")
                .occurredAt(LocalDateTime.now())
                .build();

        when(auditRepository.findByReferralIdAndCompanyIdOrderByOccurredAtDescIdDesc(eq(501L), eq(101L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(sampleEvent)));

        // 1. Personal referrer (userId=10) views their own referral history -> allowed, but internal admin fields are redacted
        Authentication referrerAuth = createAuth(10L, "referrer@example.com", "Alex", "Referrer", Role.USER);
        when(authorizationService.hasCompanyPermission(eq(referrerAuth), any(), eq(101L))).thenReturn(false);
        when(authorizationService.hasPersonalPermission(referrerAuth, ReferralPermission.REFERRAL_SUBMISSION_OWN_READ, 10L, 101L))
                .thenReturn(true);

        Page<ReferralAuditEventDto> referrerView = auditService.getReferralAuditHistory(
                referrerAuth, 501L, null, PageRequest.of(0, 10));

        assertThat(referrerView.getContent()).hasSize(1);
        ReferralAuditEventDto redactedDto = referrerView.getContent().get(0);
        assertThat(redactedDto.getActorDisplayName()).isEqualTo("Authorized Reviewer");
        assertThat(redactedDto.getActorUserId()).isNull();
        assertThat(redactedDto.getActorEmailMasked()).isNull();
        assertThat(redactedDto.getAdminReason()).isNull();
        assertThat(redactedDto.getMetadataJson()).isNull();

        // 2. Company 101 Recruiter views the same referral history -> full unredacted administrative details
        Authentication recruiterAuth = createAuth(20L, "recruiter@company101.com", "Sam", "Recruiter", Role.RECRUITER);
        when(authorizationService.hasCompanyPermission(recruiterAuth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, 101L))
                .thenReturn(true);

        Page<ReferralAuditEventDto> recruiterView = auditService.getReferralAuditHistory(
                recruiterAuth, 501L, 101L, PageRequest.of(0, 10));

        ReferralAuditEventDto fullDto = recruiterView.getContent().get(0);
        assertThat(fullDto.getActorDisplayName()).isEqualTo("Dana Owner");
        assertThat(fullDto.getActorUserId()).isEqualTo(30L);
        assertThat(fullDto.getAdminReason()).isEqualTo("Internal HR compliance note - confidential");

        // 3. Company 202 Recruiter attempts to view Company 101 referral history -> blocked
        Authentication company202Auth = createAuth(99L, "recruiter@company202.com", "Eve", "OtherTenant", Role.RECRUITER);
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> auditService.getReferralAuditHistory(company202Auth, 501L, 202L, PageRequest.of(0, 10)))
                .isInstanceOf(ReferralNotFoundException.class);

        // 4. Unrelated user without company membership or ownership -> 403 Forbidden
        when(authorizationService.hasCompanyPermission(eq(company202Auth), any(), eq(101L))).thenReturn(false);
        assertThatThrownBy(() -> auditService.getReferralAuditHistory(company202Auth, 501L, null, PageRequest.of(0, 10)))
                .isInstanceOf(ReferralAccessDeniedException.class);
    }

    @Test
    @DisplayName("getReferralAuditEventById should prevent cross-referral IDOR when auditId belongs to a different referral")
    void shouldPreventCrossReferralAuditIdor() {
        Authentication adminAuth = createAuth(1L, "superadmin@hirrapp.com", "Super", "Admin", Role.SUPER_ADMIN);

        ReferralSubmissionEntity referral501 = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(101L)
                .build();

        when(submissionRepository.findById(501L)).thenReturn(Optional.of(referral501));
        when(auditRepository.findByIdAndReferralIdAndCompanyId(9999L, 501L, 101L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> auditService.getReferralAuditEventById(adminAuth, 501L, 9999L, 101L))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("Audit event #9999 was not found for referral #501");
    }

    @Test
    @DisplayName("searchAdminAuditHistory should validate date ranges, page bounds, and company tenant scope")
    void shouldValidateSearchParametersAndEnforceTenantScope() {
        Authentication recruiterAuth = createAuth(20L, "recruiter@company101.com", "Sam", "Recruiter", Role.RECRUITER);

        // Invalid date range: fromDate > toDate
        ReferralAuditSearchRequest badDates = ReferralAuditSearchRequest.builder()
                .companyId(101L)
                .fromDate(LocalDateTime.of(2026, 12, 10, 0, 0))
                .toDate(LocalDateTime.of(2026, 12, 1, 0, 0))
                .page(0)
                .size(20)
                .build();

        assertThatThrownBy(() -> auditService.searchAdminAuditHistory(recruiterAuth, badDates))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("fromDate cannot be after toDate");

        // Invalid page size (> 100)
        ReferralAuditSearchRequest badSize = ReferralAuditSearchRequest.builder()
                .companyId(101L)
                .page(0)
                .size(500)
                .build();

        assertThatThrownBy(() -> auditService.searchAdminAuditHistory(recruiterAuth, badSize))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("size must be between 1 and 100");

        // Unauthorized company search
        when(authorizationService.hasCompanyPermission(eq(recruiterAuth), any(), eq(202L))).thenReturn(false);
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReferralAuditSearchRequest crossTenantSearch = ReferralAuditSearchRequest.builder()
                .companyId(202L)
                .page(0)
                .size(20)
                .build();

        assertThatThrownBy(() -> auditService.searchAdminAuditHistory(recruiterAuth, crossTenantSearch))
                .isInstanceOf(ReferralAccessDeniedException.class);

        // Authorized company search
        when(authorizationService.hasCompanyPermission(recruiterAuth, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ, 101L))
                .thenReturn(true);
        when(auditRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        ReferralAuditSearchRequest validSearch = ReferralAuditSearchRequest.builder()
                .companyId(101L)
                .category(ReferralAuditEventCategory.REFERRAL_LIFECYCLE)
                .page(0)
                .size(20)
                .build();

        Page<ReferralAuditEventDto> results = auditService.searchAdminAuditHistory(recruiterAuth, validSearch);
        assertThat(results).isNotNull();
    }

    @Test
    @DisplayName("rejectAuditMutationAttempt should throw ReferralAccessDeniedException and log AUDIT_ACCESS_DENIED")
    void shouldRejectAuditRecordMutationAttempt() {
        Authentication adminAuth = createAuth(1L, "superadmin@hirrapp.com", "Super", "Admin", Role.SUPER_ADMIN);
        when(auditRepository.save(any(ReferralAuditEventEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> auditService.rejectAuditMutationAttempt(adminAuth, 7001L, "DELETE"))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("append-only and immutable");

        ArgumentCaptor<ReferralAuditEventEntity> captor = ArgumentCaptor.forClass(ReferralAuditEventEntity.class);
        verify(auditRepository).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(ReferralAuditEventType.AUDIT_ACCESS_DENIED);
        assertThat(captor.getValue().getOutcome()).isEqualTo(ReferralAuditOutcome.DENIED);
    }
}
