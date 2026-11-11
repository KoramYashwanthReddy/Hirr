package com.hyrrapp.modules.resumeintelligence.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.ProfileEnrichmentOperationDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.dto.ResumeStagingProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResumeIntelligenceDetailDto {

    private CandidateResumeDto resume;
    private ResumeProcessingJobDto latestProcessingJob;

    @Builder.Default
    private List<ResumeProcessingStageDto> processingStages = new ArrayList<>();

    private ResumeQualityAssessmentProfileDto qualityAssessment;
    private ExtractedContactProfileDto contact;
    private ExtractedExperienceProfileDto experience;
    private ResumeEmploymentTimelineProfileDto timeline;
    private ExtractedQualificationsProfileDto qualifications;
    private ResumeSkillCanonicalizationProfileDto skills;
    private ResumeProvenanceProfileDto provenance;
    private ResumeStagingProfileDto staging;
    private ProfileEnrichmentOperationDto latestEnrichment;

    @Builder.Default
    private List<ResumeVersionDto> versions = new ArrayList<>();

    private boolean canRetry;

    @com.fasterxml.jackson.annotation.JsonProperty("documentId")
    public Long getDocumentId() {
        return resume != null ? resume.getId() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("filename")
    public String getFilename() {
        return resume != null ? resume.getOriginalFilename() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("isPrimary")
    public Boolean getIsPrimary() {
        return resume != null ? resume.getPrimary() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("versionNumber")
    public Integer getVersionNumber() {
        return resume != null ? resume.getVersion() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("fileSizeBytes")
    public Long getFileSizeBytes() {
        return resume != null ? resume.getFileSize() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("uploadedAt")
    public java.time.LocalDateTime getUploadedAt() {
        return resume != null ? resume.getCreatedAt() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("orchestrationStatus")
    public String getOrchestrationStatus() {
        return latestProcessingJob != null && latestProcessingJob.getStatus() != null ? latestProcessingJob.getStatus().name() : null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("pipelineStages")
    public List<ResumeProcessingStageDto> getPipelineStages() {
        return processingStages;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("contactInfo")
    public ExtractedContactProfileDto getContactInfo() {
        return contact;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("stagingRecord")
    public ResumeStagingProfileDto getStagingRecord() {
        return staging;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("experiences")
    public List<?> getExperiences() {
        if (experience != null && experience.getRecords() != null && !experience.getRecords().isEmpty()) {
            return experience.getRecords();
        }
        if (timeline != null && timeline.getRoles() != null) {
            return timeline.getRoles();
        }
        return List.of();
    }

    @com.fasterxml.jackson.annotation.JsonProperty("totalExperienceMonths")
    public Integer getTotalExperienceMonths() {
        if (timeline != null) {
            if (timeline.getDistinctDurationMonths() > 0) return timeline.getDistinctDurationMonths();
            if (timeline.getGrossDurationMonths() > 0) return timeline.getGrossDurationMonths();
        }
        return 0;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("skillsList")
    public List<?> getSkillsList() {
        if (skills != null && skills.getCanonicalSkills() != null) {
            return skills.getCanonicalSkills();
        }
        return List.of();
    }
}

