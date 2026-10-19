package com.hyrrapp.modules.billing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.contract.domain.*;
import com.hyrrapp.modules.billing.contract.dto.*;
import com.hyrrapp.modules.billing.contract.entity.*;
import com.hyrrapp.modules.billing.contract.exception.*;
import com.hyrrapp.modules.billing.contract.repository.*;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractLifecycleServiceImpl;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 34: Enterprise Contract Lifecycle, State Machine & Security Tests")
class EnterpriseContractLifecycleAndSecurityTest {

    @Mock
    private EnterpriseContractRepository contractRepository;

    @Mock
    private ContractVersionRepository versionRepository;

    @Mock
    private ContractApprovalRecordRepository approvalRecordRepository;

    @Mock
    private ContractHistoryRepository historyRepository;

    @Mock
    private ContractDocumentRepository documentRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private SubscriptionPlanRepository planRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BillingOwnershipGuard billingOwnershipGuard;

    @Mock
    private BillingPermissionService billingPermissionService;

    @InjectMocks
    private EnterpriseContractLifecycleServiceImpl lifecycleService;

    private User salesCreator;
    private User financeApprover;
    private User companyAdmin;
    private Company companyA;
    private Company companyB;
    private EnterpriseContractEntity draftContract;

    @BeforeEach
    void setUp() {
        salesCreator = User.builder()
                .id(101L)
                .email("sales@hyrr.internal")
                .role(Role.SUPER_ADMIN)
                .build();

        financeApprover = User.builder()
                .id(102L)
                .email("finance@hyrr.internal")
                .role(Role.SUPER_ADMIN)
                .build();

        companyAdmin = User.builder()
                .id(201L)
                .email("admin@acme.com")
                .role(Role.RECRUITER)
                .build();

        companyA = Company.builder().id(10L).name("Acme Corp").build();
        companyB = Company.builder().id(20L).name("Globex Corp").build();

        draftContract = EnterpriseContractEntity.builder()
                .id(1L)
                .companyId(10L)
                .contractNumber("CTR-2026-001")
                .title("Acme 2026 Annual Enterprise Contract")
                .planId(5L)
                .customPlanName("Acme Platinum Custom")
                .contractType(ContractType.NEW)
                .status(ContractStatus.DRAFT)
                .billingInterval(BillingInterval.ANNUAL)
                .currency("INR")
                .negotiatedPrice(new BigDecimal("150000.00"))
                .committedSeats(10)
                .additionalSeatPrice(new BigDecimal("5000.00"))
                .startDate(LocalDateTime.now().minusDays(1))
                .endDate(LocalDateTime.now().plusYears(1))
                .currentVersionNumber(1)
                .createdByUserId(101L)
                .internalNotes("Confidential internal margin note")
                .build();

        SubscriptionPlanEntity plan = SubscriptionPlanEntity.builder()
                .id(5L)
                .name("Enterprise Plan")
                .code("ENTERPRISE")
                .price(new BigDecimal("200000.00"))
                .currency("INR")
                .build();
        lenient().when(planRepository.findById(any())).thenReturn(Optional.of(plan));
    }

    @Nested
    @DisplayName("1. Contract Creation & Draft Management")
    class ContractCreationTests {

        @Test
        @DisplayName("Should create draft contract with version 1 snapshot and initial audit history")
        void shouldCreateDraftContractSuccessfully() {
            CreateContractRequest req = CreateContractRequest.builder()
                    .companyId(10L)
                    .contractNumber("CTR-2026-001")
                    .title("Acme Enterprise Agreement")
                    .planId(5L)
                    .customPlanName("Acme Custom Plan")
                    .billingInterval(BillingInterval.ANNUAL)
                    .currency("INR")
                    .negotiatedPrice(new BigDecimal("120000.00"))
                    .committedSeats(15)
                    .additionalSeatPrice(new BigDecimal("4000.00"))
                    .startDate(LocalDateTime.now())
                    .endDate(LocalDateTime.now().plusYears(1))
                    .internalNotes("Finance approved discount")
                    .build();

            when(companyRepository.findById(10L)).thenReturn(Optional.of(companyA));
            when(contractRepository.existsByContractNumber("CTR-2026-001")).thenReturn(false);
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(invocation -> {
                EnterpriseContractEntity e = invocation.getArgument(0);
                e.setId(99L);
                return e;
            });
            when(versionRepository.save(any(ContractVersionEntity.class))).thenAnswer(invocation -> {
                ContractVersionEntity v = invocation.getArgument(0);
                v.setId(10L);
                return v;
            });

            EnterpriseContractDto dto = lifecycleService.createDraft(req, salesCreator);

            assertThat(dto).isNotNull();
            assertThat(dto.getStatus()).isEqualTo(ContractStatus.DRAFT);
            assertThat(dto.getCurrentVersionNumber()).isEqualTo(1);
            assertThat(dto.getNegotiatedPrice()).isEqualByComparingTo("120000.00");
            assertThat(dto.getCommittedSeats()).isEqualTo(15);

            verify(versionRepository, times(1)).save(any(ContractVersionEntity.class));
            verify(historyRepository, times(1)).save(any(ContractHistoryEntity.class));
        }

        @Test
        @DisplayName("Should reject contract creation when company does not exist")
        void shouldRejectWhenCompanyNotFound() {
            CreateContractRequest req = CreateContractRequest.builder()
                    .companyId(999L)
                    .title("Invalid Company CTR")
                    .planId(5L)
                    .startDate(LocalDateTime.now())
                    .endDate(LocalDateTime.now().plusYears(1))
                    .negotiatedPrice(new BigDecimal("10000.00"))
                    .build();

            when(companyRepository.findById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> lifecycleService.createDraft(req, salesCreator))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Company not found");
        }
    }

    @Nested
    @DisplayName("2. Contract State Machine Transitions")
    class StateMachineTransitionTests {

        @Test
        @DisplayName("Should transition DRAFT -> PENDING_APPROVAL on submission")
        void shouldSubmitDraftForApproval() {
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            SubmitContractRequest req = SubmitContractRequest.builder()
                    .comments("Please review commercial pricing")
                    .build();

            EnterpriseContractDto dto = lifecycleService.submitForApproval(1L, req, salesCreator);

            assertThat(dto.getStatus()).isEqualTo(ContractStatus.PENDING_APPROVAL);
            verify(historyRepository, times(1)).save(argThat(h ->
                    h.getPreviousStatus() == ContractStatus.DRAFT && h.getNewStatus() == ContractStatus.PENDING_APPROVAL
            ));
        }

        @Test
        @DisplayName("Should reject direct transition from DRAFT to SUSPENDED")
        void shouldPreventIllegalDirectActivation() {
            draftContract.setStatus(ContractStatus.DRAFT);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));

            assertThatThrownBy(() -> lifecycleService.suspendContract(1L, SuspendContractRequest.builder().reason("Hold").build(), salesCreator))
                    .isInstanceOf(InvalidContractStateTransitionException.class)
                    .hasMessageContaining("Contract cannot be suspended from status: DRAFT");
        }

        @Test
        @DisplayName("Should transition PENDING_APPROVAL -> ACTIVE upon approval when start date has started")
        void shouldApproveAndActivateContract() {
            draftContract.setStatus(ContractStatus.PENDING_APPROVAL);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));
            when(versionRepository.findByContractIdAndVersionNumber(1L, 1))
                    .thenReturn(Optional.of(ContractVersionEntity.builder().contractId(1L).versionNumber(1).build()));

            ApproveContractRequest req = ApproveContractRequest.builder()
                    .comments("Commercially verified")
                    .build();

            EnterpriseContractDto dto = lifecycleService.approveContract(1L, req, financeApprover);

            assertThat(dto.getStatus()).isEqualTo(ContractStatus.ACTIVE);
            assertThat(dto.getApprovedByEmail()).isEqualTo(financeApprover.getEmail());
            assertThat(dto.getApprovedAt()).isNotNull();

            verify(approvalRecordRepository, times(1)).save(any(ContractApprovalRecordEntity.class));
            verify(versionRepository, times(1)).save(any(ContractVersionEntity.class));
        }

        @Test
        @DisplayName("Should transition PENDING_APPROVAL -> SCHEDULED when start date is in the future")
        void shouldScheduleContractWhenStartDateInFuture() {
            draftContract.setStatus(ContractStatus.PENDING_APPROVAL);
            draftContract.setStartDate(LocalDateTime.now().plusMonths(1));
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ApproveContractRequest req = ApproveContractRequest.builder()
                    .comments("Approved for future start")
                    .build();

            EnterpriseContractDto dto = lifecycleService.approveContract(1L, req, financeApprover);

            assertThat(dto.getStatus()).isEqualTo(ContractStatus.SCHEDULED);
        }

        @Test
        @DisplayName("Should transition PENDING_APPROVAL -> REJECTED when rejected")
        void shouldRejectContract() {
            draftContract.setStatus(ContractStatus.PENDING_APPROVAL);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            RejectContractRequest req = RejectContractRequest.builder()
                    .reason("Margin covenant below threshold")
                    .build();

            EnterpriseContractDto dto = lifecycleService.rejectContract(1L, req, financeApprover);

            assertThat(dto.getStatus()).isEqualTo(ContractStatus.REJECTED);
            verify(historyRepository, times(1)).save(argThat(h ->
                    h.getPreviousStatus() == ContractStatus.PENDING_APPROVAL && h.getNewStatus() == ContractStatus.REJECTED
            ));
        }

        @Test
        @DisplayName("Should transition ACTIVE -> SUSPENDED and SUSPENDED -> ACTIVE")
        void shouldSuspendAndResumeContract() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            // Suspend
            EnterpriseContractDto suspendedDto = lifecycleService.suspendContract(
                    1L, SuspendContractRequest.builder().reason("Audit hold").build(), financeApprover);
            assertThat(suspendedDto.getStatus()).isEqualTo(ContractStatus.SUSPENDED);

            // Resume
            EnterpriseContractDto resumedDto = lifecycleService.resumeContract(1L, financeApprover);
            assertThat(resumedDto.getStatus()).isEqualTo(ContractStatus.ACTIVE);
        }

        @Test
        @DisplayName("Should transition ACTIVE -> TERMINATED and disallow further changes")
        void shouldTerminateContractIrreversibly() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));
            when(contractRepository.save(any(EnterpriseContractEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            EnterpriseContractDto termDto = lifecycleService.terminateContract(
                    1L, TerminateContractRequest.builder().reason("Customer dissolved").build(), financeApprover);

            assertThat(termDto.getStatus()).isEqualTo(ContractStatus.TERMINATED);

            // Attempting to resume a terminated contract must fail
            assertThatThrownBy(() -> lifecycleService.resumeContract(1L, financeApprover))
                    .isInstanceOf(InvalidContractStateTransitionException.class)
                    .hasMessageContaining("Contract cannot be resumed from status: TERMINATED");
        }
    }

    @Nested
    @DisplayName("3. Separation of Duties Enforcement")
    class SeparationOfDutiesTests {

        @Test
        @DisplayName("Should throw ContractSeparationOfDutiesViolationException when creator attempts to approve their own contract")
        void shouldDisallowSelfApproval() {
            draftContract.setStatus(ContractStatus.PENDING_APPROVAL);
            draftContract.setCreatedByUserId(salesCreator.getId()); // salesCreator created it
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));

            ApproveContractRequest req = ApproveContractRequest.builder()
                    .comments("I approve my own contract")
                    .build();

            assertThatThrownBy(() -> lifecycleService.approveContract(1L, req, salesCreator))
                    .isInstanceOf(ContractSeparationOfDutiesViolationException.class)
                    .hasMessageContaining("Separation of duties violation");

            verify(approvalRecordRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("4. Contract Versioning & Immutability")
    class VersioningAndImmutabilityTests {

        @Test
        @DisplayName("Should reject direct mutation of approved active contract draft terms")
        void shouldPreventModifyingApprovedContractDirectly() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));

            UpdateContractRequest updateReq = UpdateContractRequest.builder()
                    .title("Silently changed title")
                    .negotiatedPrice(new BigDecimal("10.00"))
                    .build();

            assertThatThrownBy(() -> lifecycleService.updateDraft(1L, updateReq, salesCreator))
                    .isInstanceOf(InvalidContractStateTransitionException.class)
                    .hasMessageContaining("Only DRAFT contracts can be edited");
        }

        @Test
        @DisplayName("Should create new contract version for negotiated amendment while preserving historical version")
        void shouldCreateAmendmentVersionSuccessfully() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            draftContract.setCurrentVersionNumber(1);
            when(contractRepository.findById(1L)).thenReturn(Optional.of(draftContract));

            CreateContractVersionRequest amendReq = CreateContractVersionRequest.builder()
                    .negotiatedPrice(new BigDecimal("180000.00"))
                    .committedSeats(20)
                    .additionalSeatPrice(new BigDecimal("4500.00"))
                    .changeReason("Added 10 more seats for expansion")
                    .effectiveStartDate(LocalDateTime.now().plusDays(1))
                    .effectiveEndDate(LocalDateTime.now().plusYears(1))
                    .build();

            when(versionRepository.save(any(ContractVersionEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ContractVersionDto vDto = lifecycleService.createAmendmentVersion(1L, amendReq, salesCreator);

            assertThat(vDto.getVersionNumber()).isEqualTo(2);
            assertThat(vDto.getNegotiatedPrice()).isEqualByComparingTo("180000.00");
            assertThat(vDto.getCommittedSeats()).isEqualTo(20);
            assertThat(vDto.getStatus()).isEqualTo(ContractVersionStatus.DRAFT);
            assertThat(vDto.getChangeReason()).isEqualTo("Added 10 more seats for expansion");
        }
    }

    @Nested
    @DisplayName("5. Tenant Isolation & Confidentiality Masking")
    class TenantIsolationAndConfidentialityTests {

        @Test
        @DisplayName("Should mask confidential internal notes for tenant users (non-platform admins)")
        void shouldMaskInternalNotesForTenantUsers() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            draftContract.setInternalNotes("Top secret margin floor: 18%");
            when(contractRepository.findByCompanyIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(draftContract));

            // companyAdmin is not platform admin (isPlatformAdmin = false)
            List<EnterpriseContractDto> dtoList = lifecycleService.getContractsByCompany(10L, false);

            assertThat(dtoList).isNotEmpty();
            EnterpriseContractDto customerDto = dtoList.get(0);
            assertThat(customerDto.getInternalNotes()).isNull(); // Masked!
            assertThat(customerDto.getNegotiatedPrice()).isEqualByComparingTo("150000.00");
        }

        @Test
        @DisplayName("Should reveal internal notes to platform super admins")
        void shouldRevealInternalNotesToSuperAdmins() {
            draftContract.setStatus(ContractStatus.ACTIVE);
            draftContract.setInternalNotes("Top secret margin floor: 18%");
            when(contractRepository.findByCompanyIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(draftContract));

            // Platform super admin (isPlatformAdmin = true)
            List<EnterpriseContractDto> dtoList = lifecycleService.getContractsByCompany(10L, true);

            assertThat(dtoList).isNotEmpty();
            EnterpriseContractDto adminDto = dtoList.get(0);
            assertThat(adminDto.getInternalNotes()).isEqualTo("Top secret margin floor: 18%");
        }
    }
}
