package com.hyrrapp.modules.jobs;

import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.entity.JobStar;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobStarRepository;
import com.hyrrapp.modules.persistence.ownership.DatabaseDomain;
import com.hyrrapp.modules.persistence.ownership.DatabaseOwnershipRegistry;
import com.hyrrapp.modules.persistence.ownership.TableOwnershipDescriptor;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.ActiveProfiles("test")
@DisplayName("Module 03: Job Domain Database Schema, Relationships & Data Integrity Tests")
public class JobDomainSchemaAndDataIntegrityIntegrationTest {

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobStarRepository jobStarRepository;

    @Autowired
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Autowired
    private DatabaseOwnershipRegistry databaseOwnershipRegistry;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    @Test
    @Transactional
    void listCardsExcludeConsolidatedDocumentsAndManagedEntities() {
        JobPosting job = JobPosting.builder().title("Projection verification")
                .description("Scalar listing").location("Remote").employmentType("CONTRACT")
                .companyId(901L).userId(902L).status("ACTIVE").approvalStatus("APPROVED")
                .isPublic(true).expiresAt(LocalDateTime.now().plusDays(30)).build();
        var document = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode()
                .put("privateSnapshot", "must not hydrate on cards");
        job.setMetadata(document);
        job.setDistributionConfig(document);
        job.setFormSchema(document);
        job.setScreeningConfig(document);
        jobPostingRepository.saveAndFlush(job);
        entityManager.clear();

        var page = org.springframework.data.domain.PageRequest.of(0, 20);
        var cards = jobPostingRepository.searchCompanyJobs(901L, "Projection verification", null, null, null, page);
        assertEquals(1, cards.getTotalElements());
        JobPosting card = cards.getContent().getFirst();
        assertEquals(job.getId(), card.getId());
        assertFalse(entityManager.contains(card));
        assertTrue(card.getMetadata().isEmpty());
        assertTrue(card.getDistributionConfig().isEmpty());
        assertTrue(card.getFormSchema().isEmpty());
        assertTrue(card.getScreeningConfig().isEmpty());
        assertEquals(1, jobPostingRepository.findPublicCompanyJobs(901L, "Projection verification", null, null, null, page).getTotalElements());
        assertEquals(1, jobPostingRepository.searchRecruiterVisibleCompanyJobs(901L, 903L, "Projection verification", null, null, null, page).getTotalElements());
    }

    @Test
    @Transactional
    @DisplayName("WS3.01: Verify Canonical JobPosting supports Individual Job Poster without Company")
    void testIndividualJobPosterPersistence() {
        JobPosting individualJob = JobPosting.builder()
                .title("Independent Lead Consultant")
                .description("Contract architecture work.")
                .department("Advisory")
                .location("Remote")
                .employmentType("CONTRACT")
                .userId(901L) // Individual poster user ID
                .companyId(null) // No registered company
                .company(null) // Relaxed company column
                .postedBy("individual-consultant-901")
                .status("ACTIVE")
                .publishedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(30))
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .build();

        JobPosting saved = jobPostingRepository.save(individualJob);
        assertNotNull(saved.getId());
        assertEquals(901L, saved.getUserId());
        assertNull(saved.getCompanyId());
        assertNull(saved.getCompany());
        assertNotNull(saved.getPublishedAt());
        assertNotNull(saved.getExpiresAt());

        // Verify retrieval via user-scoped repository method
        Optional<JobPosting> retrieved = jobPostingRepository.findById(saved.getId());
        assertTrue(retrieved.isPresent());
        assertEquals(901L, retrieved.get().getUserId());
    }

    @Test
    @Transactional
    @DisplayName("WS3.02: Verify Canonical JobPosting preserves Company-owned Jobs and Timestamps")
    void testCompanyJobPostingPersistenceAndLifecycleTimestamps() {
        LocalDateTime publishedTime = LocalDateTime.now().minusDays(1);
        LocalDateTime expiryTime = publishedTime.plusDays(30);

        JobPosting companyJob = JobPosting.builder()
                .title("Senior Infrastructure Engineer")
                .description("Distributed systems architecture.")
                .department("SRE")
                .location("Hyderabad")
                .employmentType("FULL_TIME")
                .companyId(105L)
                .company("Cloud Scale Inc")
                .userId(44L)
                .postedBy("recruiter@cloudscale.com")
                .status("PUBLISHED")
                .publishedAt(publishedTime)
                .expiresAt(expiryTime)
                .applicationsCount(5)
                .viewsCount(120)
                .savedCount(8)
                .build();

        JobPosting saved = jobPostingRepository.save(companyJob);
        assertNotNull(saved.getId());
        assertEquals(105L, saved.getCompanyId());
        assertEquals("Cloud Scale Inc", saved.getCompany());
        assertEquals(publishedTime, saved.getPublishedAt());
        assertEquals(expiryTime, saved.getExpiresAt());
    }

    @Test
    @Transactional
    @DisplayName("WS3.03: Verify GitHub-Style JobStar persistence and counter tracking")
    void testJobStarPersistenceAndQueries() {
        Long testUserId = 888L;
        Long testJobId = 777L;

        JobStar star = JobStar.builder()
                .userId(testUserId)
                .jobId(testJobId)
                .build();

        JobStar savedStar = jobStarRepository.save(star);
        assertNotNull(savedStar.getId());
        assertNotNull(savedStar.getCreatedAt());

        assertTrue(jobStarRepository.existsByUserIdAndJobId(testUserId, testJobId));
        assertEquals(1, jobStarRepository.countByJobId(testJobId));

        Optional<JobStar> found = jobStarRepository.findByUserIdAndJobId(testUserId, testJobId);
        assertTrue(found.isPresent());
        assertEquals(testUserId, found.get().getUserId());
        assertEquals(testJobId, found.get().getJobId());

        // Clean removal
        jobStarRepository.deleteByUserIdAndJobId(testUserId, testJobId);
        assertFalse(jobStarRepository.existsByUserIdAndJobId(testUserId, testJobId));
    }

    @Test
    @Transactional
    @DisplayName("WS3.04: Verify GitHub-Style JobStar uniqueness constraint prevents duplicate active stars")
    void testJobStarUniquenessConstraintRejectsDuplicates() {
        Long testUserId = 9991L;
        Long testJobId = 5551L;

        JobStar star1 = JobStar.builder()
                .userId(testUserId)
                .jobId(testJobId)
                .build();
        jobStarRepository.saveAndFlush(star1);

        JobStar star2 = JobStar.builder()
                .userId(testUserId)
                .jobId(testJobId)
                .build();

        assertThrows(DataIntegrityViolationException.class, () -> {
            jobStarRepository.saveAndFlush(star2);
        });
    }

    @Test
    @Transactional
    @DisplayName("WS3.05: Verify JobPostingQuota initializes Free tier quota (1 lifetime post, max 1 active)")
    void testJobPostingQuotaFreeTierSemantics() {
        Long userId = 401L;
        JobPostingQuota quota = JobPostingQuota.builder()
                .userId(userId)
                .accountType("INDIVIDUAL")
                .planTier("FREE")
                .billingPeriodStart(LocalDateTime.of(2026, 1, 1, 0, 0))
                .billingPeriodEnd(LocalDateTime.of(2099, 12, 31, 23, 59))
                .totalPostsAllocated(1)
                .postsConsumed(0)
                .maxActiveJobs(1)
                .activeJobsCount(0)
                .listingDurationDays(30)
                .build();

        JobPostingQuota saved = jobPostingQuotaRepository.save(quota);
        assertNotNull(saved.getId());
        assertTrue(saved.canPostNewJob(), "New Free tier quota should allow posting 1 job");

        // Consume credit
        saved.consumePostCredit();
        assertEquals(1, saved.getPostsConsumed());
        assertEquals(1, saved.getActiveJobsCount());
        assertFalse(saved.canPostNewJob(), "Free tier quota exhausted after 1 post");

        // Release slot (e.g. job closed)
        saved.releaseActiveSlot();
        assertEquals(0, saved.getActiveJobsCount());
        // Still cannot post new job because lifetime posts consumed == 1
        assertFalse(saved.canPostNewJob(), "Free tier lifetime post allowance does not reset on job closure");
    }

    @Test
    @Transactional
    @DisplayName("WS3.06: Verify JobPostingQuota unique period constraint prevents duplicate periods for same user")
    void testJobPostingQuotaPeriodUniqueness() {
        Long userId = 402L;
        LocalDateTime periodStart = LocalDateTime.of(2026, 10, 1, 0, 0);

        JobPostingQuota q1 = JobPostingQuota.builder()
                .userId(userId)
                .accountType("INDIVIDUAL")
                .planTier("PREMIUM")
                .billingPeriodStart(periodStart)
                .billingPeriodEnd(periodStart.plusMonths(1))
                .totalPostsAllocated(5)
                .postsConsumed(0)
                .maxActiveJobs(3)
                .activeJobsCount(0)
                .build();
        jobPostingQuotaRepository.saveAndFlush(q1);

        JobPostingQuota q2 = JobPostingQuota.builder()
                .userId(userId)
                .accountType("INDIVIDUAL")
                .planTier("PREMIUM")
                .billingPeriodStart(periodStart) // Duplicate period start
                .billingPeriodEnd(periodStart.plusMonths(1))
                .totalPostsAllocated(5)
                .postsConsumed(0)
                .maxActiveJobs(3)
                .activeJobsCount(0)
                .build();

        assertThrows(DataIntegrityViolationException.class, () -> {
            jobPostingQuotaRepository.saveAndFlush(q2);
        });
    }

    @Test
    @DisplayName("WS3.07: Verify DatabaseOwnershipRegistry registers Jobs domain tables under JOB_MANAGEMENT")
    void testDatabaseOwnershipRegistryContainsJobsDomainTables() {
        TableOwnershipDescriptor jobPostingsDesc = databaseOwnershipRegistry.getDescriptor("job_postings").orElseThrow();
        assertEquals(DatabaseDomain.JOB_MANAGEMENT, jobPostingsDesc.getOwnerDomain());
        assertEquals("jobs", jobPostingsDesc.getTargetSchema());
        assertTrue(jobPostingsDesc.isTenantScoped());

        TableOwnershipDescriptor jobStarsDesc = databaseOwnershipRegistry.getDescriptor("job_stars").orElseThrow();
        assertEquals(DatabaseDomain.JOB_MANAGEMENT, jobStarsDesc.getOwnerDomain());
        assertEquals("jobs", jobStarsDesc.getTargetSchema());

        TableOwnershipDescriptor quotasDesc = databaseOwnershipRegistry.getDescriptor("job_posting_quotas").orElseThrow();
        assertEquals(DatabaseDomain.JOB_MANAGEMENT, quotasDesc.getOwnerDomain());
        assertEquals("jobs", quotasDesc.getTargetSchema());
        assertTrue(quotasDesc.isTenantScoped());

        TableOwnershipDescriptor promotionsDesc = databaseOwnershipRegistry.getDescriptor("job_promotions").orElseThrow();
        assertEquals(DatabaseDomain.JOB_MANAGEMENT, promotionsDesc.getOwnerDomain());
        assertEquals("jobs", promotionsDesc.getTargetSchema());
        assertTrue(promotionsDesc.isTenantScoped());
    }
}
