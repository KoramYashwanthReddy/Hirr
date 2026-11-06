package com.hyrrapp.modules.resumeintelligence.quality.model;

import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeQualityAssessmentContext {
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;

    private String normalizedText;
    private int textLength;
    private int wordCount;
    private boolean requiresOcr;

    private LayoutAdaptationResultDto layoutResult;
    private SectionRecognitionResultDto sectionResult;
    private ExtractedContactProfileDto contactProfile;
    private ExtractedExperienceProfileDto experienceProfile;
    private ExtractedQualificationsProfileDto qualificationsProfile;
    private ResumeSkillCanonicalizationProfileDto skillsProfile;
    private ResumeEmploymentTimelineProfileDto timelineProfile;
}

