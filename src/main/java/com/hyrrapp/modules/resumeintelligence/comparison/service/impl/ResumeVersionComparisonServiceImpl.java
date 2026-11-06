package com.hyrrapp.modules.resumeintelligence.comparison.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.*;
import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
import com.hyrrapp.modules.resumeintelligence.comparison.service.ResumeVersionComparisonService;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.*;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.QualityIssueDto;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeVersionComparisonServiceImpl implements ResumeVersionComparisonService {

    private final UserDocumentRepository userDocumentRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final ResumeExtractionResultRepository extractionResultRepository;
    private final ResumeVersionService resumeVersionService;

    private final ObjectProvider<ResumeContactExtractionService> contactServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    private final ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public List<ResumeVersionDto> listEligibleVersions(UserPrincipal principal, Long documentId) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (documentId == null) {
            throw new BadRequestException("Document ID cannot be null");
        }

        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found: " + documentId));

        if (!doc.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Access denied: You do not own resume document " + documentId);
        }

        return resumeVersionService.listVersionsForResume(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeVersionComparisonResultDto compareVersions(UserPrincipal principal, Long documentId,
                                                           Integer baselineVersionNumber, Integer comparisonVersionNumber) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (documentId == null) {
            throw new BadRequestException("Document ID cannot be null");
        }
        if (baselineVersionNumber == null || baselineVersionNumber <= 0) {
            throw new BadRequestException("Valid baseline version number is required");
        }
        if (comparisonVersionNumber == null || comparisonVersionNumber <= 0) {
            throw new BadRequestException("Valid comparison version number is required");
        }

        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found: " + documentId));

        if (!doc.getUserId().equals(principal.getId())) {
            throw new AccessDeniedException("Access denied: You do not own resume document " + documentId);
        }

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion baselineEntity = resumeVersionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, baselineVersionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Baseline resume version v" + baselineVersionNumber + " not found"));

        ResumeVersion comparisonEntity = resumeVersionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, comparisonVersionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Comparison resume version v" + comparisonVersionNumber + " not found"));

        if (!baselineEntity.getCandidateId().equals(principal.getId()) || !comparisonEntity.getCandidateId().equals(principal.getId())) {
            throw new AccessDeniedException("Access denied: Candidate ownership mismatch for requested resume versions");
        }

        ResumeVersionDto baselineVersionDto = resumeVersionService.getVersionByNumber(principal, rootDocId, baselineVersionNumber);
        ResumeVersionDto comparisonVersionDto = resumeVersionService.getVersionByNumber(principal, rootDocId, comparisonVersionNumber);

        String direction = baselineVersionNumber < comparisonVersionNumber
                ? "v" + baselineVersionNumber + " -> v" + comparisonVersionNumber + " (Chronological)"
                : (baselineVersionNumber > comparisonVersionNumber
                ? "v" + baselineVersionNumber + " -> v" + comparisonVersionNumber + " (Reverse Chronological)"
                : "v" + baselineVersionNumber + " -> v" + comparisonVersionNumber + " (Identical Version)");

        List<String> warnings = new ArrayList<>();
        if (baselineVersionNumber.equals(comparisonVersionNumber)) {
            warnings.add("Baseline and comparison versions are identical (v" + baselineVersionNumber + "). No delta expected.");
        }

        // 1. Diagnostics & File Level Metadata
        DocumentDiagnosticsComparisonDto diagnostics = compareDiagnostics(baselineEntity, comparisonEntity);

        // 2. Load Section Extractions
        ExtractedContactProfileDto baselineContact = getContactSafely(principal, rootDocId, baselineEntity.getDocumentId(), baselineVersionNumber);
        ExtractedContactProfileDto comparisonContact = getContactSafely(principal, rootDocId, comparisonEntity.getDocumentId(), comparisonVersionNumber);

        ExtractedExperienceProfileDto baselineExp = getExperienceSafely(principal, rootDocId, baselineEntity.getDocumentId(), baselineVersionNumber);
        ExtractedExperienceProfileDto comparisonExp = getExperienceSafely(principal, rootDocId, comparisonEntity.getDocumentId(), comparisonVersionNumber);

        ExtractedQualificationsProfileDto baselineQual = getQualificationsSafely(principal, rootDocId, baselineEntity.getDocumentId(), baselineVersionNumber);
        ExtractedQualificationsProfileDto comparisonQual = getQualificationsSafely(principal, rootDocId, comparisonEntity.getDocumentId(), comparisonVersionNumber);

        ResumeSkillCanonicalizationProfileDto baselineSkills = getSkillsSafely(principal, rootDocId, baselineEntity.getDocumentId(), baselineVersionNumber);
        ResumeSkillCanonicalizationProfileDto comparisonSkills = getSkillsSafely(principal, rootDocId, comparisonEntity.getDocumentId(), comparisonVersionNumber);

        ResumeQualityAssessmentProfileDto baselineQuality = getQualitySafely(principal, rootDocId, baselineEntity.getDocumentId(), baselineVersionNumber);
        ResumeQualityAssessmentProfileDto comparisonQuality = getQualitySafely(principal, rootDocId, comparisonEntity.getDocumentId(), comparisonVersionNumber);

        // 3. Section Field-Level Differences
        List<FieldChangeDto> personalChanges = comparePersonalInfo(baselineContact, comparisonContact, diagnostics.isContentIdentical());
        List<SkillChangeDto> skillChanges = compareSkills(baselineSkills, comparisonSkills, diagnostics.isContentIdentical());
        List<EmploymentChangeDto> employmentChanges = compareEmployment(baselineExp, comparisonExp, diagnostics.isContentIdentical());
        List<EducationChangeDto> educationChanges = compareEducation(baselineQual, comparisonQual, diagnostics.isContentIdentical());
        List<CertificationChangeDto> certificationChanges = compareCertifications(baselineQual, comparisonQual, diagnostics.isContentIdentical());
        List<ProjectChangeDto> projectChanges = compareProjects(baselineQual, comparisonQual, diagnostics.isContentIdentical());
        List<LanguageChangeDto> languageChanges = compareLanguages(baselineQual, comparisonQual, diagnostics.isContentIdentical());

        // 4. Quality Assessment Comparison
        QualityAssessmentComparisonDto qualityComparison = compareQuality(baselineQuality, comparisonQuality);

        // 5. Overall Summary
        ComparisonSummaryDto summary = buildSummary(
                diagnostics, personalChanges, skillChanges, employmentChanges,
                educationChanges, certificationChanges, projectChanges, languageChanges,
                qualityComparison, warnings
        );

        return ResumeVersionComparisonResultDto.builder()
                .documentId(documentId)
                .rootDocumentId(rootDocId)
                .candidateId(principal.getId())
                .baselineVersion(baselineVersionDto)
                .comparisonVersion(comparisonVersionDto)
                .comparedAt(LocalDateTime.now())
                .comparisonDirection(direction)
                .summary(summary)
                .personalInfoChanges(personalChanges)
                .skillChanges(skillChanges)
                .employmentChanges(employmentChanges)
                .educationChanges(educationChanges)
                .certificationChanges(certificationChanges)
                .projectChanges(projectChanges)
                .languageChanges(languageChanges)
                .qualityComparison(qualityComparison)
                .diagnosticsComparison(diagnostics)
                .warnings(warnings)
                .build();
    }

    // =========================================================================
    // SECTION COMPARISON IMPLEMENTATIONS
    // =========================================================================

    private DocumentDiagnosticsComparisonDto compareDiagnostics(ResumeVersion v1, ResumeVersion v2) {
        boolean filenameChanged = !safeTrim(v1.getFileName()).equalsIgnoreCase(safeTrim(v2.getFileName()));
        long sizeDelta = (v2.getFileSize() != null ? v2.getFileSize() : 0L) - (v1.getFileSize() != null ? v1.getFileSize() : 0L);

        String checksum1 = v1.getFileChecksum() != null ? v1.getFileChecksum() : "";
        String checksum2 = v2.getFileChecksum() != null ? v2.getFileChecksum() : "";
        boolean checksumMatches = !checksum1.isEmpty() && checksum1.equalsIgnoreCase(checksum2);

        ResumeExtractionResultEntity ext1 = extractionResultRepository.findByResumeVersionId(v1.getId()).orElse(null);
        ResumeExtractionResultEntity ext2 = extractionResultRepository.findByResumeVersionId(v2.getId()).orElse(null);

        int p1 = ext1 != null ? ext1.getPageCount() : 1;
        int p2 = ext2 != null ? ext2.getPageCount() : 1;
        int w1 = ext1 != null ? ext1.getWordCount() : 0;
        int w2 = ext2 != null ? ext2.getWordCount() : 0;
        int l1 = ext1 != null ? ext1.getLineCount() : 0;
        int l2 = ext2 != null ? ext2.getLineCount() : 0;

        boolean isContentIdentical = checksumMatches && sizeDelta == 0;
        ChangeCategory cat;
        String summary;

        if (isContentIdentical) {
            cat = ChangeCategory.UNCHANGED;
            summary = "Identical document content verified by matching SHA-256 checksum.";
        } else if (checksumMatches) {
            cat = ChangeCategory.EXTRACTION_CHANGED;
            summary = "Document files share identical cryptographic checksums; differences in output are extraction-driven.";
        } else {
            cat = ChangeCategory.MODIFIED;
            summary = "Document files differ in binary checksum, page/word metrics, and content.";
        }

        return DocumentDiagnosticsComparisonDto.builder()
                .baselineFilename(v1.getFileName())
                .comparisonFilename(v2.getFileName())
                .filenameChanged(filenameChanged)
                .baselineFileSize(v1.getFileSize())
                .comparisonFileSize(v2.getFileSize())
                .fileSizeDelta(sizeDelta)
                .baselineChecksum(checksum1)
                .comparisonChecksum(checksum2)
                .checksumMatches(checksumMatches)
                .baselinePageCount(p1)
                .comparisonPageCount(p2)
                .pageCountDelta(p2 - p1)
                .baselineWordCount(w1)
                .comparisonWordCount(w2)
                .wordCountDelta(w2 - w1)
                .baselineLineCount(l1)
                .comparisonLineCount(l2)
                .lineCountDelta(l2 - l1)
                .baselineDurationMs(ext1 != null ? ext1.getDurationMs() : 0L)
                .comparisonDurationMs(ext2 != null ? ext2.getDurationMs() : 0L)
                .isContentIdentical(isContentIdentical)
                .overallDocumentChangeCategory(cat)
                .diagnosticsSummary(summary)
                .build();
    }

    private List<FieldChangeDto> comparePersonalInfo(ExtractedContactProfileDto c1, ExtractedContactProfileDto c2, boolean identicalFile) {
        List<FieldChangeDto> changes = new ArrayList<>();

        checkScalarField(changes, "fullName", "Full Name",
                c1 != null ? c1.getFullName() : null,
                c2 != null ? c2.getFullName() : null, identicalFile);

        checkScalarField(changes, "primaryEmail", "Email Address",
                c1 != null ? c1.getPrimaryEmail() : null,
                c2 != null ? c2.getPrimaryEmail() : null, identicalFile);

        checkScalarField(changes, "primaryPhone", "Phone Number",
                c1 != null ? c1.getPrimaryPhone() : null,
                c2 != null ? c2.getPrimaryPhone() : null, identicalFile);

        checkScalarField(changes, "location", "Location / City",
                c1 != null ? c1.getFormattedLocation() : null,
                c2 != null ? c2.getFormattedLocation() : null, identicalFile);

        checkScalarField(changes, "linkedinUrl", "LinkedIn Profile",
                c1 != null ? c1.getLinkedinUrl() : null,
                c2 != null ? c2.getLinkedinUrl() : null, identicalFile);

        checkScalarField(changes, "githubUrl", "GitHub Profile",
                c1 != null ? c1.getGithubUrl() : null,
                c2 != null ? c2.getGithubUrl() : null, identicalFile);

        checkScalarField(changes, "portfolioUrl", "Portfolio / Website",
                c1 != null ? (c1.getPortfolioUrl() != null ? c1.getPortfolioUrl() : c1.getWebsiteUrl()) : null,
                c2 != null ? (c2.getPortfolioUrl() != null ? c2.getPortfolioUrl() : c2.getWebsiteUrl()) : null, identicalFile);

        return changes;
    }

    private List<SkillChangeDto> compareSkills(ResumeSkillCanonicalizationProfileDto s1,
                                               ResumeSkillCanonicalizationProfileDto s2,
                                               boolean identicalFile) {
        List<SkillChangeDto> result = new ArrayList<>();
        Map<String, CanonicalSkillMatchDto> map1 = new HashMap<>();
        Map<String, CanonicalSkillMatchDto> map2 = new HashMap<>();

        if (s1 != null && s1.getCanonicalSkills() != null) {
            for (CanonicalSkillMatchDto sk : s1.getCanonicalSkills()) {
                String key = sk.getCanonicalSkillId() != null
                        ? "ID:" + sk.getCanonicalSkillId()
                        : "NAME:" + safeTrim(sk.getCanonicalName()).toLowerCase();
                map1.put(key, sk);
            }
        }

        if (s2 != null && s2.getCanonicalSkills() != null) {
            for (CanonicalSkillMatchDto sk : s2.getCanonicalSkills()) {
                String key = sk.getCanonicalSkillId() != null
                        ? "ID:" + sk.getCanonicalSkillId()
                        : "NAME:" + safeTrim(sk.getCanonicalName()).toLowerCase();
                map2.put(key, sk);
            }
        }

        // Added or Modified in Version 2
        for (Map.Entry<String, CanonicalSkillMatchDto> entry : map2.entrySet()) {
            String key = entry.getKey();
            CanonicalSkillMatchDto skill2 = entry.getValue();

            if (!map1.containsKey(key)) {
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                String note = identicalFile ? "Newly identified by parser without underlying document change" : "Newly added to resume";
                result.add(SkillChangeDto.builder()
                        .canonicalSkillId(skill2.getCanonicalSkillId())
                        .skillName(skill2.getCanonicalName())
                        .category(skill2.getCategory())
                        .changeCategory(cat)
                        .baselineConfidence(null)
                        .comparisonConfidence(skill2.getConfidenceScore())
                        .sourceSection(skill2.getSourceSection())
                        .provenanceNote(note)
                        .build());
            } else {
                CanonicalSkillMatchDto skill1 = map1.get(key);
                boolean confDiff = !Objects.equals(skill1.getConfidenceScore(), skill2.getConfidenceScore());
                boolean catDiff = !safeTrim(skill1.getCategory()).equalsIgnoreCase(safeTrim(skill2.getCategory()));

                ChangeCategory cat = (confDiff || catDiff) ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;
                result.add(SkillChangeDto.builder()
                        .canonicalSkillId(skill2.getCanonicalSkillId())
                        .skillName(skill2.getCanonicalName())
                        .category(skill2.getCategory())
                        .changeCategory(cat)
                        .baselineConfidence(skill1.getConfidenceScore())
                        .comparisonConfidence(skill2.getConfidenceScore())
                        .sourceSection(skill2.getSourceSection())
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Category or confidence updated" : "Retained in both versions")
                        .build());
            }
        }

        // Removed in Version 2
        for (Map.Entry<String, CanonicalSkillMatchDto> entry : map1.entrySet()) {
            String key = entry.getKey();
            if (!map2.containsKey(key)) {
                CanonicalSkillMatchDto skill1 = entry.getValue();
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                String note = identicalFile ? "Omitted in subsequent parsing pass" : "Absent in newer resume version";
                result.add(SkillChangeDto.builder()
                        .canonicalSkillId(skill1.getCanonicalSkillId())
                        .skillName(skill1.getCanonicalName())
                        .category(skill1.getCategory())
                        .changeCategory(cat)
                        .baselineConfidence(skill1.getConfidenceScore())
                        .comparisonConfidence(null)
                        .sourceSection(skill1.getSourceSection())
                        .provenanceNote(note)
                        .build());
            }
        }

        return result;
    }

    private List<EmploymentChangeDto> compareEmployment(ExtractedExperienceProfileDto e1,
                                                        ExtractedExperienceProfileDto e2,
                                                        boolean identicalFile) {
        List<EmploymentChangeDto> changes = new ArrayList<>();
        List<ExtractedExperienceRecordDto> list1 = (e1 != null && e1.getRecords() != null) ? e1.getRecords() : Collections.emptyList();
        List<ExtractedExperienceRecordDto> list2 = (e2 != null && e2.getRecords() != null) ? e2.getRecords() : Collections.emptyList();

        Set<Integer> matchedIdx1 = new HashSet<>();
        Set<Integer> matchedIdx2 = new HashSet<>();

        // Match by compound key (Company + Job Title) or recordId
        for (int i = 0; i < list2.size(); i++) {
            ExtractedExperienceRecordDto r2 = list2.get(i);
            int matchIdx = -1;

            for (int j = 0; j < list1.size(); j++) {
                if (matchedIdx1.contains(j)) continue;
                ExtractedExperienceRecordDto r1 = list1.get(j);

                if (isEmploymentMatch(r1, r2)) {
                    matchIdx = j;
                    break;
                }
            }

            if (matchIdx >= 0) {
                matchedIdx1.add(matchIdx);
                matchedIdx2.add(i);

                ExtractedExperienceRecordDto r1 = list1.get(matchIdx);
                List<FieldChangeDto> fieldChanges = new ArrayList<>();

                checkScalarField(fieldChanges, "jobTitle", "Job Title", r1.getJobTitle(), r2.getJobTitle(), identicalFile);
                checkScalarField(fieldChanges, "rawDateRange", "Employment Period", r1.getRawDateRange(), r2.getRawDateRange(), identicalFile);
                checkScalarField(fieldChanges, "description", "Role Description", r1.getDescription(), r2.getDescription(), identicalFile);

                ChangeCategory cat = fieldChanges.stream().anyMatch(f -> f.getChangeCategory() != ChangeCategory.UNCHANGED)
                        ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;

                changes.add(EmploymentChangeDto.builder()
                        .recordIdentifier(r2.getRecordId() != null ? r2.getRecordId() : "exp-" + i)
                        .companyName(r2.getCompanyName())
                        .baselineJobTitle(r1.getJobTitle())
                        .comparisonJobTitle(r2.getJobTitle())
                        .baselineDates(r1.getRawDateRange())
                        .comparisonDates(r2.getRawDateRange())
                        .baselineIsCurrent(r1.isCurrent())
                        .comparisonIsCurrent(r2.isCurrent())
                        .baselineDescription(r1.getDescription())
                        .comparisonDescription(r2.getDescription())
                        .changeCategory(cat)
                        .fieldChanges(fieldChanges)
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Tenure, title, or responsibilities modified" : "Tenure and role unchanged")
                        .build());
            }
        }

        // Added records in Version 2
        for (int i = 0; i < list2.size(); i++) {
            if (!matchedIdx2.contains(i)) {
                ExtractedExperienceRecordDto r2 = list2.get(i);
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                changes.add(EmploymentChangeDto.builder()
                        .recordIdentifier(r2.getRecordId() != null ? r2.getRecordId() : "exp-add-" + i)
                        .companyName(r2.getCompanyName())
                        .baselineJobTitle(null)
                        .comparisonJobTitle(r2.getJobTitle())
                        .baselineDates(null)
                        .comparisonDates(r2.getRawDateRange())
                        .baselineIsCurrent(null)
                        .comparisonIsCurrent(r2.isCurrent())
                        .comparisonDescription(r2.getDescription())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Detected by parser in newer pass" : "New career experience added")
                        .build());
            }
        }

        // Removed records from Version 1
        for (int j = 0; j < list1.size(); j++) {
            if (!matchedIdx1.contains(j)) {
                ExtractedExperienceRecordDto r1 = list1.get(j);
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                changes.add(EmploymentChangeDto.builder()
                        .recordIdentifier(r1.getRecordId() != null ? r1.getRecordId() : "exp-rem-" + j)
                        .companyName(r1.getCompanyName())
                        .baselineJobTitle(r1.getJobTitle())
                        .comparisonJobTitle(null)
                        .baselineDates(r1.getRawDateRange())
                        .comparisonDates(null)
                        .baselineIsCurrent(r1.isCurrent())
                        .comparisonIsCurrent(null)
                        .baselineDescription(r1.getDescription())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Experience record absent in newer version")
                        .build());
            }
        }

        return changes;
    }

    private boolean isEmploymentMatch(ExtractedExperienceRecordDto r1, ExtractedExperienceRecordDto r2) {
        if (r1 == null || r2 == null) return false;
        if (r1.getRecordId() != null && r1.getRecordId().equals(r2.getRecordId())) {
            return true;
        }

        String c1 = safeTrim(r1.getCompanyName()).toLowerCase();
        String c2 = safeTrim(r2.getCompanyName()).toLowerCase();
        if (c1.isEmpty() || c2.isEmpty() || !c1.equals(c2)) {
            return false;
        }

        String t1 = safeTrim(r1.getJobTitle()).toLowerCase();
        String t2 = safeTrim(r2.getJobTitle()).toLowerCase();
        return t1.equals(t2) || t1.contains(t2) || t2.contains(t1);
    }

    private List<EducationChangeDto> compareEducation(ExtractedQualificationsProfileDto q1,
                                                      ExtractedQualificationsProfileDto q2,
                                                      boolean identicalFile) {
        List<EducationChangeDto> changes = new ArrayList<>();
        List<ExtractedEducationRecordDto> list1 = (q1 != null && q1.getEducationRecords() != null) ? q1.getEducationRecords() : Collections.emptyList();
        List<ExtractedEducationRecordDto> list2 = (q2 != null && q2.getEducationRecords() != null) ? q2.getEducationRecords() : Collections.emptyList();

        Set<Integer> matched1 = new HashSet<>();
        Set<Integer> matched2 = new HashSet<>();

        for (int i = 0; i < list2.size(); i++) {
            ExtractedEducationRecordDto e2 = list2.get(i);
            int matchIdx = -1;

            for (int j = 0; j < list1.size(); j++) {
                if (matched1.contains(j)) continue;
                ExtractedEducationRecordDto e1 = list1.get(j);
                if (isEducationMatch(e1, e2)) {
                    matchIdx = j;
                    break;
                }
            }

            if (matchIdx >= 0) {
                matched1.add(matchIdx);
                matched2.add(i);

                ExtractedEducationRecordDto e1 = list1.get(matchIdx);
                List<FieldChangeDto> fieldChanges = new ArrayList<>();

                checkScalarField(fieldChanges, "degree", "Degree",
                        e1.getQualification() != null ? e1.getQualification() : e1.getDegreeTypeDisplay(),
                        e2.getQualification() != null ? e2.getQualification() : e2.getDegreeTypeDisplay(), identicalFile);
                checkScalarField(fieldChanges, "fieldOfStudy", "Field of Study", e1.getFieldOfStudy(), e2.getFieldOfStudy(), identicalFile);
                checkScalarField(fieldChanges, "gradeOrScore", "Grade / CGPA", e1.getGrade(), e2.getGrade(), identicalFile);

                ChangeCategory cat = fieldChanges.stream().anyMatch(f -> f.getChangeCategory() != ChangeCategory.UNCHANGED)
                        ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;

                changes.add(EducationChangeDto.builder()
                        .institution(e2.getInstitution())
                        .baselineDegree(e1.getQualification() != null ? e1.getQualification() : e1.getDegreeTypeDisplay())
                        .comparisonDegree(e2.getQualification() != null ? e2.getQualification() : e2.getDegreeTypeDisplay())
                        .baselineFieldOfStudy(e1.getFieldOfStudy())
                        .comparisonFieldOfStudy(e2.getFieldOfStudy())
                        .baselineDates(e1.getRawDateText())
                        .comparisonDates(e2.getRawDateText())
                        .baselineGrade(e1.getGrade())
                        .comparisonGrade(e2.getGrade())
                        .changeCategory(cat)
                        .fieldChanges(fieldChanges)
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Education details modified" : "Academic credential unchanged")
                        .build());
            }
        }

        for (int i = 0; i < list2.size(); i++) {
            if (!matched2.contains(i)) {
                ExtractedEducationRecordDto e2 = list2.get(i);
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                changes.add(EducationChangeDto.builder()
                        .institution(e2.getInstitution())
                        .comparisonDegree(e2.getQualification() != null ? e2.getQualification() : e2.getDegreeTypeDisplay())
                        .comparisonFieldOfStudy(e2.getFieldOfStudy())
                        .comparisonDates(e2.getRawDateText())
                        .comparisonGrade(e2.getGrade())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Identified by parser in newer pass" : "New academic credential added")
                        .build());
            }
        }

        for (int j = 0; j < list1.size(); j++) {
            if (!matched1.contains(j)) {
                ExtractedEducationRecordDto e1 = list1.get(j);
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                changes.add(EducationChangeDto.builder()
                        .institution(e1.getInstitution())
                        .baselineDegree(e1.getQualification() != null ? e1.getQualification() : e1.getDegreeTypeDisplay())
                        .baselineFieldOfStudy(e1.getFieldOfStudy())
                        .baselineDates(e1.getRawDateText())
                        .baselineGrade(e1.getGrade())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Education record removed")
                        .build());
            }
        }

        return changes;
    }

    private boolean isEducationMatch(ExtractedEducationRecordDto e1, ExtractedEducationRecordDto e2) {
        if (e1 == null || e2 == null) return false;
        String inst1 = safeTrim(e1.getInstitution()).toLowerCase();
        String inst2 = safeTrim(e2.getInstitution()).toLowerCase();
        if (!inst1.isEmpty() && inst1.equals(inst2)) {
            return true;
        }
        String deg1 = safeTrim(e1.getQualification() != null ? e1.getQualification() : e1.getDegreeType()).toLowerCase();
        String deg2 = safeTrim(e2.getQualification() != null ? e2.getQualification() : e2.getDegreeType()).toLowerCase();
        return !deg1.isEmpty() && deg1.equals(deg2);
    }

    private List<CertificationChangeDto> compareCertifications(ExtractedQualificationsProfileDto q1,
                                                               ExtractedQualificationsProfileDto q2,
                                                               boolean identicalFile) {
        List<CertificationChangeDto> changes = new ArrayList<>();
        List<ExtractedCertificationRecordDto> list1 = (q1 != null && q1.getCertifications() != null) ? q1.getCertifications() : Collections.emptyList();
        List<ExtractedCertificationRecordDto> list2 = (q2 != null && q2.getCertifications() != null) ? q2.getCertifications() : Collections.emptyList();

        Map<String, ExtractedCertificationRecordDto> map1 = list1.stream()
                .collect(Collectors.toMap(c -> safeTrim(c.getName()).toLowerCase(), c -> c, (a, b) -> a));
        Map<String, ExtractedCertificationRecordDto> map2 = list2.stream()
                .collect(Collectors.toMap(c -> safeTrim(c.getName()).toLowerCase(), c -> c, (a, b) -> a));

        for (Map.Entry<String, ExtractedCertificationRecordDto> entry : map2.entrySet()) {
            String key = entry.getKey();
            ExtractedCertificationRecordDto c2 = entry.getValue();

            if (!map1.containsKey(key)) {
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                changes.add(CertificationChangeDto.builder()
                        .name(c2.getName())
                        .comparisonIssuer(c2.getIssuingOrganization())
                        .comparisonIssueDate(c2.getIssueDate())
                        .comparisonExpiryDate(c2.getExpirationDate())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Parsed in newer pass" : "New certification credential added")
                        .build());
            } else {
                ExtractedCertificationRecordDto c1 = map1.get(key);
                boolean issuerDiff = !safeTrim(c1.getIssuingOrganization()).equalsIgnoreCase(safeTrim(c2.getIssuingOrganization()));
                boolean dateDiff = !safeTrim(c1.getIssueDate()).equalsIgnoreCase(safeTrim(c2.getIssueDate()));
                ChangeCategory cat = (issuerDiff || dateDiff) ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;

                changes.add(CertificationChangeDto.builder()
                        .name(c2.getName())
                        .baselineIssuer(c1.getIssuingOrganization())
                        .comparisonIssuer(c2.getIssuingOrganization())
                        .baselineIssueDate(c1.getIssueDate())
                        .comparisonIssueDate(c2.getIssueDate())
                        .baselineExpiryDate(c1.getExpirationDate())
                        .comparisonExpiryDate(c2.getExpirationDate())
                        .changeCategory(cat)
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Certification details updated" : "Certification retained")
                        .build());
            }
        }

        for (Map.Entry<String, ExtractedCertificationRecordDto> entry : map1.entrySet()) {
            if (!map2.containsKey(entry.getKey())) {
                ExtractedCertificationRecordDto c1 = entry.getValue();
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                changes.add(CertificationChangeDto.builder()
                        .name(c1.getName())
                        .baselineIssuer(c1.getIssuingOrganization())
                        .baselineIssueDate(c1.getIssueDate())
                        .baselineExpiryDate(c1.getExpirationDate())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Certification absent in newer version")
                        .build());
            }
        }

        return changes;
    }

    private List<ProjectChangeDto> compareProjects(ExtractedQualificationsProfileDto q1,
                                                   ExtractedQualificationsProfileDto q2,
                                                   boolean identicalFile) {
        List<ProjectChangeDto> changes = new ArrayList<>();
        List<ExtractedProjectRecordDto> list1 = (q1 != null && q1.getProjects() != null) ? q1.getProjects() : Collections.emptyList();
        List<ExtractedProjectRecordDto> list2 = (q2 != null && q2.getProjects() != null) ? q2.getProjects() : Collections.emptyList();

        Map<String, ExtractedProjectRecordDto> map1 = list1.stream()
                .collect(Collectors.toMap(p -> safeTrim(p.getName()).toLowerCase(), p -> p, (a, b) -> a));
        Map<String, ExtractedProjectRecordDto> map2 = list2.stream()
                .collect(Collectors.toMap(p -> safeTrim(p.getName()).toLowerCase(), p -> p, (a, b) -> a));

        for (Map.Entry<String, ExtractedProjectRecordDto> entry : map2.entrySet()) {
            String key = entry.getKey();
            ExtractedProjectRecordDto p2 = entry.getValue();

            if (!map1.containsKey(key)) {
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                changes.add(ProjectChangeDto.builder()
                        .projectName(p2.getName())
                        .comparisonRole(p2.getRoleOrTeam())
                        .comparisonDescription(p2.getDescription())
                        .comparisonSkills(p2.getTechnologies() != null ? String.join(", ", p2.getTechnologies()) : null)
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Parsed in newer pass" : "New technical project added")
                        .build());
            } else {
                ExtractedProjectRecordDto p1 = map1.get(key);
                boolean descDiff = !safeTrim(p1.getDescription()).equalsIgnoreCase(safeTrim(p2.getDescription()));
                boolean roleDiff = !safeTrim(p1.getRoleOrTeam()).equalsIgnoreCase(safeTrim(p2.getRoleOrTeam()));
                ChangeCategory cat = (descDiff || roleDiff) ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;

                changes.add(ProjectChangeDto.builder()
                        .projectName(p2.getName())
                        .baselineRole(p1.getRoleOrTeam())
                        .comparisonRole(p2.getRoleOrTeam())
                        .baselineDescription(p1.getDescription())
                        .comparisonDescription(p2.getDescription())
                        .baselineSkills(p1.getTechnologies() != null ? String.join(", ", p1.getTechnologies()) : null)
                        .comparisonSkills(p2.getTechnologies() != null ? String.join(", ", p2.getTechnologies()) : null)
                        .changeCategory(cat)
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Project role or description modified" : "Project retained")
                        .build());
            }
        }

        for (Map.Entry<String, ExtractedProjectRecordDto> entry : map1.entrySet()) {
            if (!map2.containsKey(entry.getKey())) {
                ExtractedProjectRecordDto p1 = entry.getValue();
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                changes.add(ProjectChangeDto.builder()
                        .projectName(p1.getName())
                        .baselineRole(p1.getRoleOrTeam())
                        .baselineDescription(p1.getDescription())
                        .baselineSkills(p1.getTechnologies() != null ? String.join(", ", p1.getTechnologies()) : null)
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Project absent in newer version")
                        .build());
            }
        }

        return changes;
    }

    private List<LanguageChangeDto> compareLanguages(ExtractedQualificationsProfileDto q1,
                                                     ExtractedQualificationsProfileDto q2,
                                                     boolean identicalFile) {
        List<LanguageChangeDto> changes = new ArrayList<>();
        List<ExtractedLanguageRecordDto> list1 = (q1 != null && q1.getLanguages() != null) ? q1.getLanguages() : Collections.emptyList();
        List<ExtractedLanguageRecordDto> list2 = (q2 != null && q2.getLanguages() != null) ? q2.getLanguages() : Collections.emptyList();

        Map<String, ExtractedLanguageRecordDto> map1 = list1.stream()
                .collect(Collectors.toMap(l -> safeTrim(l.getLanguage()).toLowerCase(), l -> l, (a, b) -> a));
        Map<String, ExtractedLanguageRecordDto> map2 = list2.stream()
                .collect(Collectors.toMap(l -> safeTrim(l.getLanguage()).toLowerCase(), l -> l, (a, b) -> a));

        for (Map.Entry<String, ExtractedLanguageRecordDto> entry : map2.entrySet()) {
            String key = entry.getKey();
            ExtractedLanguageRecordDto l2 = entry.getValue();

            if (!map1.containsKey(key)) {
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
                changes.add(LanguageChangeDto.builder()
                        .language(l2.getLanguage())
                        .comparisonProficiency(l2.getProficiency())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Parsed in newer pass" : "Language fluency added")
                        .build());
            } else {
                ExtractedLanguageRecordDto l1 = map1.get(key);
                boolean profDiff = !safeTrim(l1.getProficiency()).equalsIgnoreCase(safeTrim(l2.getProficiency()));
                ChangeCategory cat = profDiff ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED;

                changes.add(LanguageChangeDto.builder()
                        .language(l2.getLanguage())
                        .baselineProficiency(l1.getProficiency())
                        .comparisonProficiency(l2.getProficiency())
                        .changeCategory(cat)
                        .provenanceNote(cat == ChangeCategory.MODIFIED ? "Proficiency level updated" : "Language retained")
                        .build());
            }
        }

        for (Map.Entry<String, ExtractedLanguageRecordDto> entry : map1.entrySet()) {
            if (!map2.containsKey(entry.getKey())) {
                ExtractedLanguageRecordDto l1 = entry.getValue();
                ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
                changes.add(LanguageChangeDto.builder()
                        .language(l1.getLanguage())
                        .baselineProficiency(l1.getProficiency())
                        .changeCategory(cat)
                        .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Language absent in newer version")
                        .build());
            }
        }

        return changes;
    }

    private QualityAssessmentComparisonDto compareQuality(ResumeQualityAssessmentProfileDto q1, ResumeQualityAssessmentProfileDto q2) {
        if (q1 == null && q2 == null) {
            return QualityAssessmentComparisonDto.builder()
                    .comparable(false)
                    .comparabilityReason("No quality assessments available for either version.")
                    .changeCategory(ChangeCategory.NOT_COMPARABLE)
                    .build();
        }

        if (q1 == null || q2 == null) {
            return QualityAssessmentComparisonDto.builder()
                    .comparable(false)
                    .comparabilityReason("Quality assessment is missing for one of the selected versions.")
                    .baselineScore(q1 != null ? q1.getOverallScore() : null)
                    .comparisonScore(q2 != null ? q2.getOverallScore() : null)
                    .changeCategory(ChangeCategory.NOT_COMPARABLE)
                    .build();
        }

        String r1 = q1.getRuleSetVersion() != null ? q1.getRuleSetVersion() : "v1";
        String r2 = q2.getRuleSetVersion() != null ? q2.getRuleSetVersion() : "v1";
        boolean rulesMatch = r1.equalsIgnoreCase(r2);

        int scoreDelta = q2.getOverallScore() - q1.getOverallScore();
        int comp1 = q1.getPassedRulesCount(); // proxy or completeness
        int comp2 = q2.getPassedRulesCount();

        Set<String> issues1 = q1.getIssues() != null
                ? q1.getIssues().stream().map(QualityIssueDto::getMessage).collect(Collectors.toSet())
                : Collections.emptySet();
        Set<String> issues2 = q2.getIssues() != null
                ? q2.getIssues().stream().map(QualityIssueDto::getMessage).collect(Collectors.toSet())
                : Collections.emptySet();

        List<String> newlyIntroduced = issues2.stream().filter(i -> !issues1.contains(i)).toList();
        List<String> resolved = issues1.stream().filter(i -> !issues2.contains(i)).toList();
        List<String> persistent = issues2.stream().filter(issues1::contains).toList();

        ChangeCategory cat = scoreDelta > 0 ? ChangeCategory.MODIFIED : (scoreDelta < 0 ? ChangeCategory.MODIFIED : ChangeCategory.UNCHANGED);

        return QualityAssessmentComparisonDto.builder()
                .comparable(rulesMatch)
                .comparabilityReason(rulesMatch ? "Assessment rulesets are aligned (" + r1 + ")" : "Ruleset versions differ (" + r1 + " vs " + r2 + ")")
                .baselineScore(q1.getOverallScore())
                .comparisonScore(q2.getOverallScore())
                .scoreDelta(scoreDelta)
                .baselineCompleteness(comp1)
                .comparisonCompleteness(comp2)
                .completenessDelta(comp2 - comp1)
                .baselineRuleSetVersion(r1)
                .comparisonRuleSetVersion(r2)
                .changeCategory(cat)
                .newlyIntroducedIssues(newlyIntroduced)
                .resolvedIssues(resolved)
                .persistentIssues(persistent)
                .build();
    }

    private ComparisonSummaryDto buildSummary(
            DocumentDiagnosticsComparisonDto diagnostics,
            List<FieldChangeDto> personalChanges,
            List<SkillChangeDto> skillChanges,
            List<EmploymentChangeDto> employmentChanges,
            List<EducationChangeDto> educationChanges,
            List<CertificationChangeDto> certificationChanges,
            List<ProjectChangeDto> projectChanges,
            List<LanguageChangeDto> languageChanges,
            QualityAssessmentComparisonDto qualityComp,
            List<String> warnings) {

        int added = 0;
        int removed = 0;
        int modified = 0;
        int unchanged = 0;
        int extractionDiff = 0;

        List<ChangeCategory> allCategories = new ArrayList<>();
        personalChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        skillChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        employmentChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        educationChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        certificationChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        projectChanges.forEach(c -> allCategories.add(c.getChangeCategory()));
        languageChanges.forEach(c -> allCategories.add(c.getChangeCategory()));

        for (ChangeCategory cat : allCategories) {
            if (cat == ChangeCategory.ADDED) added++;
            else if (cat == ChangeCategory.REMOVED) removed++;
            else if (cat == ChangeCategory.MODIFIED) modified++;
            else if (cat == ChangeCategory.UNCHANGED) unchanged++;
            else if (cat == ChangeCategory.EXTRACTION_CHANGED) extractionDiff++;
        }

        int totalChanges = added + removed + modified + extractionDiff;
        Integer scoreDelta = (qualityComp != null && qualityComp.isComparable()) ? qualityComp.getScoreDelta() : null;

        List<String> highlights = new ArrayList<>();
        if (skillChanges.stream().anyMatch(s -> s.getChangeCategory() == ChangeCategory.ADDED)) {
            long newSkills = skillChanges.stream().filter(s -> s.getChangeCategory() == ChangeCategory.ADDED).count();
            highlights.add(newSkills + " new canonical skill(s) added");
        }
        if (employmentChanges.stream().anyMatch(e -> e.getChangeCategory() == ChangeCategory.ADDED)) {
            highlights.add("New employment history record added");
        }
        if (scoreDelta != null && scoreDelta != 0) {
            highlights.add("Quality score shifted by " + (scoreDelta > 0 ? "+" + scoreDelta : scoreDelta) + " points");
        }
        if (diagnostics.isContentIdentical()) {
            highlights.add("Underlying document binaries are cryptographically identical");
        }

        String headline;
        if (totalChanges == 0) {
            headline = "No changes detected. Both resume versions contain identical information.";
        } else if (diagnostics.isContentIdentical() && extractionDiff > 0) {
            headline = "Found " + extractionDiff + " extraction differences without underlying document alterations.";
        } else {
            headline = String.format("Found %d total change(s): %d added, %d modified, %d removed across sections.",
                    totalChanges, added, modified, removed);
        }

        return ComparisonSummaryDto.builder()
                .totalChanges(totalChanges)
                .addedCount(added)
                .removedCount(removed)
                .modifiedCount(modified)
                .unchangedCount(unchanged)
                .extractionDifferenceCount(extractionDiff)
                .skillChangesCount(skillChanges.size())
                .employmentChangesCount(employmentChanges.size())
                .educationChangesCount(educationChanges.size())
                .qualificationChangesCount(certificationChanges.size() + projectChanges.size() + languageChanges.size())
                .qualityScoreDelta(scoreDelta)
                .isContentIdentical(diagnostics.isContentIdentical())
                .summaryHeadline(headline)
                .changeHighlights(highlights)
                .warnings(warnings)
                .build();
    }

    // =========================================================================
    // HELPER UTILITIES
    // =========================================================================

    private void checkScalarField(List<FieldChangeDto> list, String name, String label, String val1, String val2, boolean identicalFile) {
        String s1 = safeTrim(val1);
        String s2 = safeTrim(val2);

        if (s1.isEmpty() && s2.isEmpty()) {
            return; // no data in either version
        }

        if (s1.isEmpty()) {
            ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.ADDED;
            list.add(FieldChangeDto.builder()
                    .fieldName(name)
                    .fieldLabel(label)
                    .baselineValue(null)
                    .comparisonValue(val2)
                    .changeCategory(cat)
                    .provenanceNote(identicalFile ? "Extracted in newer pass without file modification" : "Newly added field")
                    .build());
        } else if (s2.isEmpty()) {
            ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.REMOVED;
            list.add(FieldChangeDto.builder()
                    .fieldName(name)
                    .fieldLabel(label)
                    .baselineValue(val1)
                    .comparisonValue(null)
                    .changeCategory(cat)
                    .provenanceNote(identicalFile ? "Omitted in subsequent parsing pass" : "Field removed in newer version")
                    .build());
        } else if (!s1.equalsIgnoreCase(s2)) {
            ChangeCategory cat = identicalFile ? ChangeCategory.EXTRACTION_CHANGED : ChangeCategory.MODIFIED;
            list.add(FieldChangeDto.builder()
                    .fieldName(name)
                    .fieldLabel(label)
                    .baselineValue(val1)
                    .comparisonValue(val2)
                    .changeCategory(cat)
                    .provenanceNote(identicalFile ? "Extraction variation across versions" : "Value updated in newer version")
                    .build());
        } else {
            list.add(FieldChangeDto.builder()
                    .fieldName(name)
                    .fieldLabel(label)
                    .baselineValue(val1)
                    .comparisonValue(val2)
                    .changeCategory(ChangeCategory.UNCHANGED)
                    .provenanceNote("Identical across versions")
                    .build());
        }
    }

    private ExtractedContactProfileDto getContactSafely(UserPrincipal principal, Long rootDocId, Long docId, Integer vNum) {
        ResumeContactExtractionService service = contactServiceProvider.getIfAvailable();
        if (service == null) return null;
        try {
            ExtractedContactProfileDto dto = service.getContactForVersion(principal, rootDocId, vNum);
            if (dto != null) return dto;
        } catch (Exception ignored) {}
        try {
            return service.getContactForDocument(principal, docId);
        } catch (Exception ignored) {}
        return null;
    }

    private ExtractedExperienceProfileDto getExperienceSafely(UserPrincipal principal, Long rootDocId, Long docId, Integer vNum) {
        ResumeExperienceExtractionService service = experienceServiceProvider.getIfAvailable();
        if (service == null) return null;
        try {
            ExtractedExperienceProfileDto dto = service.getExperienceForVersion(principal, rootDocId, vNum);
            if (dto != null) return dto;
        } catch (Exception ignored) {}
        try {
            return service.getExperienceForDocument(principal, docId);
        } catch (Exception ignored) {}
        return null;
    }

    private ExtractedQualificationsProfileDto getQualificationsSafely(UserPrincipal principal, Long rootDocId, Long docId, Integer vNum) {
        ResumeQualificationsExtractionService service = qualificationsServiceProvider.getIfAvailable();
        if (service == null) return null;
        try {
            ExtractedQualificationsProfileDto dto = service.getQualificationsForVersion(principal, rootDocId, vNum);
            if (dto != null) return dto;
        } catch (Exception ignored) {}
        try {
            return service.getQualificationsForDocument(principal, docId);
        } catch (Exception ignored) {}
        return null;
    }

    private ResumeSkillCanonicalizationProfileDto getSkillsSafely(UserPrincipal principal, Long rootDocId, Long docId, Integer vNum) {
        ResumeSkillCanonicalizationService service = skillServiceProvider.getIfAvailable();
        if (service == null) return null;
        try {
            ResumeSkillCanonicalizationProfileDto dto = service.getSkillsForVersion(principal, rootDocId, vNum);
            if (dto != null) return dto;
        } catch (Exception ignored) {}
        try {
            return service.getSkillsForDocument(principal, docId);
        } catch (Exception ignored) {}
        return null;
    }

    private ResumeQualityAssessmentProfileDto getQualitySafely(UserPrincipal principal, Long rootDocId, Long docId, Integer vNum) {
        ResumeQualityAssessmentService service = qualityServiceProvider.getIfAvailable();
        if (service == null) return null;
        try {
            ResumeQualityAssessmentProfileDto dto = service.getAssessmentForVersion(principal, rootDocId, vNum);
            if (dto != null) return dto;
        } catch (Exception ignored) {}
        try {
            return service.getAssessmentForDocument(principal, docId);
        } catch (Exception ignored) {}
        return null;
    }

    private String safeTrim(String val) {
        return val != null ? val.trim() : "";
    }
}

