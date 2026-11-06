package com.hyrrapp.modules.resumeintelligence.timeline.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;

public interface ResumeEmploymentTimelineService {

    ResumeEmploymentTimelineProfileDto calculateTimeline(UserPrincipal principal, Long documentId);

    ResumeEmploymentTimelineProfileDto getTimelineForDocument(UserPrincipal principal, Long documentId);

    ResumeEmploymentTimelineProfileDto getTimelineForVersion(UserPrincipal principal, Long documentId, Integer versionNumber);
}

