package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.contract.repository.EnterpriseContractRepository;
import com.hyrrapp.modules.billing.exception.domain.*;
import com.hyrrapp.modules.billing.exception.dto.*;
import com.hyrrapp.modules.billing.exception.entity.*;
import com.hyrrapp.modules.billing.exception.exception.*;
import com.hyrrapp.modules.billing.exception.repository.*;
import com.hyrrapp.modules.billing.exception.service.SubscriptionExceptionLifecycleServiceImpl;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.seat.repository.CompanySeatPolicyRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 35: Subscription Exception Lifecycle, State Machine & Security Tests")
class SubscriptionExceptionLifecycleAndSecurityTest {

    @Mock
    private SubscriptionExceptionRepository exceptionRepository;

    @Mock
    private SubscriptionExceptionApprovalRepository approvalRepository;

    @Mock
    private SubscriptionExceptionHistoryRepository historyRepository;

    @Mock
    private SubscriptionExceptionApplicationRepository applicationRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private EnterpriseContractRepository contractRepository;

    @Mock
    private CompanySeatPolicyRepository seatPolicyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private BillingPermissionService permissionService;

    @Mock
    private Authentication requesterAuth;

    @Mock
    private Authentication reviewerAuth;

    @Mock
    private Authentication companyAuth;

    @InjectMocks
    private SubscriptionExceptionLifecycleServiceImpl lifecycleService;

    private User requesterAdmin;
    private User reviewerAdmin;
    private User companyAdmin;
    private Company targetCompany;
    private SubscriptionExceptionEntity draftException;
    private SubscriptionExceptionEntity pendingException;
    private SubscriptionExceptionEntity activeException;

    @BeforeEach
    void setUp() {
        requesterAdmin = User.builder()
                .id(101L)
                .email("requester@hyrr.internal")
                .role(Role.SUPER_ADMIN)
                .build();

        reviewerAdmin = User.builder()
                .id(102L)
                .email("reviewer@hyrr.internal")
                .role(Role.SUPER_ADMIN)
                .build();

        companyAdmin = User.builder()
                .id(201L)
                .email("admin@acme.com")
                .role(Role.RECRUITER)
                .build();

        targetCompany = Company.builder()
                .id(500L)
                .name("Acme Corp")
                .build();

        draftException = SubscriptionExceptionEntity.builder()
                .id(1L)
                .exceptionNumber("EXC-2026-0001")
                .companyId(500L)
                .subscriptionId(10L)
                .category(SubscriptionExceptionCategory.CAPACITY)
                .exceptionType(SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION)
                .status(SubscriptionExceptionStatus.DRAFT)
                .riskLevel(ExceptionRiskLevel.MEDIUM)
                .title("Temporary extra seats for Acme")
                .justification("Approved expansion for enterprise pilot")
                .internalNotes("Confidential commercial note")
                .requestedSeatLimit(25)
                .requesterUserId(101L)
                .requesterEmail("requester@hyrr.internal")
                .effectiveFrom(LocalDateTime.now())
                .effectiveTo(LocalDateTime.now().plusDays(30))
                .build();

        pendingException = SubscriptionExceptionEntity.builder()
                .id(2L)
                .exceptionNumber("EXC-2026-0002")
                .companyId(500L)
                .subscriptionId(10L)
                .category(SubscriptionExceptionCategory.LIFECYCLE)
                .exceptionType(SubscriptionExceptionType.ACCESS_EXTENSION)
                .status(SubscriptionExceptionStatus.PENDING_APPROVAL)
                .riskLevel(ExceptionRiskLevel.HIGH)
                .title("Grace period access extension")
                .justification("Bank transfer pending settlement")
                .internalNotes("High value customer")
                .requesterUserId(101L)
                .requesterEmail("requester@hyrr.internal")
                .effectiveFrom(LocalDateTime.now().minusHours(1))
                .effectiveTo(LocalDateTime.now().plusDays(14))
                .build();

        activeException = SubscriptionExceptionEntity.builder()
                .id(3L)
                .exceptionNumber("EXC-2026-0003")
                .companyId(500L)
                .subscriptionId(10L)
                .category(SubscriptionExceptionCategory.ENTITLEMENT)
                .exceptionType(SubscriptionExceptionType.FEATURE_GRANT)
                .status(SubscriptionExceptionStatus.ACTIVE)
                .riskLevel(ExceptionRiskLevel.LOW)
                .title("Feature trial grant")
                .justification("Trial evaluation granted")
                .targetFeatureCode("AI_RESUME_PARSER")
                .requesterUserId(101L)
                .effectiveFrom(LocalDateTime.now().minusHours(2))
                .effectiveTo(LocalDateTime.now().plusDays(7))
                .build();
    }

    @Nested
    @DisplayName("Creation & Draft Modification Tests")
    class CreationAndDraftTests {

        @Test
        @DisplayName("Should create draft exception successfully")
        void shouldCreateDraftExceptionSuccessfully() {
            when(billingOwnershipGuard.resolvePrincipal(requesterAuth)).thenReturn(requesterAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(requesterAdmin)).thenReturn(true);
            when(companyRepository.findById(500L)).thenReturn(Optional.of(targetCompany));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenAnswer(i -> {
                SubscriptionExceptionEntity saved = i.getArgument(0);
                saved.setId(10L);
                return saved;
            });

            CreateSubscriptionExceptionRequest request = CreateSubscriptionExceptionRequest.builder()
                    .companyId(500L)
                    .exceptionType(SubscriptionExceptionType.SEAT_LIMIT_EXCEPTION)
                    .riskLevel(ExceptionRiskLevel.LOW)
                    .title("Pilot extra seats")
                    .justification("Pilot expansion")
                    .requestedSeatLimit(20)
                    .effectiveFrom(LocalDateTime.now())
                    .effectiveTo(LocalDateTime.now().plusDays(30))
                    .build();

            SubscriptionExceptionDto result = lifecycleService.createExceptionDraft(request, requesterAuth);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(SubscriptionExceptionStatus.DRAFT);
            assertThat(result.getCompanyId()).isEqualTo(500L);
            verify(historyRepository).save(any(SubscriptionExceptionHistoryEntity.class));
        }

        @Test
        @DisplayName("Should update draft exception successfully")
        void shouldUpdateDraftExceptionSuccessfully() {
            when(billingOwnershipGuard.resolvePrincipal(requesterAuth)).thenReturn(requesterAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(requesterAdmin)).thenReturn(true);
            when(exceptionRepository.findById(1L)).thenReturn(Optional.of(draftException));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenReturn(draftException);

            UpdateSubscriptionExceptionRequest updateReq = UpdateSubscriptionExceptionRequest.builder()
                    .requestedSeatLimit(30)
                    .justification("Revised expansion request")
                    .build();

            SubscriptionExceptionDto result = lifecycleService.updateExceptionDraft(1L, updateReq, requesterAuth);

            assertThat(result.getRequestedSeatLimit()).isEqualTo(30);
            assertThat(result.getJustification()).isEqualTo("Revised expansion request");
        }

        @Test
        @DisplayName("Should reject modification of non-draft exception")
        void shouldRejectModificationOfNonDraftException() {
            when(billingOwnershipGuard.resolvePrincipal(requesterAuth)).thenReturn(requesterAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(requesterAdmin)).thenReturn(true);
            when(exceptionRepository.findById(2L)).thenReturn(Optional.of(pendingException));

            UpdateSubscriptionExceptionRequest updateReq = UpdateSubscriptionExceptionRequest.builder()
                    .requestedSeatLimit(99)
                    .build();

            assertThatThrownBy(() -> lifecycleService.updateExceptionDraft(2L, updateReq, requesterAuth))
                    .isInstanceOf(InvalidExceptionStateTransitionException.class)
                    .hasMessageContaining("Only DRAFT exceptions can be modified");
        }
    }

    @Nested
    @DisplayName("Separation of Duties & Approval Security Tests")
    class SeparationOfDutiesAndApprovalTests {

        @Test
        @DisplayName("Separation of Duties: Requester cannot self-approve their own exception")
        void requesterCannotSelfApproveTheirOwnException() {
            when(billingOwnershipGuard.resolvePrincipal(requesterAuth)).thenReturn(requesterAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(requesterAdmin)).thenReturn(true);
            when(exceptionRepository.findById(2L)).thenReturn(Optional.of(pendingException));

            ApproveSubscriptionExceptionRequest approveReq = ApproveSubscriptionExceptionRequest.builder()
                    .comments("Self-approving my own request")
                    .build();

            // requesterAdmin (id 101L) created pendingException (requesterUserId 101L)
            assertThatThrownBy(() -> lifecycleService.approveException(2L, approveReq, requesterAuth))
                    .isInstanceOf(ExceptionSeparationOfDutiesViolationException.class)
                    .hasMessageContaining("Separation of duties violation: Requester");

            verify(approvalRepository, never()).save(any());
        }

        @Test
        @DisplayName("Independent Reviewer can approve pending exception successfully")
        void independentReviewerCanApproveSuccessfully() {
            when(billingOwnershipGuard.resolvePrincipal(reviewerAuth)).thenReturn(reviewerAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(reviewerAdmin)).thenReturn(true);
            when(exceptionRepository.findById(2L)).thenReturn(Optional.of(pendingException));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            ApproveSubscriptionExceptionRequest approveReq = ApproveSubscriptionExceptionRequest.builder()
                    .comments("Commercial justification verified")
                    .build();

            // reviewerAdmin (id 102L) != requesterAdmin (id 101L)
            SubscriptionExceptionDto result = lifecycleService.approveException(2L, approveReq, reviewerAuth);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(SubscriptionExceptionStatus.ACTIVE);
            verify(approvalRepository).save(any(SubscriptionExceptionApprovalEntity.class));
            verify(historyRepository).save(any(SubscriptionExceptionHistoryEntity.class));
            verify(applicationRepository).save(any(SubscriptionExceptionApplicationEntity.class));
        }

        @Test
        @DisplayName("Should reject pending exception with explicit reason")
        void shouldRejectPendingExceptionWithReason() {
            when(billingOwnershipGuard.resolvePrincipal(reviewerAuth)).thenReturn(reviewerAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(reviewerAdmin)).thenReturn(true);
            when(exceptionRepository.findById(2L)).thenReturn(Optional.of(pendingException));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            RejectSubscriptionExceptionRequest rejectReq = RejectSubscriptionExceptionRequest.builder()
                    .reason("Risk threshold exceeded without secondary security approval")
                    .build();

            SubscriptionExceptionDto result = lifecycleService.rejectException(2L, rejectReq, reviewerAuth);

            assertThat(result.getStatus()).isEqualTo(SubscriptionExceptionStatus.REJECTED);
            verify(approvalRepository).save(any(SubscriptionExceptionApprovalEntity.class));
        }

        @Test
        @DisplayName("Should reject approval of non-pending exception")
        void shouldRejectApprovalOfNonPendingException() {
            when(billingOwnershipGuard.resolvePrincipal(reviewerAuth)).thenReturn(reviewerAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(reviewerAdmin)).thenReturn(true);
            when(exceptionRepository.findById(3L)).thenReturn(Optional.of(activeException));

            ApproveSubscriptionExceptionRequest approveReq = ApproveSubscriptionExceptionRequest.builder()
                    .comments("Approving already active exception")
                    .build();

            assertThatThrownBy(() -> lifecycleService.approveException(3L, approveReq, reviewerAuth))
                    .isInstanceOf(InvalidExceptionStateTransitionException.class)
                    .hasMessageContaining("Exception cannot be approved in state: ACTIVE");
        }
    }

    @Nested
    @DisplayName("Revocation & Cancellation Tests")
    class RevocationAndCancellationTests {

        @Test
        @DisplayName("Should revoke active exception with documented reason")
        void shouldRevokeActiveExceptionWithDocumentedReason() {
            when(billingOwnershipGuard.resolvePrincipal(reviewerAuth)).thenReturn(reviewerAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(reviewerAdmin)).thenReturn(true);
            when(exceptionRepository.findById(3L)).thenReturn(Optional.of(activeException));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            RevokeSubscriptionExceptionRequest revokeReq = RevokeSubscriptionExceptionRequest.builder()
                    .reason("Customer delinquent on subsequent terms")
                    .build();

            SubscriptionExceptionDto result = lifecycleService.revokeException(3L, revokeReq, reviewerAuth);

            assertThat(result.getStatus()).isEqualTo(SubscriptionExceptionStatus.REVOKED);
            assertThat(result.getRevocationReason()).isEqualTo("Customer delinquent on subsequent terms");
            verify(historyRepository).save(any(SubscriptionExceptionHistoryEntity.class));
        }

        @Test
        @DisplayName("Should cancel draft exception successfully")
        void shouldCancelDraftExceptionSuccessfully() {
            when(billingOwnershipGuard.resolvePrincipal(requesterAuth)).thenReturn(requesterAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(requesterAdmin)).thenReturn(true);
            when(exceptionRepository.findById(1L)).thenReturn(Optional.of(draftException));
            when(exceptionRepository.save(any(SubscriptionExceptionEntity.class))).thenAnswer(i -> i.getArgument(0));

            SubscriptionExceptionDto result = lifecycleService.cancelException(1L, requesterAuth);

            assertThat(result.getStatus()).isEqualTo(SubscriptionExceptionStatus.CANCELLED);
        }
    }

    @Nested
    @DisplayName("Tenant Isolation & Confidentiality Security Tests")
    class TenantIsolationAndConfidentialityTests {

        @Test
        @DisplayName("Tenant Isolation: Company user cannot access another company's exceptions")
        void companyUserCannotAccessAnotherCompanysExceptions() {
            when(billingOwnershipGuard.resolvePrincipal(companyAuth)).thenReturn(companyAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(companyAdmin)).thenReturn(false);
            doThrow(new AccessDeniedException("Access denied to organization resources"))
                    .when(billingOwnershipGuard).assertCompanyAccess(eq(companyAuth), eq(999L));

            assertThatThrownBy(() -> lifecycleService.listExceptions(999L, null, null, null, PageRequest.of(0, 10), companyAuth))
                    .isInstanceOf(AccessDeniedException.class);
        }

        @Test
        @DisplayName("Confidentiality: Internal notes are masked for non-platform admin users")
        void internalNotesAreMaskedForNonPlatformAdmin() {
            when(billingOwnershipGuard.resolvePrincipal(companyAuth)).thenReturn(companyAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(companyAdmin)).thenReturn(false);
            when(exceptionRepository.findById(1L)).thenReturn(Optional.of(draftException));

            SubscriptionExceptionDto dto = lifecycleService.getExceptionById(1L, companyAuth);

            assertThat(dto.getInternalNotes()).isNull();
        }

        @Test
        @DisplayName("Confidentiality: Internal notes are preserved for Platform Admins")
        void internalNotesArePreservedForPlatformAdmins() {
            when(billingOwnershipGuard.resolvePrincipal(reviewerAuth)).thenReturn(reviewerAdmin);
            when(billingOwnershipGuard.isPlatformAdmin(reviewerAdmin)).thenReturn(true);
            when(exceptionRepository.findById(1L)).thenReturn(Optional.of(draftException));

            SubscriptionExceptionDto dto = lifecycleService.getExceptionById(1L, reviewerAuth);

            assertThat(dto.getInternalNotes()).isEqualTo("Confidential commercial note");
        }
    }
}
