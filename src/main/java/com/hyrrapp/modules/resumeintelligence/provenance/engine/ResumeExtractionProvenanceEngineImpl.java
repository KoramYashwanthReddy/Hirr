package com.hyrrapp.modules.resumeintelligence.provenance.engine;

import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactFieldDto;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutBlockDto;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ConfidenceLabel;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.EvidenceStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceEntityType;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.TransformationType;
import com.hyrrapp.modules.resumeintelligence.provenance.model.FieldProvenanceRecord;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ProvenanceEvaluationContext;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ResumeProvenanceProfile;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.*;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Production deterministic implementation of ResumeExtractionProvenanceEngine.
 * Computes character offsets, snippet excerpts, transformation classifications,
 * and rule-based confidence provenance scores across all resume sections.
 */
@Slf4j
@Component
public class ResumeExtractionProvenanceEngineImpl implements ResumeExtractionProvenanceEngine {

    private static final String METHODOLOGY_VERSION = "v1.0";
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Override
    public ResumeProvenanceProfile evaluateProvenance(ProvenanceEvaluationContext context) {
        long startTime = System.currentTimeMillis();
        log.info("Starting extraction provenance evaluation for resumeVersionId={}",
                context != null ? context.getResumeVersionId() : null);

        if (context == null) {
            return buildEmptyProfile(null, null, null, 0);
        }

        String normalizedText = context.getNormalizedText() != null ? context.getNormalizedText() : "";
        List<FieldProvenanceRecord> records = new ArrayList<>();

        // 1. Contact Information Provenance
        traceContactProvenance(context.getContactProfile(), normalizedText, records, context);

        // 2. Experience Records Provenance
        traceExperienceProvenance(context.getExperienceProfile(), normalizedText, records, context);

        // 3. Qualifications (Education, Certification, Project, Language) Provenance
        traceQualificationsProvenance(context.getQualificationsProfile(), normalizedText, records, context);

        // 4. Skills Taxonomy & Canonicalization Provenance
        traceSkillsProvenance(context.getSkillsProfile(), normalizedText, records, context);

        // 5. Employment Timeline Derived Provenance
        traceTimelineProvenance(context.getTimelineProfile(), normalizedText, records, context);

        // 6. Document Structure Provenance
        traceDocumentStructureProvenance(context, records);

        // Calculate summary aggregates
        int totalCount = records.size();
        int withEvidenceCount = 0;
        int highCount = 0;
        int modCount = 0;
        int lowCount = 0;
        int unassessedCount = 0;
        int reviewCount = 0;
        double sumScore = 0.0;

        Map<String, Integer> byEntityType = new LinkedHashMap<>();
        Map<String, Integer> byConfidenceLabel = new LinkedHashMap<>();
        Map<String, Integer> byEvidenceStatus = new LinkedHashMap<>();
        Map<String, Integer> byTransformationType = new LinkedHashMap<>();

        for (FieldProvenanceRecord r : records) {
            if (r.getEvidenceStatus() == EvidenceStatus.AVAILABLE || r.getEvidenceStatus() == EvidenceStatus.PARTIAL) {
                withEvidenceCount++;
            }
            if (r.getConfidenceLabel() == ConfidenceLabel.HIGH) {
                highCount++;
            } else if (r.getConfidenceLabel() == ConfidenceLabel.MODERATE) {
                modCount++;
            } else if (r.getConfidenceLabel() == ConfidenceLabel.LOW) {
                lowCount++;
            } else {
                unassessedCount++;
            }

            if (Boolean.TRUE.equals(r.getRequiresReview())) {
                reviewCount++;
            }

            int score = r.getConfidenceScore() != null ? r.getConfidenceScore() : 0;
            sumScore += score;

            // Stats breakdown
            String et = r.getEntityType() != null ? r.getEntityType().name() : "UNKNOWN";
            byEntityType.put(et, byEntityType.getOrDefault(et, 0) + 1);

            String cl = r.getConfidenceLabel() != null ? r.getConfidenceLabel().name() : "UNKNOWN";
            byConfidenceLabel.put(cl, byConfidenceLabel.getOrDefault(cl, 0) + 1);

            String es = r.getEvidenceStatus() != null ? r.getEvidenceStatus().name() : "UNKNOWN";
            byEvidenceStatus.put(es, byEvidenceStatus.getOrDefault(es, 0) + 1);

            String tt = r.getTransformationType() != null ? r.getTransformationType().name() : "UNKNOWN";
            byTransformationType.put(tt, byTransformationType.getOrDefault(tt, 0) + 1);
        }

        double coveragePercentage = totalCount > 0
                ? Math.round((withEvidenceCount * 100.0 / totalCount) * 100.0) / 100.0
                : 0.0;
        double averageScore = totalCount > 0
                ? Math.round((sumScore / totalCount) * 100.0) / 100.0
                : 0.0;

        Map<String, Object> summaryStats = new LinkedHashMap<>();
        summaryStats.put("byEntityType", byEntityType);
        summaryStats.put("byConfidenceLabel", byConfidenceLabel);
        summaryStats.put("byEvidenceStatus", byEvidenceStatus);
        summaryStats.put("byTransformationType", byTransformationType);
        summaryStats.put("textLength", normalizedText.length());
        summaryStats.put("wordCount", context.getWordCount());

        long durationMs = System.currentTimeMillis() - startTime;

        ProvenanceProcessingStatus status = ProvenanceProcessingStatus.COMPLETED;
        if (totalCount == 0) {
            status = ProvenanceProcessingStatus.COMPLETED;
        } else if (withEvidenceCount < totalCount && withEvidenceCount > 0) {
            status = ProvenanceProcessingStatus.PARTIAL;
        }

        log.info("Finished provenance evaluation: totalFields={}, withEvidence={}, avgScore={}, durationMs={}",
                totalCount, withEvidenceCount, averageScore, durationMs);

        return ResumeProvenanceProfile.builder()
                .resumeVersionId(context.getResumeVersionId())
                .documentId(context.getDocumentId())
                .candidateId(context.getCandidateId())
                .status(status)
                .methodologyVersion(METHODOLOGY_VERSION)
                .totalFieldsCount(totalCount)
                .fieldsWithEvidenceCount(withEvidenceCount)
                .highConfidenceCount(highCount)
                .moderateConfidenceCount(modCount)
                .lowConfidenceCount(lowCount)
                .unassessedCount(unassessedCount)
                .requiresReviewCount(reviewCount)
                .coveragePercentage(coveragePercentage)
                .averageConfidenceScore(averageScore)
                .fieldRecords(records)
                .summaryStats(summaryStats)
                .durationMs(durationMs)
                .extractedAt(Instant.now())
                .build();
    }

    // =========================================================================
    // 1. CONTACT TRACING
    // =========================================================================

    private void traceContactProvenance(ExtractedContactProfileDto contact, String text,
                                       List<FieldProvenanceRecord> records,
                                       ProvenanceEvaluationContext ctx) {
        if (contact == null) return;

        // Full Name
        if (contact.getFullName() != null && !contact.getFullName().isBlank()) {
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_fullName",
                    ProvenanceEntityType.CONTACT_INFO,
                    "fullName",
                    contact.getFullName(),
                    contact.getFullName(),
                    contact.getFullName(),
                    TransformationType.TEXT_NORMALIZATION,
                    "CONTACT_FULLNAME_EXTRACTION",
                    "CONTACT",
                    text,
                    ctx,
                    true
            );
            records.add(r);
        }

        // Primary Email
        if (contact.getPrimaryEmail() != null && !contact.getPrimaryEmail().isBlank()) {
            boolean isValidEmail = EMAIL_PATTERN.matcher(contact.getPrimaryEmail().trim()).matches();
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_email",
                    ProvenanceEntityType.CONTACT_INFO,
                    "primaryEmail",
                    contact.getPrimaryEmail(),
                    contact.getPrimaryEmail().toLowerCase().trim(),
                    contact.getPrimaryEmail().toLowerCase().trim(),
                    TransformationType.TEXT_NORMALIZATION,
                    "CONTACT_EMAIL_REGEX",
                    "CONTACT",
                    text,
                    ctx,
                    isValidEmail
            );
            records.add(r);
        }

        // Primary Phone
        if (contact.getPrimaryPhone() != null && !contact.getPrimaryPhone().isBlank()) {
            String cleanPhone = contact.getPrimaryPhone().replaceAll("[^0-9+]", "");
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_phone",
                    ProvenanceEntityType.CONTACT_INFO,
                    "primaryPhone",
                    contact.getPrimaryPhone(),
                    cleanPhone,
                    cleanPhone,
                    TransformationType.TEXT_NORMALIZATION,
                    "CONTACT_PHONE_REGEX",
                    "CONTACT",
                    text,
                    ctx,
                    cleanPhone.length() >= 7
            );
            records.add(r);
        }

        // Formatted Location
        if (contact.getFormattedLocation() != null && !contact.getFormattedLocation().isBlank()) {
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_location",
                    ProvenanceEntityType.CONTACT_INFO,
                    "formattedLocation",
                    contact.getFormattedLocation(),
                    contact.getFormattedLocation(),
                    contact.getFormattedLocation(),
                    TransformationType.TEXT_NORMALIZATION,
                    "CONTACT_LOCATION_EXTRACTION",
                    "CONTACT",
                    text,
                    ctx,
                    true
            );
            records.add(r);
        }

        // LinkedIn URL
        if (contact.getLinkedinUrl() != null && !contact.getLinkedinUrl().isBlank()) {
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_linkedin",
                    ProvenanceEntityType.CONTACT_INFO,
                    "linkedinUrl",
                    contact.getLinkedinUrl(),
                    contact.getLinkedinUrl(),
                    contact.getLinkedinUrl(),
                    TransformationType.EXACT_EXTRACTION,
                    "CONTACT_LINKEDIN_REGEX",
                    "CONTACT",
                    text,
                    ctx,
                    contact.getLinkedinUrl().toLowerCase().contains("linkedin")
            );
            records.add(r);
        }

        // GitHub URL
        if (contact.getGithubUrl() != null && !contact.getGithubUrl().isBlank()) {
            FieldProvenanceRecord r = locateAndScoreField(
                    "prov_contact_github",
                    ProvenanceEntityType.CONTACT_INFO,
                    "githubUrl",
                    contact.getGithubUrl(),
                    contact.getGithubUrl(),
                    contact.getGithubUrl(),
                    TransformationType.EXACT_EXTRACTION,
                    "CONTACT_GITHUB_REGEX",
                    "CONTACT",
                    text,
                    ctx,
                    contact.getGithubUrl().toLowerCase().contains("github")
            );
            records.add(r);
        }

        // Additional evidence fields from contact profile if available
        if (contact.getFieldEvidence() != null) {
            for (ExtractedContactFieldDto f : contact.getFieldEvidence()) {
                if (f.getFieldType() != null && "PORTFOLIO".equalsIgnoreCase(f.getFieldType().name())
                        && f.getRawValue() != null) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            "prov_contact_portfolio",
                            ProvenanceEntityType.CONTACT_INFO,
                            "portfolioUrl",
                            f.getRawValue(),
                            f.getNormalizedValue(),
                            f.getNormalizedValue(),
                            TransformationType.EXACT_EXTRACTION,
                            f.getRuleId() != null ? f.getRuleId() : "CONTACT_PORTFOLIO_REGEX",
                            "CONTACT",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }
            }
        }
    }

    // =========================================================================
    // 2. EXPERIENCE TRACING
    // =========================================================================

    private void traceExperienceProvenance(ExtractedExperienceProfileDto experience, String text,
                                           List<FieldProvenanceRecord> records,
                                           ProvenanceEvaluationContext ctx) {
        if (experience == null || experience.getRecords() == null) return;

        int idx = 0;
        for (ExtractedExperienceRecordDto exp : experience.getRecords()) {
            idx++;
            String prefix = "prov_exp_" + idx;

            // Company Name
            if (exp.getCompanyName() != null && !exp.getCompanyName().isBlank()) {
                FieldProvenanceRecord r = locateAndScoreField(
                        prefix + "_company",
                        ProvenanceEntityType.WORK_EXPERIENCE,
                        "companyName",
                        exp.getCompanyName(),
                        exp.getCompanyName().trim(),
                        exp.getCompanyName().trim(),
                        TransformationType.TEXT_NORMALIZATION,
                        "EXPERIENCE_COMPANY_EXTRACTION",
                        exp.getSourceSection() != null ? exp.getSourceSection() : "EXPERIENCE",
                        text,
                        ctx,
                        true
                );
                records.add(r);
            }

            // Job Title
            if (exp.getJobTitle() != null && !exp.getJobTitle().isBlank()) {
                FieldProvenanceRecord r = locateAndScoreField(
                        prefix + "_title",
                        ProvenanceEntityType.WORK_EXPERIENCE,
                        "jobTitle",
                        exp.getJobTitle(),
                        exp.getJobTitle().trim(),
                        exp.getJobTitle().trim(),
                        TransformationType.TEXT_NORMALIZATION,
                        "EXPERIENCE_TITLE_EXTRACTION",
                        exp.getSourceSection() != null ? exp.getSourceSection() : "EXPERIENCE",
                        text,
                        ctx,
                        true
                );
                records.add(r);
            }

            // Start Date
            if (exp.getStartDate() != null && !exp.getStartDate().isBlank()) {
                FieldProvenanceRecord r = locateAndScoreField(
                        prefix + "_startDate",
                        ProvenanceEntityType.WORK_EXPERIENCE,
                        "startDate",
                        exp.getRawDateRange() != null ? exp.getRawDateRange() : exp.getStartDate(),
                        exp.getStartDate(),
                        exp.getStartDate(),
                        TransformationType.DATE_NORMALIZATION,
                        "EXPERIENCE_DATE_EXTRACTION",
                        exp.getSourceSection() != null ? exp.getSourceSection() : "EXPERIENCE",
                        text,
                        ctx,
                        !exp.isDateAmbiguous()
                );
                records.add(r);
            }

            // End Date
            if (exp.getEndDate() != null && !exp.getEndDate().isBlank()) {
                FieldProvenanceRecord r = locateAndScoreField(
                        prefix + "_endDate",
                        ProvenanceEntityType.WORK_EXPERIENCE,
                        "endDate",
                        exp.getRawDateRange() != null ? exp.getRawDateRange() : exp.getEndDate(),
                        exp.getEndDate(),
                        exp.getEndDate(),
                        TransformationType.DATE_NORMALIZATION,
                        "EXPERIENCE_DATE_EXTRACTION",
                        exp.getSourceSection() != null ? exp.getSourceSection() : "EXPERIENCE",
                        text,
                        ctx,
                        !exp.isDateAmbiguous()
                );
                records.add(r);
            }

            // Location
            if (exp.getLocation() != null && !exp.getLocation().isBlank()) {
                FieldProvenanceRecord r = locateAndScoreField(
                        prefix + "_location",
                        ProvenanceEntityType.WORK_EXPERIENCE,
                        "location",
                        exp.getLocation(),
                        exp.getLocation().trim(),
                        exp.getLocation().trim(),
                        TransformationType.TEXT_NORMALIZATION,
                        "EXPERIENCE_LOCATION_EXTRACTION",
                        exp.getSourceSection() != null ? exp.getSourceSection() : "EXPERIENCE",
                        text,
                        ctx,
                        true
                );
                records.add(r);
            }
        }
    }

    // =========================================================================
    // 3. QUALIFICATIONS TRACING (Education, Certification, Project, Language)
    // =========================================================================

    private void traceQualificationsProvenance(ExtractedQualificationsProfileDto qual, String text,
                                               List<FieldProvenanceRecord> records,
                                               ProvenanceEvaluationContext ctx) {
        if (qual == null) return;

        // Education
        if (qual.getEducationRecords() != null) {
            int edIdx = 0;
            for (ExtractedEducationRecordDto edu : qual.getEducationRecords()) {
                edIdx++;
                String prefix = "prov_edu_" + edIdx;

                if (edu.getInstitution() != null && !edu.getInstitution().isBlank()) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            prefix + "_institution",
                            ProvenanceEntityType.EDUCATION,
                            "institution",
                            edu.getInstitution(),
                            edu.getInstitution().trim(),
                            edu.getInstitution().trim(),
                            TransformationType.TEXT_NORMALIZATION,
                            "EDUCATION_INSTITUTION_EXTRACTION",
                            edu.getSourceSection() != null ? edu.getSourceSection() : "EDUCATION",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }

                if (edu.getQualification() != null && !edu.getQualification().isBlank()) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            prefix + "_degree",
                            ProvenanceEntityType.EDUCATION,
                            "qualification",
                            edu.getQualification(),
                            edu.getDegreeType() != null ? edu.getDegreeType() : edu.getQualification(),
                            edu.getDegreeTypeDisplay() != null ? edu.getDegreeTypeDisplay() : edu.getQualification(),
                            TransformationType.TEXT_NORMALIZATION,
                            "EDUCATION_DEGREE_EXTRACTION",
                            edu.getSourceSection() != null ? edu.getSourceSection() : "EDUCATION",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }
            }
        }

        // Certifications
        if (qual.getCertifications() != null) {
            int certIdx = 0;
            for (ExtractedCertificationRecordDto cert : qual.getCertifications()) {
                certIdx++;
                String prefix = "prov_cert_" + certIdx;

                if (cert.getName() != null && !cert.getName().isBlank()) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            prefix + "_name",
                            ProvenanceEntityType.CERTIFICATION,
                            "certificationName",
                            cert.getName(),
                            cert.getName().trim(),
                            cert.getName().trim(),
                            TransformationType.TEXT_NORMALIZATION,
                            "CERTIFICATION_NAME_EXTRACTION",
                            cert.getSourceSection() != null ? cert.getSourceSection() : "CERTIFICATIONS",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }
            }
        }

        // Projects
        if (qual.getProjects() != null) {
            int pIdx = 0;
            for (ExtractedProjectRecordDto prj : qual.getProjects()) {
                pIdx++;
                String prefix = "prov_proj_" + pIdx;

                if (prj.getName() != null && !prj.getName().isBlank()) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            prefix + "_name",
                            ProvenanceEntityType.PROJECT,
                            "projectName",
                            prj.getName(),
                            prj.getName().trim(),
                            prj.getName().trim(),
                            TransformationType.TEXT_NORMALIZATION,
                            "PROJECT_NAME_EXTRACTION",
                            prj.getSourceSection() != null ? prj.getSourceSection() : "PROJECTS",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }
            }
        }

        // Languages
        if (qual.getLanguages() != null) {
            int lIdx = 0;
            for (ExtractedLanguageRecordDto lang : qual.getLanguages()) {
                lIdx++;
                String prefix = "prov_lang_" + lIdx;

                if (lang.getLanguage() != null && !lang.getLanguage().isBlank()) {
                    FieldProvenanceRecord r = locateAndScoreField(
                            prefix + "_name",
                            ProvenanceEntityType.LANGUAGE,
                            "languageName",
                            lang.getLanguage(),
                            lang.getLanguage().trim(),
                            lang.getLanguage().trim(),
                            TransformationType.TEXT_NORMALIZATION,
                            "LANGUAGE_NAME_EXTRACTION",
                            lang.getSourceSection() != null ? lang.getSourceSection() : "LANGUAGES",
                            text,
                            ctx,
                            true
                    );
                    records.add(r);
                }
            }
        }
    }

    // =========================================================================
    // 4. SKILLS TRACING
    // =========================================================================

    private void traceSkillsProvenance(ResumeSkillCanonicalizationProfileDto skills, String text,
                                       List<FieldProvenanceRecord> records,
                                       ProvenanceEvaluationContext ctx) {
        if (skills == null || skills.getCanonicalSkills() == null) return;

        int sIdx = 0;
        for (CanonicalSkillMatchDto skill : skills.getCanonicalSkills()) {
            sIdx++;
            String prefix = "prov_skill_" + sIdx;

            TransformationType transType = TransformationType.EXACT_EXTRACTION;
            String ruleId = "SKILL_TAXONOMY_MATCH";
            if (skill.getMatchMethod() != null) {
                switch (skill.getMatchMethod()) {
                    case EXACT_CANONICAL:
                        transType = TransformationType.EXACT_EXTRACTION;
                        ruleId = "SKILL_TAXONOMY_EXACT";
                        break;
                    case EXACT_ALIAS:
                        transType = TransformationType.SKILL_ALIAS_CANONICALIZATION;
                        ruleId = "SKILL_TAXONOMY_ALIAS";
                        break;
                    case NORMALIZED_RULE:
                    default:
                        transType = TransformationType.TEXT_NORMALIZATION;
                        ruleId = "SKILL_TAXONOMY_NORMALIZED";
                        break;
                }
            }

            String searchTerm = skill.getOriginalTerm() != null ? skill.getOriginalTerm() : skill.getCanonicalName();
            FieldProvenanceRecord r = locateAndScoreField(
                    prefix + "_" + sanitizeIdentifier(skill.getCanonicalName()),
                    ProvenanceEntityType.SKILL,
                    "canonicalSkill",
                    searchTerm,
                    searchTerm != null ? searchTerm.toLowerCase() : null,
                    skill.getCanonicalName(),
                    transType,
                    ruleId,
                    skill.getSourceSection() != null ? skill.getSourceSection() : "SKILLS",
                    text,
                    ctx,
                    !skill.isRequiresConfirmation()
            );

            // Skill specific confidence augmentation from taxonomy match
            if (skill.getConfidenceScore() != null) {
                int taxScore = (int) Math.round(skill.getConfidenceScore() * 100);
                // Weighted blend: 60% taxonomy confidence + 40% textual location score
                int blendedScore = (int) Math.round((taxScore * 0.6) + (r.getConfidenceScore() * 0.4));
                r.setConfidenceScore(Math.min(100, Math.max(0, blendedScore)));
                r.setConfidenceLabel(ConfidenceLabel.fromScore(r.getConfidenceScore()));
                if (r.getConfidenceScore() < 50) {
                    r.setRequiresReview(true);
                }
            }

            records.add(r);
        }
    }

    // =========================================================================
    // 5. TIMELINE TRACING (Derived Calculations)
    // =========================================================================

    private void traceTimelineProvenance(ResumeEmploymentTimelineProfileDto timeline, String text,
                                         List<FieldProvenanceRecord> records,
                                         ProvenanceEvaluationContext ctx) {
        if (timeline == null) return;

        // Gross duration
        records.add(FieldProvenanceRecord.builder()
                .recordId("prov_timeline_grossDuration")
                .entityType(ProvenanceEntityType.TIMELINE)
                .fieldName("grossDurationMonths")
                .sourceSnippet("Calculated from " + timeline.getRolesCount() + " employment experience roles")
                .startOffset(null)
                .endOffset(null)
                .pageNumber(null)
                .lineIndex(null)
                .sectionIdentifier("EXPERIENCE")
                .extractionRuleId("TIMELINE_AGGREGATE_CALCULATION")
                .originalValue(String.valueOf(timeline.getGrossDurationMonths()))
                .normalizedValue(timeline.getGrossDurationDisplay())
                .canonicalValue(timeline.getGrossDurationDisplay())
                .transformationType(TransformationType.DERIVED_CALCULATION)
                .evidenceStatus(EvidenceStatus.AVAILABLE)
                .confidenceScore(95)
                .confidenceLabel(ConfidenceLabel.HIGH)
                .requiresReview(false)
                .warnings(new ArrayList<>())
                .build());

        // Overlaps count
        records.add(FieldProvenanceRecord.builder()
                .recordId("prov_timeline_overlapsCount")
                .entityType(ProvenanceEntityType.TIMELINE)
                .fieldName("overlapsCount")
                .sourceSnippet("Detected " + timeline.getOverlapsCount() + " concurrent employment date ranges")
                .startOffset(null)
                .endOffset(null)
                .pageNumber(null)
                .lineIndex(null)
                .sectionIdentifier("EXPERIENCE")
                .extractionRuleId("TIMELINE_OVERLAP_DETECTION")
                .originalValue(String.valueOf(timeline.getOverlapsCount()))
                .normalizedValue(String.valueOf(timeline.getOverlapsCount()))
                .canonicalValue(String.valueOf(timeline.getOverlapsCount()))
                .transformationType(TransformationType.DERIVED_CALCULATION)
                .evidenceStatus(EvidenceStatus.AVAILABLE)
                .confidenceScore(90)
                .confidenceLabel(ConfidenceLabel.HIGH)
                .requiresReview(timeline.getOverlapsCount() > 0)
                .warnings(timeline.getOverlapsCount() > 0 ? List.of("Detected concurrent employment dates") : new ArrayList<>())
                .build());

        // Gaps count
        records.add(FieldProvenanceRecord.builder()
                .recordId("prov_timeline_gapsCount")
                .entityType(ProvenanceEntityType.TIMELINE)
                .fieldName("gapsCount")
                .sourceSnippet("Detected " + timeline.getGapsCount() + " employment gaps > 90 days")
                .startOffset(null)
                .endOffset(null)
                .pageNumber(null)
                .lineIndex(null)
                .sectionIdentifier("EXPERIENCE")
                .extractionRuleId("TIMELINE_GAP_DETECTION")
                .originalValue(String.valueOf(timeline.getGapsCount()))
                .normalizedValue(String.valueOf(timeline.getGapsCount()))
                .canonicalValue(String.valueOf(timeline.getGapsCount()))
                .transformationType(TransformationType.DERIVED_CALCULATION)
                .evidenceStatus(EvidenceStatus.AVAILABLE)
                .confidenceScore(90)
                .confidenceLabel(ConfidenceLabel.HIGH)
                .requiresReview(timeline.getGapsCount() > 0)
                .warnings(timeline.getGapsCount() > 0 ? List.of("Detected career employment gaps") : new ArrayList<>())
                .build());
    }

    // =========================================================================
    // 6. DOCUMENT STRUCTURE TRACING
    // =========================================================================

    private void traceDocumentStructureProvenance(ProvenanceEvaluationContext ctx,
                                                  List<FieldProvenanceRecord> records) {
        if (ctx == null) return;

        records.add(FieldProvenanceRecord.builder()
                .recordId("prov_doc_textLength")
                .entityType(ProvenanceEntityType.DOCUMENT_STRUCTURE)
                .fieldName("textLength")
                .sourceSnippet("Extracted clean normalized text length: " + ctx.getTextLength() + " chars")
                .startOffset(0)
                .endOffset(ctx.getTextLength())
                .pageNumber(1)
                .lineIndex(1)
                .sectionIdentifier("DOCUMENT_BODY")
                .extractionRuleId("DOCUMENT_TEXT_EXTRACTION")
                .originalValue(String.valueOf(ctx.getTextLength()))
                .normalizedValue(String.valueOf(ctx.getTextLength()))
                .canonicalValue(String.valueOf(ctx.getTextLength()))
                .transformationType(TransformationType.EXACT_EXTRACTION)
                .evidenceStatus(ctx.getTextLength() > 0 ? EvidenceStatus.AVAILABLE : EvidenceStatus.UNAVAILABLE)
                .confidenceScore(ctx.getTextLength() > 0 ? 100 : 0)
                .confidenceLabel(ctx.getTextLength() > 0 ? ConfidenceLabel.HIGH : ConfidenceLabel.NOT_ASSESSED)
                .requiresReview(ctx.getTextLength() <= 0)
                .warnings(ctx.getTextLength() <= 0 ? List.of("Normalized text is empty") : new ArrayList<>())
                .build());
    }

    // =========================================================================
    // CORE DETERMINISTIC EVIDENCE LOCATOR & CONFIDENCE SCORER
    // =========================================================================

    private FieldProvenanceRecord locateAndScoreField(String recordId,
                                                      ProvenanceEntityType entityType,
                                                      String fieldName,
                                                      String rawValue,
                                                      String normalizedValue,
                                                      String canonicalValue,
                                                      TransformationType transformationType,
                                                      String ruleId,
                                                      String expectedSection,
                                                      String text,
                                                      ProvenanceEvaluationContext ctx,
                                                      boolean passesValidation) {
        List<String> warnings = new ArrayList<>();
        EvidenceStatus status = EvidenceStatus.UNAVAILABLE;
        Integer startOffset = null;
        Integer endOffset = null;
        Integer pageNumber = null;
        Integer lineIndex = null;
        String sectionFound = null;
        String snippet = null;

        int score = 0;

        if (text == null || text.isBlank() || rawValue == null || rawValue.isBlank()) {
            return FieldProvenanceRecord.builder()
                    .recordId(recordId)
                    .entityType(entityType)
                    .fieldName(fieldName)
                    .sourceSnippet(null)
                    .startOffset(null)
                    .endOffset(null)
                    .pageNumber(null)
                    .lineIndex(null)
                    .sectionIdentifier(null)
                    .extractionRuleId(ruleId)
                    .originalValue(rawValue)
                    .normalizedValue(normalizedValue)
                    .canonicalValue(canonicalValue)
                    .transformationType(transformationType)
                    .evidenceStatus(EvidenceStatus.UNAVAILABLE)
                    .confidenceScore(0)
                    .confidenceLabel(ConfidenceLabel.NOT_ASSESSED)
                    .requiresReview(true)
                    .warnings(List.of("Source text or field value is missing or empty"))
                    .build();
        }

        // Search in text: try exact raw, then normalized, then case-insensitive
        String searchTarget = rawValue.trim();
        int foundIdx = text.indexOf(searchTarget);
        int matchedLength = searchTarget.length();

        if (foundIdx < 0 && normalizedValue != null && !normalizedValue.isBlank()) {
            searchTarget = normalizedValue.trim();
            foundIdx = text.indexOf(searchTarget);
            matchedLength = searchTarget.length();
        }

        if (foundIdx < 0) {
            // Case-insensitive fallback
            String lowerText = text.toLowerCase();
            String lowerTarget = rawValue.trim().toLowerCase();
            foundIdx = lowerText.indexOf(lowerTarget);
            if (foundIdx >= 0) {
                matchedLength = lowerTarget.length();
            }
        }

        if (foundIdx >= 0) {
            startOffset = foundIdx;
            endOffset = foundIdx + matchedLength;
            status = EvidenceStatus.AVAILABLE;

            // Compute line number (1-based)
            lineIndex = countNewlinesBefore(text, startOffset) + 1;

            // Extract rich surrounding snippet (up to 40 chars before and after)
            int snippetStart = Math.max(0, startOffset - 40);
            int snippetEnd = Math.min(text.length(), endOffset + 40);
            snippet = text.substring(snippetStart, snippetEnd).trim();

            // Detect multiple occurrences (ambiguity check)
            int occurrences = countOccurrences(text, rawValue.trim());
            if (occurrences > 1) {
                warnings.add("Multiple occurrences (" + occurrences + ") found in document text");
            }

            // Section matching
            sectionFound = determineSection(ctx, lineIndex, startOffset);
            if (sectionFound == null) {
                sectionFound = expectedSection;
            }

            // Determine page number from Layout Blocks or approximate line calculation
            pageNumber = determinePageNumber(ctx, lineIndex, startOffset);

            // Confidence Scoring Dimensions (40 + 20 + 20 + 20 = 100)
            // Dimension 1: Verbatim source match in text
            score += 40;

            // Dimension 2: Section concordance
            if (expectedSection != null && sectionFound != null
                    && (sectionFound.equalsIgnoreCase(expectedSection) || sectionFound.contains(expectedSection) || expectedSection.contains(sectionFound))) {
                score += 20;
            } else {
                score += 5; // Partial points for finding anywhere
                warnings.add("Section mismatch: expected '" + expectedSection + "', located in '" + sectionFound + "'");
            }

            // Dimension 3: Deterministic Rule ID presence
            if (ruleId != null && !ruleId.isBlank()) {
                score += 20;
            }

            // Dimension 4: Validation Rule passing
            if (passesValidation) {
                score += 20;
            } else {
                warnings.add("Field syntax or boundary validation reported ambiguity or format warning");
            }

            // Penalty for multiple ambiguous occurrences
            if (occurrences > 2) {
                score = Math.max(0, score - 20);
                status = EvidenceStatus.AMBIGUOUS;
            }
        } else {
            // Field not found verbatim in normalized clean text
            status = EvidenceStatus.PARTIAL;
            score = 25; // Base partial score for successfully parsed field even if exact substring drifted
            warnings.add("Field value was extracted but exact character offset could not be located in normalized text");
            sectionFound = expectedSection;
        }

        // Clamp score 0 - 100
        score = Math.min(100, Math.max(0, score));
        ConfidenceLabel label = ConfidenceLabel.fromScore(score);
        boolean requiresReview = score < 50 || status == EvidenceStatus.AMBIGUOUS || status == EvidenceStatus.INVALID;

        return FieldProvenanceRecord.builder()
                .recordId(recordId)
                .entityType(entityType)
                .fieldName(fieldName)
                .sourceSnippet(snippet)
                .startOffset(startOffset)
                .endOffset(endOffset)
                .pageNumber(pageNumber)
                .lineIndex(lineIndex)
                .sectionIdentifier(sectionFound)
                .extractionRuleId(ruleId)
                .originalValue(rawValue)
                .normalizedValue(normalizedValue)
                .canonicalValue(canonicalValue)
                .transformationType(transformationType)
                .evidenceStatus(status)
                .confidenceScore(score)
                .confidenceLabel(label)
                .requiresReview(requiresReview)
                .warnings(warnings)
                .build();
    }

    private int countNewlinesBefore(String text, int offset) {
        int count = 0;
        int limit = Math.min(text.length(), offset);
        for (int i = 0; i < limit; i++) {
            if (text.charAt(i) == '\n') {
                count++;
            }
        }
        return count;
    }

    private int countOccurrences(String text, String target) {
        if (target == null || target.length() < 3) return 1;
        int count = 0;
        int idx = 0;
        String lowerText = text.toLowerCase();
        String lowerTarget = target.toLowerCase();
        while ((idx = lowerText.indexOf(lowerTarget, idx)) != -1) {
            count++;
            idx += lowerTarget.length();
            if (count > 10) break; // cap search
        }
        return count;
    }

    private String determineSection(ProvenanceEvaluationContext ctx, Integer lineIndex, int startOffset) {
        if (ctx == null || ctx.getSectionResult() == null || ctx.getSectionResult().getSections() == null) {
            return null;
        }

        if (lineIndex != null) {
            for (RecognizedSectionDto sec : ctx.getSectionResult().getSections()) {
                if (lineIndex >= sec.getStartLine() && lineIndex <= sec.getEndLine()) {
                    return sec.getSectionType() != null ? sec.getSectionType().name() : null;
                }
            }
        }

        return null;
    }

    private Integer determinePageNumber(ProvenanceEvaluationContext ctx, Integer lineIndex, int startOffset) {
        if (ctx == null) return 1;

        if (ctx.getLayoutResult() != null && ctx.getLayoutResult().getStructuralBlocks() != null) {
            for (LayoutBlockDto b : ctx.getLayoutResult().getStructuralBlocks()) {
                if (b.getPageNumber() > 0 && b.getText() != null && !b.getText().isBlank()) {
                    // Check if block contains the line or substring
                    if (lineIndex != null && lineIndex <= b.getLineCount() && b.getPageNumber() > 0) {
                        return b.getPageNumber();
                    }
                }
            }
        }

        // Default heuristic: ~45 lines per page
        if (lineIndex != null && lineIndex > 0) {
            return ((lineIndex - 1) / 45) + 1;
        }

        return 1;
    }

    private String sanitizeIdentifier(String name) {
        if (name == null) return "item";
        return name.replaceAll("[^a-zA-Z0-9_]", "_");
    }

    private ResumeProvenanceProfile buildEmptyProfile(Long resumeVersionId, Long docId, Long candId, long durationMs) {
        return ResumeProvenanceProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(docId)
                .candidateId(candId)
                .status(ProvenanceProcessingStatus.COMPLETED)
                .methodologyVersion(METHODOLOGY_VERSION)
                .totalFieldsCount(0)
                .fieldsWithEvidenceCount(0)
                .highConfidenceCount(0)
                .moderateConfidenceCount(0)
                .lowConfidenceCount(0)
                .unassessedCount(0)
                .requiresReviewCount(0)
                .coveragePercentage(0.0)
                .averageConfidenceScore(0.0)
                .fieldRecords(new ArrayList<>())
                .summaryStats(new HashMap<>())
                .durationMs(durationMs)
                .extractedAt(Instant.now())
                .build();
    }
}

