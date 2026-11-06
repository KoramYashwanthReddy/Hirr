package com.hyrrapp.modules.resumeintelligence.quality;

import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedCertificationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedEducationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedLanguageRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedProjectRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.engine.ResumeQualityAssessmentEngine;
import com.hyrrapp.modules.resumeintelligence.quality.engine.ResumeQualityAssessmentEngineImpl;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentCategory;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentSeverity;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentStatus;
import com.hyrrapp.modules.resumeintelligence.quality.enums.CategoryCompletenessStatus;
import com.hyrrapp.modules.resumeintelligence.quality.model.CategoryAssessmentResult;
import com.hyrrapp.modules.resumeintelligence.quality.model.QualityIssue;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentContext;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentProfile;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.skills.dto.AmbiguousSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.UnrecognizedSkillTermDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.TimelineGapRecordDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.TimelineOverlapRecordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Resume Intelligence Module 12 — Quality Assessment & Completeness Validation Engine Tests")
class ResumeQualityAssessmentEngineTest {

    private ResumeQualityAssessmentEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ResumeQualityAssessmentEngineImpl();
    }

    private ResumeQualityAssessmentContext buildFullContext() {
        // High quality full resume context
        ExtractedContactProfileDto contact = ExtractedContactProfileDto.builder()
                .fullName("Sarah Connor")
                .primaryEmail("sarah.connor@example.com")
                .primaryPhone("+1-555-0199")
                .linkedinUrl("https://linkedin.com/in/sarahconnor")
                .city("Los Angeles")
                .stateOrRegion("CA")
                .country("USA")
                .formattedLocation("Los Angeles, CA, USA")
                .build();

        ExtractedExperienceRecordDto role1 = ExtractedExperienceRecordDto.builder()
                .companyName("Cyberdyne Systems")
                .jobTitle("Principal Engineer")
                .startDate("2020-01-01")
                .endDate("2023-12-31")
                .responsibilities(List.of("Led neural network architecture design", "Optimized parallel microservices"))
                .build();

        ExtractedExperienceProfileDto experience = ExtractedExperienceProfileDto.builder()
                .records(List.of(role1))
                .build();

        ResumeSkillCanonicalizationProfileDto skills = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalName("Java").build(),
                        CanonicalSkillMatchDto.builder().canonicalName("Spring Boot").build(),
                        CanonicalSkillMatchDto.builder().canonicalName("PostgreSQL").build(),
                        CanonicalSkillMatchDto.builder().canonicalName("Docker").build(),
                        CanonicalSkillMatchDto.builder().canonicalName("Kubernetes").build()
                ))
                .ambiguousSkills(Collections.emptyList())
                .unrecognizedSkills(Collections.emptyList())
                .build();

        ExtractedEducationRecordDto edu1 = ExtractedEducationRecordDto.builder()
                .qualification("B.S. in Computer Science")
                .institution("California Institute of Technology")
                .graduationDate("2019-05-15")
                .build();

        ExtractedQualificationsProfileDto qual = ExtractedQualificationsProfileDto.builder()
                .educationRecords(List.of(edu1))
                .certifications(List.of(
                        ExtractedCertificationRecordDto.builder().name("AWS Certified Solutions Architect").build()
                ))
                .projects(List.of(
                        ExtractedProjectRecordDto.builder().name("Distributed Consensus Engine").description("Raft based key-value store").build()
                ))
                .languages(List.of(
                        ExtractedLanguageRecordDto.builder().language("English").proficiency("Native").build()
                ))
                .build();

        SectionRecognitionResultDto sections = SectionRecognitionResultDto.builder()
                .sections(List.of(
                        RecognizedSectionDto.builder().sectionType(SectionType.PREAMBLE).content("Sarah Connor\nLos Angeles, CA").build(),
                        RecognizedSectionDto.builder().sectionType(SectionType.SUMMARY).content("Experienced Principal Systems Engineer with extensive background in distributed architectures.").build(),
                        RecognizedSectionDto.builder().sectionType(SectionType.EXPERIENCE).content("Cyberdyne Systems\nPrincipal Engineer\n2020 - 2023").build(),
                        RecognizedSectionDto.builder().sectionType(SectionType.SKILLS).content("Java, Spring Boot, PostgreSQL, Docker, Kubernetes").build(),
                        RecognizedSectionDto.builder().sectionType(SectionType.EDUCATION).content("California Institute of Technology\nB.S. Computer Science").build()
                ))
                .build();

        ResumeEmploymentTimelineProfileDto timeline = ResumeEmploymentTimelineProfileDto.builder()
                .overlaps(Collections.emptyList())
                .gaps(Collections.emptyList())
                .build();

        return ResumeQualityAssessmentContext.builder()
                .resumeVersionId(1L)
                .documentId(10L)
                .candidateId(100L)
                .normalizedText("A very detailed resume for Sarah Connor with more than two hundred characters of rich and informative professional text that covers systems engineering, architecture, and cloud distributed computing solutions.")
                .textLength(250)
                .wordCount(45)
                .requiresOcr(false)
                .contactProfile(contact)
                .experienceProfile(experience)
                .skillsProfile(skills)
                .qualificationsProfile(qual)
                .sectionResult(sections)
                .timelineProfile(timeline)
                .build();
    }

    @Nested
    @DisplayName("1. Contact Information Evaluation")
    class ContactInformationTests {

        @Test
        @DisplayName("Scores full 20 points for complete contact details")
        void testCompleteContact() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.CONTACT_INFORMATION)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(20);
            assertThat(cat.getStatus()).isEqualTo(CategoryCompletenessStatus.COMPLETE);
            assertThat(cat.getIssues()).isEmpty();
        }

        @Test
        @DisplayName("Flags missing candidate name as CRITICAL with 0 name points")
        void testMissingNameGivesCritical() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.getContactProfile().setFullName(null);

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.CONTACT_INFORMATION)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(12); // lost 8 pts for name
            assertThat(profile.getCriticalIssuesCount()).isGreaterThanOrEqualTo(1);
            assertThat(profile.getStatus()).isEqualTo(AssessmentStatus.INSUFFICIENT_DATA);

            QualityIssue nameIssue = cat.getIssues().stream()
                    .filter(i -> "CONT_NAME_MISSING".equals(i.getRuleCode()))
                    .findFirst().orElseThrow();
            assertThat(nameIssue.getSeverity()).isEqualTo(AssessmentSeverity.CRITICAL);
        }

        @Test
        @DisplayName("Distinguishes missing email from invalid/malformed email")
        void testInvalidEmailVersusMissing() {
            ResumeQualityAssessmentContext ctx1 = buildFullContext();
            ctx1.getContactProfile().setPrimaryEmail(null);
            ResumeQualityAssessmentProfile p1 = engine.evaluateQuality(ctx1);
            assertThat(p1.getIssues()).anyMatch(i -> "CONT_EMAIL_MISSING".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.ERROR);

            ResumeQualityAssessmentContext ctx2 = buildFullContext();
            ctx2.getContactProfile().setPrimaryEmail("invalid-email-no-domain");
            ResumeQualityAssessmentProfile p2 = engine.evaluateQuality(ctx2);
            assertThat(p2.getIssues()).anyMatch(i -> "CONT_EMAIL_INVALID".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.ERROR);
        }

        @Test
        @DisplayName("Flags missing phone as WARNING and missing location as INFO")
        void testMissingPhoneAndLocation() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.getContactProfile().setPrimaryPhone(null);
            ctx.getContactProfile().setFormattedLocation(null);
            ctx.getContactProfile().setCity(null);
            ctx.getContactProfile().setCountry(null);

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            assertThat(profile.getIssues()).anyMatch(i -> "CONT_PHONE_MISSING".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.WARNING);
            assertThat(profile.getIssues()).anyMatch(i -> "CONT_LOCATION_MISSING".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.INFO);
        }
    }

    @Nested
    @DisplayName("2. Employment History & Timeline Intelligence Evaluation")
    class EmploymentHistoryTests {

        @Test
        @DisplayName("Scores full 30 points for comprehensive work experience")
        void testCompleteEmployment() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.EMPLOYMENT_HISTORY)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(30);
            assertThat(cat.getStatus()).isEqualTo(CategoryCompletenessStatus.COMPLETE);
        }

        @Test
        @DisplayName("Flags missing employment dates and responsibilities as WARNINGs")
        void testMissingDatesAndBullets() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ExtractedExperienceRecordDto role = ExtractedExperienceRecordDto.builder()
                    .companyName("Acme Corp")
                    .jobTitle("Developer")
                    .startDate(null)
                    .endDate(null)
                    .responsibilities(Collections.emptyList())
                    .build();
            ctx.getExperienceProfile().setRecords(List.of(role));

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.EMPLOYMENT_HISTORY)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(20); // 10 (present) + 5 (company) + 5 (title)
            assertThat(cat.getIssues()).anyMatch(i -> "EMP_DATE_MISSING".equals(i.getRuleCode()));
            assertThat(cat.getIssues()).anyMatch(i -> "EMP_BULLETS_EMPTY".equals(i.getRuleCode()));
        }

        @Test
        @DisplayName("Surfaces timeline gaps and overlaps from Module 11 without failing score")
        void testTimelineGapsAndOverlapsIntegration() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.getTimelineProfile().setOverlaps(List.of(
                    TimelineOverlapRecordDto.builder().companyA("A").companyB("B").overlapMonths(3).explanation("Overlap").build()
            ));
            ctx.getTimelineProfile().setGaps(List.of(
                    TimelineGapRecordDto.builder().gapMonths(6).explanation("Career gap").build()
            ));

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            assertThat(profile.getIssues()).anyMatch(i -> "EMP_OVERLAP_DETECTED".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.INFO);
            assertThat(profile.getIssues()).anyMatch(i -> "EMP_GAP_DETECTED".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.INFO);
        }
    }

    @Nested
    @DisplayName("3. Skills Taxonomy & Canonicalization Evaluation")
    class SkillsEvaluationTests {

        @Test
        @DisplayName("Scores full 20 points for >= 3 canonical skills and >= 5 total skills")
        void testCompleteSkills() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.SKILLS)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(20);
            assertThat(cat.getStatus()).isEqualTo(CategoryCompletenessStatus.COMPLETE);
        }

        @Test
        @DisplayName("Flags ambiguous skills and unrecognized terms")
        void testAmbiguousAndUnrecognizedSkills() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.getSkillsProfile().setAmbiguousSkills(List.of(
                    AmbiguousSkillMatchDto.builder().originalTerm("ML").build()
            ));
            ctx.getSkillsProfile().setUnrecognizedSkills(List.of(
                    UnrecognizedSkillTermDto.builder().originalTerm("FooBarLang9000").build()
            ));

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.SKILLS)
                    .findFirst().orElseThrow();

            assertThat(cat.getIssues()).anyMatch(i -> "SKILL_AMBIGUOUS_DETECTED".equals(i.getRuleCode()));
            assertThat(cat.getIssues()).anyMatch(i -> "SKILL_UNRECOGNIZED_TERMS".equals(i.getRuleCode()));
        }
    }

    @Nested
    @DisplayName("4. Education & Academic Qualifications Evaluation")
    class EducationEvaluationTests {

        @Test
        @DisplayName("Scores full 15 points for degree and institution")
        void testCompleteEducation() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.EDUCATION)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(15);
            assertThat(cat.getStatus()).isEqualTo(CategoryCompletenessStatus.COMPLETE);
        }

        @Test
        @DisplayName("Flags education record missing degree or institution as WARNING")
        void testMissingDegreeOrInstitution() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ExtractedEducationRecordDto edu = ExtractedEducationRecordDto.builder()
                    .qualification(null)
                    .institution(null)
                    .build();
            ctx.getQualificationsProfile().setEducationRecords(List.of(edu));

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.EDUCATION)
                    .findFirst().orElseThrow();

            assertThat(cat.getScore()).isEqualTo(7); // only 7 for presence
            assertThat(cat.getIssues()).anyMatch(i -> "EDU_DEGREE_MISSING".equals(i.getRuleCode()));
            assertThat(cat.getIssues()).anyMatch(i -> "EDU_INSTITUTION_MISSING".equals(i.getRuleCode()));
        }
    }

    @Nested
    @DisplayName("5. Document Structure & OCR Evaluation")
    class DocumentStructureTests {

        @Test
        @DisplayName("Flags OCR requirement as CRITICAL and blocks high completeness score")
        void testOcrRequiredTriggersCritical() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.setRequiresOcr(true);

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.DOCUMENT_STRUCTURE)
                    .findFirst().orElseThrow();

            assertThat(cat.getIssues()).anyMatch(i -> "DOC_OCR_REQUIRED".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.CRITICAL);
            assertThat(profile.getCriticalIssuesCount()).isGreaterThanOrEqualTo(1);
            assertThat(profile.getStatus()).isEqualTo(AssessmentStatus.INSUFFICIENT_DATA);
        }

        @Test
        @DisplayName("Flags short document text (< 200 characters)")
        void testShortDocumentText() {
            ResumeQualityAssessmentContext ctx = buildFullContext();
            ctx.setNormalizedText("This is a short resume text that contains more than fifty characters but fewer than two hundred characters in total.");
            ctx.setTextLength(116);

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(ctx);

            CategoryAssessmentResult cat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.DOCUMENT_STRUCTURE)
                    .findFirst().orElseThrow();

            assertThat(cat.getIssues()).anyMatch(i -> "DOC_TEXT_TOO_SHORT".equals(i.getRuleCode()) && i.getSeverity() == AssessmentSeverity.WARNING);
        }
    }

    @Nested
    @DisplayName("6. Graceful Degradation & Data Limitations")
    class GracefulDegradationTests {

        @Test
        @DisplayName("Handles null upstream extraction modules gracefully without throwing NPE")
        void testGracefulDegradationOnMissingUpstream() {
            ResumeQualityAssessmentContext emptyCtx = ResumeQualityAssessmentContext.builder()
                    .resumeVersionId(2L)
                    .documentId(20L)
                    .candidateId(200L)
                    .build();

            ResumeQualityAssessmentProfile profile = engine.evaluateQuality(emptyCtx);

            assertThat(profile).isNotNull();
            assertThat(profile.getDataLimitations()).isNotEmpty();
            assertThat(profile.getOverallScore()).isZero();
            assertThat(profile.getStatus()).isEqualTo(AssessmentStatus.INSUFFICIENT_DATA);

            // Unavailable categories must be marked UNAVAILABLE
            CategoryAssessmentResult contactCat = profile.getCategoryResults().stream()
                    .filter(c -> c.getCategory() == AssessmentCategory.CONTACT_INFORMATION)
                    .findFirst().orElseThrow();
            assertThat(contactCat.getStatus()).isEqualTo(CategoryCompletenessStatus.UNAVAILABLE);
        }
    }

    @Nested
    @DisplayName("7. Determinism & Score Reproducibility")
    class DeterminismTests {

        @Test
        @DisplayName("Repeated evaluation on identical context produces identical scores and issues")
        void testDeterministicReproducibility() {
            ResumeQualityAssessmentContext ctx = buildFullContext();

            ResumeQualityAssessmentProfile run1 = engine.evaluateQuality(ctx);
            ResumeQualityAssessmentProfile run2 = engine.evaluateQuality(ctx);

            assertThat(run1.getOverallScore()).isEqualTo(run2.getOverallScore());
            assertThat(run1.getStatus()).isEqualTo(run2.getStatus());
            assertThat(run1.getTotalIssuesCount()).isEqualTo(run2.getTotalIssuesCount());
            assertThat(run1.getPassedRulesCount()).isEqualTo(run2.getPassedRulesCount());
            assertThat(run1.getFailedRulesCount()).isEqualTo(run2.getFailedRulesCount());
            assertThat(run1.getCategoryResults().size()).isEqualTo(run2.getCategoryResults().size());
            assertThat(run1.getRecommendations()).isEqualTo(run2.getRecommendations());
        }
    }
}
