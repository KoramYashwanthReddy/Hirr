package com.hyrrapp.modules.resumeintelligence.timeline.engine;

import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.timeline.model.ResumeEmploymentTimelineProfile;

import java.time.LocalDate;
import java.util.List;

public interface EmploymentTimelineEngine {

    ResumeEmploymentTimelineProfile calculateTimeline(
            Long resumeVersionId,
            Long documentId,
            Long candidateId,
            List<ExtractedExperienceRecordDto> experienceRecords,
            LocalDate referenceDate
    );
}

