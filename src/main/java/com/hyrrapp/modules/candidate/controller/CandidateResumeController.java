package com.hyrrapp.modules.candidate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.dto.ResumeIngestionConfigDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.extraction.dto.ExtractionResultDto;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates")
public class CandidateResumeController {

    private final CandidateResumeService resumeService;

    @Autowired(required = false)
    private DocumentTextExtractionService extractionService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService;

    @Autowired(required = false)
    private ResumeFormatCompatibilityService formatCompatibilityService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService sectionRecognitionService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService contactExtractionService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService experienceExtractionService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService qualificationsExtractionService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService skillCanonicalizationService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService timelineService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService qualityAssessmentService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService extractionProvenanceService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService processingJobService;

    public void setResumeVersionService(com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService) {
        this.resumeVersionService = resumeVersionService;
    }

    public void setFormatCompatibilityService(ResumeFormatCompatibilityService formatCompatibilityService) {
        this.formatCompatibilityService = formatCompatibilityService;
    }

    public void setSectionRecognitionService(com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService sectionRecognitionService) {
        this.sectionRecognitionService = sectionRecognitionService;
    }

    public void setContactExtractionService(com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService contactExtractionService) {
        this.contactExtractionService = contactExtractionService;
    }

    public void setExperienceExtractionService(com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService experienceExtractionService) {
        this.experienceExtractionService = experienceExtractionService;
    }

    public void setQualificationsExtractionService(com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService qualificationsExtractionService) {
        this.qualificationsExtractionService = qualificationsExtractionService;
    }

    public void setSkillCanonicalizationService(com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService skillCanonicalizationService) {
        this.skillCanonicalizationService = skillCanonicalizationService;
    }

    public void setTimelineService(com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService timelineService) {
        this.timelineService = timelineService;
    }

    public void setQualityAssessmentService(com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService qualityAssessmentService) {
        this.qualityAssessmentService = qualityAssessmentService;
    }

    public void setExtractionProvenanceService(com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService extractionProvenanceService) {
        this.extractionProvenanceService = extractionProvenanceService;
    }

    public void setProcessingJobService(com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService processingJobService) {
        this.processingJobService = processingJobService;
    }

    @Autowired
    public CandidateResumeController(CandidateResumeService resumeService) {
        this.resumeService = resumeService;
    }

    public CandidateResumeController(CandidateResumeService resumeService, DocumentTextExtractionService extractionService) {
        this.resumeService = resumeService;
        this.extractionService = extractionService;
    }

    public CandidateResumeController(CandidateResumeService resumeService,
                                     DocumentTextExtractionService extractionService,
                                     com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService) {
        this.resumeService = resumeService;
        this.extractionService = extractionService;
        this.resumeVersionService = resumeVersionService;
    }

    @PostMapping("/me/resumes/{id}/extract")
    public ResponseEntity<ApiResponse<ExtractionResultDto>> extractResumeText(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (extractionService == null) {
            throw new BadRequestException("Document extraction service is not configured");
        }
        ExtractionResult result = extractionService.extractResumeText(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume text extracted and normalized successfully", ExtractionResultDto.fromResult(result)));
    }

    @GetMapping("/me/resumes/{id}/extraction")
    public ResponseEntity<ApiResponse<ExtractionResultDto>> getResumeExtraction(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (extractionService == null) {
            throw new BadRequestException("Document extraction service is not configured");
        }
        ExtractionResult result = extractionService.getExtractionResult(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume extraction result retrieved successfully", ExtractionResultDto.fromResult(result)));
    }

    @GetMapping(value = "/me/resumes/{id}/normalized-text", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> getNormalizedResumeText(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (extractionService == null) {
            throw new BadRequestException("Document extraction service is not configured");
        }
        String text = extractionService.getNormalizedText(userPrincipal, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/plain; charset=utf-8"))
                .header("X-Content-Type-Options", "nosniff")
                .body(text);
    }

    @GetMapping("/me/resumes/{id}/layout")
    public ResponseEntity<ApiResponse<LayoutAdaptationResultDto>> getResumeLayout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (formatCompatibilityService == null) {
            throw new BadRequestException("Resume layout adaptation service is not configured");
        }
        LayoutAdaptationResultDto result = formatCompatibilityService.getLayoutForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume layout adaptation retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/layout")
    public ResponseEntity<ApiResponse<LayoutAdaptationResultDto>> getResumeVersionLayout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (formatCompatibilityService == null) {
            throw new BadRequestException("Resume layout adaptation service is not configured");
        }
        LayoutAdaptationResultDto result = formatCompatibilityService.getLayoutForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version layout adaptation retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/adapt-layout")
    public ResponseEntity<ApiResponse<LayoutAdaptationResultDto>> adaptResumeLayout(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (formatCompatibilityService == null) {
            throw new BadRequestException("Resume layout adaptation service is not configured");
        }
        LayoutAdaptationResultDto result = formatCompatibilityService.adaptLayout(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume layout adapted and linearized successfully", result));
    }

    @GetMapping("/me/resumes/{id}/sections")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto>> getResumeSections(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (sectionRecognitionService == null) {
            throw new BadRequestException("Resume section recognition service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto result =
                sectionRecognitionService.getSectionsForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume sections retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/sections")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto>> getResumeVersionSections(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (sectionRecognitionService == null) {
            throw new BadRequestException("Resume section recognition service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto result =
                sectionRecognitionService.getSectionsForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version sections retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/recognize-sections")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto>> recognizeResumeSections(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (sectionRecognitionService == null) {
            throw new BadRequestException("Resume section recognition service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto result =
                sectionRecognitionService.recognizeSections(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume sections recognized successfully", result));
    }

    @GetMapping("/me/resumes/{id}/contact")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto>> getResumeContact(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (contactExtractionService == null) {
            throw new BadRequestException("Resume contact extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto result =
                contactExtractionService.getContactForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume contact information retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/contact")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto>> getResumeVersionContact(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (contactExtractionService == null) {
            throw new BadRequestException("Resume contact extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto result =
                contactExtractionService.getContactForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version contact information retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/extract-contact")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto>> extractResumeContact(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (contactExtractionService == null) {
            throw new BadRequestException("Resume contact extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto result =
                contactExtractionService.extractContact(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Candidate contact information extracted successfully", result));
    }

    @GetMapping("/me/resumes/{id}/experience")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto>> getResumeExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (experienceExtractionService == null) {
            throw new BadRequestException("Resume employment extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto result =
                experienceExtractionService.getExperienceForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume employment history retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/experience")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto>> getResumeVersionExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (experienceExtractionService == null) {
            throw new BadRequestException("Resume employment extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto result =
                experienceExtractionService.getExperienceForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version employment history retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/extract-experience")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto>> extractResumeExperience(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (experienceExtractionService == null) {
            throw new BadRequestException("Resume employment extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto result =
                experienceExtractionService.extractExperience(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Candidate employment history extracted successfully", result));
    }

    @GetMapping("/me/resumes/{id}/qualifications")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto>> getResumeQualifications(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (qualificationsExtractionService == null) {
            throw new BadRequestException("Resume qualifications extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto result =
                qualificationsExtractionService.getQualificationsForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume qualifications retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/qualifications")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto>> getResumeVersionQualifications(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (qualificationsExtractionService == null) {
            throw new BadRequestException("Resume qualifications extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto result =
                qualificationsExtractionService.getQualificationsForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version qualifications retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/extract-qualifications")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto>> extractResumeQualifications(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (qualificationsExtractionService == null) {
            throw new BadRequestException("Resume qualifications extraction service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto result =
                qualificationsExtractionService.extractQualifications(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Candidate qualifications extracted successfully", result));
    }

    @GetMapping("/me/resumes/{id}/skills")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto>> getResumeSkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (skillCanonicalizationService == null) {
            throw new BadRequestException("Resume skill canonicalization service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto result =
                skillCanonicalizationService.getSkillsForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume skills canonicalized successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/skills")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto>> getResumeVersionSkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (skillCanonicalizationService == null) {
            throw new BadRequestException("Resume skill canonicalization service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto result =
                skillCanonicalizationService.getSkillsForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version skills retrieved successfully", result));
    }

    @PostMapping("/me/resumes/{id}/canonicalize-skills")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto>> canonicalizeResumeSkills(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (skillCanonicalizationService == null) {
            throw new BadRequestException("Resume skill canonicalization service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto result =
                skillCanonicalizationService.canonicalizeSkills(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Candidate skills canonicalized successfully", result));
    }

    @GetMapping("/me/resumes/{id}/timeline")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto>> getResumeTimeline(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (timelineService == null) {
            throw new BadRequestException("Resume employment timeline service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto result =
                timelineService.getTimelineForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume employment timeline retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/timeline")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto>> getResumeVersionTimeline(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (timelineService == null) {
            throw new BadRequestException("Resume employment timeline service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto result =
                timelineService.getTimelineForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version employment timeline retrieved successfully", result));
    }

    @PostMapping({"/me/resumes/{id}/timeline/calculate", "/me/resumes/{id}/calculate-timeline"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto>> calculateResumeTimeline(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (timelineService == null) {
            throw new BadRequestException("Resume employment timeline service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto result =
                timelineService.calculateTimeline(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Employment timeline calculated successfully", result));
    }

    @GetMapping({"/me/resumes/{id}/quality-assessment", "/me/resumes/{id}/quality"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto>> getResumeQualityAssessment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (qualityAssessmentService == null) {
            throw new BadRequestException("Resume quality assessment service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto result =
                qualityAssessmentService.getAssessmentForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume quality assessment retrieved successfully", result));
    }

    @GetMapping({"/me/resumes/{id}/versions/{versionNumber}/quality-assessment", "/me/resumes/{id}/versions/{versionNumber}/quality"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto>> getResumeVersionQualityAssessment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (qualityAssessmentService == null) {
            throw new BadRequestException("Resume quality assessment service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto result =
                qualityAssessmentService.getAssessmentForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version quality assessment retrieved successfully", result));
    }

    @PostMapping({"/me/resumes/{id}/quality-assessment/recalculate", "/me/resumes/{id}/assess-quality", "/me/resumes/{id}/calculate-quality"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto>> assessResumeQuality(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (qualityAssessmentService == null) {
            throw new BadRequestException("Resume quality assessment service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto result =
                qualityAssessmentService.assessQuality(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume quality assessment calculated successfully", result));
    }

    @GetMapping({"/me/resumes/{id}/provenance", "/me/resumes/{id}/evidence"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto>> getResumeExtractionProvenance(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (extractionProvenanceService == null) {
            throw new BadRequestException("Resume extraction provenance service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto result =
                extractionProvenanceService.getProvenanceForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume extraction provenance retrieved successfully", result));
    }

    @GetMapping({"/me/resumes/{id}/versions/{versionNumber}/provenance", "/me/resumes/{id}/versions/{versionNumber}/evidence"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto>> getResumeVersionExtractionProvenance(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (extractionProvenanceService == null) {
            throw new BadRequestException("Resume extraction provenance service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto result =
                extractionProvenanceService.getProvenanceForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version extraction provenance retrieved successfully", result));
    }

    @PostMapping({"/me/resumes/{id}/provenance/recalculate", "/me/resumes/{id}/trace-provenance", "/me/resumes/{id}/trace-evidence"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto>> traceResumeExtractionProvenance(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (extractionProvenanceService == null) {
            throw new BadRequestException("Resume extraction provenance service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto result =
                extractionProvenanceService.traceProvenance(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume extraction provenance traced successfully", result));
    }

    @PostMapping({"/me/resumes/{id}/processing-jobs", "/me/resumes/{id}/start-processing"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto>> startResumeProcessingJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(value = "workflowType", required = false, defaultValue = "STANDARD_PIPELINE") String workflowType) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto result =
                processingJobService.createOrGetJob(userPrincipal, id, workflowType);
        return ResponseEntity.ok(ApiResponse.success("Resume processing job initiated successfully", result));
    }

    @GetMapping({"/me/resumes/{id}/processing-job", "/me/resumes/{id}/latest-processing-job"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto>> getLatestResumeProcessingJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto result =
                processingJobService.getLatestJobForDocument(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Latest resume processing job retrieved successfully", result));
    }

    @GetMapping("/me/processing-jobs/{jobId}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto>> getResumeProcessingJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto result =
                processingJobService.getJobById(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing job retrieved successfully", result));
    }

    @GetMapping("/me/processing-jobs/{jobId}/stages")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto>>> getResumeProcessingStages(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        List<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto> result =
                processingJobService.getStagesForJob(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing stages retrieved successfully", result));
    }

    @GetMapping("/me/processing-jobs/{jobId}/attempts")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingAttemptDto>>> getResumeProcessingAttempts(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        List<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingAttemptDto> result =
                processingJobService.getAttemptsForJob(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing attempts retrieved successfully", result));
    }

    @PostMapping("/me/processing-jobs/{jobId}/retry")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto>> retryResumeProcessingJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto result =
                processingJobService.retryJob(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing job retry scheduled successfully", result));
    }

    @PostMapping("/me/processing-jobs/{jobId}/cancel")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto>> cancelResumeProcessingJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {
        if (processingJobService == null) {
            throw new BadRequestException("Resume processing orchestration service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto result =
                processingJobService.cancelJob(userPrincipal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Resume processing job cancelled successfully", result));
    }

    @GetMapping("/resumes/config")
    public ResponseEntity<ApiResponse<ResumeIngestionConfigDto>> getIngestionConfig() {
        ResumeIngestionConfigDto config = resumeService.getIngestionConfig();
        return ResponseEntity.ok(ApiResponse.success("Resume ingestion configuration retrieved successfully", config));
    }

    @PostMapping(value = "/me/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CandidateResumeDto>> uploadResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "isPrimary", required = false, defaultValue = "false") Boolean isPrimary) {
        CandidateResumeDto result = resumeService.uploadResume(userPrincipal, file, description, isPrimary);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Resume uploaded successfully", result));
    }

    @PostMapping(value = "/me/resumes/{id}/version", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CandidateResumeDto>> uploadResumeVersion(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description) {
        CandidateResumeDto result = resumeService.uploadResumeVersion(userPrincipal, id, file, description);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("New resume version uploaded successfully", result));
    }

    @GetMapping("/me/resumes")
    public ResponseEntity<ApiResponse<List<CandidateResumeDto>>> listResumes(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateResumeDto> list = resumeService.listResumes(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Resumes retrieved successfully", list));
    }

    @GetMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<CandidateResumeDto>> getResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto result = resumeService.getResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume metadata retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions")
    public ResponseEntity<ApiResponse<?>> getResumeVersions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (resumeVersionService != null) {
            List<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto> versions = resumeVersionService.listVersionsForResume(userPrincipal, id);
            return ResponseEntity.ok(ApiResponse.success("Resume version history retrieved successfully", versions));
        }
        List<CandidateResumeDto> versions = resumeService.getResumeVersions(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume version history retrieved successfully", versions));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto>> getResumeVersionByNumber(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (resumeVersionService == null) {
            throw new BadRequestException("Resume versioning service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto version = resumeVersionService.getVersionByNumber(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Resume version metadata retrieved successfully", version));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/extraction")
    public ResponseEntity<ApiResponse<ExtractionResultDto>> getExtractionForVersion(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (resumeVersionService == null) {
            throw new BadRequestException("Resume versioning service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity entity =
                resumeVersionService.getExtractionForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Extraction result retrieved for version " + versionNumber, ExtractionResultDto.fromEntity(entity)));
    }

    @GetMapping("/me/resumes/{id}/versions/{versionNumber}/parsing-result")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto>> getParsingResultForVersion(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Integer versionNumber) {
        if (resumeVersionService == null) {
            throw new BadRequestException("Resume versioning service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto parsingDto =
                resumeVersionService.getParsingResultForVersion(userPrincipal, id, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Parsing result retrieved for version " + versionNumber, parsingDto));
    }

    @PostMapping(value = "/me/resumes/{id}/replace", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeReplacementResponseDto>> replaceResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description) {
        if (resumeVersionService == null) {
            throw new BadRequestException("Resume versioning service is not configured");
        }
        com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeReplacementResponseDto result =
                resumeVersionService.replaceResume(userPrincipal, id, file, description);
        HttpStatus status = result.isDuplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(ApiResponse.success(result.getMessage(), result));
    }

    @GetMapping("/me/resumes/{id}/audits")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionAuditDto>>> getResumeVersionAudits(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        if (resumeVersionService == null) {
            throw new BadRequestException("Resume versioning service is not configured");
        }
        List<com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionAuditDto> audits =
                resumeVersionService.getVersionAudits(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume version audit trail retrieved successfully", audits));
    }

    @PutMapping("/me/resumes/{id}/default")
    public ResponseEntity<ApiResponse<Void>> setDefaultResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        resumeService.setDefaultResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Default resume updated successfully", null));
    }

    @DeleteMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        resumeService.deactivateOrDeleteResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume deactivated successfully", null));
    }

    @GetMapping("/me/resumes/{id}/download")
    public ResponseEntity<byte[]> downloadMyResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto meta = resumeService.getResume(userPrincipal, id);
        byte[] content = resumeService.downloadResume(userPrincipal, id);

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "resume.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/pdf"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @GetMapping("/me/resumes/{id}/preview")
    public ResponseEntity<byte[]> previewMyResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto meta = resumeService.getResume(userPrincipal, id);
        byte[] content = resumeService.previewResume(userPrincipal, id);

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "resume.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/pdf"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeFilename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }

    @PatchMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<CandidateResumeDto>> updateResumeMetadata(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.candidate.dto.CandidateResumeUpdateRequest request) {
        String originalFilename = request != null ? request.getOriginalFilename() : null;
        String description = request != null ? request.getDescription() : null;
        CandidateResumeDto updated = resumeService.updateResumeMetadata(userPrincipal, id, originalFilename, description);
        return ResponseEntity.ok(ApiResponse.success("Resume updated successfully", updated));
    }

    @PostMapping("/me/resumes/{id}/share")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> createShareToken(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(value = "durationMinutes", required = false, defaultValue = "60") int durationMinutes) {
        String token = resumeService.generateShareToken(userPrincipal, id, durationMinutes);
        String shareUri = "/api/v1/candidates/resumes/shared/" + token;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Share link generated successfully", java.util.Map.of(
                "token", token,
                "shareUri", shareUri,
                "expiresInMinutes", durationMinutes
        )));
    }

    @DeleteMapping("/me/resumes/{id}/share/{token}")
    public ResponseEntity<ApiResponse<Void>> revokeShareToken(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable String token) {
        resumeService.revokeShareToken(userPrincipal, id, token);
        return ResponseEntity.ok(ApiResponse.success("Share token revoked successfully", null));
    }

    @GetMapping("/resumes/shared/{token}")
    public ResponseEntity<byte[]> viewSharedResume(@PathVariable String token) {
        byte[] content = resumeService.getSharedResumeContent(token);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"shared_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }

    @GetMapping("/applications/{applicationId}/resumes/{id}/download")
    public ResponseEntity<byte[]> downloadApplicationResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long applicationId,
            @PathVariable Long id) {
        byte[] content = resumeService.downloadApplicationResume(userPrincipal, applicationId, id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"application_" + applicationId + "_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @GetMapping("/applications/{applicationId}/resumes/{id}/preview")
    public ResponseEntity<byte[]> previewApplicationResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long applicationId,
            @PathVariable Long id) {
        byte[] content = resumeService.previewApplicationResume(userPrincipal, applicationId, id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"application_" + applicationId + "_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }
}
