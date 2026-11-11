package com.hyrrapp.modules.resumeintelligence.candidate.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.CandidateResumeIntelligenceDashboardDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceDetailDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceSummaryItemDto;
import com.hyrrapp.modules.resumeintelligence.candidate.service.CandidateResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.ProfileEnrichmentOperationDto;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto;
import com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.review.dto.ResumeStagingProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateResumeIntelligenceServiceImpl implements CandidateResumeIntelligenceService {

    private final CandidateResumeService resumeService;
    private final UserDocumentRepository userDocumentRepository;

    private final ObjectProvider<ResumeProcessingJobService> jobServiceProvider;
    private final ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;
    private final ObjectProvider<ResumeExtractionStagingService> stagingServiceProvider;
    private final ObjectProvider<ResumeContactExtractionService> contactServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    private final ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;
    private final ObjectProvider<ResumeExtractionProvenanceService> provenanceServiceProvider;
    private final ObjectProvider<ResumeVersionService> versionServiceProvider;
    private final ObjectProvider<CandidateProfileEnrichmentService> enrichmentServiceProvider;

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public CandidateResumeIntelligenceDashboardDto getDashboard(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        List<CandidateResumeDto> resumes = resumeService.listResumes(principal);
        if (resumes == null) {
            resumes = new ArrayList<>();
        }

        List<ResumeIntelligenceSummaryItemDto> items = new ArrayList<>();
        int completedCount = 0;
        int processingCount = 0;
        int awaitingReviewCount = 0;
        Long latestDocId = null;

        ResumeProcessingJobService jobService = jobServiceProvider.getIfAvailable();
        ResumeQualityAssessmentService qualityService = qualityServiceProvider.getIfAvailable();
        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();

        for (CandidateResumeDto r : resumes) {
            if (latestDocId == null) {
                latestDocId = r.getId();
            }

            String procStatus = "NOT_STARTED";
            Long jobId = null;
            boolean canRetry = false;

            if (jobService != null) {
                try {
                    ResumeProcessingJobDto job = jobService.getLatestJobForDocument(principal, r.getId());
                    if (job != null) {
                        procStatus = job.getStatus() != null ? job.getStatus().name() : "QUEUED";
                        jobId = job.getId();
                        canRetry = "FAILED".equalsIgnoreCase(procStatus) || "CANCELLED".equalsIgnoreCase(procStatus);
                    }
                } catch (Exception ex) {
                    log.debug("No active processing job found for document {}: {}", r.getId(), ex.getMessage());
                }
            }

            String revStatus = "UNREVIEWED";
            Long stgId = null;
            if (stagingService != null) {
                try {
                    ResumeStagingProfileDto stg = stagingService.getLatestStagingForDocument(principal, r.getId());
                    if (stg != null) {
                        revStatus = stg.getStatus() != null ? stg.getStatus().name() : "PENDING_REVIEW";
                        stgId = stg.getId();
                    }
                } catch (Exception ex) {
                    log.debug("No staging found for document {}: {}", r.getId(), ex.getMessage());
                }
            }

            Double qScore = null;
            String qGrade = null;
            Double compScore = null;
            if (qualityService != null) {
                try {
                    ResumeQualityAssessmentProfileDto qa = qualityService.getAssessmentForDocument(principal, r.getId());
                    if (qa != null) {
                        qScore = (double) qa.getOverallScore();
                        if (qScore >= 90.0) qGrade = "A";
                        else if (qScore >= 80.0) qGrade = "B";
                        else if (qScore >= 70.0) qGrade = "C";
                        else if (qScore >= 60.0) qGrade = "D";
                        else qGrade = "F";

                        int totalRules = qa.getPassedRulesCount() + qa.getFailedRulesCount();
                        compScore = totalRules > 0 ? Math.round(((double) qa.getPassedRulesCount() / totalRules) * 1000.0) / 10.0 : qScore;
                    }
                } catch (Exception ex) {
                    log.debug("No quality assessment found for document {}: {}", r.getId(), ex.getMessage());
                }
            }

            if ("COMPLETED".equalsIgnoreCase(procStatus)) {
                completedCount++;
            } else if ("PROCESSING".equalsIgnoreCase(procStatus) || "QUEUED".equalsIgnoreCase(procStatus)) {
                processingCount++;
            }

            if ("PENDING_REVIEW".equalsIgnoreCase(revStatus) || "IN_REVIEW".equalsIgnoreCase(revStatus) || "SUBMITTED".equalsIgnoreCase(revStatus)) {
                awaitingReviewCount++;
            }

            items.add(ResumeIntelligenceSummaryItemDto.builder()
                    .id(r.getId())
                    .filename(r.getOriginalFilename())
                    .fileSize(r.getFileSize())
                    .mimeType(r.getMimeType())
                    .version(r.getVersion())
                    .primary(r.getPrimary())
                    .uploadDate(r.getCreatedAt())
                    .lastUpdated(r.getUpdatedAt())
                    .processingStatus(procStatus)
                    .processingJobId(jobId)
                    .reviewStatus(revStatus)
                    .stagingId(stgId)
                    .qualityScore(qScore)
                    .qualityGrade(qGrade)
                    .completenessScore(compScore)
                    .canRetry(canRetry)
                    .downloadUri(r.getDownloadUri())
                    .previewUri(r.getPreviewUri())
                    .build());
        }

        return CandidateResumeIntelligenceDashboardDto.builder()
                .totalResumes(items.size())
                .completedResumes(completedCount)
                .processingResumes(processingCount)
                .awaitingReviewResumes(awaitingReviewCount)
                .latestDocumentId(latestDocId)
                .resumes(items)
                .build();
    }

    @Override
    @Transactional(propagation = Propagation.SUPPORTS, noRollbackFor = { Exception.class })
    public ResumeIntelligenceDetailDto getResumeIntelligenceDetail(UserPrincipal principal, Long documentId) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (documentId == null) {
            throw new BadRequestException("Document ID cannot be null");
        }

        // Ownership authorization check
        assertDocumentOwnership(principal, documentId);

        CandidateResumeDto resume = resumeService.getResume(principal, documentId);

        ResumeProcessingJobService jobService = jobServiceProvider.getIfAvailable();
        ResumeProcessingJobDto latestJob = null;
        List<ResumeProcessingStageDto> stages = new ArrayList<>();
        boolean canRetry = false;

        if (jobService != null) {
            try {
                latestJob = jobService.getLatestJobForDocument(principal, documentId);
                if (latestJob != null) {
                    stages = jobService.getStagesForJob(principal, latestJob.getId());
                    String status = latestJob.getStatus() != null ? latestJob.getStatus().name() : "";
                    canRetry = "FAILED".equalsIgnoreCase(status) || "CANCELLED".equalsIgnoreCase(status);
                }
            } catch (Exception ex) {
                log.debug("Orchestration job details not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeQualityAssessmentService qualityService = qualityServiceProvider.getIfAvailable();
        ResumeQualityAssessmentProfileDto qualityAssessment = null;
        if (qualityService != null) {
            try {
                qualityAssessment = qualityService.getAssessmentForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Quality assessment not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeContactExtractionService contactService = contactServiceProvider.getIfAvailable();
        ExtractedContactProfileDto contact = null;
        if (contactService != null) {
            try {
                contact = contactService.getContactForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Contact extraction not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeExperienceExtractionService experienceService = experienceServiceProvider.getIfAvailable();
        ExtractedExperienceProfileDto experience = null;
        if (experienceService != null) {
            try {
                experience = experienceService.getExperienceForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Experience extraction not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeEmploymentTimelineService timelineService = timelineServiceProvider.getIfAvailable();
        ResumeEmploymentTimelineProfileDto timeline = null;
        if (timelineService != null) {
            try {
                timeline = timelineService.getTimelineForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Timeline intelligence not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeQualificationsExtractionService qualService = qualificationsServiceProvider.getIfAvailable();
        ExtractedQualificationsProfileDto qualifications = null;
        if (qualService != null) {
            try {
                qualifications = qualService.getQualificationsForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Qualifications extraction not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeSkillCanonicalizationService skillService = skillServiceProvider.getIfAvailable();
        ResumeSkillCanonicalizationProfileDto skills = null;
        if (skillService != null) {
            try {
                skills = skillService.getSkillsForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Skills canonicalization not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeExtractionProvenanceService provenanceService = provenanceServiceProvider.getIfAvailable();
        ResumeProvenanceProfileDto provenance = null;
        if (provenanceService != null) {
            try {
                provenance = provenanceService.getProvenanceForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Provenance details not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        ResumeExtractionStagingService stagingService = stagingServiceProvider.getIfAvailable();
        ResumeStagingProfileDto staging = null;
        if (stagingService != null) {
            try {
                staging = stagingService.getLatestStagingForDocument(principal, documentId);
            } catch (Exception ex) {
                log.debug("Staging review not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        CandidateProfileEnrichmentService enrichmentService = enrichmentServiceProvider.getIfAvailable();
        ProfileEnrichmentOperationDto latestEnrichment = null;
        if (enrichmentService != null) {
            try {
                latestEnrichment = enrichmentService.getLatestEnrichment(principal);
            } catch (Exception ex) {
                log.debug("Profile enrichment details not available: {}", ex.getMessage());
            }
        }

        ResumeVersionService versionService = versionServiceProvider.getIfAvailable();
        List<ResumeVersionDto> versions = new ArrayList<>();
        if (versionService != null) {
            try {
                versions = versionService.listVersionsForResume(principal, documentId);
            } catch (Exception ex) {
                log.debug("Version history not available for doc {}: {}", documentId, ex.getMessage());
            }
        }

        return ResumeIntelligenceDetailDto.builder()
                .resume(resume)
                .latestProcessingJob(latestJob)
                .processingStages(stages)
                .qualityAssessment(qualityAssessment)
                .contact(contact)
                .experience(experience)
                .timeline(timeline)
                .qualifications(qualifications)
                .skills(skills)
                .provenance(provenance)
                .staging(staging)
                .latestEnrichment(latestEnrichment)
                .versions(versions)
                .canRetry(canRetry)
                .build();
    }

    @Override
    @Transactional
    public ResumeProcessingJobDto retryProcessing(UserPrincipal principal, Long documentId) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (documentId == null) {
            throw new BadRequestException("Document ID cannot be null");
        }

        assertDocumentOwnership(principal, documentId);

        ResumeProcessingJobService jobService = jobServiceProvider.getIfAvailable();
        if (jobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not available");
        }

        ResumeProcessingJobDto latestJob = jobService.getLatestJobForDocument(principal, documentId);
        if (latestJob == null) {
            // Initiate a fresh job
            return jobService.createOrGetJob(principal, documentId, "STANDARD_PIPELINE");
        }

        return jobService.retryJob(principal, latestJob.getId());
    }

    private void assertDocumentOwnership(UserPrincipal principal, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found: " + documentId));

        if (doc.getUser() == null || !doc.getUser().getId().equals(principal.getId())) {
            throw new AccessDeniedException("Access denied: You do not own resume document ID " + documentId);
        }
    }
}

