package com.hyrrapp.modules.resumeintelligence.section.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.engine.ResumeSectionFsmEngine;
import com.hyrrapp.modules.resumeintelligence.section.entity.ResumeSectionRecognitionEntity;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;
import com.hyrrapp.modules.resumeintelligence.section.repository.ResumeSectionRecognitionRepository;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeSectionRecognitionServiceImpl implements ResumeSectionRecognitionService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeSectionRecognitionRepository sectionRecognitionRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeSectionFsmEngine fsmEngine;
    private final ResumeFormatCompatibilityService formatCompatibilityService;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public SectionRecognitionResultDto recognizeSections(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // Retrieve or perform layout adaptation (Module 05) to get linearized, normalized text
        LayoutAdaptationResultDto layoutDto = formatCompatibilityService.getLayoutForDocument(principal, documentId);
        String adaptedText = layoutDto != null ? layoutDto.getAdaptedText() : null;

        // Execute Finite-State-Machine section recognition
        SectionRecognitionResult recognitionResult = fsmEngine.recognizeSectionsFromText(
                version.getId(),
                doc.getId(),
                user.getId(),
                adaptedText
        );

        // Persist or update resume_section_recognitions entity
        ResumeSectionRecognitionEntity entity = sectionRecognitionRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeSectionRecognitionEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setEngineVersion(recognitionResult.getEngineVersion());
        entity.setStatus(recognitionResult.getStatus());
        entity.setSectionsCount(recognitionResult.getSectionsCount());
        entity.setSectionsDetected(String.join(",", recognitionResult.getSectionsDetected()));
        entity.setUnclassifiedContent(recognitionResult.getUnclassifiedContent());
        entity.setDurationMs(recognitionResult.getDurationMs());
        entity.setRecognizedAt(LocalDateTime.now());

        if (recognitionResult.getWarnings() != null && !recognitionResult.getWarnings().isEmpty()) {
            entity.setWarnings(String.join(" | ", recognitionResult.getWarnings()));
        } else {
            entity.setWarnings(null);
        }

        String sectionsJson = "[]";
        try {
            sectionsJson = objectMapper.writeValueAsString(recognitionResult.getSections());
            entity.setSectionsJson(sectionsJson);
        } catch (Exception ex) {
            log.warn("Failed to serialize sections to JSON for version {}: {}", version.getId(), ex.getMessage());
            entity.setSectionsJson("[]");
        }

        ResumeSectionRecognitionEntity saved = sectionRecognitionRepository.save(entity);
        log.info("Persisted section recognition for candidate [{}] document [{}] version [{}] with {} sections",
                user.getId(), doc.getId(), version.getVersionNumber(), saved.getSectionsCount());

        // Downstream sync with resume_parsing_results (Module 04 persistence contract)
        syncWithParsingResult(version, user, saved, sectionsJson);

        return SectionRecognitionResultDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public SectionRecognitionResultDto getSectionsForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeSectionRecognitionEntity> existing = sectionRecognitionRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            ResumeSectionRecognitionEntity entity = existing.get();
            if (entity.getSectionsDetected() == null || !entity.getSectionsDetected().contains("PROJECTS")) {
                return recognizeSections(principal, documentId);
            }
            return SectionRecognitionResultDto.fromEntity(entity);
        }

        return recognizeSections(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public SectionRecognitionResultDto getSectionsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeSectionRecognitionEntity entity = sectionRecognitionRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Section recognition has not yet been processed for version: " + versionNumber));

        return SectionRecognitionResultDto.fromEntity(entity);
    }

    private void syncWithParsingResult(ResumeVersion version, User user,
                                       ResumeSectionRecognitionEntity sectionEntity, String sectionsJson) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            parsing.setStatus(sectionEntity.getSectionsCount() > 0 ? ParsingStatus.PARSED : ParsingStatus.PENDING);
            parsing.setSectionsDetected(sectionEntity.getSectionsDetected());
            parsing.setStructuredPayload(sectionsJson);
            parsing.setParsedAt(LocalDateTime.now());
            if (sectionEntity.getSectionsCount() > 0) {
                parsing.setConfidenceScore(BigDecimal.valueOf(90.0));
            }
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to sync parsing result for version {}: {}", version.getId(), ex.getMessage());
        }
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + documentId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this resume document");
        }

        String scanStatus = doc.getScanStatus() != null ? doc.getScanStatus().toUpperCase() : "UNSCANNED";
        if ("INFECTED".equals(scanStatus) || "QUARANTINED".equals(scanStatus) || "SCAN_FAILED".equals(scanStatus)) {
            log.warn("Blocked section recognition on document ID {} due to security scan status [{}]", doc.getId(), scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be processed.");
        }

        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new BadRequestException("Resume document is inactive or marked for deletion");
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
}

