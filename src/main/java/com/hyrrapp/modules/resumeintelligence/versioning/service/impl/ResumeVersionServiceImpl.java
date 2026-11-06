package com.hyrrapp.modules.resumeintelligence.versioning.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.layout.entity.ResumeLayoutAdaptationEntity;
import com.hyrrapp.modules.resumeintelligence.layout.repository.ResumeLayoutAdaptationRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeReplacementResponseDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionAuditDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersionAuditEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.AuditAction;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionAuditRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeVersionServiceImpl implements ResumeVersionService {

    private final ResumeVersionRepository versionRepository;
    private final ResumeExtractionResultRepository extractionResultRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeVersionAuditRepository auditRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ObjectProvider<CandidateResumeService> candidateResumeServiceProvider;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    @Autowired(required = false)
    private ObjectProvider<ResumeLayoutAdaptationRepository> layoutAdaptationRepositoryProvider;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.section.repository.ResumeSectionRecognitionRepository> sectionRecognitionRepositoryProvider;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository> contactExtractionRepositoryProvider;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.experience.repository.ResumeExperienceExtractionRepository> experienceExtractionRepositoryProvider;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.qualifications.repository.ResumeQualificationExtractionRepository> qualificationExtractionRepositoryProvider;

    @Autowired(required = false)
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.skills.repository.ResumeSkillCanonicalizationRepository> skillCanonicalizationRepositoryProvider;

    @Override
    @Transactional
    public ResumeVersion createInitialVersion(User candidate, UserDocument document, String fileChecksum, String description) {
        if (candidate == null || document == null) {
            throw new IllegalArgumentException("Candidate and document must not be null");
        }

        // Unset any previous current versions for this root document
        versionRepository.unsetCurrentForRootDocument(document.getId());

        ResumeVersion version = ResumeVersion.builder()
                .candidate(candidate)
                .document(document)
                .rootDocumentId(document.getId())
                .versionNumber(1)
                .current(true)
                .fileChecksum(fileChecksum != null ? fileChecksum : document.getFileChecksum())
                .fileName(document.getOriginalFilename())
                .fileSize(document.getFileSize())
                .mimeType(document.getMimeType())
                .storageReference(document.getStorageReference())
                .processingStatus(ProcessingStatus.PENDING)
                .provenanceType(ProvenanceType.INITIAL_UPLOAD)
                .changeSummary(description != null ? description : "Initial resume upload")
                .build();

        ResumeVersion saved = versionRepository.save(version);

        recordAudit(saved.getId(), document.getId(), candidate.getId(), candidate.getId(),
                AuditAction.VERSION_CREATED, "Created initial resume version 1");

        return saved;
    }

    @Override
    @Transactional
    public ResumeVersion createNextVersion(User candidate, Long parentDocumentId, UserDocument newDoc,
                                           String fileChecksum, String description, ProvenanceType provenanceType) {
        if (candidate == null || newDoc == null || parentDocumentId == null) {
            throw new IllegalArgumentException("Candidate, parentDocumentId, and newDoc must not be null");
        }

        UserDocument parentDoc = userDocumentRepository.findById(parentDocumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent document not found: " + parentDocumentId));

        Long rootDocId = parentDoc.getParentDocumentId() != null ? parentDoc.getParentDocumentId() : parentDoc.getId();

        // Ensure parent has a ResumeVersion record
        ResumeVersion parentVersion = getOrCreateVersionForDocument(candidate, parentDoc);

        // Find current maximum version number for this root sequence
        Integer maxVersion = versionRepository.findMaxVersionNumberByRootDocumentId(rootDocId);
        int nextVersionNumber = (maxVersion != null ? maxVersion : 1) + 1;

        // Atomically unset existing current version
        versionRepository.unsetCurrentForRootDocument(rootDocId);

        ResumeVersion newVersion = ResumeVersion.builder()
                .candidate(candidate)
                .document(newDoc)
                .rootDocumentId(rootDocId)
                .versionNumber(nextVersionNumber)
                .current(true)
                .fileChecksum(fileChecksum != null ? fileChecksum : newDoc.getFileChecksum())
                .fileName(newDoc.getOriginalFilename())
                .fileSize(newDoc.getFileSize())
                .mimeType(newDoc.getMimeType())
                .storageReference(newDoc.getStorageReference())
                .processingStatus(ProcessingStatus.PENDING)
                .provenanceType(provenanceType != null ? provenanceType : ProvenanceType.REPLACEMENT_UPLOAD)
                .parentVersion(parentVersion)
                .changeSummary(description != null ? description : "Updated resume to version " + nextVersionNumber)
                .build();

        ResumeVersion saved = versionRepository.save(newVersion);

        recordAudit(saved.getId(), newDoc.getId(), candidate.getId(), candidate.getId(),
                AuditAction.REPLACEMENT_UPLOAD,
                "Uploaded new resume version " + nextVersionNumber + " replacing version " + parentVersion.getVersionNumber());

        publishVersionEvent("candidate.resume.version_created", candidate.getId(), Map.of(
                "candidateId", candidate.getId(),
                "resumeVersionId", saved.getId(),
                "rootDocumentId", rootDocId,
                "versionNumber", saved.getVersionNumber(),
                "isCurrent", true
        ));

        return saved;
    }

    @Override
    @Transactional
    public ResumeVersion getOrCreateVersionForDocument(User candidate, UserDocument doc) {
        Optional<ResumeVersion> existing = versionRepository.findByDocumentId(doc.getId());
        if (existing.isPresent()) {
            return existing.get();
        }

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        int versionNum = doc.getVersion() != null ? doc.getVersion() : 1;
        boolean isCurrent = Boolean.TRUE.equals(doc.getActive());

        ResumeVersion created = ResumeVersion.builder()
                .candidate(candidate)
                .document(doc)
                .rootDocumentId(rootDocId)
                .versionNumber(versionNum)
                .current(isCurrent)
                .fileChecksum(doc.getFileChecksum())
                .fileName(doc.getOriginalFilename())
                .fileSize(doc.getFileSize())
                .mimeType(doc.getMimeType())
                .storageReference(doc.getStorageReference())
                .processingStatus(ProcessingStatus.PENDING)
                .provenanceType(versionNum == 1 ? ProvenanceType.INITIAL_UPLOAD : ProvenanceType.VERSION_UPLOAD)
                .changeSummary(doc.getDescription())
                .build();

        return versionRepository.save(created);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeVersionDto> listVersionsForResume(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        List<ResumeVersion> versions = versionRepository.findByRootDocumentIdOrderByVersionNumberAsc(rootDocId);

        if (versions.isEmpty()) {
            // Lazy initialization for existing legacy records
            ResumeVersion initial = getOrCreateVersionForDocument(user, doc);
            return List.of(mapToDto(initial));
        }

        return versions.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeVersionDto getVersionByNumber(UserPrincipal principal, Long resumeId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for resume ID: " + resumeId));

        return mapToDto(version);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeVersionDto getCurrentVersion(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion current = versionRepository.findByRootDocumentIdAndCurrentTrue(rootDocId)
                .orElseGet(() -> getOrCreateVersionForDocument(user, doc));

        return mapToDto(current);
    }

    @Override
    @Transactional
    public ResumeReplacementResponseDto replaceResume(UserPrincipal principal, Long resumeId, MultipartFile file, String description) {
        User user = resolveUser(principal);
        UserDocument parentDoc = findAuthorizedDocument(user, resumeId);

        CandidateResumeService resumeService = candidateResumeServiceProvider.getIfAvailable();
        if (resumeService == null) {
            throw new IllegalStateException("CandidateResumeService unavailable for document replacement");
        }

        // Delegate to resumeService for validation, checksum check, scan, and document creation
        CandidateResumeDto createdDto = resumeService.uploadResumeVersion(principal, parentDoc.getId(), file, description);

        UserDocument newDoc = userDocumentRepository.findById(createdDto.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Uploaded document not found: " + createdDto.getId()));

        boolean isDuplicate = parentDoc.getId().equals(newDoc.getId());
        if (isDuplicate) {
            recordDuplicateUpload(user, parentDoc.getId(), createdDto.getFileChecksum());
            ResumeVersion currentVer = getOrCreateVersionForDocument(user, parentDoc);
            return ResumeReplacementResponseDto.builder()
                    .isDuplicate(true)
                    .message("Identical resume content detected via checksum. Existing active version retained without creating duplicate.")
                    .activeVersion(mapToDto(currentVer))
                    .previousVersion(mapToDto(currentVer))
                    .build();
        }

        ResumeVersion previousVersion = getOrCreateVersionForDocument(user, parentDoc);
        ResumeVersion newVersion = versionRepository.findByDocumentId(newDoc.getId())
                .orElseGet(() -> createNextVersion(user, parentDoc.getId(), newDoc, createdDto.getFileChecksum(), description, ProvenanceType.REPLACEMENT_UPLOAD));

        return ResumeReplacementResponseDto.builder()
                .isDuplicate(false)
                .message("Resume replaced successfully with version " + newVersion.getVersionNumber())
                .activeVersion(mapToDto(newVersion))
                .previousVersion(mapToDto(previousVersion))
                .build();
    }

    @Override
    @Transactional
    public void recordDuplicateUpload(User candidate, Long rootDocumentId, String checksum) {
        recordAudit(null, rootDocumentId, candidate.getId(), candidate.getId(),
                AuditAction.DUPLICATE_DETECTED,
                "Duplicate upload detected matching checksum: " + checksum);
    }

    @Override
    @Transactional
    public void associateExtractionResult(User candidate, Long documentId, ExtractionResult extractionResult) {
        if (extractionResult == null || documentId == null) return;

        UserDocument doc = userDocumentRepository.findById(documentId).orElse(null);
        if (doc == null) return;

        ResumeVersion version = getOrCreateVersionForDocument(candidate, doc);

        Optional<ResumeExtractionResultEntity> existing = extractionResultRepository.findByResumeVersionId(version.getId());
        ResumeExtractionResultEntity entity = existing.orElseGet(() -> ResumeExtractionResultEntity.builder()
                .resumeVersion(version)
                .document(doc)
                .candidate(candidate)
                .build());

        entity.setStatus(extractionResult.getStatus() != null ? extractionResult.getStatus().name() : "FAILED");
        entity.setDetectedFormat(extractionResult.getDetectedFormat() != null ? extractionResult.getDetectedFormat() : "UNKNOWN");
        entity.setExtractionEngine(extractionResult.getDiagnostics() != null ? extractionResult.getDiagnostics().getExtractionEngine() : "Engine");
        int pageCount = (extractionResult.getPages() != null && !extractionResult.getPages().isEmpty())
                ? extractionResult.getPages().size()
                : (extractionResult.getDiagnostics() != null && extractionResult.getDiagnostics().getPageCount() > 0
                ? extractionResult.getDiagnostics().getPageCount() : 1);
        entity.setPageCount(pageCount);
        entity.setLineCount(extractionResult.getDiagnostics() != null ? extractionResult.getDiagnostics().getLineCount() : 0);
        entity.setWordCount(extractionResult.getDiagnostics() != null ? extractionResult.getDiagnostics().getWordCount() : 0);
        entity.setCharacterCount(extractionResult.getDiagnostics() != null ? extractionResult.getDiagnostics().getNormalizedCharacterCount() : 0);
        entity.setNormalizedText(extractionResult.getNormalizedText());
        entity.setRawText(extractionResult.getRawText());
        entity.setFailureReason(extractionResult.getFailureReason());
        entity.setRequiresOcr(extractionResult.getDiagnostics() != null && extractionResult.getDiagnostics().isRequiresOcr());
        entity.setDurationMs(extractionResult.getDiagnostics() != null ? extractionResult.getDiagnostics().getProcessingDurationMs() : 0L);
        entity.setExtractedAt(LocalDateTime.now());

        if (extractionResult.getDiagnostics() != null && extractionResult.getDiagnostics().getWarnings() != null) {
            entity.setWarnings(String.join("\n", extractionResult.getDiagnostics().getWarnings()));
        }

        extractionResultRepository.save(entity);

        // Update version processing status
        version.setProcessingStatus(extractionResult.isSuccessful() ? ProcessingStatus.EXTRACTED : ProcessingStatus.FAILED);
        versionRepository.save(version);

        recordAudit(version.getId(), doc.getId(), candidate.getId(), candidate.getId(),
                AuditAction.EXTRACTION_ASSOCIATED,
                "Associated extraction output [status: " + entity.getStatus() + "] with version " + version.getVersionNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeExtractionResultEntity getExtractionForVersion(UserPrincipal principal, Long resumeId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found"));

        return extractionResultRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No extraction results recorded for resume version " + versionNumber));
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeParsingResultDto getParsingResultForVersion(UserPrincipal principal, Long resumeId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found"));

        Optional<ResumeParsingResultEntity> opt = parsingResultRepository.findByResumeVersionId(version.getId());
        if (opt.isPresent()) {
            return mapParsingToDto(opt.get(), version.getVersionNumber());
        }

        // Downstream parser contract boundary: when structured parsing has not yet run, return default PENDING contract
        return ResumeParsingResultDto.builder()
                .resumeVersionId(version.getId())
                .documentId(version.getDocument().getId())
                .candidateId(user.getId())
                .versionNumber(version.getVersionNumber())
                .parserVersion("1.0.0")
                .schemaVersion("v1")
                .status(ParsingStatus.PENDING.name())
                .structuredPayload(null)
                .sectionsDetected(List.of())
                .failureReason(null)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public ResumeParsingResultDto associateParsingResult(User candidate, Long resumeId, Integer versionNumber,
                                                         String parserVersion, String schemaVersion, ParsingStatus status,
                                                         String structuredPayload, List<String> sections,
                                                         BigDecimal confidence, String failureReason) {
        UserDocument doc = findAuthorizedDocument(candidate, resumeId);
        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found"));

        ResumeParsingResultEntity entity = parsingResultRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeParsingResultEntity.builder()
                        .resumeVersion(version)
                        .candidate(candidate)
                        .build());

        entity.setParserVersion(parserVersion != null ? parserVersion : "1.0.0");
        entity.setSchemaVersion(schemaVersion != null ? schemaVersion : "v1");
        entity.setStatus(status != null ? status : ParsingStatus.PARSED);
        entity.setStructuredPayload(structuredPayload);
        entity.setConfidenceScore(confidence);
        entity.setFailureReason(failureReason);
        entity.setParsedAt(LocalDateTime.now());
        if (sections != null && !sections.isEmpty()) {
            entity.setSectionsDetected(String.join(",", sections));
        }

        ResumeParsingResultEntity saved = parsingResultRepository.save(entity);

        if (status == ParsingStatus.PARSED) {
            version.setProcessingStatus(ProcessingStatus.PARSED);
            versionRepository.save(version);
        }

        recordAudit(version.getId(), doc.getId(), candidate.getId(), candidate.getId(),
                AuditAction.PARSING_ASSOCIATED,
                "Associated structured parsing output [status: " + status + "] with version " + version.getVersionNumber());

        return mapParsingToDto(saved, version.getVersionNumber());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeVersionAuditDto> getVersionAudits(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, resumeId);
        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        List<ResumeVersion> versions = versionRepository.findByRootDocumentIdOrderByVersionNumberAsc(rootDocId);
        List<Long> versionIds = versions.stream().map(ResumeVersion::getId).toList();

        return auditRepository.findByCandidateIdOrderByCreatedAtDesc(user.getId()).stream()
                .filter(a -> a.getResumeVersionId() != null && versionIds.contains(a.getResumeVersionId()))
                .map(this::mapAuditToDto)
                .collect(Collectors.toList());
    }

    private void recordAudit(Long versionId, Long docId, Long candidateId, Long actorId, AuditAction action, String details) {
        try {
            User candidate = userRepository.findById(candidateId).orElse(null);
            if (candidate == null) return;

            ResumeVersionAuditEntity audit = ResumeVersionAuditEntity.builder()
                    .resumeVersionId(versionId)
                    .documentId(docId)
                    .candidate(candidate)
                    .actorId(actorId)
                    .action(action)
                    .details(details)
                    .build();
            auditRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to record resume version audit event [{}]: {}", action, ex.getMessage());
        }
    }

    private void publishVersionEvent(String eventType, Long candidateId, Map<String, Object> payload) {
        TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
        if (outboxService != null) {
            try {
                EventEnvelope envelope = EventEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .aggregateType("CandidateResumeVersion")
                        .aggregateId(String.valueOf(candidateId))
                        .payload(payload)
                        .occurredAt(Instant.now())
                        .build();
                outboxService.recordEnvelope(envelope);
            } catch (Exception ex) {
                log.warn("Failed to publish version outbox event {}: {}", eventType, ex.getMessage());
            }
        }
    }

    private UserDocument findAuthorizedDocument(User candidate, Long resumeId) {
        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + resumeId));
        if (!doc.getUser().getId().equals(candidate.getId())) {
            throw new AccessDeniedException("You do not own this resume document");
        }
        return doc;
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate user not found: " + principal.getId()));
    }

    private ResumeVersionDto mapToDto(ResumeVersion v) {
        String extStatus = null;
        Optional<ResumeExtractionResultEntity> extOpt = extractionResultRepository.findByResumeVersionId(v.getId());
        if (extOpt.isPresent()) {
            extStatus = extOpt.get().getStatus();
        }

        String parseStatus = null;
        Optional<ResumeParsingResultEntity> parseOpt = parsingResultRepository.findByResumeVersionId(v.getId());
        if (parseOpt.isPresent()) {
            parseStatus = parseOpt.get().getStatus().name();
        }

        String layoutProfile = null;
        String layoutStatus = null;
        if (layoutAdaptationRepositoryProvider != null) {
            ResumeLayoutAdaptationRepository layoutRepo = layoutAdaptationRepositoryProvider.getIfAvailable();
            if (layoutRepo != null) {
                Optional<ResumeLayoutAdaptationEntity> layoutOpt = layoutRepo.findByResumeVersionId(v.getId());
                if (layoutOpt.isPresent()) {
                    layoutProfile = layoutOpt.get().getLayoutProfile() != null ? layoutOpt.get().getLayoutProfile().name() : null;
                    layoutStatus = layoutOpt.get().getCompatibilityStatus() != null ? layoutOpt.get().getCompatibilityStatus().name() : null;
                }
            }
        }

        Integer sectionsCount = null;
        if (sectionRecognitionRepositoryProvider != null) {
            com.hyrrapp.modules.resumeintelligence.section.repository.ResumeSectionRecognitionRepository secRepo =
                    sectionRecognitionRepositoryProvider.getIfAvailable();
            if (secRepo != null) {
                Optional<com.hyrrapp.modules.resumeintelligence.section.entity.ResumeSectionRecognitionEntity> secOpt =
                        secRepo.findByResumeVersionId(v.getId());
                if (secOpt.isPresent()) {
                    sectionsCount = secOpt.get().getSectionsCount();
                }
            }
        }

        String contactStatus = null;
        if (contactExtractionRepositoryProvider != null) {
            com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository contactRepo =
                    contactExtractionRepositoryProvider.getIfAvailable();
            if (contactRepo != null) {
                Optional<com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity> contactOpt =
                        contactRepo.findByResumeVersionId(v.getId());
                if (contactOpt.isPresent() && contactOpt.get().getStatus() != null) {
                    contactStatus = contactOpt.get().getStatus().name();
                }
            }
        }

        String expStatus = null;
        Integer expRecordsCount = null;
        if (experienceExtractionRepositoryProvider != null) {
            var expRepo = experienceExtractionRepositoryProvider.getIfAvailable();
            if (expRepo != null) {
                var expOpt = expRepo.findByResumeVersionId(v.getId());
                if (expOpt.isPresent()) {
                    if (expOpt.get().getStatus() != null) {
                        expStatus = expOpt.get().getStatus().name();
                    }
                    expRecordsCount = expOpt.get().getRecordsCount();
                }
            }
        }

        String qualStatus = null;
        Integer eduCount = null;
        Integer certCount = null;
        Integer projCount = null;
        Integer langCount = null;
        if (qualificationExtractionRepositoryProvider != null) {
            var qualRepo = qualificationExtractionRepositoryProvider.getIfAvailable();
            if (qualRepo != null) {
                var qualOpt = qualRepo.findByResumeVersionId(v.getId());
                if (qualOpt.isPresent()) {
                    if (qualOpt.get().getStatus() != null) {
                        qualStatus = qualOpt.get().getStatus().name();
                    }
                    eduCount = qualOpt.get().getEducationCount();
                    certCount = qualOpt.get().getCertificationsCount();
                    projCount = qualOpt.get().getProjectsCount();
                    langCount = qualOpt.get().getLanguagesCount();
                }
            }
        }

        String skillsStatus = null;
        Integer canonicalSkillsCount = null;
        Integer ambiguousSkillsCount = null;
        Integer unrecognizedSkillsCount = null;
        if (skillCanonicalizationRepositoryProvider != null) {
            var skillRepo = skillCanonicalizationRepositoryProvider.getIfAvailable();
            if (skillRepo != null) {
                var skillOpt = skillRepo.findByResumeVersionId(v.getId());
                if (skillOpt.isPresent()) {
                    if (skillOpt.get().getStatus() != null) {
                        skillsStatus = skillOpt.get().getStatus().name();
                    }
                    canonicalSkillsCount = skillOpt.get().getCanonicalSkillsCount();
                    ambiguousSkillsCount = skillOpt.get().getAmbiguousSkillsCount();
                    unrecognizedSkillsCount = skillOpt.get().getUnrecognizedSkillsCount();
                }
            }
        }

        return ResumeVersionDto.builder()
                .id(v.getId())
                .candidateId(v.getCandidateId())
                .documentId(v.getDocument() != null ? v.getDocument().getId() : null)
                .rootDocumentId(v.getRootDocumentId())
                .versionNumber(v.getVersionNumber())
                .isCurrent(v.getCurrent())
                .fileName(v.getFileName())
                .fileSize(v.getFileSize())
                .fileChecksum(v.getFileChecksum())
                .mimeType(v.getMimeType())
                .processingStatus(v.getProcessingStatus() != null ? v.getProcessingStatus().name() : null)
                .provenanceType(v.getProvenanceType() != null ? v.getProvenanceType().name() : null)
                .parentVersionId(v.getParentVersion() != null ? v.getParentVersion().getId() : null)
                .changeSummary(v.getChangeSummary())
                .createdAt(v.getCreatedAt())
                .updatedAt(v.getUpdatedAt())
                .extractionStatus(extStatus)
                .parsingStatus(parseStatus)
                .layoutProfile(layoutProfile)
                .layoutCompatibilityStatus(layoutStatus)
                .sectionsCount(sectionsCount)
                .contactStatus(contactStatus)
                .experienceStatus(expStatus)
                .experienceRecordsCount(expRecordsCount)
                .qualificationsStatus(qualStatus)
                .educationRecordsCount(eduCount)
                .certificationsCount(certCount)
                .projectsCount(projCount)
                .languagesCount(langCount)
                .skillsStatus(skillsStatus)
                .canonicalSkillsCount(canonicalSkillsCount)
                .ambiguousSkillsCount(ambiguousSkillsCount)
                .unrecognizedSkillsCount(unrecognizedSkillsCount)
                .downloadUri("/api/v1/candidates/me/resumes/" + (v.getDocument() != null ? v.getDocument().getId() : v.getRootDocumentId()) + "/download")
                .previewUri("/api/v1/candidates/me/resumes/" + (v.getDocument() != null ? v.getDocument().getId() : v.getRootDocumentId()) + "/preview")
                .build();
    }

    private ResumeParsingResultDto mapParsingToDto(ResumeParsingResultEntity p, Integer versionNum) {
        List<String> sections = p.getSectionsDetected() != null && !p.getSectionsDetected().isBlank()
                ? Arrays.asList(p.getSectionsDetected().split(","))
                : List.of();

        return ResumeParsingResultDto.builder()
                .id(p.getId())
                .resumeVersionId(p.getResumeVersion().getId())
                .documentId(p.getResumeVersion().getDocument() != null ? p.getResumeVersion().getDocument().getId() : null)
                .candidateId(p.getCandidate().getId())
                .versionNumber(versionNum)
                .parserVersion(p.getParserVersion())
                .schemaVersion(p.getSchemaVersion())
                .status(p.getStatus() != null ? p.getStatus().name() : ParsingStatus.PENDING.name())
                .structuredPayload(p.getStructuredPayload())
                .sectionsDetected(sections)
                .confidenceScore(p.getConfidenceScore())
                .failureReason(p.getFailureReason())
                .parsedAt(p.getParsedAt())
                .createdAt(p.getCreatedAt())
                .build();
    }

    private ResumeVersionAuditDto mapAuditToDto(ResumeVersionAuditEntity a) {
        return ResumeVersionAuditDto.builder()
                .id(a.getId())
                .resumeVersionId(a.getResumeVersionId())
                .documentId(a.getDocumentId())
                .candidateId(a.getCandidate().getId())
                .actorId(a.getActorId())
                .action(a.getAction() != null ? a.getAction().name() : null)
                .details(a.getDetails())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
