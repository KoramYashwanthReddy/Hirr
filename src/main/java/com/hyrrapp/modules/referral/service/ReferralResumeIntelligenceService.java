package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;

import java.util.List;

public interface ReferralResumeIntelligenceService {

    ResumeProcessingStatusDto getReferralResumeStatus(Long submissionId, UserPrincipal principal);

    ExtractedResumeProfileDto getReferralResumeProfile(Long submissionId, UserPrincipal principal);

    List<NormalizedSkillDto> getReferralResumeSkills(Long submissionId, UserPrincipal principal);

    ResumeProcessingStatusDto reprocessReferralResume(Long submissionId, ReprocessResumeRequest request, UserPrincipal principal);

    ResumeProcessingStatusDto linkCandidateResume(ReferralResumeLinkRequest request, UserPrincipal principal);

    List<ResumeProcessingStatusDto> getCandidateResumes(UserPrincipal principal);

    boolean handleCandidateResumeEvent(String eventId, String eventType, Long candidateId, Long documentId, Integer version);
}

