package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.JobDraftRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.dto.JobUpdateRequest;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 06: Job Editing, Versioning & Concurrent Update Protection Test Suite.
 * Validates optimistic concurrency locking, HTTP 409 conflict detection,
 * partial updates, immutable metadata protection, role boundaries, zero quota consumption,
 * and ETag / If-Match HTTP header propagation.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Module 06: Job Editing & Concurrency Protection Test Suite")
class JobEditingAndConcurrencyIntegrationTest {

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
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private JobManagementService jobManagementService;
    private JobManagementController jobManagementController;

    private UserPrincipal companyAdminPrincipal;
    private UserPrincipal individualPosterPrincipal;

    @BeforeEach
    void setUp() {
        lenient().when(auditLogServiceProvider.getIfAvailable()).thenReturn(auditLogService);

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
                null
        );

        jobManagementController = new JobManagementController(jobManagementService);

        companyAdminPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .authorities(Collections.emptyList())
                .build();

        individualPosterPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("poster@indie.com")
                .role(Role.USER)
                .authorities(Collections.emptyList())
                .build();
    }

    @Nested
    @DisplayName("1. Optimistic Locking & Concurrency Protection")
    class ConcurrencyAndLockingTests {

        @Test
        @DisplayName("Should successfully update job when expected version matches server version")
        void testSuccessfulJobUpdateWithMatchingVersion() {
            // Arrange
            JobPosting existing = JobPosting.builder()
                    .id(10L)
                    .companyId(1L)
                    .company("Acme Corp")
                    .title("Backend Engineer")
                    .department("Engineering")
                    .location("Bengaluru")
                    .employmentType("Full-time")
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting p = invocation.getArgument(0);
                p.setVersion(2L); // Hibernate increments version on flush
                return p;
            });

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Senior Backend Engineer")
                    .version(1L)
                    .build();

            // Act
            JobResponse resp = jobManagementService.updateJob(10L, req, "admin@acme.com", 101L);

            // Assert
            assertThat(resp).isNotNull();
            assertThat(resp.getTitle()).isEqualTo("Senior Backend Engineer");
            assertThat(resp.getVersion()).isEqualTo(2L);

            verify(jobPostingRepository).save(existing);
            verify(companyAccessPolicyService).enforceRecruitmentAccess(1L, "admin@acme.com", "UPDATE_JOB");
        }

        @Test
        @DisplayName("Should reject stale job update when client version does not match server version")
        void testStaleJobUpdateRejectedWithOptimisticLockException() {
            // Arrange: Server job has been updated to version 2 by another user
            JobPosting existing = JobPosting.builder()
                    .id(10L)
                    .companyId(1L)
                    .title("Backend Engineer")
                    .version(2L)
                    .build();

            when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(existing));

            // Client submits update based on stale version 1
            JobUpdateRequest staleReq = JobUpdateRequest.builder()
                    .title("Outdated Edit")
                    .version(1L)
                    .build();

            // Act & Assert
            assertThatThrownBy(() -> jobManagementService.updateJob(10L, staleReq, "admin@acme.com", 101L))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);

            verify(jobPostingRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should reject stale draft update when version does not match")
        void testStaleDraftUpdateRejectedWithOptimisticLockException() {
            // Arrange: Draft is at version 3
            JobPosting existingDraft = JobPosting.builder()
                    .id(55L)
                    .companyId(1L)
                    .title("Draft Requisition")
                    .status("DRAFT")
                    .version(3L)
                    .build();

            when(jobPostingRepository.findById(55L)).thenReturn(Optional.of(existingDraft));

            JobDraftRequest staleDraftReq = JobDraftRequest.builder()
                    .title("Stale Autosave")
                    .version(2L)
                    .build();

            // Act & Assert
            assertThatThrownBy(() -> jobManagementService.updateDraft(55L, staleDraftReq, "admin@acme.com", 101L))
                    .isInstanceOf(ObjectOptimisticLockingFailureException.class);

            verify(jobPostingRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("2. Partial Updates & Field Preservation")
    class PartialUpdateTests {

        @Test
        @DisplayName("Partial update must preserve omitted fields intact without accidental data loss")
        void testPartialUpdatePreservesOmittedFields() {
            // Arrange
            JobPosting existing = JobPosting.builder()
                    .id(20L)
                    .companyId(1L)
                    .title("Frontend Developer")
                    .subtitle("Original Subtitle")
                    .department("UI Engineering")
                    .location("Remote")
                    .employmentType("Full-time")
                    .experienceLevel("Mid-level")
                    .openingsCount(3)
                    .salaryRange("INR 1200000 - 1800000")
                    .description("Original thorough description text...")
                    .skills("React, CSS, JavaScript")
                    .contactEmail("hr@acme.com")
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(20L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Only update title and openingsCount, leave other fields null/omitted
            JobUpdateRequest partialReq = JobUpdateRequest.builder()
                    .title("Staff Frontend Architect")
                    .openingsCount(5)
                    .version(1L)
                    .build();

            // Act
            JobResponse resp = jobManagementService.updateJob(20L, partialReq, "admin@acme.com", 101L);

            // Assert
            assertThat(resp.getTitle()).isEqualTo("Staff Frontend Architect");
            assertThat(resp.getOpeningsCount()).isEqualTo(5);
            // Verify omitted fields preserved
            assertThat(resp.getSubtitle()).isEqualTo("Original Subtitle");
            assertThat(resp.getDepartment()).isEqualTo("UI Engineering");
            assertThat(resp.getLocation()).isEqualTo("Remote");
            assertThat(resp.getSalaryRange()).isEqualTo("INR 1200000 - 1800000");
            assertThat(resp.getDescription()).isEqualTo("Original thorough description text...");
            assertThat(resp.getSkills()).isEqualTo("React, CSS, JavaScript");
            assertThat(resp.getContactEmail()).isEqualTo("hr@acme.com");
        }
    }

    @Nested
    @DisplayName("3. Immutable Metadata & Ownership Protection")
    class ImmutableMetadataTests {

        @Test
        @DisplayName("Should reject attempt to reassign job ownership userId via update")
        void testCannotReassignJobOwnerUserId() {
            JobPosting existing = JobPosting.builder()
                    .id(30L)
                    .userId(202L)
                    .title("Indie Game Developer")
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(30L)).thenReturn(Optional.of(existing));

            JobUpdateRequest maliciousReq = JobUpdateRequest.builder()
                    .title("Attempted Ownership Hijack")
                    .userId(999L) // Trying to reassign owner
                    .version(1L)
                    .build();

            assertThatThrownBy(() -> jobManagementService.updateJob(30L, maliciousReq, "poster@indie.com", 202L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cannot reassign job ownership userId via update");

            verify(jobPostingRepository, never()).save(any());
        }

        @Test
        @DisplayName("System metadata (id, companyId, createdAt, postedBy, applicationsCount) remains immutable")
        void testSystemMetadataRemainsImmutable() {
            LocalDateTime originalCreatedAt = LocalDateTime.of(2026, 1, 15, 10, 0);
            JobPosting existing = JobPosting.builder()
                    .id(40L)
                    .companyId(1L)
                    .userId(null)
                    .title("Platform Engineer")
                    .department("Infrastructure")
                    .location("Hyderabad")
                    .postedBy("OriginalRecruiter")
                    .applicationsCount(42)
                    .viewsCount(150)
                    .savedCount(25)
                    .createdAt(originalCreatedAt)
                    .status("ACTIVE")
                    .version(2L)
                    .build();

            when(jobPostingRepository.findById(40L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> invocation.getArgument(0));

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Lead Platform Engineer")
                    .version(2L)
                    .build();

            JobResponse resp = jobManagementService.updateJob(40L, req, "admin@acme.com", 101L);

            assertThat(resp.getTitle()).isEqualTo("Lead Platform Engineer");
            assertThat(existing.getId()).isEqualTo(40L);
            assertThat(existing.getCompanyId()).isEqualTo(1L);
            assertThat(existing.getPostedBy()).isEqualTo("OriginalRecruiter");
            assertThat(existing.getApplicationsCount()).isEqualTo(42);
            assertThat(existing.getViewsCount()).isEqualTo(150);
            assertThat(existing.getSavedCount()).isEqualTo(25);
            assertThat(existing.getCreatedAt()).isEqualTo(originalCreatedAt);
        }
    }

    @Nested
    @DisplayName("4. Role Boundaries & Tenant Isolation")
    class RoleAndTenantSecurityTests {

        @Test
        @DisplayName("Should block cross-tenant job updates by non-member recruiters")
        void testCrossTenantJobUpdateBlocked() {
            JobPosting companyAJob = JobPosting.builder()
                    .id(50L)
                    .companyId(10L)
                    .title("Company A Job")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(50L)).thenReturn(Optional.of(companyAJob));
            doThrow(new UnauthorizedException("Access denied: Recruiter is not authorized for company 10"))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(10L, "recruiter@othercorp.com", "UPDATE_JOB");

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Malicious Cross-Tenant Edit")
                    .version(1L)
                    .build();

            assertThatThrownBy(() -> jobManagementService.updateJob(50L, req, "recruiter@othercorp.com", 999L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("not authorized");

            verify(jobPostingRepository, never()).save(any());
        }

        @Test
        @DisplayName("Should block individual poster from updating another user's job")
        void testIndividualCannotEditAnotherUsersJob() {
            JobPosting userJob = JobPosting.builder()
                    .id(60L)
                    .userId(202L)
                    .title("User 202's Job")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(60L)).thenReturn(Optional.of(userJob));

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Hacked Title")
                    .version(1L)
                    .build();

            // User 303 attempts to edit User 202's job
            assertThatThrownBy(() -> jobManagementService.updateJob(60L, req, "intruder@domain.com", 303L))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("you do not own job posting 60");

            verify(jobPostingRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("5. Quota Safety & Ordinary Edits")
    class QuotaSafetyTests {

        @Test
        @DisplayName("Editing an existing active job must NOT consume new posting quota or credits")
        void testOrdinaryJobEditDoesNotConsumeQuota() {
            JobPosting existing = JobPosting.builder()
                    .id(70L)
                    .companyId(1L)
                    .title("DevOps Engineer")
                    .department("Cloud")
                    .location("Remote")
                    .status("ACTIVE")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(70L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> invocation.getArgument(0));

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Senior Cloud DevOps Engineer")
                    .version(1L)
                    .build();

            JobResponse resp = jobManagementService.updateJob(70L, req, "admin@acme.com", 101L);

            assertThat(resp).isNotNull();
            // Verify entitlement / quota methods were NEVER invoked
            verify(entitlementService, never()).enforceTotalPostingAllowance(anyLong(), anyInt());
            verify(entitlementService, never()).enforceJobPostingQuota(anyLong(), anyInt());
            verify(jobPostingQuotaRepository, never()).findActiveQuotaByUserId(anyLong(), any());
        }
    }

    @Nested
    @DisplayName("6. HTTP ETag & If-Match Controller Contract")
    class ControllerHttpHeaderTests {

        @Test
        @DisplayName("GET /manage/{id} should return ETag header matching job version")
        void testGetJobByIdReturnsETag() {
            JobPosting job = JobPosting.builder()
                    .id(80L)
                    .companyId(1L)
                    .title("Security Engineer")
                    .department("Security")
                    .location("Remote")
                    .status("ACTIVE")
                    .version(5L)
                    .build();

            when(jobPostingRepository.findById(80L)).thenReturn(Optional.of(job));

            ResponseEntity<ApiResponse<JobResponse>> responseEntity = jobManagementController.getJobById(80L, 1L, companyAdminPrincipal);

            assertThat(responseEntity.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(responseEntity.getHeaders().getETag()).isEqualTo("\"5\"");
            assertThat(responseEntity.getBody().getData().getVersion()).isEqualTo(5L);
        }

        @Test
        @DisplayName("PUT /manage/{id} should parse If-Match header and set version on update request")
        void testUpdateJobParsesIfMatchHeader() {
            JobPosting job = JobPosting.builder()
                    .id(90L)
                    .companyId(1L)
                    .title("Original Title")
                    .version(2L)
                    .build();

            when(jobPostingRepository.findById(90L)).thenReturn(Optional.of(job));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting p = invocation.getArgument(0);
                p.setVersion(3L);
                return p;
            });

            // Request without explicit body version, but supplied via If-Match header
            JobUpdateRequest reqWithoutVersion = JobUpdateRequest.builder()
                    .title("Updated via Header")
                    .build();

            ResponseEntity<ApiResponse<JobResponse>> respEntity = jobManagementController.updateJob(
                    90L,
                    "\"2\"", // If-Match header
                    reqWithoutVersion,
                    companyAdminPrincipal
            );

            assertThat(respEntity.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(respEntity.getHeaders().getETag()).isEqualTo("\"3\"");
            assertThat(respEntity.getBody().getData().getTitle()).isEqualTo("Updated via Header");
            assertThat(respEntity.getBody().getData().getVersion()).isEqualTo(3L);
        }
    }

    @Nested
    @DisplayName("7. Audit Log Trail & Field Change Tracking")
    class AuditLogTests {

        @Test
        @DisplayName("Audit log must record field-level diffs and version transition")
        void testAuditLogRecordsFieldChanges() {
            JobPosting existing = JobPosting.builder()
                    .id(100L)
                    .companyId(1L)
                    .title("Software Engineer")
                    .department("Core")
                    .location("Pune")
                    .version(1L)
                    .build();

            when(jobPostingRepository.findById(100L)).thenReturn(Optional.of(existing));
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> {
                JobPosting p = invocation.getArgument(0);
                p.setVersion(2L);
                return p;
            });

            JobUpdateRequest req = JobUpdateRequest.builder()
                    .title("Principal Software Engineer")
                    .department("Advanced Platform")
                    .version(1L)
                    .build();

            jobManagementService.updateJob(100L, req, "admin@acme.com", 101L);

            ArgumentCaptor<String> detailsCaptor = ArgumentCaptor.forClass(String.class);
            verify(auditLogService).logAction(
                    isNull(),
                    eq("admin@acme.com"),
                    eq(100L),
                    isNull(),
                    eq("UPDATE_JOB"),
                    detailsCaptor.capture()
            );

            String details = detailsCaptor.getValue();
            assertThat(details).contains("Principal Software Engineer");
            assertThat(details).contains("v1 -> v2");
            assertThat(details).contains("title");
            assertThat(details).contains("department");
        }
    }
}
