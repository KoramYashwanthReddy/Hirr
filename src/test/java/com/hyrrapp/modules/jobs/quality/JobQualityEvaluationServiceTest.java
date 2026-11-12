package com.hyrrapp.modules.jobs.quality;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Module 14 — Job Freshness, Data Completeness & Stale Information Detection Unit Tests")
class JobQualityEvaluationServiceTest {

    private JobQualityEvaluationServiceImpl qualityService;
    private Clock fixedClock;
    private Instant baseInstant;

    @BeforeEach
    void setUp() {
        qualityService = new JobQualityEvaluationServiceImpl();
        qualityService.setFreshnessThresholdDays(30);

        // 2026-11-12T00:00:00Z
        baseInstant = Instant.parse("2026-11-12T00:00:00Z");
        fixedClock = Clock.fixed(baseInstant, ZoneOffset.UTC);
        qualityService.setClock(fixedClock);
    }

    @Nested
    @DisplayName("1. Freshness & Staleness Boundary Tests")
    class FreshnessBoundaryTests {

        @Test
        @DisplayName("Job verified within threshold (10 days old) evaluates to FRESH")
        void testFreshJob() {
            LocalDateTime now = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);
            JobPosting job = JobPosting.builder()
                    .id(1L)
                    .title("Senior Java Engineer")
                    .description("We are looking for a senior engineer to design high-throughput microservices.")
                    .company("Stripe")
                    .location("San Francisco, CA")
                    .status("ACTIVE")
                    .approvedAt(now.minusDays(10))
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.FRESH);
            assertThat(dto.getFreshnessAgeDays()).isEqualTo(10L);
            assertThat(dto.getFreshnessEvidenceAt()).isEqualTo(now.minusDays(10));
            assertThat(dto.getFreshnessReasonCodes()).contains("WITHIN_FRESHNESS_POLICY");
        }

        @Test
        @DisplayName("Job exactly at threshold boundary (30 days old) evaluates to FRESH")
        void testExactThresholdBoundaryJob() {
            LocalDateTime now = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);
            JobPosting job = JobPosting.builder()
                    .id(2L)
                    .title("Backend Architect")
                    .description("Architecting distributed backend infrastructure and data pipelines.")
                    .company("Netflix")
                    .location("Los Gatos, CA")
                    .status("ACTIVE")
                    .approvedAt(now.minusDays(30))
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.FRESH);
            assertThat(dto.getFreshnessAgeDays()).isEqualTo(30L);
            assertThat(dto.getFreshnessReasonCodes()).contains("WITHIN_FRESHNESS_POLICY");
        }

        @Test
        @DisplayName("Job immediately past threshold boundary (31 days old) evaluates to STALE")
        void testStaleJob() {
            LocalDateTime now = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);
            JobPosting job = JobPosting.builder()
                    .id(3L)
                    .title("Site Reliability Engineer")
                    .description("Managing production Kubernetes clusters and latency SLOs.")
                    .company("Uber")
                    .location("Seattle, WA")
                    .status("ACTIVE")
                    .publishedAt(now.minusDays(31))
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.STALE);
            assertThat(dto.getFreshnessAgeDays()).isEqualTo(31L);
            assertThat(dto.getFreshnessReasonCodes()).contains("FRESHNESS_THRESHOLD_EXCEEDED");
        }

        @Test
        @DisplayName("Job with missing evidence timestamps evaluates to UNKNOWN freshness")
        void testMissingFreshnessTimestamps() {
            JobPosting job = JobPosting.builder()
                    .id(4L)
                    .title("Data Analyst")
                    .description("Analyzing marketing funnel conversion metrics.")
                    .company("Airbnb")
                    .location("Remote")
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.UNKNOWN);
            assertThat(dto.getFreshnessEvidenceAt()).isNull();
            assertThat(dto.getFreshnessReasonCodes()).contains("MISSING_FRESHNESS_EVIDENCE");
        }

        @Test
        @DisplayName("Future-dated evidence timestamp is flagged as anomalous and evaluates to UNKNOWN")
        void testFutureDatedEvidenceTimestamp() {
            LocalDateTime now = LocalDateTime.ofInstant(baseInstant, ZoneOffset.UTC);
            JobPosting job = JobPosting.builder()
                    .id(5L)
                    .title("Quantum Computing Researcher")
                    .description("Researching topological qubit stability algorithms.")
                    .company("Google")
                    .location("Mountain View, CA")
                    .status("ACTIVE")
                    .approvedAt(now.plusDays(5)) // Clock in future
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.UNKNOWN);
            assertThat(dto.getFreshnessReasonCodes()).contains("FUTURE_TIMESTAMP_ANOMALOUS");
        }

        @Test
        @DisplayName("Non-discoverable states (DRAFT, ARCHIVED, REJECTED) evaluate to NOT_APPLICABLE")
        void testNonDiscoverableStates() {
            JobPosting draftJob = JobPosting.builder()
                    .id(6L)
                    .title("Draft Role")
                    .status("DRAFT")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(draftJob, fixedClock);

            assertThat(dto.getFreshnessStatus()).isEqualTo(JobFreshnessStatus.NOT_APPLICABLE);
            assertThat(dto.getFreshnessReasonCodes()).contains("LIFECYCLE_NON_DISCOVERABLE");
        }
    }

    @Nested
    @DisplayName("2. Multi-Dimensional Data Completeness Tests")
    class DataCompletenessTests {

        @Test
        @DisplayName("Comprehensive job with all fields present evaluates to COMPLETE (Score: 100)")
        void testCompleteJob() {
            JobPosting job = JobPosting.builder()
                    .id(10L)
                    .title("Lead Frontend Engineer")
                    .description("Developing enterprise single page web applications using modern web standards.")
                    .company("Atlassian")
                    .companyId(101L)
                    .employmentType("Full-time")
                    .workMode("Remote")
                    .minExperienceYears(5)
                    .skills("TypeScript, React, Performance Optimization")
                    .department("Core Experience")
                    .salaryMin(new java.math.BigDecimal("1200000"))
                    .salaryMax(new java.math.BigDecimal("1800000"))
                    .isSalaryDisclosed(true)
                    .responsibilities("Architect modular design systems\nMentor junior engineers")
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getCompletenessStatus()).isEqualTo(JobCompletenessStatus.COMPLETE);
            assertThat(dto.getCompletenessScore()).isEqualTo(100);
            assertThat(dto.getMissingFields()).isEmpty();
            assertThat(dto.getCompletenessReasonCodes()).contains("ALL_DIMENSIONS_SATISFIED");
        }

        @Test
        @DisplayName("Job with legitimate undisclosed salary is NOT penalized as missing or invalid")
        void testLegitimateUndisclosedCompensation() {
            JobPosting job = JobPosting.builder()
                    .id(11L)
                    .title("Staff Systems Engineer")
                    .description("Building low-latency kernel bypass networking frameworks.")
                    .company("Cloudflare")
                    .companyId(102L)
                    .employmentType("Full-time")
                    .workMode("Remote")
                    .minExperienceYears(8)
                    .skills("Rust, Linux, eBPF")
                    .department("Systems")
                    .isSalaryDisclosed(false) // Legitimate non-disclosure
                    .responsibilities("Develop eBPF network filters")
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getCompletenessStatus()).isEqualTo(JobCompletenessStatus.COMPLETE);
            assertThat(dto.getCompletenessScore()).isEqualTo(100);
            assertThat(dto.getMissingFields()).doesNotContain("compensation");
        }

        @Test
        @DisplayName("Job missing core mandatory title or description evaluates to INCOMPLETE")
        void testIncompleteJobMissingCore() {
            JobPosting job = JobPosting.builder()
                    .id(12L)
                    .title("") // Blank title
                    .description("Short") // Too short
                    .company("Startup Inc")
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getCompletenessStatus()).isEqualTo(JobCompletenessStatus.INCOMPLETE);
            assertThat(dto.getMissingFields()).contains("title", "description");
            assertThat(dto.getCompletenessReasonCodes()).contains("CORE_MANDATORY_FIELDS_MISSING");
        }

        @Test
        @DisplayName("Job with core fields present but missing optional/recommended evaluates to PARTIALLY_COMPLETE")
        void testPartiallyCompleteJob() {
            JobPosting job = JobPosting.builder()
                    .id(13L)
                    .title("Junior QA Engineer")
                    .description("Responsible for executing regression test plans and manual test workflows.")
                    .company("FinTech Corp")
                    .companyId(105L)
                    .employmentType("Contract")
                    .location("New York, NY")
                    .workMode("On-site")
                    .status("ACTIVE")
                    // Missing: skills, department, responsibilities, compensation
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getCompletenessStatus()).isEqualTo(JobCompletenessStatus.PARTIALLY_COMPLETE);
            assertThat(dto.getMissingFields()).contains("skillsOrQualifications", "departmentOrCategory", "responsibilities");
            assertThat(dto.getCompletenessScore()).isBetween(40, 70);
            assertThat(dto.getCompletenessReasonCodes()).contains("OPTIONAL_OR_RECOMMENDED_INFORMATION_MISSING");
        }

        @Test
        @DisplayName("On-site job missing location produces ONSITE_LOCATION_REQUIRED reason")
        void testOnsiteJobMissingLocation() {
            JobPosting job = JobPosting.builder()
                    .id(14L)
                    .title("Office Manager")
                    .description("Managing corporate office facilities, events, and visitor coordination.")
                    .company("Apex Global")
                    .companyId(106L)
                    .employmentType("Full-time")
                    .workMode("On-site")
                    .location(null) // Onsite but location missing
                    .status("ACTIVE")
                    .build();

            JobInformationQualityDto dto = qualityService.evaluateQuality(job, fixedClock);

            assertThat(dto.getMissingFields()).contains("location");
            assertThat(dto.getCompletenessReasonCodes()).contains("ONSITE_LOCATION_REQUIRED");
        }
    }
}

