package com.hyrrapp.modules.resumeintelligence.qualifications.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.*;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExtractedQualificationsProfileDto {

    private Long id;
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;
    private QualificationsExtractionStatus status;
    private String statusDisplay;

    private int educationCount;
    private int certificationsCount;
    private int projectsCount;
    private int languagesCount;

    @Builder.Default
    private List<ExtractedEducationRecordDto> educationRecords = new ArrayList<>();

    @Builder.Default
    private List<ExtractedCertificationRecordDto> certifications = new ArrayList<>();

    @Builder.Default
    private List<ExtractedProjectRecordDto> projects = new ArrayList<>();

    @Builder.Default
    private List<ExtractedLanguageRecordDto> languages = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private LocalDateTime extractedAt;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static ExtractedQualificationsProfileDto fromModel(ExtractedQualificationsProfile profile) {
        if (profile == null) return null;

        List<ExtractedEducationRecordDto> eduDtos = new ArrayList<>();
        if (profile.getEducationRecords() != null) {
            for (ExtractedEducationRecord r : profile.getEducationRecords()) {
                eduDtos.add(ExtractedEducationRecordDto.fromModel(r));
            }
        }

        List<ExtractedCertificationRecordDto> certDtos = new ArrayList<>();
        if (profile.getCertifications() != null) {
            for (ExtractedCertificationRecord r : profile.getCertifications()) {
                certDtos.add(ExtractedCertificationRecordDto.fromModel(r));
            }
        }

        List<ExtractedProjectRecordDto> projDtos = new ArrayList<>();
        if (profile.getProjects() != null) {
            for (ExtractedProjectRecord r : profile.getProjects()) {
                projDtos.add(ExtractedProjectRecordDto.fromModel(r));
            }
        }

        List<ExtractedLanguageRecordDto> langDtos = new ArrayList<>();
        if (profile.getLanguages() != null) {
            for (ExtractedLanguageRecord r : profile.getLanguages()) {
                langDtos.add(ExtractedLanguageRecordDto.fromModel(r));
            }
        }

        return ExtractedQualificationsProfileDto.builder()
                .resumeVersionId(profile.getResumeVersionId())
                .documentId(profile.getDocumentId())
                .candidateId(profile.getCandidateId())
                .status(profile.getStatus())
                .statusDisplay(profile.getStatusDisplay() != null ? profile.getStatusDisplay()
                        : (profile.getStatus() != null ? profile.getStatus().getDisplayName() : null))
                .educationCount(profile.getEducationCount())
                .certificationsCount(profile.getCertificationsCount())
                .projectsCount(profile.getProjectsCount())
                .languagesCount(profile.getLanguagesCount())
                .educationRecords(eduDtos)
                .certifications(certDtos)
                .projects(projDtos)
                .languages(langDtos)
                .warnings(profile.getWarnings() != null ? new ArrayList<>(profile.getWarnings()) : new ArrayList<>())
                .durationMs(profile.getDurationMs())
                .extractedAt(LocalDateTime.now())
                .build();
    }

    public static ExtractedQualificationsProfileDto fromEntity(ResumeQualificationExtractionEntity entity) {
        if (entity == null) return null;

        List<ExtractedEducationRecordDto> eduDtos = new ArrayList<>();
        if (entity.getEducationJson() != null && !entity.getEducationJson().isBlank()) {
            try {
                List<ExtractedEducationRecord> list = OBJECT_MAPPER.readValue(
                        entity.getEducationJson(),
                        new TypeReference<List<ExtractedEducationRecord>>() {}
                );
                for (ExtractedEducationRecord r : list) {
                    eduDtos.add(ExtractedEducationRecordDto.fromModel(r));
                }
            } catch (Exception ignored) {}
        }

        List<ExtractedCertificationRecordDto> certDtos = new ArrayList<>();
        if (entity.getCertificationsJson() != null && !entity.getCertificationsJson().isBlank()) {
            try {
                List<ExtractedCertificationRecord> list = OBJECT_MAPPER.readValue(
                        entity.getCertificationsJson(),
                        new TypeReference<List<ExtractedCertificationRecord>>() {}
                );
                for (ExtractedCertificationRecord r : list) {
                    certDtos.add(ExtractedCertificationRecordDto.fromModel(r));
                }
            } catch (Exception ignored) {}
        }

        List<ExtractedProjectRecordDto> projDtos = new ArrayList<>();
        if (entity.getProjectsJson() != null && !entity.getProjectsJson().isBlank()) {
            try {
                List<ExtractedProjectRecord> list = OBJECT_MAPPER.readValue(
                        entity.getProjectsJson(),
                        new TypeReference<List<ExtractedProjectRecord>>() {}
                );
                for (ExtractedProjectRecord r : list) {
                    projDtos.add(ExtractedProjectRecordDto.fromModel(r));
                }
            } catch (Exception ignored) {}
        }

        List<ExtractedLanguageRecordDto> langDtos = new ArrayList<>();
        if (entity.getLanguagesJson() != null && !entity.getLanguagesJson().isBlank()) {
            try {
                List<ExtractedLanguageRecord> list = OBJECT_MAPPER.readValue(
                        entity.getLanguagesJson(),
                        new TypeReference<List<ExtractedLanguageRecord>>() {}
                );
                for (ExtractedLanguageRecord r : list) {
                    langDtos.add(ExtractedLanguageRecordDto.fromModel(r));
                }
            } catch (Exception ignored) {}
        }

        List<String> warningsList = new ArrayList<>();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warningsList = Arrays.asList(entity.getWarnings().split(" \\| "));
        }

        return ExtractedQualificationsProfileDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .status(entity.getStatus())
                .statusDisplay(entity.getStatusDisplay() != null ? entity.getStatusDisplay()
                        : (entity.getStatus() != null ? entity.getStatus().getDisplayName() : null))
                .educationCount(entity.getEducationCount())
                .certificationsCount(entity.getCertificationsCount())
                .projectsCount(entity.getProjectsCount())
                .languagesCount(entity.getLanguagesCount())
                .educationRecords(eduDtos)
                .certifications(certDtos)
                .projects(projDtos)
                .languages(langDtos)
                .warnings(warningsList)
                .durationMs(entity.getDurationMs())
                .extractedAt(entity.getExtractedAt())
                .build();
    }
}

