package com.hyrrapp.modules.resumeintelligence.experience.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedExperienceProfileDto {

    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private ExperienceExtractionStatus status;
    private String statusDisplay;
    private int recordsCount;
    private int completeRecordsCount;
    private int missingFieldsCount;
    private int ambiguousDatesCount;

    @Builder.Default
    private List<ExtractedExperienceRecordDto> records = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private LocalDateTime extractedAt;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static ExtractedExperienceProfileDto fromModel(ExtractedExperienceProfile profile) {
        if (profile == null) return null;
        List<ExtractedExperienceRecordDto> recordDtos = new ArrayList<>();
        if (profile.getRecords() != null) {
            for (ExtractedExperienceRecord r : profile.getRecords()) {
                recordDtos.add(ExtractedExperienceRecordDto.fromModel(r));
            }
        }

        return ExtractedExperienceProfileDto.builder()
                .resumeVersionId(profile.getResumeVersionId())
                .documentId(profile.getDocumentId())
                .candidateId(profile.getCandidateId())
                .status(profile.getStatus())
                .statusDisplay(profile.getStatus() != null ? profile.getStatus().getDisplayName() : null)
                .recordsCount(profile.getRecordsCount())
                .completeRecordsCount(profile.getCompleteRecordsCount())
                .missingFieldsCount(profile.getMissingFieldsCount())
                .ambiguousDatesCount(profile.getAmbiguousDatesCount())
                .records(recordDtos)
                .warnings(profile.getWarnings() != null ? new ArrayList<>(profile.getWarnings()) : new ArrayList<>())
                .durationMs(profile.getDurationMs())
                .extractedAt(LocalDateTime.now())
                .build();
    }

    public static ExtractedExperienceProfileDto fromEntity(ResumeExperienceExtractionEntity entity) {
        if (entity == null) return null;

        List<ExtractedExperienceRecordDto> recordDtos = new ArrayList<>();
        if (entity.getRecordsJson() != null && !entity.getRecordsJson().isBlank()) {
            try {
                List<ExtractedExperienceRecord> parsed = OBJECT_MAPPER.readValue(
                        entity.getRecordsJson(),
                        new TypeReference<List<ExtractedExperienceRecord>>() {}
                );
                for (ExtractedExperienceRecord r : parsed) {
                    recordDtos.add(ExtractedExperienceRecordDto.fromModel(r));
                }
            } catch (Exception ex) {
                // Return empty if parsing error
            }
        }

        List<String> warningsList = new ArrayList<>();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warningsList = Arrays.asList(entity.getWarnings().split(" \\| "));
        }

        return ExtractedExperienceProfileDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .status(entity.getStatus())
                .statusDisplay(entity.getStatus() != null ? entity.getStatus().getDisplayName() : null)
                .recordsCount(entity.getRecordsCount())
                .completeRecordsCount(entity.getCompleteRecordsCount())
                .missingFieldsCount(entity.getMissingFieldsCount())
                .ambiguousDatesCount(entity.getAmbiguousDatesCount())
                .records(recordDtos)
                .warnings(warningsList)
                .durationMs(entity.getDurationMs())
                .extractedAt(entity.getExtractedAt())
                .build();
    }
}

