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
}

