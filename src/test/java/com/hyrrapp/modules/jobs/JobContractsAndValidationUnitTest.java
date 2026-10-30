package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException;
import com.hyrrapp.modules.superadmin.dto.SuperAdminJobResponse;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 02: Jobs Domain Contracts, Validation, and DTO Mapping Tests")
public class JobContractsAndValidationUnitTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("WS2.01: Valid JobCreateRequest passes Bean Validation without violations")
    void testValidJobCreateRequest() {
        JobCreateRequest request = JobCreateRequest.builder()
                .title("Senior Backend Engineer")
                .description("Build scalable distributed systems with Java 21 and Spring Boot.")
                .department("Engineering")
                .location("Hyderabad, India")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .experienceLevel("Senior")
                .salaryRange("20 LPA - 35 LPA")
                .currency("INR")
                .skills("Java, Spring Boot, PostgreSQL, Kafka")
                .openingsCount(2)
                .build();

        Set<ConstraintViolation<JobCreateRequest>> violations = validator.validate(request);
        assertTrue(violations.isEmpty(), "Expected no validation violations for well-formed request");
    }

    @Test
    @DisplayName("WS2.02: Invalid JobCreateRequest rejects blank title, blank location, and invalid openingsCount")
    void testInvalidJobCreateRequestFailsValidation() {
        JobCreateRequest request = JobCreateRequest.builder()
                .title("") // Blank title
                .description("Some description")
                .department("Engineering")
                .location("   ") // Blank location
                .openingsCount(0) // Minimum is 1
                .build();

        Set<ConstraintViolation<JobCreateRequest>> violations = validator.validate(request);
        assertFalse(violations.isEmpty(), "Expected validation violations for blank and out-of-range fields");

        boolean hasTitleError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("title"));
        boolean hasLocationError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("location"));
        boolean hasOpeningsError = violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("openingsCount"));

        assertTrue(hasTitleError, "Must flag blank title");
        assertTrue(hasLocationError, "Must flag blank location");
        assertTrue(hasOpeningsError, "Must flag openingsCount < 1");
    }

    @Test
    @DisplayName("WS2.03: JobStatusUpdateRequest requires non-blank target status")
    void testJobStatusUpdateRequestValidation() {
        JobStatusUpdateRequest blankStatusRequest = JobStatusUpdateRequest.builder()
                .status("  ")
                .reason("Just testing")
                .build();

        Set<ConstraintViolation<JobStatusUpdateRequest>> violations = validator.validate(blankStatusRequest);
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("status")));

        JobStatusUpdateRequest validRequest = JobStatusUpdateRequest.builder()
                .status("PUBLISHED")
                .reason("Approved by hiring manager")
                .build();

        Set<ConstraintViolation<JobStatusUpdateRequest>> validViolations = validator.validate(validRequest);
        assertTrue(validViolations.isEmpty());
    }

    @Test
    @DisplayName("WS2.04: JobDtoMapper maps JobCreateRequest to JobPosting ensuring server invariants")
    void testJobDtoMapperToEntityEnforcesServerInvariants() {
        JobCreateRequest request = JobCreateRequest.builder()
                .title("Staff Cloud Architect")
                .description("Design AWS/GCP cloud platforms.")
                .department("Infrastructure")
                .location("Remote")
                .workMode("Remote")
                .employmentType("Full-time")
                .experienceLevel("Lead")
                .salaryRange("40 LPA - 60 LPA")
                .currency("INR")
                .skills("AWS, Kubernetes, Terraform")
                .openingsCount(1)
                .build();

        Long companyId = 55L;
        String companyName = "Enterprise Corp";
        String posterId = "recruiter-101";

        JobPosting entity = JobDtoMapper.toEntity(request, companyId, companyName, posterId);

        assertNotNull(entity);
        assertEquals("Staff Cloud Architect", entity.getTitle());
        assertEquals(companyId, entity.getCompanyId());
        assertEquals(companyName, entity.getCompany());
        assertEquals(posterId, entity.getPostedBy());
        assertEquals("ACTIVE", entity.getStatus());
        assertEquals(0, entity.getApplicationsCount(), "Server invariant: applicationsCount must initialize to 0");
        assertEquals(0, entity.getViewsCount(), "Server invariant: viewsCount must initialize to 0");
        assertEquals(0, entity.getSavedCount(), "Server invariant: savedCount must initialize to 0");
    }

    @Test
    @DisplayName("WS2.05: JobDtoMapper updates mutable fields while preserving identity and invariants")
    void testJobDtoMapperUpdateEntityPreservesInvariants() {
        JobPosting existing = JobPosting.builder()
                .id(999L)
                .companyId(55L)
                .company("Enterprise Corp")
                .postedBy("recruiter-101")
                .title("Old Title")
                .description("Old Description")
                .department("Old Dept")
                .location("Old Location")
                .employmentType("Contract")
                .status("DRAFT")
                .applicationsCount(12) // Invariant: must not be overwritten
                .viewsCount(250)      // Invariant: must not be overwritten
                .savedCount(45)       // Invariant: must not be overwritten
                .build();

        JobUpdateRequest updateRequest = JobUpdateRequest.builder()
                .title("New Title")
                .description("New Description")
                .department("New Dept")
                .location("New Location")
                .employmentType("Full-time")
                .experienceLevel("Senior")
                .salaryRange("25 LPA - 35 LPA")
                .skills("Go, Docker")
                .openingsCount(3)
                .build();

        JobDtoMapper.updateEntity(existing, updateRequest);

        assertEquals(999L, existing.getId(), "Job ID must not change");
        assertEquals(55L, existing.getCompanyId(), "Company ID must not change");
        assertEquals("recruiter-101", existing.getPostedBy(), "Poster ID must not change");
        assertEquals("New Title", existing.getTitle());
        assertEquals("New Description", existing.getDescription());
        assertEquals("New Dept", existing.getDepartment());
        assertEquals("New Location", existing.getLocation());
        assertEquals(12, existing.getApplicationsCount(), "applicationsCount invariant must be preserved");
        assertEquals(250, existing.getViewsCount(), "viewsCount invariant must be preserved");
        assertEquals(45, existing.getSavedCount(), "savedCount invariant must be preserved");
    }

    @Test
    @DisplayName("WS2.06: JobDtoMapper maps JobPosting to standardized JobResponse")
    void testJobDtoMapperToResponse() {
        JobPosting entity = JobPosting.builder()
                .id(777L)
                .companyId(88L)
                .company("Acme Global")
                .postedBy("recruiter-12")
                .title("Principal Security Engineer")
                .description("Drive zero-trust architecture.")
                .department("Security")
                .location("Bengaluru")
                .employmentType("Full-time")
                .experienceLevel("Staff")
                .salaryRange("35 LPA - 55 LPA")
                .skills("OAuth2, SAML, PenTesting")
                .status("PUBLISHED")
                .openingsCount(1)
                .applicationsCount(15)
                .viewsCount(420)
                .savedCount(33)
                .createdAt(LocalDateTime.now().minusDays(2))
                .version(3L)
                .build();

        JobResponse response = JobDtoMapper.toResponse(entity);

        assertNotNull(response);
        assertEquals(777L, response.getId());
        assertEquals(88L, response.getCompanyId());
        assertEquals("Acme Global", response.getCompany());
        assertEquals("recruiter-12", response.getPostedBy());
        assertEquals("Principal Security Engineer", response.getTitle());
        assertEquals("PUBLISHED", response.getStatus());
        assertEquals(15, response.getApplicationsCount());
        assertEquals(420, response.getViewsCount());
        assertEquals(33, response.getSavedCount());
        assertEquals(3L, response.getVersion());
    }

    @Test
    @DisplayName("WS2.07: Compatibility Adapters correctly bridge CompanyJobDto and SuperAdminJobResponse")
    void testCompatibilityAdapters() {
        JobPosting entity = JobPosting.builder()
                .id(500L)
                .companyId(10L)
                .company("Tech Innovations")
                .title("DevOps Lead")
                .status("PUBLISHED")
                .applicationsCount(7)
                .viewsCount(100)
                .savedCount(14)
                .build();

        // Entity to CompanyJobDto
        CompanyJobDto companyDto = JobDtoMapper.toCompanyJobDto(entity);
        assertEquals(500L, companyDto.getId());
        assertEquals("DevOps Lead", companyDto.getTitle());

        // Entity to SuperAdminJobResponse
        SuperAdminJobResponse adminDto = JobDtoMapper.toSuperAdminJobResponse(entity);
        assertEquals(500L, adminDto.getId());
        assertEquals("DevOps Lead", adminDto.getTitle());
        assertEquals("Tech Innovations", adminDto.getCompany());

        // CompanyJobDto to JobCreateRequest
        JobCreateRequest requestFromCompany = JobDtoMapper.fromCompanyJobDto(companyDto, 10L, "Tech Innovations");
        assertEquals("DevOps Lead", requestFromCompany.getTitle());
        assertEquals(10L, requestFromCompany.getCompanyId());
        assertEquals("Tech Innovations", requestFromCompany.getCompany());
    }

    @Test
    @DisplayName("WS2.08: InvalidJobStatusTransitionException behaves as a BadRequestException with correct payload")
    void testInvalidJobStatusTransitionException() {
        InvalidJobStatusTransitionException ex = new InvalidJobStatusTransitionException(
                "CLOSED",
                "PUBLISHED",
                "Cannot reopen closed job posting without re-review"
        );

        assertTrue(ex instanceof BadRequestException, "Must inherit from BadRequestException for backward compatibility");
        assertTrue(ex instanceof RuntimeException);
        assertEquals("CLOSED", ex.getFromStatus());
        assertEquals("PUBLISHED", ex.getToStatus());
        assertTrue(ex.getMessage().contains("Cannot transition job from CLOSED to PUBLISHED"));
        assertTrue(ex.getMessage().contains("Cannot reopen closed job posting without re-review"));
    }

    @Test
    @DisplayName("WS2.09: JobPostingStatus lifecycle state machine transition validation")
    void testJobPostingStatusLifecycleRules() {
        // Valid transitions
        assertTrue(JobPostingStatus.DRAFT.canTransitionTo(JobPostingStatus.PENDING_APPROVAL));
        assertTrue(JobPostingStatus.PENDING_APPROVAL.canTransitionTo(JobPostingStatus.PUBLISHED));
        assertTrue(JobPostingStatus.PUBLISHED.canTransitionTo(JobPostingStatus.PAUSED));
        assertTrue(JobPostingStatus.PUBLISHED.canTransitionTo(JobPostingStatus.CLOSED));
        assertTrue(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.PUBLISHED));
        assertTrue(JobPostingStatus.PAUSED.canTransitionTo(JobPostingStatus.CLOSED));

        // Invalid transitions
        assertFalse(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.PUBLISHED), "ARCHIVED cannot transition directly to PUBLISHED");
        assertFalse(JobPostingStatus.ARCHIVED.canTransitionTo(JobPostingStatus.PAUSED), "ARCHIVED cannot transition to PAUSED");
    }

    @Test
    @DisplayName("WS2.10: JobDtoMapper preserves benefits and customFields in requests, entities, and responses")
    void testBenefitsAndCustomFieldsMapping() {
        String benefitsText = "Health Insurance, 401(k) matching, Gym membership, Home office stipend";
        String customJson = "{\"securityClearance\": \"Secret\", \"customBudgetCode\": \"ENG-2026-Q1\"}";

        JobCreateRequest createRequest = JobCreateRequest.builder()
                .title("Principal Cloud Engineer")
                .description("Lead multi-region cloud infrastructure and Kubernetes platforms.")
                .department("Engineering")
                .location("Remote")
                .benefits(benefitsText)
                .customFields(customJson)
                .build();

        JobPosting entity = JobDtoMapper.toEntity(createRequest, 15L, "CloudCorp", "cloudadmin");
        assertNotNull(entity);
        assertEquals(benefitsText, entity.getBenefits());
        assertEquals(customJson, entity.getCustomFields());

        JobResponse response = JobDtoMapper.toResponse(entity);
        assertNotNull(response);
        assertEquals(benefitsText, response.getBenefits());
        assertEquals(customJson, response.getCustomFields());

        // Test update mapping
        JobUpdateRequest updateRequest = JobUpdateRequest.builder()
                .benefits("Updated Benefits: Unlimited PTO")
                .customFields("{\"updatedKey\": \"val\"}")
                .build();
        JobDtoMapper.updateEntity(entity, updateRequest);
        assertEquals("Updated Benefits: Unlimited PTO", entity.getBenefits());
        assertEquals("{\"updatedKey\": \"val\"}", entity.getCustomFields());
    }

    @Test
    @DisplayName("WS2.11: JobCreateRequest rejects benefits exceeding 2000 characters")
    void testBenefitsMaxLengthValidation() {
        String oversizedBenefits = "A".repeat(2001);

        JobCreateRequest oversizedRequest = JobCreateRequest.builder()
                .title("Frontend Developer")
                .description("Build Vue and React applications.")
                .department("Product")
                .location("Hyderabad")
                .benefits(oversizedBenefits)
                .build();

        Set<ConstraintViolation<JobCreateRequest>> violations = validator.validate(oversizedRequest);
        assertFalse(violations.isEmpty(), "Expected validation error for oversized benefits");
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("benefits")));
    }
}
