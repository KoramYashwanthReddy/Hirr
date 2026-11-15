package com.hyrrapp.modules.jobs.transparency;

import com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl;
import com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl;
import com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl;
import com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 20 — Salary and Employment Transparency Across Search Cards, Job Details & APIs Unit Tests")
class JobTransparencyConsolidationServiceTest {

    private JobTransparencyConsolidationServiceImpl consolidationService;

    @BeforeEach
    void setUp() {
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("compensationService", new JobCompensationServiceImpl());
        beanFactory.addBean("workplaceService", new JobWorkplaceServiceImpl());
        beanFactory.addBean("requirementsService", new JobRequirementsServiceImpl());
        beanFactory.addBean("infoHandlingService", new JobInformationHandlingServiceImpl());

        consolidationService = new JobTransparencyConsolidationServiceImpl(
                beanFactory.getBeanProvider(com.hyrrapp.modules.jobs.compensation.JobCompensationService.class),
                beanFactory.getBeanProvider(com.hyrrapp.modules.jobs.workplace.JobWorkplaceService.class),
                beanFactory.getBeanProvider(com.hyrrapp.modules.jobs.requirements.JobRequirementsService.class),
                beanFactory.getBeanProvider(com.hyrrapp.modules.jobs.information.JobInformationHandlingService.class),
                beanFactory.getBeanProvider(com.hyrrapp.config.redis.CacheService.class),
                beanFactory.getBeanProvider(com.hyrrapp.config.redis.RedisKeyService.class)
        );
    }

    @Test
    @DisplayName("Complete job consolidates unified public labels across cards and details")
    void testConsolidateTransparency_completeJob() {
        JobPosting job = new JobPosting();
        job.setId(2001L);
        job.setTitle("Senior Cloud Platform Engineer");
        job.setCompany("CloudScale Technologies");
        job.setIsSalaryDisclosed(true);
        job.setSalaryMin(new BigDecimal("2500000"));
        job.setSalaryMax(new BigDecimal("3500000"));
        job.setWorkMode("Hybrid");
        job.setLocation("Bengaluru, India");
        job.setEmploymentType("Full-time");
        job.setMinExperienceYears(4);
        job.setMaxExperienceYears(8);
        job.setRequiredSkills("AWS, Kubernetes, Java 21");

        JobTransparencySnapshotDto snapshot = consolidationService.consolidateTransparency(job, false);

        assertNotNull(snapshot);
        assertEquals(2001L, snapshot.getJobId());
        assertTrue(snapshot.getPublicSalaryLabel().contains("2,500,000") || snapshot.getPublicSalaryLabel().contains("2500000"));
        assertEquals("Hybrid", snapshot.getPublicWorkplaceLabel());
        assertEquals("Full-time", snapshot.getPublicEmploymentTypeLabel());
        assertEquals("4-8 yrs", snapshot.getPublicExperienceLabel());
        assertTrue(snapshot.getIsCrossSurfaceConsistent());
    }

    @Test
    @DisplayName("Confidential salary produces honest 'Salary not disclosed' label across all surfaces")
    void testConsolidateTransparency_confidentialSalary() {
        JobPosting job = new JobPosting();
        job.setId(2002L);
        job.setTitle("Director of Product");
        job.setIsSalaryDisclosed(false);
        job.setSalaryMin(new BigDecimal("4000000"));
        job.setSalaryMax(new BigDecimal("6000000"));

        JobTransparencySnapshotDto snapshot = consolidationService.consolidateTransparency(job, false);

        assertNotNull(snapshot);
        assertEquals("Salary not disclosed", snapshot.getPublicSalaryLabel());
        assertFalse(snapshot.getPublicSalaryLabel().contains("4000000"));
    }

    @Test
    @DisplayName("Missing attributes produce truthful fallback labels without fabricating defaults")
    void testConsolidateTransparency_missingValues() {
        JobPosting job = new JobPosting();
        job.setId(2003L);
        job.setTitle("Unspecified Requisition");

        JobTransparencySnapshotDto snapshot = consolidationService.consolidateTransparency(job, false);

        assertNotNull(snapshot);
        assertNotEquals("₹0", snapshot.getPublicSalaryLabel());
        assertNotEquals("0 yrs", snapshot.getPublicExperienceLabel());
    }

    @Test
    @DisplayName("Verifies cross-surface consistency when search, recommendations, and details agree")
    void testVerifyCrossSurfaceConsistency_matchingValues() {
        JobPosting job = new JobPosting();
        job.setId(2004L);
        job.setIsSalaryDisclosed(true);
        job.setSalaryMin(new BigDecimal("1500000"));
        job.setSalaryMax(new BigDecimal("2000000"));

        String uniformSalary = "₹1,500,000 - ₹2,000,000 / year";
        boolean consistent = consolidationService.verifyCrossSurfaceConsistency(
                job,
                uniformSalary,
                uniformSalary,
                uniformSalary
        );

        assertTrue(consistent);
    }

    @Test
    @DisplayName("Flags cross-surface discrepancy when a surface leaks or fabricates confidential salary")
    void testVerifyCrossSurfaceConsistency_confidentialIntegrity() {
        JobPosting job = new JobPosting();
        job.setId(2005L);
        job.setIsSalaryDisclosed(false);

        // Discrepancy: search displays confidential, but recommendation fabricates ₹50,000
        boolean consistent = consolidationService.verifyCrossSurfaceConsistency(
                job,
                "Salary not disclosed",
                "₹50,000 / month",
                "Salary not disclosed"
        );

        assertFalse(consistent, "Fabricated compensation on a confidential posting should be flagged as inconsistent");
    }

    @Test
    @DisplayName("Invalidating job transparency caches executes without throwing exceptions")
    void testInvalidateJobTransparencyCaches_safeExecution() {
        assertDoesNotThrow(() -> consolidationService.invalidateJobTransparencyCaches(2001L));
        assertDoesNotThrow(() -> consolidationService.invalidateJobTransparencyCaches(null));
    }
}

