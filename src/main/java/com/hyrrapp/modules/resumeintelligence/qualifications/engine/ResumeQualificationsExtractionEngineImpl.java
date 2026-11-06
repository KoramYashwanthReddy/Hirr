package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.*;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeQualificationsExtractionEngineImpl implements ResumeQualificationsExtractionEngine {

    private final EducationExtractor educationExtractor;
    private final CertificationExtractor certificationExtractor;
    private final ProjectExtractor projectExtractor;
    private final LanguageExtractor languageExtractor;

    @Override
    public ExtractedQualificationsProfile extractQualifications(
            Long resumeVersionId,
            Long documentId,
            Long candidateId,
            String fullText,
            List<RecognizedSection> sections
    ) {
        long startTime = System.currentTimeMillis();
        List<String> warnings = new ArrayList<>();

        if (fullText == null || fullText.isBlank()) {
            return ExtractedQualificationsProfile.builder()
                    .resumeVersionId(resumeVersionId)
                    .documentId(documentId)
                    .candidateId(candidateId)
                    .status(QualificationsExtractionStatus.NOT_FOUND)
                    .statusDisplay("Document text is empty or unavailable")
                    .warnings(List.of("No extractable document text provided"))
                    .extractedAt(Instant.now())
                    .durationMs(System.currentTimeMillis() - startTime)
                    .build();
        }

        // 1. Extract Education records
        List<ExtractedEducationRecord> eduList = educationExtractor.extractEducationRecords(fullText, sections);

        // 2. Extract Certification records
        List<ExtractedCertificationRecord> certList = certificationExtractor.extractCertifications(fullText, sections);

        // 3. Extract Project records
        List<ExtractedProjectRecord> projList = projectExtractor.extractProjects(fullText, sections);

        // 4. Extract Language records
        List<ExtractedLanguageRecord> langList = languageExtractor.extractLanguages(fullText, sections);

        int totalCount = eduList.size() + certList.size() + projList.size() + langList.size();

        // Collect warnings
        for (ExtractedEducationRecord e : eduList) {
            warnings.addAll(e.getWarnings());
        }
        for (ExtractedCertificationRecord c : certList) {
            warnings.addAll(c.getWarnings());
        }
        for (ExtractedProjectRecord p : projList) {
            warnings.addAll(p.getWarnings());
        }
        for (ExtractedLanguageRecord l : langList) {
            warnings.addAll(l.getWarnings());
        }

        // Determine extraction status
        QualificationsExtractionStatus status;
        String statusDisplay;

        if (totalCount == 0) {
            status = QualificationsExtractionStatus.NOT_FOUND;
            statusDisplay = "No qualifications, certifications, projects, or languages detected";
        } else if (!warnings.isEmpty()) {
            status = QualificationsExtractionStatus.COMPLETED_WITH_WARNINGS;
            statusDisplay = String.format("Extracted %d qualifications with %d minor warnings", totalCount, warnings.size());
        } else if (eduList.isEmpty() && certList.isEmpty() && projList.isEmpty()) {
            status = QualificationsExtractionStatus.PARTIALLY_EXTRACTED;
            statusDisplay = "Only language records detected; academic and project records missing";
        } else {
            status = QualificationsExtractionStatus.COMPLETED;
            statusDisplay = String.format("Successfully extracted %d qualification records", totalCount);
        }

        long durationMs = System.currentTimeMillis() - startTime;
        log.info("Extracted qualifications for resume document [{}] version [{}]: {} education, {} certs, {} projects, {} languages in {}ms",
                documentId, resumeVersionId, eduList.size(), certList.size(), projList.size(), langList.size(), durationMs);

        return ExtractedQualificationsProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(status)
                .statusDisplay(statusDisplay)
                .educationRecords(eduList)
                .certifications(certList)
                .projects(projList)
                .languages(langList)
                .educationCount(eduList.size())
                .certificationsCount(certList.size())
                .projectsCount(projList.size())
                .languagesCount(langList.size())
                .warnings(warnings)
                .durationMs(durationMs)
                .extractedAt(Instant.now())
                .build();
    }
}

