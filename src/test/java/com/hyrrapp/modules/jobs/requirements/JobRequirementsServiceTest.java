package com.hyrrapp.modules.jobs.requirements;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JobRequirementsService Unit Tests (Module 18)")
class JobRequirementsServiceTest {

    private JobRequirementsServiceImpl requirementsService;

    @BeforeEach
    void setUp() {
        requirementsService = new JobRequirementsServiceImpl();
    }

    @Test
    @DisplayName("Complete job with all requirements resolves COMPLETE status and taxonomies")
    void testResolveRequirements_completeJob() {
        JobPosting job = new JobPosting();
        job.setId(101L);
        job.setTitle("Senior Java Backend Engineer");
        job.setMinExperienceYears(3);
        job.setMaxExperienceYears(7);
        job.setRequiredSkills("Java, Spring Boot, PostgreSQL, Kafka");
        job.setPreferredSkills("Docker, Kubernetes");
        job.setEducationRequirement("B.Tech in Computer Science or equivalent");
        job.setCertificationsRequirement("AWS Certified Solutions Architect");
        job.setBenefits("Health Insurance, 401(k) Retirement Match, Flexible Hours, Stock Options (ESOP), Gym Membership");

        JobRequirementsDto result = requirementsService.resolveRequirements(job);

        assertNotNull(result);
        assertEquals(101L, result.getJobId());
        assertEquals(3, result.getMinExperienceYears());
        assertEquals(7, result.getMaxExperienceYears());
        assertEquals("3-7 yrs", result.getExperienceRangeFormatted());
        assertFalse(result.getIsFresherEligible());
        assertEquals(4, result.getRequiredSkills().size());
        assertEquals(2, result.getPreferredSkills().size());
        assertEquals(RequirementCompletenessStatus.COMPLETE, result.getCompletenessStatus());
        assertTrue(result.getCompletenessScore() >= 80);
        assertTrue(result.getMissingElements().isEmpty());

        // Verify benefits taxonomy classification
        assertEquals(5, result.getStructuredBenefits().size());
        assertTrue(result.getStructuredBenefits().stream().anyMatch(b -> b.getCategory() == JobBenefitCategory.HEALTH_AND_INSURANCE));
        assertTrue(result.getStructuredBenefits().stream().anyMatch(b -> b.getCategory() == JobBenefitCategory.RETIREMENT_AND_PF));
        assertTrue(result.getStructuredBenefits().stream().anyMatch(b -> b.getCategory() == JobBenefitCategory.FLEXIBLE_WORK_AND_HOURS));
        assertTrue(result.getStructuredBenefits().stream().anyMatch(b -> b.getCategory() == JobBenefitCategory.EQUITY_AND_STOCK_OPTIONS));
        assertTrue(result.getStructuredBenefits().stream().anyMatch(b -> b.getCategory() == JobBenefitCategory.WELLNESS_AND_LIFESTYLE));

        // Verify qualification level classification
        assertFalse(result.getStructuredQualifications().isEmpty());
        assertEquals(QualificationLevel.BACHELORS, result.getStructuredQualifications().get(0).getLevel());

        // Verify certification
        assertEquals(1, result.getStructuredCertifications().size());
        assertEquals("AWS Certified Solutions Architect", result.getStructuredCertifications().get(0).getName());
    }

    @Test
    @DisplayName("Fresher job with 0 min experience correctly identifies fresher eligibility")
    void testResolveRequirements_fresherJob() {
        JobPosting job = new JobPosting();
        job.setId(102L);
        job.setTitle("Junior Associate Engineer - Freshers Welcome");
        job.setMinExperienceYears(0);
        job.setMaxExperienceYears(1);
        job.setRequiredSkills("Java, SQL");
        job.setEducationRequirement("B.Tech, B.E., MCA");

        JobRequirementsDto result = requirementsService.resolveRequirements(job);

        assertNotNull(result);
        assertTrue(result.getIsFresherEligible());
        assertTrue(result.getExperienceRangeFormatted().contains("Fresher Friendly"));
    }

    @Test
    @DisplayName("Incomplete job posting resolves INSUFFICIENT status with clear missing elements")
    void testResolveRequirements_incompleteJob() {
        JobPosting job = new JobPosting();
        job.setId(103L);
        job.setTitle("Generic Placeholder Role");

        JobRequirementsDto result = requirementsService.resolveRequirements(job);

        assertNotNull(result);
        assertEquals(RequirementCompletenessStatus.INSUFFICIENT, result.getCompletenessStatus());
        assertTrue(result.getCompletenessScore() < 40);
        assertTrue(result.getMissingElements().contains("Experience bounds"));
        assertTrue(result.getMissingElements().contains("Required skills"));
        assertTrue(result.getMissingElements().contains("Educational qualifications"));
        assertTrue(result.getMissingElements().contains("Benefits package"));
    }

    @Test
    @DisplayName("Negative min experience throws BadRequestException")
    void testValidateRequirements_negativeMinThrows() {
        assertThrows(BadRequestException.class, () ->
                requirementsService.validateRequirements(-1, 5, false, "Degree", "Java"));
    }

    @Test
    @DisplayName("Negative max experience throws BadRequestException")
    void testValidateRequirements_negativeMaxThrows() {
        assertThrows(BadRequestException.class, () ->
                requirementsService.validateRequirements(2, -3, false, "Degree", "Java"));
    }

    @Test
    @DisplayName("Min experience exceeding max experience throws BadRequestException")
    void testValidateRequirements_minExceedsMaxThrows() {
        assertThrows(BadRequestException.class, () ->
                requirementsService.validateRequirements(5, 2, false, "Degree", "Java"));
    }

    @Test
    @DisplayName("Marking fresher-eligible when experience > 0 throws BadRequestException")
    void testValidateRequirements_fresherContradictionThrows() {
        assertThrows(BadRequestException.class, () ->
                requirementsService.validateRequirements(3, 5, true, "Degree", "Java"));
    }

    @Test
    @DisplayName("Valid boundaries pass validation without throwing")
    void testValidateRequirements_validPasses() {
        assertDoesNotThrow(() ->
                requirementsService.validateRequirements(0, 2, true, "B.Tech", "Java, Spring"));
    }

    @Test
    @DisplayName("Taxonomy correctly detects Masters, Doctorate, and Diploma degrees")
    void testQualificationTaxonomyDegrees() {
        JobPosting job = new JobPosting();
        job.setId(104L);
        job.setEducationRequirement("M.Tech in Artificial Intelligence, Ph.D in Computer Science, Diploma in Electronics");

        JobRequirementsDto result = requirementsService.resolveRequirements(job);

        assertTrue(result.getStructuredQualifications().stream().anyMatch(q -> q.getLevel() == QualificationLevel.MASTERS));
        assertTrue(result.getStructuredQualifications().stream().anyMatch(q -> q.getLevel() == QualificationLevel.DOCTORATE));
        assertTrue(result.getStructuredQualifications().stream().anyMatch(q -> q.getLevel() == QualificationLevel.DIPLOMA));
    }
}

