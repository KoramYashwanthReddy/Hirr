package com.hyrrapp.modules.resumeintelligence.section.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.resumeintelligence.section.entity.ResumeSectionRecognitionEntity;
import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SectionRecognitionResultDto {

    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private String engineVersion;
    private RecognitionStatus status;
    private String statusDisplay;
    private int sectionsCount;
    private List<String> sectionsDetected;
    private List<RecognizedSectionDto> sections;
    private String unclassifiedContent;
    private List<String> warnings;
    private long durationMs;
    private LocalDateTime recognizedAt;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static SectionRecognitionResultDto fromModel(SectionRecognitionResult result) {
        if (result == null) return null;

        List<RecognizedSectionDto> sectionDtos = new ArrayList<>();
        if (result.getSections() != null) {
            for (RecognizedSection s : result.getSections()) {
                sectionDtos.add(RecognizedSectionDto.fromModel(s));
            }
        }

        return SectionRecognitionResultDto.builder()
                .resumeVersionId(result.getResumeVersionId())
                .documentId(result.getDocumentId())
                .candidateId(result.getCandidateId())
                .engineVersion(result.getEngineVersion())
                .status(result.getStatus())
                .statusDisplay(result.getStatus() != null ? result.getStatus().getDisplayName() : null)
                .sectionsCount(result.getSectionsCount())
                .sectionsDetected(result.getSectionsDetected())
                .sections(sectionDtos)
                .unclassifiedContent(result.getUnclassifiedContent())
                .warnings(result.getWarnings())
                .durationMs(result.getDurationMs())
                .recognizedAt(result.getRecognizedAt() != null
                        ? LocalDateTime.ofInstant(result.getRecognizedAt(), ZoneOffset.UTC)
                        : LocalDateTime.now())
                .build();
    }

    public static SectionRecognitionResultDto fromEntity(ResumeSectionRecognitionEntity entity) {
        if (entity == null) return null;

        List<RecognizedSectionDto> sectionDtos = new ArrayList<>();
        if (entity.getSectionsJson() != null && !entity.getSectionsJson().isBlank()) {
            try {
                List<RecognizedSection> parsed = OBJECT_MAPPER.readValue(
                        entity.getSectionsJson(),
                        new TypeReference<List<RecognizedSection>>() {}
                );
                for (RecognizedSection s : parsed) {
                    sectionDtos.add(RecognizedSectionDto.fromModel(s));
                }
            } catch (Exception ignored) {
            }
        }

        List<String> detected = new ArrayList<>();
        if (entity.getSectionsDetected() != null && !entity.getSectionsDetected().isBlank()) {
            detected = Arrays.asList(entity.getSectionsDetected().split(","));
        }

        List<String> warnings = new ArrayList<>();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warnings = Arrays.asList(entity.getWarnings().split(" \\| "));
        }

        return SectionRecognitionResultDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .engineVersion(entity.getEngineVersion())
                .status(entity.getStatus())
                .statusDisplay(entity.getStatus() != null ? entity.getStatus().getDisplayName() : null)
                .sectionsCount(entity.getSectionsCount())
                .sectionsDetected(detected)
                .sections(sectionDtos)
                .unclassifiedContent(entity.getUnclassifiedContent())
                .warnings(warnings)
                .durationMs(entity.getDurationMs())
                .recognizedAt(entity.getRecognizedAt())
                .build();
    }
}

