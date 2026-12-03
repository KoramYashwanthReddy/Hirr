package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 05: Dynamic Job Creation Forms, Draft Management & Input Validation Test Suite.
 * Validates draft persistence, partial validation, publication enforcement,
 * quota consumption isolation, and tenant boundary security.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Dynamic Job Creation Forms & Draft Management Test Suite")
class JobCreationFormAndDraftIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.config.redis.CacheInvalidationService> cacheInvalidationServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.jobs.form.repository.JobFormRepository> jobFormRepositoryProvider;

    private JobManagementServiceImpl jobManagementService;
    private JobManagementController jobManagementController;

    @BeforeEach
    void setUp() {
        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                companyAccessPolicyService,
                entitlementService,
                jobPostingQuotaRepository,
                outboxServiceProvider,
                cacheInvalidationServiceProvider,
                auditLogServiceProvider,
                jobFormRepositoryProvider
        );

        jobManagementController = new JobManagementController(jobManagementService);
    }

    private void authenticateUser(String username, Long userId, Role role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email(username)
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role.name())))
                .build();

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Nested
    @DisplayName("1. Draft Creation & Partial Validation")
    class DraftCreationTests {

        @Test
        @DisplayName("WS5.01: Saves draft with minimal incomplete fields (zero quota consumed)")
        void testSaveDraftWithIncompleteFieldsSucceeds() {
            authenticateUser("poster@test.com", 601L, Role.USER);

            JobDraftRequest draftReq = JobDraftRequest.builder()
                    .title("Draft Frontend Engineer")
                    // department, location, description deliberately omitted
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(901L);
                return jp;
            });

            JobResponse response = jobManagementService.saveDraft(draftReq, "poster@test.com", 601L);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isEqualTo(901L);
            assertThat(response.getStatus()).isEqualTo("DRAFT");
            assertThat(response.getTitle()).isEqualTo("Draft Frontend Engineer");
            assertThat(response.getUserId()).isEqualTo(601L);

            // Crucial: No quota check or post consumption should have occurred
            verifyNoInteractions(jobPostingQuotaRepository);
            verifyNoInteractions(entitlementService);
        }

        @Test
        @DisplayName("WS5.01a: Ignores client-supplied owner and binds draft to authenticated user")
        void testDraftOwnerIsServerDerived() {
            authenticateUser("poster@test.com", 601L, Role.USER);

            JobDraftRequest draftReq = JobDraftRequest.builder()
                    .title("Server-bound Draft")
                    .userId(99999L)
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(902L);
                return jp;
            });

            JobResponse response = jobManagementService.saveDraft(draftReq, "poster@test.com", 601L);

            assertThat(response.getUserId()).isEqualTo(601L);
            verify(jobPostingRepository).save(argThat(job -> job.getUserId().equals(601L)));
        }

        @Test
        @DisplayName("WS5.02: Saves draft with blank title defaulting to 'Untitled Draft'")
        void testSaveDraftDefaultsBlankTitle() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            Company company = Company.builder().id(10L).name("Acme Corp").domain("acme.com").build();
            when(companyRepository.findById(10L)).thenReturn(Optional.of(company));

            JobDraftRequest draftReq = JobDraftRequest.builder()
                    .companyId(10L)
                    .title("   ") // blank
                    .build();

            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(902L);
                return jp;
            });

            JobResponse response = jobManagementService.saveDraft(draftReq, "recruiter@acme.com", 602L);

            assertThat(response).isNotNull();
            assertThat(response.getTitle()).isEqualTo("Untitled Draft");
            assertThat(response.getStatus()).isEqualTo("DRAFT");
            assertThat(response.getCompanyId()).isEqualTo(10L);
        }

        @Test
        @DisplayName("WS5.03: Rejects draft if minimum salary exceeds maximum salary")
        void testSaveDraftRejectsInvertedSalary() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobDraftRequest draftReq = JobDraftRequest.builder()
                    .title("Architect")
                    .salaryMin(2500000.0)
                    .salaryMax(1500000.0) // min > max
                    .build();

            assertThatThrownBy(() -> jobManagementService.saveDraft(draftReq, "recruiter@acme.com", 602L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot exceed maximum salary");
        }

        @Test
        @DisplayName("WS5.04: Rejects draft if salary contains negative numbers")
        void testSaveDraftRejectsNegativeSalary() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobDraftRequest draftReq = JobDraftRequest.builder()
                    .title("QA Lead")
                    .salaryMin(-50000.0)
                    .build();

            assertThatThrownBy(() -> jobManagementService.saveDraft(draftReq, "recruiter@acme.com", 602L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot be negative");
        }
    }

    @Nested
    @DisplayName("2. Draft Update & Optimistic Locking")
    class DraftUpdateTests {

        @Test
        @DisplayName("WS5.05: Updates existing draft successfully preserving DRAFT status")
        void testUpdateDraftSuccessfully() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(905L)
                    .companyId(10L)
                    .title("Draft Title")
                    .status("DRAFT")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(905L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobDraftRequest updateReq = JobDraftRequest.builder()
                    .title("Updated Draft Title")
                    .department("Engineering")
                    .version(1L)
                    .build();

            JobResponse response = jobManagementService.updateDraft(905L, updateReq, "recruiter@acme.com", 602L);

            assertThat(response).isNotNull();
            assertThat(response.getTitle()).isEqualTo("Updated Draft Title");
            assertThat(response.getDepartment()).isEqualTo("Engineering");
            assertThat(response.getStatus()).isEqualTo("DRAFT");
        }

        @Test
        @DisplayName("WS5.06: Rejects draft update on optimistic lock version mismatch")
        void testUpdateDraftOptimisticLockFailure() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting existing = JobPosting.builder()
                    .id(906L)
                    .companyId(10L)
                    .title("Draft Title")
                    .version(2L) // Current version is 2
                    .build();

            when(jobPostingRepository.findById(906L)).thenReturn(Optional.of(existing));

            JobDraftRequest updateReq = JobDraftRequest.builder()
                    .title("Stale Update")
                    .version(1L) // Client sends stale version 1
                    .build();

            assertThatThrownBy(() -> jobManagementService.updateDraft(906L, updateReq, "recruiter@acme.com", 602L))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        }

        @Test
        @DisplayName("WS5.07: Rejects draft update by unauthorized non-owner user")
        void testUpdateDraftUnauthorizedUser() {
            authenticateUser("other@user.com", 777L, Role.USER);

            JobPosting existing = JobPosting.builder()
                    .id(907L)
                    .userId(601L) // Owned by 601
                    .title("User 601 Draft")
                    .build();

            when(jobPostingRepository.findById(907L)).thenReturn(Optional.of(existing));

            JobDraftRequest updateReq = JobDraftRequest.builder().title("Hacked").build();

            assertThatThrownBy(() -> jobManagementService.updateDraft(907L, updateReq, "other@user.com", 777L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("Access denied: you do not own draft job posting 907");
        }
    }

    @Nested
    @DisplayName("3. Draft Publication Validation & Quota Enforcement")
    class DraftPublicationTests {

        @Test
        @DisplayName("WS5.08: Rejects publication when required fields are missing")
        void testPublishDraftRejectsMissingRequiredFields() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting incompleteJob = JobPosting.builder()
                    .id(908L)
                    .companyId(10L)
                    .title("Incomplete Engineer")
                    // department, location, description missing
                    .status("DRAFT")
                    .build();

            when(jobPostingRepository.findById(908L)).thenReturn(Optional.of(incompleteJob));

            assertThatThrownBy(() -> jobManagementService.publishJob(908L, "recruiter@acme.com", 602L, 10L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Department is required to publish requisition");
        }

        @Test
        @DisplayName("WS5.09: Rejects publication when description is missing")
        void testPublishDraftRejectsMissingDescription() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting incompleteJob = JobPosting.builder()
                    .id(909L)
                    .companyId(10L)
                    .title("Full Engineer")
                    .department("Engineering")
                    .location("Bengaluru, India")
                    // description is null
                    .status("DRAFT")
                    .build();

            when(jobPostingRepository.findById(909L)).thenReturn(Optional.of(incompleteJob));

            assertThatThrownBy(() -> jobManagementService.publishJob(909L, "recruiter@acme.com", 602L, 10L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job description is required to publish requisition");
        }

        @Test
        @DisplayName("WS5.10: Successfully publishes draft and enforces company quota")
        void testPublishDraftEnforcesCompanyQuotaAndTransitionsStatus() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting completeDraft = JobPosting.builder()
                    .id(910L)
                    .companyId(10L)
                    .title("Staff Security Architect")
                    .department("Information Security")
                    .location("Bengaluru, India")
                    .description("Lead platform cybersecurity and identity architectures.")
                    .employmentType("Full-time")
                    .status("DRAFT")
                    .build();

            when(jobPostingRepository.findById(910L)).thenReturn(Optional.of(completeDraft));
            when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(10L, "ACTIVE")).thenReturn(5L);
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.publishJob(910L, "recruiter@acme.com", 602L, 10L);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo("ACTIVE");
            assertThat(response.getPublishedAt()).isNotNull();

            // Verify company quota was enforced on publication
            verify(entitlementService).enforceJobPostingQuota(10L, 5);
        }

        @Test
        @DisplayName("WS5.11: Successfully publishes draft for individual poster and consumes credit")
        void testPublishDraftConsumesIndividualQuota() {
            authenticateUser("individual@poster.com", 801L, Role.USER);

            JobPosting completeDraft = JobPosting.builder()
                    .id(911L)
                    .userId(801L)
                    .title("Freelance Flutter Developer")
                    .department("Mobile")
                    .location("Remote")
                    .description("Build modular mobile client app.")
                    .employmentType("Contract")
                    .status("DRAFT")
                    .build();

            when(jobPostingRepository.findById(911L)).thenReturn(Optional.of(completeDraft));

            JobPostingQuota freeQuota = JobPostingQuota.builder()
                    .userId(801L)
                    .planTier("FREE")
                    .totalPostsAllocated(1)
                    .postsConsumed(0)
                    .maxActiveJobs(1)
                    .activeJobsCount(0)
                    .build();

            when(jobPostingQuotaRepository.findActiveQuotaByUserId(eq(801L), any(LocalDateTime.class)))
                    .thenReturn(Optional.of(freeQuota));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> inv.getArgument(0));

            JobResponse response = jobManagementService.publishJob(911L, "individual@poster.com", 801L, null);

            assertThat(response).isNotNull();
            assertThat(response.getStatus()).isEqualTo("ACTIVE");

            // Verify quota was consumed on publication
            ArgumentCaptor<JobPostingQuota> quotaCaptor = ArgumentCaptor.forClass(JobPostingQuota.class);
            verify(jobPostingQuotaRepository).save(quotaCaptor.capture());
            JobPostingQuota savedQuota = quotaCaptor.getValue();
            assertThat(savedQuota.getPostsConsumed()).isEqualTo(1);
            assertThat(savedQuota.getActiveJobsCount()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("4. Dynamic Form Configuration & Controller Endpoints")
    class DynamicFormConfigTests {

        @Test
        @DisplayName("WS5.12: Retrieves canonical 7-section form metadata configuration")
        void testGetJobFormConfigReturnsAll7Sections() {
            JobFormConfigDto config = jobManagementService.getJobFormConfig();

            assertThat(config).isNotNull();
            assertThat(config.getVersion()).isEqualTo("1.0.0");
            assertThat(config.getSections()).hasSize(7);

            List<String> sectionKeys = config.getSections().stream()
                    .map(JobFormSectionConfigDto::getSectionKey)
                    .toList();

            assertThat(sectionKeys).containsExactly(
                    "overview",
                    "description",
                    "location",
                    "compensation",
                    "experience",
                    "application",
                    "review"
            );

            // Verify Section C conditional remote rule
            JobFormSectionConfigDto locationSection = config.getSections().get(2);
            JobFormFieldConfigDto remoteField = locationSection.getFields().stream()
                    .filter(f -> "remoteEligibility".equals(f.getFieldKey()))
                    .findFirst()
                    .orElse(null);

            assertThat(remoteField).isNotNull();
            assertThat(remoteField.getConditionalRule()).isNotNull();
            assertThat(remoteField.getConditionalRule().get("dependsOnFieldKey")).isEqualTo("workMode");

            // Verify Section D salary toggle conditional rules
            JobFormSectionConfigDto compSection = config.getSections().get(3);
            JobFormFieldConfigDto minSalary = compSection.getFields().stream()
                    .filter(f -> "salaryMin".equals(f.getFieldKey()))
                    .findFirst()
                    .orElse(null);

            assertThat(minSalary).isNotNull();
            assertThat(minSalary.getConditionalRule().get("dependsOnFieldKey")).isEqualTo("displaySalary");
        }

        @Test
        @DisplayName("WS5.13: Controller draft and config endpoints return standardized ApiResponse")
        void testControllerDraftAndConfigEndpoints() {
            UserPrincipal principal = UserPrincipal.builder().id(999L).email("admin").build();

            // Form config endpoint
            var configResp = jobManagementController.getJobFormConfig();
            assertThat(configResp.getStatusCode().value()).isEqualTo(200);
            assertThat(configResp.getBody().isSuccess()).isTrue();
            assertThat(configResp.getBody().getData().getSections()).hasSize(7);

            // Drafts list endpoint
            Page<JobPosting> page = new PageImpl<>(List.of(
                    JobPosting.builder().id(1L).title("Draft 1").status("DRAFT").build()
            ));
            when(jobPostingRepository.findByUserIdAndStatusIgnoreCase(eq(999L), eq("DRAFT"), any(Pageable.class)))
                    .thenReturn(page);

            var draftsResp = jobManagementController.getDrafts(null, 0, 10, principal);
            assertThat(draftsResp.getStatusCode().value()).isEqualTo(200);
            assertThat(draftsResp.getBody().getData().getContent()).hasSize(1);
            assertThat(draftsResp.getBody().getData().getContent().get(0).getTitle()).isEqualTo("Draft 1");
        }

        @Test
        @DisplayName("WS5.14: Duplicate job clones existing job as new DRAFT with '(Copy)' title suffix")
        void testDuplicateJobClonesToDraft() {
            authenticateUser("recruiter@acme.com", 602L, Role.COMPANY_ADMIN);

            JobPosting original = JobPosting.builder()
                    .id(1001L)
                    .companyId(10L)
                    .company("Acme Corp")
                    .title("Staff Reliability Architect")
                    .department("Infrastructure")
                    .location("Bengaluru, India")
                    .employmentType("Full-time")
                    .workMode("Hybrid")
                    .salaryMin(new java.math.BigDecimal("3500000"))
                    .salaryMax(new java.math.BigDecimal("5000000"))
                    .currency("INR")
                    .benefits("Full Medical, ESPP, Remote Stipend")
                    .customFields("{\"env\":\"prod\"}")
                    .status("PUBLISHED")
                    .applicationsCount(45)
                    .viewsCount(230)
                    .savedCount(12)
                    .build();

            when(jobPostingRepository.findById(1001L)).thenReturn(Optional.of(original));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(inv -> {
                JobPosting jp = inv.getArgument(0);
                jp.setId(2002L);
                return jp;
            });

            JobResponse duplicated = jobManagementService.duplicateJob(1001L, 10L, "recruiter@acme.com", 602L);

            assertThat(duplicated).isNotNull();
            assertThat(duplicated.getId()).isEqualTo(2002L);
            assertThat(duplicated.getTitle()).isEqualTo("Staff Reliability Architect (Copy)");
            assertThat(duplicated.getStatus()).isEqualTo("DRAFT");
            assertThat(duplicated.getBenefits()).isEqualTo("Full Medical, ESPP, Remote Stipend");
            assertThat(duplicated.getCustomFields()).isEqualTo("{\"env\":\"prod\"}");
            // Reset counters
            assertThat(duplicated.getApplicationsCount()).isEqualTo(0);
            assertThat(duplicated.getViewsCount()).isEqualTo(0);
            assertThat(duplicated.getSavedCount()).isEqualTo(0);
        }

        @Test
        @DisplayName("WS5.15: Dynamic form config exposes benefits in Section D and customFields in Section G")
        void testDynamicFormConfigContainsBenefitsAndCustomFields() {
            JobFormConfigDto config = jobManagementService.getJobFormConfig();

            // Section D has benefits
            JobFormSectionConfigDto compSection = config.getSections().get(3);
            boolean hasBenefits = compSection.getFields().stream()
                    .anyMatch(f -> "benefits".equals(f.getFieldKey()));
            assertThat(hasBenefits).isTrue();

            // Section G has customFields
            JobFormSectionConfigDto reviewSection = config.getSections().get(6);
            boolean hasCustomFields = reviewSection.getFields().stream()
                    .anyMatch(f -> "customFields".equals(f.getFieldKey()));
            assertThat(hasCustomFields).isTrue();
        }
    }
}
