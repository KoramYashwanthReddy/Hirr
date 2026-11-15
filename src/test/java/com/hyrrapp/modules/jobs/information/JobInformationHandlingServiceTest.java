package com.hyrrapp.modules.jobs.information;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 19 — Missing, Unavailable, Unverified & Conflicting Job Information Handling Unit Tests")
class JobInformationHandlingServiceTest {

    private JobInformationHandlingServiceImpl infoService;

    @BeforeEach
    void setUp() {
        infoService = new JobInformationHandlingServiceImpl();
    }

    @Test
    @DisplayName("Complete valid job evaluates PROVIDED states and VERIFIED employer")
    void testEvaluateInformationHandling_allProvidedAndVerified() {
        JobPosting job = new JobPosting();
        job.setId(1901L);
        job.setTitle("Principal Architect");
        job.setCompany("Enterprise Systems Ltd");
        job.setIsCompanyVerified(true);
        job.setIsSalaryDisclosed(true);
        job.setSalaryMin(new BigDecimal("3000000"));
        job.setSalaryMax(new BigDecimal("4500000"));
        job.setMinExperienceYears(8);
        job.setMaxExperienceYears(12);
        job.setEmploymentType("Full-time");
        job.setWorkMode("Hybrid");
        job.setLocation("Bengaluru, India");
        job.setBenefits("Health Insurance, 401(k), ESOP");
        job.setEducationRequirement("B.Tech / M.Tech in Computer Science");
        job.setRequiredSkills("Java 21, Spring Boot, Microservices");

        JobInformationHandlingDto result = infoService.evaluateInformationHandling(job, true);

        assertNotNull(result);
        assertEquals(1901L, result.getJobId());
        assertFalse(result.getHasConflictingInformation());
        assertEquals(0, result.getMissingFieldsCount());
        assertEquals(0, result.getUndisclosedFieldsCount());
        assertTrue(result.getVerifiedFieldsCount() >= 1);

        FieldInformationStateDto salaryField = result.getFields().get("salary");
        assertEquals(InformationState.PROVIDED, salaryField.getState());

        FieldInformationStateDto expField = result.getFields().get("experience");
        assertEquals(InformationState.PROVIDED, expField.getState());

        FieldInformationStateDto compVerif = result.getFields().get("companyVerification");
        assertEquals(InformationState.VERIFIED, compVerif.getState());
        assertTrue(compVerif.getIsVerified());
    }

    @Test
    @DisplayName("Explicitly undisclosed salary evaluates to UNDISCLOSED without inventing values")
    void testEvaluateInformationHandling_undisclosedSalary() {
        JobPosting job = new JobPosting();
        job.setId(1902L);
        job.setTitle("Confidential Role");
        job.setIsSalaryDisclosed(false);
        job.setSalaryMin(new BigDecimal("2000000"));
        job.setSalaryMax(new BigDecimal("3000000"));

        JobInformationHandlingDto result = infoService.evaluateInformationHandling(job, false);

        assertNotNull(result);
        assertEquals(1, result.getUndisclosedFieldsCount());

        FieldInformationStateDto salaryField = result.getFields().get("salary");
        assertEquals(InformationState.UNDISCLOSED, salaryField.getState());
        assertEquals("Salary not disclosed by employer", salaryField.getDisplayValue());
    }

    @Test
    @DisplayName("Missing fields do not substitute misleading defaults (no 0 salary, no 0 yrs exp)")
    void testEvaluateInformationHandling_missingFieldsDoNotInventDefaults() {
        JobPosting job = new JobPosting();
        job.setId(1903L);
        job.setTitle("Incomplete Job Posting");

        JobInformationHandlingDto result = infoService.evaluateInformationHandling(job, false);

        assertNotNull(result);
        assertTrue(result.getMissingFieldsCount() >= 4);

        FieldInformationStateDto salaryField = result.getFields().get("salary");
        assertEquals(InformationState.MISSING, salaryField.getState());
        assertEquals("Salary not provided", salaryField.getDisplayValue());
        assertNotEquals("₹0", salaryField.getDisplayValue());

        FieldInformationStateDto expField = result.getFields().get("experience");
        assertEquals(InformationState.MISSING, expField.getState());
        assertEquals("Experience not specified", expField.getDisplayValue());
        assertNotEquals("0 yrs", expField.getDisplayValue());

        FieldInformationStateDto benefitsField = result.getFields().get("benefits");
        assertEquals(InformationState.MISSING, benefitsField.getState());
        assertEquals("Benefits not provided", benefitsField.getDisplayValue());
    }

    @Test
    @DisplayName("Detects experience bound inversion (min > max)")
    void testDetectConflicts_experienceBoundInversion() {
        JobPosting job = new JobPosting();
        job.setId(1904L);
        job.setMinExperienceYears(7);
        job.setMaxExperienceYears(3);

        List<JobInformationConflictDto> conflicts = infoService.detectConflicts(job);

        assertFalse(conflicts.isEmpty());
        assertTrue(conflicts.stream().anyMatch(c -> "EXPERIENCE_BOUND_INVERSION".equals(c.getConflictCode())));

        JobInformationHandlingDto dto = infoService.evaluateInformationHandling(job, true);
        assertTrue(dto.getHasConflictingInformation());
        assertEquals(InformationState.CONFLICTING, dto.getFields().get("experience").getState());
    }

    @Test
    @DisplayName("Detects fresher eligibility contradictory with positive experience requirement")
    void testDetectConflicts_fresherContradiction() {
        JobPosting job = new JobPosting();
        job.setId(1905L);
        job.setTitle("Fresher Software Trainee");
        job.setMinExperienceYears(4);

        List<JobInformationConflictDto> conflicts = infoService.detectConflicts(job);

        assertFalse(conflicts.isEmpty());
        assertTrue(conflicts.stream().anyMatch(c -> "FRESHER_EXPERIENCE_CONTRADICTION".equals(c.getConflictCode())));
    }

    @Test
    @DisplayName("Detects compensation bound inversion (min > max)")
    void testDetectConflicts_compensationBoundInversion() {
        JobPosting job = new JobPosting();
        job.setId(1906L);
        job.setIsSalaryDisclosed(true);
        job.setSalaryMin(new BigDecimal("5000000"));
        job.setSalaryMax(new BigDecimal("2000000"));

        List<JobInformationConflictDto> conflicts = infoService.detectConflicts(job);

        assertFalse(conflicts.isEmpty());
        assertTrue(conflicts.stream().anyMatch(c -> "COMPENSATION_BOUND_INVERSION".equals(c.getConflictCode())));
    }

    @Test
    @DisplayName("Detects onsite workplace without valid physical location")
    void testDetectConflicts_onsiteWithoutLocation() {
        JobPosting job = new JobPosting();
        job.setId(1907L);
        job.setWorkMode("On-site");
        job.setLocation("Remote");

        List<JobInformationConflictDto> conflicts = infoService.detectConflicts(job);

        assertFalse(conflicts.isEmpty());
        assertTrue(conflicts.stream().anyMatch(c -> "ONSITE_LOCATION_MISSING_OR_REMOTE".equals(c.getConflictCode())));
    }

    @Test
    @DisplayName("Candidate notice remains polite and truthful without leaking internal moderation")
    void testCandidateNotice_doesNotLeakModeration() {
        JobPosting job = new JobPosting();
        job.setId(1908L);
        job.setMinExperienceYears(5);
        job.setMaxExperienceYears(2); // Inverted

        JobInformationHandlingDto dto = infoService.evaluateInformationHandling(job, false);

        assertTrue(dto.getHasConflictingInformation());
        assertNotNull(dto.getCandidateNotice());
        assertFalse(dto.getCandidateNotice().contains("RULE_"));
        assertFalse(dto.getCandidateNotice().contains("MODERATION"));
        assertTrue(dto.getCandidateNotice().contains("clarification"));
    }

    @Test
    @DisplayName("Verification invalidation resets verified state when company changes")
    void testHandleFieldChanges_invalidationOnCompanyChange() {
        JobPosting existingJob = new JobPosting();
        existingJob.setId(1909L);
        existingJob.setCompanyId(501L);
        existingJob.setIsCompanyVerified(true);

        JobPosting incomingChanges = new JobPosting();
        incomingChanges.setCompanyId(999L); // New company

        infoService.handleFieldChanges(existingJob, incomingChanges);

        assertFalse(existingJob.getIsCompanyVerified(), "Previous company verification should be invalidated");
    }
}
