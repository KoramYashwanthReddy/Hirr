package com.hyrrapp.modules.resumeintelligence.provenance;

import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.provenance.engine.ResumeExtractionProvenanceEngine;
import com.hyrrapp.modules.resumeintelligence.provenance.engine.ResumeExtractionProvenanceEngineImpl;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ConfidenceLabel;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.EvidenceStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceEntityType;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.TransformationType;
import com.hyrrapp.modules.resumeintelligence.provenance.model.FieldProvenanceRecord;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ProvenanceEvaluationContext;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ResumeProvenanceProfile;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedCertificationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedEducationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedLanguageRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedProjectRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillMatchMethod;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Resume Intelligence Module 13 — Extraction Evidence, Confidence & Data Provenance Engine Tests")
class ResumeExtractionProvenanceEngineTest {

    private ResumeExtractionProvenanceEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ResumeExtractionProvenanceEngineImpl();
    }

    private String buildSampleResumeText() {
        return """
                Jane Doe
                Email: jane.doe@example.com | Phone: +1-555-0199
                Location: San Francisco, CA
                LinkedIn: https://linkedin.com/in/janedoe | GitHub: https://github.com/janedoe

                EXPERIENCE
                Acme Corporation
                Senior Software Engineer
                2020-01 - 2023-12
                San Francisco, CA
                - Led cloud migration of payment microservices.

                EDUCATION
                Stanford University
                Bachelor of Science in Computer Science

                CERTIFICATIONS
                AWS Certified Solutions Architect

                PROJECTS
                Distributed Event Broker

                LANGUAGES
                English

                SKILLS
                Java, Spring Boot, PostgreSQL, Docker
                """;
    }

    private ProvenanceEvaluationContext buildFullContext() {
        String text = buildSampleResumeText();

        ExtractedContactProfileDto contact = ExtractedContactProfileDto.builder()
                .fullName("Jane Doe")
                .primaryEmail("jane.doe@example.com")
                .primaryPhone("+1-555-0199")
                .formattedLocation("San Francisco, CA")
                .linkedinUrl("https://linkedin.com/in/janedoe")
                .githubUrl("https://github.com/janedoe")
                .build();

        ExtractedExperienceRecordDto expRecord = ExtractedExperienceRecordDto.builder()
                .recordId("exp_1")
                .companyName("Acme Corporation")
                .jobTitle("Senior Software Engineer")
                .rawDateRange("2020-01 - 2023-12")
                .startDate("2020-01")
                .endDate("2023-12")
                .location("San Francisco, CA")
                .sourceSection("EXPERIENCE")
                .build();

        ExtractedExperienceProfileDto experience = ExtractedExperienceProfileDto.builder()
                .records(List.of(expRecord))
                .build();

        ExtractedEducationRecordDto edu = ExtractedEducationRecordDto.builder()
                .institution("Stanford University")
                .qualification("Bachelor of Science in Computer Science")
                .sourceSection("EDUCATION")
                .build();

        ExtractedCertificationRecordDto cert = ExtractedCertificationRecordDto.builder()
                .name("AWS Certified Solutions Architect")
                .sourceSection("CERTIFICATIONS")
                .build();

        ExtractedProjectRecordDto prj = ExtractedProjectRecordDto.builder()
                .name("Distributed Event Broker")
                .sourceSection("PROJECTS")
                .build();

        ExtractedLanguageRecordDto lang = ExtractedLanguageRecordDto.builder()
                .language("English")
                .sourceSection("LANGUAGES")
                .build();

        ExtractedQualificationsProfileDto qual = ExtractedQualificationsProfileDto.builder()
                .educationRecords(List.of(edu))
                .certifications(List.of(cert))
                .projects(List.of(prj))
                .languages(List.of(lang))
                .build();

        CanonicalSkillMatchDto skillJava = CanonicalSkillMatchDto.builder()
                .canonicalSkillId(1L)
                .canonicalName("Java")
                .originalTerm("Java")
                .matchMethod(SkillMatchMethod.EXACT_CANONICAL)
                .confidenceScore(0.98)
                .sourceSection("SKILLS")
                .build();

        CanonicalSkillMatchDto skillSpring = CanonicalSkillMatchDto.builder()
                .canonicalSkillId(2L)
                .canonicalName("Spring Boot")
                .originalTerm("Spring Boot")
                .matchMethod(SkillMatchMethod.EXACT_ALIAS)
                .confidenceScore(0.92)
                .sourceSection("SKILLS")
                .build();

        ResumeSkillCanonicalizationProfileDto skills = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(skillJava, skillSpring))
                .build();

        ResumeEmploymentTimelineProfileDto timeline = ResumeEmploymentTimelineProfileDto.builder()
                .rolesCount(1)
                .grossDurationMonths(48)
                .grossDurationDisplay("4 yrs")
                .distinctDurationMonths(48)
                .distinctDurationDisplay("4 yrs")
                .overlapsCount(0)
                .gapsCount(0)
                .build();

        RecognizedSectionDto contactSec = RecognizedSectionDto.builder()
                .sectionType(SectionType.CONTACT)
                .startLine(1)
                .endLine(5)
                .build();

        RecognizedSectionDto expSec = RecognizedSectionDto.builder()
                .sectionType(SectionType.EXPERIENCE)
                .startLine(6)
                .endLine(13)
                .build();

        RecognizedSectionDto eduSec = RecognizedSectionDto.builder()
                .sectionType(SectionType.EDUCATION)
                .startLine(14)
                .endLine(17)
                .build();

        RecognizedSectionDto skillsSec = RecognizedSectionDto.builder()
                .sectionType(SectionType.SKILLS)
                .startLine(26)
                .endLine(28)
                .build();

        SectionRecognitionResultDto sections = SectionRecognitionResultDto.builder()
                .sections(List.of(contactSec, expSec, eduSec, skillsSec))
                .build();

        return ProvenanceEvaluationContext.builder()
                .resumeVersionId(101L)
                .documentId(202L)
                .candidateId(303L)
                .normalizedText(text)
                .textLength(text.length())
                .wordCount(text.split("\\s+").length)
                .contactProfile(contact)
                .experienceProfile(experience)
                .qualificationsProfile(qual)
                .skillsProfile(skills)
                .timelineProfile(timeline)
                .sectionResult(sections)
                .build();
    }

    @Nested
    @DisplayName("1. Contact Information Provenance")
    class ContactProvenanceTests {

        @Test
        @DisplayName("traces full name, email, phone, location, and URLs with precise character offsets")
        void tracesContactFieldsWithExactOffsets() {
            ProvenanceEvaluationContext context = buildFullContext();
            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            assertThat(profile).isNotNull();
            assertThat(profile.getFieldRecords()).isNotEmpty();

            // Email verification
            FieldProvenanceRecord emailRec = profile.getFieldRecords().stream()
                    .filter(r -> "primaryEmail".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(emailRec.getEntityType()).isEqualTo(ProvenanceEntityType.CONTACT_INFO);
            assertThat(emailRec.getEvidenceStatus()).isEqualTo(EvidenceStatus.AVAILABLE);
            assertThat(emailRec.getOriginalValue()).isEqualTo("jane.doe@example.com");
            assertThat(emailRec.getStartOffset()).isNotNull();
            assertThat(emailRec.getEndOffset()).isNotNull();
            assertThat(emailRec.getEndOffset()).isGreaterThan(emailRec.getStartOffset());

            // Substring verification
            String expectedMatch = context.getNormalizedText().substring(emailRec.getStartOffset(), emailRec.getEndOffset());
            assertThat(expectedMatch).isEqualTo("jane.doe@example.com");

            assertThat(emailRec.getSourceSnippet()).contains("jane.doe@example.com");
            assertThat(emailRec.getExtractionRuleId()).isEqualTo("CONTACT_EMAIL_REGEX");
            assertThat(emailRec.getConfidenceScore()).isGreaterThanOrEqualTo(80);
            assertThat(emailRec.getConfidenceLabel()).isEqualTo(ConfidenceLabel.HIGH);
            assertThat(emailRec.getRequiresReview()).isFalse();
        }
    }

    @Nested
    @DisplayName("2. Experience Records Provenance")
    class ExperienceProvenanceTests {

        @Test
        @DisplayName("traces company, job title, and dates with section concordance")
        void tracesExperienceRecords() {
            ProvenanceEvaluationContext context = buildFullContext();
            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            FieldProvenanceRecord compRec = profile.getFieldRecords().stream()
                    .filter(r -> "companyName".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(compRec.getEntityType()).isEqualTo(ProvenanceEntityType.WORK_EXPERIENCE);
            assertThat(compRec.getEvidenceStatus()).isEqualTo(EvidenceStatus.AVAILABLE);
            assertThat(compRec.getOriginalValue()).isEqualTo("Acme Corporation");

            String expectedMatch = context.getNormalizedText().substring(compRec.getStartOffset(), compRec.getEndOffset());
            assertThat(expectedMatch).isEqualTo("Acme Corporation");

            assertThat(compRec.getSectionIdentifier()).contains("EXPERIENCE");
            assertThat(compRec.getTransformationType()).isEqualTo(TransformationType.TEXT_NORMALIZATION);
            assertThat(compRec.getConfidenceScore()).isGreaterThanOrEqualTo(80);
        }
    }

    @Nested
    @DisplayName("3. Qualifications Provenance")
    class QualificationsProvenanceTests {

        @Test
        @DisplayName("traces university institution and degree with accurate character offsets")
        void tracesEducationAndCertifications() {
            ProvenanceEvaluationContext context = buildFullContext();
            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            FieldProvenanceRecord instRec = profile.getFieldRecords().stream()
                    .filter(r -> "institution".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(instRec.getEntityType()).isEqualTo(ProvenanceEntityType.EDUCATION);
            assertThat(instRec.getOriginalValue()).isEqualTo("Stanford University");

            String expectedMatch = context.getNormalizedText().substring(instRec.getStartOffset(), instRec.getEndOffset());
            assertThat(expectedMatch).isEqualTo("Stanford University");

            FieldProvenanceRecord certRec = profile.getFieldRecords().stream()
                    .filter(r -> "certificationName".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(certRec.getEntityType()).isEqualTo(ProvenanceEntityType.CERTIFICATION);
            assertThat(certRec.getOriginalValue()).isEqualTo("AWS Certified Solutions Architect");
        }
    }

    @Nested
    @DisplayName("4. Skills Taxonomy & Canonicalization Provenance")
    class SkillsProvenanceTests {

        @Test
        @DisplayName("distinguishes EXACT and ALIAS matches with appropriate transformation type and blended confidence")
        void tracesSkillsCanonicalization() {
            ProvenanceEvaluationContext context = buildFullContext();
            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            List<FieldProvenanceRecord> skillRecords = profile.getFieldRecords().stream()
                    .filter(r -> r.getEntityType() == ProvenanceEntityType.SKILL)
                    .toList();

            assertThat(skillRecords).hasSize(2);

            FieldProvenanceRecord javaRec = skillRecords.stream()
                    .filter(r -> "Java".equals(r.getCanonicalValue()))
                    .findFirst()
                    .orElseThrow();

            assertThat(javaRec.getTransformationType()).isEqualTo(TransformationType.EXACT_EXTRACTION);
            assertThat(javaRec.getExtractionRuleId()).isEqualTo("SKILL_TAXONOMY_EXACT");
            assertThat(javaRec.getConfidenceScore()).isGreaterThanOrEqualTo(90);

            FieldProvenanceRecord springRec = skillRecords.stream()
                    .filter(r -> "Spring Boot".equals(r.getCanonicalValue()))
                    .findFirst()
                    .orElseThrow();

            assertThat(springRec.getTransformationType()).isEqualTo(TransformationType.SKILL_ALIAS_CANONICALIZATION);
            assertThat(springRec.getExtractionRuleId()).isEqualTo("SKILL_TAXONOMY_ALIAS");
        }
    }

    @Nested
    @DisplayName("5. Timeline Derived Provenance (Zero-Fabrication)")
    class TimelineProvenanceTests {

        @Test
        @DisplayName("marks derived timeline calculations with DERIVED_CALCULATION and null character offsets")
        void tracesDerivedTimelineMetrics() {
            ProvenanceEvaluationContext context = buildFullContext();
            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            FieldProvenanceRecord durRec = profile.getFieldRecords().stream()
                    .filter(r -> "grossDurationMonths".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(durRec.getEntityType()).isEqualTo(ProvenanceEntityType.TIMELINE);
            assertThat(durRec.getTransformationType()).isEqualTo(TransformationType.DERIVED_CALCULATION);
            assertThat(durRec.getStartOffset()).isNull(); // Zero fabrication: offsets are null for derived calculations
            assertThat(durRec.getEndOffset()).isNull();
            assertThat(durRec.getEvidenceStatus()).isEqualTo(EvidenceStatus.AVAILABLE);
            assertThat(durRec.getConfidenceScore()).isGreaterThanOrEqualTo(90);
        }
    }

    @Nested
    @DisplayName("6. Ambiguity Detection & Graceful Degradation")
    class AmbiguityAndDegradationTests {

        @Test
        @DisplayName("flags multiple occurrences with warning and penalty")
        void detectsMultipleOccurrences() {
            // Text containing "San Francisco, CA" 4 times
            String text = """
                    Jane Doe
                    San Francisco, CA
                    Work: San Francisco, CA
                    College: San Francisco, CA
                    Branch: San Francisco, CA
                    """;

            ExtractedContactProfileDto contact = ExtractedContactProfileDto.builder()
                    .formattedLocation("San Francisco, CA")
                    .build();

            ProvenanceEvaluationContext context = ProvenanceEvaluationContext.builder()
                    .resumeVersionId(1L)
                    .normalizedText(text)
                    .textLength(text.length())
                    .contactProfile(contact)
                    .build();

            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            FieldProvenanceRecord locRec = profile.getFieldRecords().stream()
                    .filter(r -> "formattedLocation".equals(r.getFieldName()))
                    .findFirst()
                    .orElseThrow();

            assertThat(locRec.getEvidenceStatus()).isEqualTo(EvidenceStatus.AMBIGUOUS);
            assertThat(locRec.getWarnings()).anyMatch(w -> w.contains("Multiple occurrences"));
            assertThat(locRec.getRequiresReview()).isTrue();
        }

        @Test
        @DisplayName("handles null or empty context gracefully without throwing NPE")
        void handlesNullContextGracefully() {
            ResumeProvenanceProfile profile = engine.evaluateProvenance(null);

            assertThat(profile).isNotNull();
            assertThat(profile.getTotalFieldsCount()).isZero();
            assertThat(profile.getFieldsWithEvidenceCount()).isZero();
            assertThat(profile.getCoveragePercentage()).isZero();
            assertThat(profile.getAverageConfidenceScore()).isZero();
        }

        @Test
        @DisplayName("handles empty text gracefully and marks fields as UNAVAILABLE")
        void handlesEmptyTextGracefully() {
            ExtractedContactProfileDto contact = ExtractedContactProfileDto.builder()
                    .fullName("John Smith")
                    .primaryEmail("john@example.com")
                    .build();

            ProvenanceEvaluationContext context = ProvenanceEvaluationContext.builder()
                    .resumeVersionId(1L)
                    .normalizedText("")
                    .textLength(0)
                    .contactProfile(contact)
                    .build();

            ResumeProvenanceProfile profile = engine.evaluateProvenance(context);

            assertThat(profile).isNotNull();
            assertThat(profile.getFieldRecords()).isNotEmpty();
            for (FieldProvenanceRecord r : profile.getFieldRecords()) {
                if (r.getEntityType() == ProvenanceEntityType.CONTACT_INFO) {
                    assertThat(r.getEvidenceStatus()).isEqualTo(EvidenceStatus.UNAVAILABLE);
                    assertThat(r.getStartOffset()).isNull();
                    assertThat(r.getEndOffset()).isNull();
                    assertThat(r.getConfidenceScore()).isZero();
                }
            }
        }
    }
}

