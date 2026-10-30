package com.hyrrapp.modules.recruitment.fairhiring.service;

import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.recruitment.fairhiring.dto.*;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.List;

public interface FairHiringService {

    FairHiringConfigDto getConfigForJob(Long jobId, String userEmail);

    FairHiringConfigDto saveOrUpdateConfig(Long jobId, UpdateFairHiringConfigRequest request, String userEmail);

    FairHiringConfigDto getEffectiveConfig(Long companyId, Long jobId);

    boolean isBlindScreeningActive(JobApplication application, String userEmail);

    boolean isBlindScreeningActive(JobApplication application, Long actorUserId, Collection<? extends GrantedAuthority> authorities);

    JobApplicationResponse maskApplicationResponse(JobApplicationResponse response, JobApplication application, String userEmail);

    JobApplicationResponse maskApplicationResponse(JobApplicationResponse response, JobApplication application, Long actorUserId, Collection<? extends GrantedAuthority> authorities);

    FairHiringRevealEventDto revealCandidateDetails(Long applicationId, RevealCandidateRequest request, String userEmail);

    List<FairHiringRevealEventDto> getRevealHistory(Long applicationId, String userEmail);

    List<FairHiringAuditLogDto> getAuditLogs(Long jobId, Long companyId, String userEmail);

    FairHiringStatusDto getFairHiringStatus(Long applicationId, String userEmail);

    boolean isResumeDownloadAllowed(JobApplication application, String userEmail, Collection<? extends GrantedAuthority> authorities);
}
