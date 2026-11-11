package com.hyrrapp.modules.resumeintelligence.quality.service.impl;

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
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.CategoryAssessmentResultDto;
import com.hyrrapp.modules.resumeintelligence.quality.dto.QualityIssueDto;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.engine.ResumeQualityAssessmentEngine;
import com.hyrrapp.modules.resumeintelligence.quality.entity.ResumeQualityAssessmentEntity;
import com.hyrrapp.modules.resumeintelligence.quality.model.CategoryAssessmentResult;
import com.hyrrapp.modules.resumeintelligence.quality.model.QualityIssue;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentContext;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentProfile;
import com.hyrrapp.modules.resumeintelligence.quality.repository.ResumeQualityAssessmentRepository;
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
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ResumeQualityAssessmentServiceImpl implements ResumeQualityAssessmentService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeVersionService resumeVersionService;
    private final ResumeQualityAssessmentRepository qualityAssessmentRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeQualityAssessmentEngine qualityEngine;

    // Upstream services (injected via ObjectProvider for modular isolation and graceful degradation)
    private final ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider;
    private final ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider;
    private final ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider;
    private final ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider;
    private final ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Autowired
    public ResumeQualityAssessmentServiceImpl(
            UserDocumentRepository userDocumentRepository,
            UserRepository userRepository,
            ResumeVersionRepository versionRepository,
            ResumeVersionService resumeVersionService,
            ResumeQualityAssessmentRepository qualityAssessmentRepository,
            ResumeParsingResultRepository parsingResultRepository,
            ResumeQualityAssessmentEngine qualityEngine,
            ObjectProvider<DocumentTextExtractionService> textExtractionServiceProvider,
            ObjectProvider<ResumeFormatCompatibilityService> formatCompatibilityServiceProvider,
            ObjectProvider<ResumeSectionRecognitionService> sectionRecognitionServiceProvider,
            ObjectProvider<ResumeContactExtractionService> contactExtractionServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceExtractionServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsExtractionServiceProvider,
            ObjectProvider<ResumeSkillCanonicalizationService> skillCanonicalizationServiceProvider,
            ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider) {
        this.userDocumentRepository = userDocumentRepository;
        this.userRepository = userRepository;
        this.versionRepository = versionRepository;
        this.resumeVersionService = resumeVersionService;
        this.qualityAssessmentRepository = qualityAssessmentRepository;
        this.parsingResultRepository = parsingResultRepository;
        this.qualityEngine = qualityEngine;
        this.textExtractionServiceProvider = textExtractionServiceProvider;
        this.formatCompatibilityServiceProvider = formatCompatibilityServiceProvider;
        this.sectionRecognitionServiceProvider = sectionRecognitionServiceProvider;
        this.contactExtractionServiceProvider = contactExtractionServiceProvider;
        this.experienceExtractionServiceProvider = experienceExtractionServiceProvider;
        this.qualificationsExtractionServiceProvider = qualificationsExtractionServiceProvider;
        this.skillCanonicalizationServiceProvider = skillCanonicalizationServiceProvider;
        this.timelineServiceProvider = timelineServiceProvider;
    }

    @Override
    @Transactional(noRollbackFor = { Exception.class })
    public ResumeQualityAssessmentProfileDto assessQuality(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        // Security scan verification
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // 1. Build evaluation context from all available upstream modules
        ResumeQualityAssessmentContext context = buildAssessmentContext(principal, doc, user, version);

        // 2. Run deterministic rule-based evaluation engine
        ResumeQualityAssessmentProfile profile = qualityEngine.evaluateQuality(context);

        // 3. Persist entity
        ResumeQualityAssessmentEntity entity = qualityAssessmentRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeQualityAssessmentEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setOverallScore(profile.getOverallScore());
        entity.setRuleSetVersion(profile.getRuleSetVersion() != null ? profile.getRuleSetVersion() : "v1.0");
        entity.setPassedRulesCount(profile.getPassedRulesCount());
        entity.setFailedRulesCount(profile.getFailedRulesCount());
        entity.setSkippedRulesCount(profile.getSkippedRulesCount());
        entity.setTotalIssuesCount(profile.getTotalIssuesCount());
        entity.setCriticalIssuesCount(profile.getCriticalIssuesCount());
        entity.setErrorIssuesCount(profile.getErrorIssuesCount());
        entity.setWarningIssuesCount(profile.getWarningIssuesCount());
        entity.setInfoIssuesCount(profile.getInfoIssuesCount());

        List<CategoryAssessmentResultDto> categoryDtos = mapCategoryResultsToDto(profile.getCategoryResults());
        List<QualityIssueDto> issueDtos = mapIssuesToDto(profile.getIssues());

        entity.setCategoryResultsJson(serializeJson(categoryDtos));
        entity.setIssuesJson(serializeJson(issueDtos));
        entity.setRecommendationsJson(serializeJson(profile.getRecommendations()));
        entity.setDurationMs(profile.getDurationMs());
        entity.setCalculatedAt(LocalDateTime.now());

        ResumeQualityAssessmentEntity saved = qualityAssessmentRepository.save(entity);

        // 4. Synchronize parsing result status
        syncWithParsingResult(version, user, saved);

        return mapEntityToDto(saved);
    }

    @Override
    @Transactional(noRollbackFor = { Exception.class })
    public ResumeQualityAssessmentProfileDto getAssessmentForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeQualityAssessmentEntity> entityOpt = qualityAssessmentRepository.findByResumeVersionId(version.getId());
        if (entityOpt.isPresent()) {
            return mapEntityToDto(entityOpt.get());
        }

        // On-demand assessment if not yet evaluated
        log.info("Quality assessment not found for document {}, calculating on demand", documentId);
        return assessQuality(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeQualityAssessmentProfileDto getAssessmentForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeQualityAssessmentEntity entity = qualityAssessmentRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Quality assessment has not yet been calculated for version: " + versionNumber));

        return mapEntityToDto(entity);
    }

    private ResumeQualityAssessmentContext buildAssessmentContext(
            UserPrincipal principal,
            UserDocument doc,
            User user,
            ResumeVersion version) {

        ResumeQualityAssessmentContext.ResumeQualityAssessmentContextBuilder ctx = ResumeQualityAssessmentContext.builder()
                .resumeVersionId(version.getId())
                .documentId(doc.getId())
                .candidateId(user.getId());

        // Module 03: Text Extraction
        DocumentTextExtractionService extractionService = textExtractionServiceProvider.getIfAvailable();
        if (extractionService != null) {
            try {
                ExtractionResult result = extractionService.getExtractionResult(principal, doc.getId());
                if (result == null) {
                    result = extractionService.extractResumeText(principal, doc.getId());
                }
                if (result != null) {
                    ctx.normalizedText(result.getNormalizedText());
                    ExtractionDiagnostics diag = result.getDiagnostics();
                    if (diag != null) {
                        ctx.textLength(diag.getNormalizedCharacterCount());
                        ctx.wordCount(diag.getWordCount());
                        ctx.requiresOcr(diag.isRequiresOcr());
                    } else if (result.getNormalizedText() != null) {
                        ctx.textLength(result.getNormalizedText().length());
                        ctx.wordCount(result.getNormalizedText().split("\\s+").length);
                    }
                }
            } catch (Exception ex) {
                log.info("Text extraction result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 05: Layout Adaptation
        ResumeFormatCompatibilityService formatService = formatCompatibilityServiceProvider.getIfAvailable();
        if (formatService != null) {
            try {
                LayoutAdaptationResultDto layout = formatService.getLayoutForDocument(principal, doc.getId());
                ctx.layoutResult(layout);
            } catch (Exception ex) {
                log.info("Layout adaptation result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 06: Section Recognition
        ResumeSectionRecognitionService sectionService = sectionRecognitionServiceProvider.getIfAvailable();
        if (sectionService != null) {
            try {
                SectionRecognitionResultDto sections = sectionService.getSectionsForDocument(principal, doc.getId());
                ctx.sectionResult(sections);
            } catch (Exception ex) {
                log.info("Section recognition result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 07: Contact Extraction
        ResumeContactExtractionService contactService = contactExtractionServiceProvider.getIfAvailable();
        if (contactService != null) {
            try {
                ExtractedContactProfileDto contact = contactService.getContactForDocument(principal, doc.getId());
                ctx.contactProfile(contact);
            } catch (Exception ex) {
                log.info("Contact extraction result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 08: Experience Extraction
        ResumeExperienceExtractionService experienceService = experienceExtractionServiceProvider.getIfAvailable();
        if (experienceService != null) {
            try {
                ExtractedExperienceProfileDto experience = experienceService.getExperienceForDocument(principal, doc.getId());
                ctx.experienceProfile(experience);
            } catch (Exception ex) {
                log.info("Experience extraction result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 09: Qualifications Extraction
        ResumeQualificationsExtractionService qualService = qualificationsExtractionServiceProvider.getIfAvailable();
        if (qualService != null) {
            try {
                ExtractedQualificationsProfileDto qual = qualService.getQualificationsForDocument(principal, doc.getId());
                ctx.qualificationsProfile(qual);
            } catch (Exception ex) {
                log.info("Qualifications extraction result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 10: Skill Canonicalization
        ResumeSkillCanonicalizationService skillService = skillCanonicalizationServiceProvider.getIfAvailable();
        if (skillService != null) {
            try {
                ResumeSkillCanonicalizationProfileDto skills = skillService.getSkillsForDocument(principal, doc.getId());
                ctx.skillsProfile(skills);
            } catch (Exception ex) {
                log.info("Skill canonicalization result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Module 11: Timeline Service
        ResumeEmploymentTimelineService timelineService = timelineServiceProvider.getIfAvailable();
        if (timelineService != null) {
            try {
                ResumeEmploymentTimelineProfileDto timeline = timelineService.getTimelineForDocument(principal, doc.getId());
                ctx.timelineProfile(timeline);
            } catch (Exception ex) {
                log.info("Employment timeline result not available for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        return ctx.build();
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeQualityAssessmentEntity entity) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            if (parsing.getStatus() == null || parsing.getStatus() == ParsingStatus.PENDING) {
                parsing.setStatus(entity.getOverallScore() >= 50 ? ParsingStatus.PARSED : ParsingStatus.PARTIAL);
            }
            parsing.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to synchronize parsing result with quality assessment for version {}: {}",
                    version.getId(), ex.getMessage());
        }
    }

    private void validateScanStatus(UserDocument doc) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                log.warn("Blocked quality assessment on document ID {} due to security scan status [{}]", doc.getId(), scan);
                throw new BadRequestException("Document " + doc.getId() + " cannot be processed due to security scan status: " + doc.getScanStatus());
            }
        }
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume quality assessment");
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
            log.warn("Error serializing quality assessment JSON payload: {}", ex.getMessage());
            return "[]";
        }
    }

    private ResumeQualityAssessmentProfileDto mapEntityToDto(ResumeQualityAssessmentEntity entity) {
        List<CategoryAssessmentResultDto> categories = Collections.emptyList();
        if (entity.getCategoryResultsJson() != null && !entity.getCategoryResultsJson().isBlank()) {
            try {
                categories = objectMapper.readValue(entity.getCategoryResultsJson(),
                        new TypeReference<List<CategoryAssessmentResultDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize category results JSON: {}", ex.getMessage());
            }
        }

        List<QualityIssueDto> issues = Collections.emptyList();
        if (entity.getIssuesJson() != null && !entity.getIssuesJson().isBlank()) {
            try {
                issues = objectMapper.readValue(entity.getIssuesJson(),
                        new TypeReference<List<QualityIssueDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize issues JSON: {}", ex.getMessage());
            }
        }

        List<String> recommendations = Collections.emptyList();
        if (entity.getRecommendationsJson() != null && !entity.getRecommendationsJson().isBlank()) {
            try {
                recommendations = objectMapper.readValue(entity.getRecommendationsJson(),
                        new TypeReference<List<String>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize recommendations JSON: {}", ex.getMessage());
            }
        }

        return ResumeQualityAssessmentProfileDto.builder()
                .resumeVersionId(entity.getResumeVersion().getId())
                .documentId(entity.getDocument().getId())
                .candidateId(entity.getCandidate().getId())
                .overallScore(entity.getOverallScore())
                .status(entity.getStatus())
                .statusDisplayName(entity.getStatus() != null ? entity.getStatus().name() : null)
                .ruleSetVersion(entity.getRuleSetVersion())
                .categoryResults(categories)
                .issues(issues)
                .recommendations(recommendations)
                .passedRulesCount(entity.getPassedRulesCount())
                .failedRulesCount(entity.getFailedRulesCount())
                .skippedRulesCount(entity.getSkippedRulesCount())
                .totalIssuesCount(entity.getTotalIssuesCount())
                .criticalIssuesCount(entity.getCriticalIssuesCount())
                .errorIssuesCount(entity.getErrorIssuesCount())
                .warningIssuesCount(entity.getWarningIssuesCount())
                .infoIssuesCount(entity.getInfoIssuesCount())
                .calculatedAt(entity.getCalculatedAt())
                .durationMs(entity.getDurationMs())
                .build();
    }

    private List<CategoryAssessmentResultDto> mapCategoryResultsToDto(List<CategoryAssessmentResult> results) {
        if (results == null) return Collections.emptyList();
        return results.stream().map(cat -> CategoryAssessmentResultDto.builder()
                .category(cat.getCategory())
                .categoryName(cat.getCategory() != null ? cat.getCategory().getDisplayName() : null)
                .status(cat.getStatus())
                .statusDisplayName(cat.getStatus() != null ? cat.getStatus().getDisplayName() : null)
                .score(cat.getScore())
                .maxScore(cat.getMaxScore())
                .passedRulesCount(cat.getPassedRulesCount())
                .failedRulesCount(cat.getFailedRulesCount())
                .skippedRulesCount(cat.getSkippedRulesCount())
                .issuesCount(cat.getIssuesCount())
                .issues(mapIssuesToDto(cat.getIssues()))
                .summary(cat.getSummary())
                .build()).collect(Collectors.toList());
    }

    private List<QualityIssueDto> mapIssuesToDto(List<QualityIssue> issues) {
        if (issues == null) return Collections.emptyList();
        return issues.stream().map(issue -> QualityIssueDto.builder()
                .ruleCode(issue.getRuleCode())
                .category(issue.getCategory())
                .categoryDisplayName(issue.getCategory() != null ? issue.getCategory().getDisplayName() : null)
                .severity(issue.getSeverity())
                .title(issue.getTitle())
                .message(issue.getMessage())
                .recommendation(issue.getRecommendation())
                .affectedSection(issue.getAffectedSection())
                .affectedRecordId(issue.getAffectedRecordId())
                .userActionable(issue.isUserActionable())
                .build()).collect(Collectors.toList());
    }
}

