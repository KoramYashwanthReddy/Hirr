package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 08: Deterministic Employment History & Career Record Extraction Engine Tests")
class ResumeExperienceExtractionEngineTest {

    private ResumeExperienceExtractionEngine engine;
    private EmploymentSectionResolver sectionResolver;
    private EmploymentDateExtractor dateExtractor;
    private JobTitleExtractor titleExtractor;
    private EmployerExtractor employerExtractor;
    private EmploymentMetadataExtractor metadataExtractor;
    private EmploymentContentExtractor contentExtractor;
    private EmploymentRecordSegmenter segmenter;

    @BeforeEach
    void setUp() {
        sectionResolver = new EmploymentSectionResolver();
        dateExtractor = new EmploymentDateExtractor();
        titleExtractor = new JobTitleExtractor();
        employerExtractor = new EmployerExtractor(titleExtractor);
        metadataExtractor = new EmploymentMetadataExtractor();
        contentExtractor = new EmploymentContentExtractor();
        segmenter = new EmploymentRecordSegmenter(
                dateExtractor,
                titleExtractor,
                employerExtractor,
                metadataExtractor,
                contentExtractor
        );

        engine = new ResumeExperienceExtractionEngineImpl(
                sectionResolver,
                segmenter
        );
    }

    @Test
    @DisplayName("1. Extracts complete career history from recognized experience section")
    void extractsCompleteExperienceProfileFromSection() {
        String experienceSectionText = """
                EXPERIENCE
                Senior Software Engineer | Acme Technologies Inc. | San Francisco, CA | Full-Time
                Jan 2021 - Present
                - Spearheaded the migration of core legacy monolith to Spring Boot microservices.
                - Reduced p99 API latency by 45% through Redis caching and PostgreSQL query optimization.
                - Mentored 5 junior engineers and led bi-weekly technical design reviews.
                
                Software Engineer | Global Logistics Corp | Austin, TX | Remote
                06/2018 - 12/2020
                - Maintained real-time package tracking microservices handling 250,000 requests per minute.
                - Implemented OAuth2 and JWT authentication across internal gateway proxies.
                - Saved $150,000 annually by decommissioning redundant cloud infrastructure.
                """;

        RecognizedSection expSec = RecognizedSection.builder()
                .sectionType(SectionType.EXPERIENCE)
                .normalizedHeading("WORK EXPERIENCE")
                .originalHeading("EXPERIENCE")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .startLine(1)
                .endLine(16)
                .content(experienceSectionText)
                .build();

        ExtractedExperienceProfile profile = engine.extractExperience(
                10L, 100L, 1L, experienceSectionText, List.of(expSec)
        );

        assertNotNull(profile);
        assertEquals(ExperienceExtractionStatus.COMPLETED, profile.getStatus());
        assertEquals(2, profile.getRecordsCount());
        assertFalse(profile.getRecords().isEmpty());

        // Role 1
        ExtractedExperienceRecord role1 = profile.getRecords().get(0);
        assertEquals("Acme Technologies Inc.", role1.getCompanyName());
        assertEquals("Senior Software Engineer", role1.getJobTitle());
        assertEquals("2021-01", role1.getStartDate());
        assertNull(role1.getEndDate());
        assertTrue(role1.isCurrent());
        assertEquals("San Francisco, CA", role1.getLocation());
        assertEquals(LocationType.UNSPECIFIED, role1.getLocationType());
        assertEquals(EmploymentType.FULL_TIME, role1.getEmploymentType());
        assertEquals(RecordCompleteness.COMPLETE, role1.getCompleteness());
        assertFalse(role1.getResponsibilities().isEmpty());
        assertTrue(role1.getAchievements().stream().anyMatch(a -> a.contains("Reduced p99 API latency by 45%")));

        // Role 2
        ExtractedExperienceRecord role2 = profile.getRecords().get(1);
        assertEquals("Global Logistics Corp", role2.getCompanyName());
        assertEquals("Software Engineer", role2.getJobTitle());
        assertEquals("2018-06", role2.getStartDate());
        assertEquals("2020-12", role2.getEndDate());
        assertFalse(role2.isCurrent());
        assertEquals(LocationType.REMOTE, role2.getLocationType());
        assertEquals(RecordCompleteness.COMPLETE, role2.getCompleteness());
        assertTrue(role2.getAchievements().stream().anyMatch(a -> a.contains("Saved $150,000 annually")));
    }

    @Test
    @DisplayName("2. Date Extraction: correctly extracts month-year, numeric, year-only, and active indicators")
    void testsDateExtractionFormats() {
        // Month name and year with present
        EmploymentDateExtractor.DateRangeResult res1 = dateExtractor.extractDateRange("March 2020 - Present").orElseThrow();
        assertNotNull(res1);
        assertEquals("2020-03", res1.getStartDate());
        assertNull(res1.getEndDate());
        assertTrue(res1.isCurrent());
        assertFalse(res1.isAmbiguous());

        // Numeric MM/YYYY to MM/YYYY
        EmploymentDateExtractor.DateRangeResult res2 = dateExtractor.extractDateRange("05/2019 - 11/2021").orElseThrow();
        assertNotNull(res2);
        assertEquals("2019-05", res2.getStartDate());
        assertEquals("2021-11", res2.getEndDate());
        assertFalse(res2.isCurrent());

        // Year only
        EmploymentDateExtractor.DateRangeResult res3 = dateExtractor.extractDateRange("2017 to 2019").orElseThrow();
        assertNotNull(res3);
        assertEquals("2017", res3.getStartDate());
        assertEquals("2019", res3.getEndDate());
        assertFalse(res3.isCurrent());

        // Since [Date]
        EmploymentDateExtractor.DateRangeResult res4 = dateExtractor.extractDateRange("Since Jan 2022").orElseThrow();
        assertNotNull(res4);
        assertEquals("2022-01", res4.getStartDate());
        assertNull(res4.getEndDate());
        assertTrue(res4.isCurrent());

        // Inverted dates detection (start after end)
        EmploymentDateExtractor.DateRangeResult res5 = dateExtractor.extractDateRange("2023 - 2020").orElseThrow();
        assertNotNull(res5);
        assertTrue(res5.isAmbiguous());
    }

    @Test
    @DisplayName("3. Job Title Extraction: handles seniority prefixes, compound titles, and separators")
    void testsJobTitleExtraction() {
        // Compound title with seniority prefix
        Optional<JobTitleExtractor.JobTitleExtractionResult> res1 = titleExtractor.extractJobTitleFromLine(
                "Lead Site Reliability Engineer"
        );
        assertTrue(res1.isPresent());
        assertEquals("Lead Site Reliability Engineer", res1.get().getJobTitle());

        // Title with separator 'at'
        Optional<JobTitleExtractor.JobTitleExtractionResult> res2 = titleExtractor.extractJobTitleFromLine(
                "Principal Architect at CloudScale Systems"
        );
        assertTrue(res2.isPresent());
        assertEquals("Principal Architect", res2.get().getJobTitle());
        assertEquals("CloudScale Systems", res2.get().getCompanionEmployer());

        // Title with hyphen separator
        Optional<JobTitleExtractor.JobTitleExtractionResult> res3 = titleExtractor.extractJobTitleFromLine(
                "Software Engineer II - Datadog"
        );
        assertTrue(res3.isPresent());
        assertEquals("Software Engineer II", res3.get().getJobTitle());
        assertEquals("Datadog", res3.get().getCompanionEmployer());
    }

    @Test
    @DisplayName("4. Employer Extraction: recognizes corporate suffixes and separates titles")
    void testsEmployerExtraction() {
        // Corporate suffix
        Optional<String> emp1 = employerExtractor.extractEmployerFromLine("Oracle Corp.");
        assertTrue(emp1.isPresent());
        assertEquals("Oracle Corp.", emp1.get());

        // From corporate name candidate
        Optional<String> emp2 = employerExtractor.extractEmployerFromLine("Stripe Inc.");
        assertTrue(emp2.isPresent());
        assertEquals("Stripe Inc.", emp2.get());

        // Rejects generic titles as employer
        Optional<String> emp3 = employerExtractor.extractEmployerFromLine("Software Engineer");
        assertTrue(emp3.isEmpty());
    }

    @Test
    @DisplayName("5. Metadata Extraction: parses remote/hybrid/onsite, employment type, and city/state")
    void testsMetadataExtraction() {
        // Location and remote
        EmploymentMetadataExtractor.MetadataExtractionResult meta1 = metadataExtractor.extractMetadata(
                "Seattle, WA (Remote) - Contract"
        );
        assertEquals("Seattle, WA", meta1.getLocation());
        assertEquals(LocationType.REMOTE, meta1.getLocationType());
        assertEquals(EmploymentType.CONTRACT, meta1.getEmploymentType());

        // Hybrid and Internship
        EmploymentMetadataExtractor.MetadataExtractionResult meta2 = metadataExtractor.extractMetadata(
                "New York, NY [Hybrid] • Summer Internship"
        );
        assertEquals("New York, NY", meta2.getLocation());
        assertEquals(LocationType.HYBRID, meta2.getLocationType());
        assertEquals(EmploymentType.INTERNSHIP, meta2.getEmploymentType());
    }

    @Test
    @DisplayName("6. Content Disaggregation: distinguishes duties from quantifiable achievements")
    void testsContentDisaggregation() {
        List<String> rawLines = List.of(
                "- Responsible for leading backend engineering meetings.",
                "- Spearheaded database migration that reduced p99 query latency by 60%.",
                "- Maintained existing REST APIs and updated API documentation.",
                "- Drove 3x increase in deployment velocity and cut AWS infrastructure costs by $250,000.",
                "- Participated in on-call rotation."
        );

        EmploymentContentExtractor.ContentExtractionResult res = contentExtractor.extractContent(rawLines);
        assertNotNull(res);

        // Responsibilities
        assertEquals(3, res.getResponsibilities().size());
        assertTrue(res.getResponsibilities().contains("Responsible for leading backend engineering meetings."));
        assertTrue(res.getResponsibilities().contains("Maintained existing REST APIs and updated API documentation."));
        assertTrue(res.getResponsibilities().contains("Participated in on-call rotation."));

        // Achievements (quantifiable metrics: %, $, 3x)
        assertEquals(2, res.getAchievements().size());
        assertTrue(res.getAchievements().stream().anyMatch(a -> a.contains("reduced p99 query latency by 60%")));
        assertTrue(res.getAchievements().stream().anyMatch(a -> a.contains("cut AWS infrastructure costs by $250,000")));
    }

    @Test
    @DisplayName("7. Multi-Role Segmentation: inherits employer for successive roles / promotions")
    void testsMultiRolePromotionCompanyInheritance() {
        String experienceContent = """
                Google Inc.
                
                Staff Software Engineer
                2022 - Present
                - Lead architectural initiatives for cloud scalability.
                
                Senior Software Engineer
                2019 - 2022
                - Developed core search indexing microservices.
                """;

        RecognizedSection expSec = RecognizedSection.builder()
                .sectionType(SectionType.EXPERIENCE)
                .originalHeading("EXPERIENCE")
                .startLine(1)
                .endLine(12)
                .content(experienceContent)
                .build();

        ExtractedExperienceProfile profile = engine.extractExperience(
                10L, 100L, 1L, experienceContent, List.of(expSec)
        );

        assertNotNull(profile);
        assertEquals(2, profile.getRecordsCount());

        ExtractedExperienceRecord r1 = profile.getRecords().get(0);
        ExtractedExperienceRecord r2 = profile.getRecords().get(1);

        assertEquals("Google Inc.", r1.getCompanyName());
        assertEquals("Staff Software Engineer", r1.getJobTitle());
        assertTrue(r1.isCurrent());

        // Second role promoted under same company inherits "Google Inc."
        assertEquals("Google Inc.", r2.getCompanyName());
        assertEquals("Senior Software Engineer", r2.getJobTitle());
        assertEquals("2019", r2.getStartDate());
        assertEquals("2022", r2.getEndDate());
    }

    @Test
    @DisplayName("8. Fallback Extraction: extracts experience when section recognition is not provided")
    void testsFallbackExtractionWithoutSections() {
        String fullResumeText = """
                Jane Doe
                jane@example.com
                
                WORK EXPERIENCE
                Senior Java Developer at FinTech Global
                01/2020 - Present | New York, NY
                - Engineered low-latency trading message queues.
                
                EDUCATION
                B.S. in Computer Science - NYU (2015 - 2019)
                """;

        ExtractedExperienceProfile profile = engine.extractExperience(
                10L, 100L, 1L, fullResumeText, null
        );

        assertNotNull(profile);
        assertFalse(profile.getRecords().isEmpty());
        ExtractedExperienceRecord r = profile.getRecords().get(0);
        assertEquals("FinTech Global", r.getCompanyName());
        assertEquals("Senior Java Developer", r.getJobTitle());
        assertTrue(r.isCurrent());
    }

    @Test
    @DisplayName("9. Deterministic Repeatability: identical inputs yield byte-for-byte identical output")
    void testsDeterministicRepeatability() {
        String experienceText = """
                TechCorp LLC
                Principal Architect
                Jan 2019 - Dec 2023 | Chicago, IL
                - Designed event-driven messaging backbone.
                - Reduced cloud infrastructure spending by 35%.
                """;

        RecognizedSection sec = RecognizedSection.builder()
                .sectionType(SectionType.EXPERIENCE)
                .originalHeading("EXPERIENCE")
                .startLine(1)
                .endLine(8)
                .content(experienceText)
                .build();

        ExtractedExperienceProfile run1 = engine.extractExperience(10L, 100L, 1L, experienceText, List.of(sec));
        ExtractedExperienceProfile run2 = engine.extractExperience(10L, 100L, 1L, experienceText, List.of(sec));

        assertEquals(run1.getStatus(), run2.getStatus());
        assertEquals(run1.getRecordsCount(), run2.getRecordsCount());
        assertEquals(run1.getRecords().get(0).getCompanyName(), run2.getRecords().get(0).getCompanyName());
        assertEquals(run1.getRecords().get(0).getJobTitle(), run2.getRecords().get(0).getJobTitle());
        assertEquals(run1.getRecords().get(0).getStartDate(), run2.getRecords().get(0).getStartDate());
        assertEquals(run1.getRecords().get(0).getEndDate(), run2.getRecords().get(0).getEndDate());
        assertEquals(run1.getRecords().get(0).getAchievements(), run2.getRecords().get(0).getAchievements());
        assertEquals(run1.getRecords().get(0).getResponsibilities(), run2.getRecords().get(0).getResponsibilities());
    }
}

