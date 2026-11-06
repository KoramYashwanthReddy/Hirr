package com.hyrrapp.modules.resumeintelligence.layout.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.resumeintelligence.layout.entity.ResumeLayoutAdaptationEntity;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutBlock;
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
public class LayoutAdaptationResultDto {

    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private LayoutProfile layoutProfile;
    private String layoutProfileDisplay;
    private LayoutCompatibilityStatus compatibilityStatus;
    private String compatibilityStatusDisplay;
    private String adaptedText;
    private List<LayoutBlockDto> structuralBlocks;
    private int strippedHeadersCount;
    private int strippedFootersCount;
    private List<String> warnings;
    private long durationMs;
    private LocalDateTime adaptedAt;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static LayoutAdaptationResultDto fromModel(LayoutAdaptationResult result) {
        if (result == null) return null;
        List<LayoutBlockDto> blockDtos = new ArrayList<>();
        if (result.getStructuralBlocks() != null) {
            for (LayoutBlock block : result.getStructuralBlocks()) {
                blockDtos.add(LayoutBlockDto.fromModel(block));
            }
        }
        return LayoutAdaptationResultDto.builder()
                .resumeVersionId(result.getResumeVersionId())
                .documentId(result.getDocumentId())
                .candidateId(result.getCandidateId())
                .layoutProfile(result.getLayoutProfile())
                .layoutProfileDisplay(result.getLayoutProfile() != null ? result.getLayoutProfile().getDisplayName() : null)
                .compatibilityStatus(result.getCompatibilityStatus())
                .compatibilityStatusDisplay(result.getCompatibilityStatus() != null ? result.getCompatibilityStatus().getDisplayName() : null)
                .adaptedText(result.getAdaptedText())
                .structuralBlocks(blockDtos)
                .strippedHeadersCount(result.getStrippedHeadersCount())
                .strippedFootersCount(result.getStrippedFootersCount())
                .warnings(result.getWarnings())
                .durationMs(result.getDurationMs())
                .adaptedAt(result.getAdaptedAt() != null ? LocalDateTime.ofInstant(result.getAdaptedAt(), ZoneOffset.UTC) : LocalDateTime.now())
                .build();
    }

    public static LayoutAdaptationResultDto fromEntity(ResumeLayoutAdaptationEntity entity) {
        if (entity == null) return null;

        List<LayoutBlockDto> blocks = new ArrayList<>();
        if (entity.getStructuralBlocksJson() != null && !entity.getStructuralBlocksJson().isBlank()) {
            try {
                List<LayoutBlock> parsedBlocks = OBJECT_MAPPER.readValue(
                        entity.getStructuralBlocksJson(),
                        new TypeReference<List<LayoutBlock>>() {}
                );
                for (LayoutBlock block : parsedBlocks) {
                    blocks.add(LayoutBlockDto.fromModel(block));
                }
            } catch (Exception ignored) {
            }
        }

        List<String> warnings = new ArrayList<>();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warnings = Arrays.asList(entity.getWarnings().split(" \\| "));
        }

        return LayoutAdaptationResultDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .layoutProfile(entity.getLayoutProfile())
                .layoutProfileDisplay(entity.getLayoutProfile() != null ? entity.getLayoutProfile().getDisplayName() : null)
                .compatibilityStatus(entity.getCompatibilityStatus())
                .compatibilityStatusDisplay(entity.getCompatibilityStatus() != null ? entity.getCompatibilityStatus().getDisplayName() : null)
                .adaptedText(entity.getAdaptedText())
                .structuralBlocks(blocks)
                .strippedHeadersCount(entity.getStrippedHeadersCount())
                .strippedFootersCount(entity.getStrippedFootersCount())
                .warnings(warnings)
                .durationMs(entity.getDurationMs())
                .adaptedAt(entity.getAdaptedAt())
                .build();
    }
}

