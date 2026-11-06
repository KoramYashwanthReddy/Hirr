package com.hyrrapp.modules.resumeintelligence.experience.engine;

import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeExperienceExtractionEngineImpl implements ResumeExperienceExtractionEngine {

    private final EmploymentSectionResolver sectionResolver;
    private final EmploymentRecordSegmenter recordSegmenter;

    @Override
    public ExtractedExperienceProfile extractExperience(Long resumeVersionId,
                                                        Long documentId,
                                                        Long candidateId,
                                                        String normalizedText,
                                                        List<RecognizedSection> recognizedSections) {
        long startTime = System.currentTimeMillis();

        if (normalizedText == null || normalizedText.trim().length() < 10) {
            return buildEmptyProfile(resumeVersionId, documentId, candidateId, startTime,
                    ExperienceExtractionStatus.NOT_FOUND, "Document text is empty or too short");
        }

        // 1. Resolve employment sections from Module 06 recognized sections or fallback
        List<EmploymentSectionResolver.ResolvedEmploymentSection> sections =
                sectionResolver.resolveExperienceSections(normalizedText, recognizedSections);

        if (sections.isEmpty()) {
            return buildEmptyProfile(resumeVersionId, documentId, candidateId, startTime,
                    ExperienceExtractionStatus.NOT_FOUND, "No employment history or work experience section found");
        }

        List<ExtractedExperienceRecord> allRecords = new ArrayList<>();
        List<String> profileWarnings = new ArrayList<>();

        for (EmploymentSectionResolver.ResolvedEmploymentSection section : sections) {
            List<ExtractedExperienceRecord> segmented = recordSegmenter.segmentRecords(
                    section.getSectionContent(),
                    section.getSectionName(),
                    section.getStartLine()
            );
            allRecords.addAll(segmented);
        }

        if (allRecords.isEmpty()) {
            return buildEmptyProfile(resumeVersionId, documentId, candidateId, startTime,
                    ExperienceExtractionStatus.NOT_FOUND, "Employment section identified but no discrete career entries could be extracted");
        }

        // 2. Compute aggregate metrics
        int completeCount = 0;
        int missingFieldsCount = 0;
        int ambiguousDatesCount = 0;

        for (ExtractedExperienceRecord r : allRecords) {
            if (r.getCompleteness() == RecordCompleteness.COMPLETE) {
                completeCount++;
            } else {
                missingFieldsCount++;
            }
            if (r.isDateAmbiguous()) {
                ambiguousDatesCount++;
            }
        }

        // 3. Resolve status
        ExperienceExtractionStatus status;
        if (ambiguousDatesCount > 0 && completeCount == 0) {
            status = ExperienceExtractionStatus.AMBIGUOUS;
            profileWarnings.add("Records detected but dates or boundaries were ambiguous");
        } else if (missingFieldsCount > 0 && completeCount > 0) {
            status = ExperienceExtractionStatus.COMPLETED_WITH_WARNINGS;
            profileWarnings.add(missingFieldsCount + " record(s) contain missing essential fields");
        } else if (missingFieldsCount > 0) {
            status = ExperienceExtractionStatus.PARTIALLY_EXTRACTED;
            profileWarnings.add("Partially extracted employment records with missing fields");
        } else if (ambiguousDatesCount > 0) {
            status = ExperienceExtractionStatus.COMPLETED_WITH_WARNINGS;
            profileWarnings.add(ambiguousDatesCount + " record(s) contain date format ambiguities");
        } else {
            status = ExperienceExtractionStatus.COMPLETED;
        }

        long duration = System.currentTimeMillis() - startTime;

        return ExtractedExperienceProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(status)
                .recordsCount(allRecords.size())
                .completeRecordsCount(completeCount)
                .missingFieldsCount(missingFieldsCount)
                .ambiguousDatesCount(ambiguousDatesCount)
                .records(allRecords)
                .warnings(profileWarnings)
                .durationMs(duration)
                .extractedAt(Instant.now())
                .build();
    }

    private ExtractedExperienceProfile buildEmptyProfile(Long resumeVersionId, Long documentId,
                                                         Long candidateId, long startTime,
                                                         ExperienceExtractionStatus status, String warning) {
        long duration = System.currentTimeMillis() - startTime;
        return ExtractedExperienceProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .status(status)
                .recordsCount(0)
                .completeRecordsCount(0)
                .missingFieldsCount(0)
                .ambiguousDatesCount(0)
                .records(Collections.emptyList())
                .warnings(warning != null ? List.of(warning) : Collections.emptyList())
                .durationMs(duration)
                .extractedAt(Instant.now())
                .build();
    }
}

