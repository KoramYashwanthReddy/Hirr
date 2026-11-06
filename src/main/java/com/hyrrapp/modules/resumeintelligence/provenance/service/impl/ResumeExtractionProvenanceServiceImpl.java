package com.hyrrapp.modules.resumeintelligence.provenance.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.FieldProvenanceRecordDto;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto;
import com.hyrrapp.modules.resumeintelligence.provenance.engine.ResumeExtractionProvenanceEngine;
import com.hyrrapp.modules.resumeintelligence.provenance.entity.ResumeExtractionProvenanceEntity;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.model.FieldProvenanceRecord;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ProvenanceEvaluationContext;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ResumeProvenanceProfile;
import com.hyrrapp.modules.resumeintelligence.provenance.repository.ResumeExtractionProvenanceRepository;
import com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.ResumeEmploymentTimelineProfileDto;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Slf4j
@Service
public class ResumeExtractionProvenanceServiceImpl implements ResumeExtractionProvenanceService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeVersionService resumeVersionService;
    private final ResumeExtractionProvenanceRepository provenanceRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeExtractionProvenanceEngine provenanceEngine;

    // Upstream services via ObjectProvider
    private final ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider;
    private final ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider;
    private final ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider;
    private final ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider;
    private final ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;
    private final ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;

    private final ObjectMapper objectMapper;

    @Autowired
    public ResumeExtractionProvenanceServiceImpl(
            UserDocumentRepository userDocumentRepository,
            UserRepository userRepository,
            ResumeVersionRepository versionRepository,
            ResumeVersionService resumeVersionService,
            ResumeExtractionProvenanceRepository provenanceRepository,
            ResumeParsingResultRepository parsingResultRepository,
            ResumeExtractionProvenanceEngine provenanceEngine,
            ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider,
            ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider,
            ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider,
            ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider,
            ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider,
            ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider,
            ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider) {
        this.userDocumentRepository = userDocumentRepository;
        this.userRepository = userRepository;
        this.versionRepository = versionRepository;
        this.resumeVersionService = resumeVersionService;
        this.provenanceRepository = provenanceRepository;
        this.parsingResultRepository = parsingResultRepository;
        this.provenanceEngine = provenanceEngine;
        this.textExtractionServiceProvider = textExtractionServiceProvider;
        this.formatCompatibilityServiceProvider = formatCompatibilityServiceProvider;
        this.sectionRecognitionServiceProvider = sectionRecognitionServiceProvider;
        this.contactExtractionServiceProvider = contactExtractionServiceProvider;
        this.experienceExtractionServiceProvider = experienceExtractionServiceProvider;
        this.qualificationsExtractionServiceProvider = qualificationsExtractionServiceProvider;
        this.skillCanonicalizationServiceProvider = skillCanonicalizationServiceProvider;
        this.timelineServiceProvider = timelineServiceProvider;
        this.qualityServiceProvider = qualityServiceProvider;

        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.objectMapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
    }

    @Override
    @Transactional
    public ResumeProvenanceProfileDto traceProvenance(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);
        return executeProvenanceTracing(doc, version, user);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProvenanceProfileDto getProvenanceForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);
        Optional<ResumeExtractionProvenanceEntity> existing = provenanceRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return mapEntityToDto(existing.get());
        }

        return traceProvenance(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeProvenanceProfileDto getProvenanceForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        Optional<ResumeExtractionProvenanceEntity> existing = provenanceRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return mapEntityToDto(existing.get());
        }

        return executeProvenanceTracing(doc, version, user);
    }

    private ResumeProvenanceProfileDto executeProvenanceTracing(UserDocument doc, ResumeVersion version, User user) {
        log.info("Executing extraction provenance tracing for documentId={}, versionId={}", doc.getId(), version.getId());

        // 1. Gather Upstream Context
        ProvenanceEvaluationContext context = gatherEvaluationContext(doc, version, user);

        // 2. Evaluate Provenance
        ResumeProvenanceProfile profile = provenanceEngine.evaluateProvenance(context);

        // 3. Persist Entity
        ResumeExtractionProvenanceEntity entity = provenanceRepository.findByResumeVersionId(version.getId())
                .orElse(ResumeExtractionProvenanceEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setMethodologyVersion(profile.getMethodologyVersion());
        entity.setTotalFieldsCount(profile.getTotalFieldsCount());
        entity.setFieldsWithEvidenceCount(profile.getFieldsWithEvidenceCount());
        entity.setHighConfidenceCount(profile.getHighConfidenceCount());
        entity.setModerateConfidenceCount(profile.getModerateConfidenceCount());
        entity.setLowConfidenceCount(profile.getLowConfidenceCount());
        entity.setUnassessedCount(profile.getUnassessedCount());
        entity.setRequiresReviewCount(profile.getRequiresReviewCount());
        entity.setCoveragePercentage(profile.getCoveragePercentage());
        entity.setAverageConfidenceScore(profile.getAverageConfidenceScore());
        entity.setProvenanceRecordsJson(serializeJson(profile.getFieldRecords()));
        entity.setSummaryStatsJson(serializeJson(profile.getSummaryStats()));
        entity.setDurationMs(profile.getDurationMs());
        entity.setExtractedAt(LocalDateTime.now());

        ResumeExtractionProvenanceEntity saved = provenanceRepository.save(entity);

        // 4. Update ResumeParsingResultEntity if exists
        Optional<ResumeParsingResultEntity> parsingResultOpt = parsingResultRepository.findByResumeVersionId(version.getId());
        if (parsingResultOpt.isPresent()) {
            ResumeParsingResultEntity parsingResult = parsingResultOpt.get();
            if (parsingResult.getStatus() == null || parsingResult.getStatus() == ParsingStatus.PENDING) {
                parsingResult.setStatus(ParsingStatus.PARSED);
                parsingResultRepository.save(parsingResult);
            }
        }

        return mapEntityToDto(saved);
    }

    private ProvenanceEvaluationContext gatherEvaluationContext(UserDocument doc, ResumeVersion version, User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        ProvenanceEvaluationContext.ProvenanceEvaluationContextBuilder builder = ProvenanceEvaluationContext.builder()
                .resumeVersionId(version.getId())
                .documentId(doc.getId())
                .candidateId(user.getId());

        // Text extraction
        DocumentTextExtractionService textService = textExtractionServiceProvider.getIfAvailable();
        if (textService != null) {
            try {
                ExtractionResult textResult = textService.getExtractionResult(principal, doc.getId());
                if (textResult == null) {
                    textResult = textService.extractResumeText(principal, doc.getId());
                }
                if (textResult != null) {
                    builder.normalizedText(textResult.getNormalizedText());
                    ExtractionDiagnostics diag = textResult.getDiagnostics();
                    if (diag != null) {
                        builder.textLength(diag.getNormalizedCharacterCount());
                        builder.wordCount(diag.getWordCount());
                        builder.requiresOcr(diag.isRequiresOcr());
                    } else if (textResult.getNormalizedText() != null) {
                        builder.textLength(textResult.getNormalizedText().length());
                        builder.wordCount(textResult.getNormalizedText().split("\\s+").length);
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed retrieving text extraction for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Layout
        ResumeFormatCompatibilityService layoutService = formatCompatibilityServiceProvider.getIfAvailable();
        if (layoutService != null) {
            try {
                LayoutAdaptationResultDto layout = layoutService.getLayoutForDocument(principal, doc.getId());
                builder.layoutResult(layout);
            } catch (Exception ex) {
                log.debug("Layout service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Section recognition
        ResumeSectionRecognitionService sectionService = sectionRecognitionServiceProvider.getIfAvailable();
        if (sectionService != null) {
            try {
                SectionRecognitionResultDto sec = sectionService.getSectionsForDocument(principal, doc.getId());
                builder.sectionResult(sec);
            } catch (Exception ex) {
                log.debug("Section service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Contact
        ResumeContactExtractionService contactService = contactExtractionServiceProvider.getIfAvailable();
        if (contactService != null) {
            try {
                ExtractedContactProfileDto contact = contactService.getContactForDocument(principal, doc.getId());
                builder.contactProfile(contact);
            } catch (Exception ex) {
                log.debug("Contact service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Experience
        ResumeExperienceExtractionService expService = experienceExtractionServiceProvider.getIfAvailable();
        if (expService != null) {
            try {
                ExtractedExperienceProfileDto exp = expService.getExperienceForDocument(principal, doc.getId());
                builder.experienceProfile(exp);
            } catch (Exception ex) {
                log.debug("Experience service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Qualifications
        ResumeQualificationsExtractionService qualService = qualificationsExtractionServiceProvider.getIfAvailable();
        if (qualService != null) {
            try {
                ExtractedQualificationsProfileDto qual = qualService.getQualificationsForDocument(principal, doc.getId());
                builder.qualificationsProfile(qual);
            } catch (Exception ex) {
                log.debug("Qualifications service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Skills
        ResumeSkillCanonicalizationService skillService = skillCanonicalizationServiceProvider.getIfAvailable();
        if (skillService != null) {
            try {
                ResumeSkillCanonicalizationProfileDto skills = skillService.getSkillsForDocument(principal, doc.getId());
                builder.skillsProfile(skills);
            } catch (Exception ex) {
                log.debug("Skill canonicalization service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Timeline
        ResumeEmploymentTimelineService timelineService = timelineServiceProvider.getIfAvailable();
        if (timelineService != null) {
            try {
                ResumeEmploymentTimelineProfileDto timeline = timelineService.getTimelineForDocument(principal, doc.getId());
                builder.timelineProfile(timeline);
            } catch (Exception ex) {
                log.debug("Timeline service unavailable or skipped: {}", ex.getMessage());
            }
        }

        // Quality
        ResumeQualityAssessmentService qualityService = qualityServiceProvider.getIfAvailable();
        if (qualityService != null) {
            try {
                ResumeQualityAssessmentProfileDto quality = qualityService.getAssessmentForDocument(principal, doc.getId());
                builder.qualityProfile(quality);
            } catch (Exception ex) {
                log.debug("Quality service unavailable or skipped: {}", ex.getMessage());
            }
        }

        return builder.build();
    }

    private void validateScanStatus(UserDocument doc) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                log.warn("Blocked provenance tracing on document ID {} due to security scan status [{}]", doc.getId(), scan);
                throw new BadRequestException("Document " + doc.getId() + " cannot be processed due to security scan status: " + doc.getScanStatus());
            }
        }
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume extraction provenance");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found in repository"));
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with id: " + documentId));

        if (!doc.getUser().getId().equals(user.getId())) {
            log.warn("Access denied: User [{}] attempted to access resume [{}] belonging to [{}]",
                    user.getId(), documentId, doc.getUser().getId());
            throw new AccessDeniedException("You do not have permission to access this resume");
        }

        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new BadRequestException("Resume document is inactive or marked for deletion");
        }

        return doc;
    }

    private String serializeJson(Object object) {
        if (object == null) return "[]";
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception ex) {
            log.warn("Error serializing provenance JSON payload: {}", ex.getMessage());
            return "[]";
        }
    }

    private ResumeProvenanceProfileDto mapEntityToDto(ResumeExtractionProvenanceEntity entity) {
        List<FieldProvenanceRecordDto> records = Collections.emptyList();
        if (entity.getProvenanceRecordsJson() != null && !entity.getProvenanceRecordsJson().isBlank()) {
            try {
                records = objectMapper.readValue(entity.getProvenanceRecordsJson(),
                        new TypeReference<List<FieldProvenanceRecordDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize field provenance records JSON: {}", ex.getMessage());
            }
        }

        Map<String, Object> summaryStats = Collections.emptyMap();
        if (entity.getSummaryStatsJson() != null && !entity.getSummaryStatsJson().isBlank()) {
            try {
                summaryStats = objectMapper.readValue(entity.getSummaryStatsJson(),
                        new TypeReference<Map<String, Object>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize summary stats JSON: {}", ex.getMessage());
            }
        }

        return ResumeProvenanceProfileDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion().getId())
                .documentId(entity.getDocument().getId())
                .candidateId(entity.getCandidate().getId())
                .status(entity.getStatus())
                .methodologyVersion(entity.getMethodologyVersion())
                .totalFieldsCount(entity.getTotalFieldsCount())
                .fieldsWithEvidenceCount(entity.getFieldsWithEvidenceCount())
                .highConfidenceCount(entity.getHighConfidenceCount())
                .moderateConfidenceCount(entity.getModerateConfidenceCount())
                .lowConfidenceCount(entity.getLowConfidenceCount())
                .unassessedCount(entity.getUnassessedCount())
                .requiresReviewCount(entity.getRequiresReviewCount())
                .coveragePercentage(entity.getCoveragePercentage())
                .averageConfidenceScore(entity.getAverageConfidenceScore())
                .fieldRecords(records)
                .summaryStats(summaryStats)
                .durationMs(entity.getDurationMs())
                .extractedAt(entity.getExtractedAt() != null ? entity.getExtractedAt().atZone(ZoneId.systemDefault()).toInstant() : null)
                .build();
    }
}

