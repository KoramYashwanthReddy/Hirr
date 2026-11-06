package com.hyrrapp.modules.resumeintelligence.layout.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.engine.ResumeLayoutAdaptationEngine;
import com.hyrrapp.modules.resumeintelligence.layout.entity.ResumeLayoutAdaptationEntity;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.layout.repository.ResumeLayoutAdaptationRepository;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeFormatCompatibilityServiceImpl implements ResumeFormatCompatibilityService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeExtractionResultRepository extractionResultRepository;
    private final ResumeLayoutAdaptationRepository layoutAdaptationRepository;
    private final ResumeLayoutAdaptationEngine layoutEngine;
    private final DocumentTextExtractionService extractionService;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public LayoutAdaptationResultDto adaptLayout(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // Check if extraction result exists or trigger extraction
        Optional<ResumeExtractionResultEntity> extEntityOpt = extractionResultRepository.findByResumeVersionId(version.getId());
        LayoutAdaptationResult adaptationResult;

        if (extEntityOpt.isPresent()) {
            adaptationResult = layoutEngine.adaptLayoutFromEntity(extEntityOpt.get());
        } else {
            // Trigger text extraction
            ExtractionResult extResult = extractionService.extractResumeText(principal, doc.getId());
            resumeVersionService.associateExtractionResult(user, doc.getId(), extResult);
            adaptationResult = layoutEngine.adaptLayout(extResult);
        }

        // Persist or update layout adaptation entity
        ResumeLayoutAdaptationEntity entity = layoutAdaptationRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeLayoutAdaptationEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setLayoutProfile(adaptationResult.getLayoutProfile());
        entity.setCompatibilityStatus(adaptationResult.getCompatibilityStatus());
        entity.setAdaptedText(adaptationResult.getAdaptedText());
        entity.setStrippedHeadersCount(adaptationResult.getStrippedHeadersCount());
        entity.setStrippedFootersCount(adaptationResult.getStrippedFootersCount());
        entity.setDurationMs(adaptationResult.getDurationMs());
        entity.setAdaptedAt(LocalDateTime.now());

        if (adaptationResult.getWarnings() != null && !adaptationResult.getWarnings().isEmpty()) {
            entity.setWarnings(String.join(" | ", adaptationResult.getWarnings()));
        } else {
            entity.setWarnings(null);
        }

        try {
            String blocksJson = objectMapper.writeValueAsString(adaptationResult.getStructuralBlocks());
            entity.setStructuralBlocksJson(blocksJson);
        } catch (Exception ex) {
            log.warn("Failed to serialize structural blocks to JSON for version {}: {}", version.getId(), ex.getMessage());
            entity.setStructuralBlocksJson("[]");
        }

        ResumeLayoutAdaptationEntity saved = layoutAdaptationRepository.save(entity);
        log.info("Persisted layout adaptation for candidate [{}] document [{}] version [{}] with status [{}] and profile [{}]",
                user.getId(), doc.getId(), version.getVersionNumber(), saved.getCompatibilityStatus(), saved.getLayoutProfile());

        return LayoutAdaptationResultDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public LayoutAdaptationResultDto getLayoutForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeLayoutAdaptationEntity> existing = layoutAdaptationRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return LayoutAdaptationResultDto.fromEntity(existing.get());
        }

        return adaptLayout(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public LayoutAdaptationResultDto getLayoutForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeLayoutAdaptationEntity entity = layoutAdaptationRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Layout adaptation has not yet been processed for version: " + versionNumber));

        return LayoutAdaptationResultDto.fromEntity(entity);
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + documentId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this resume document");
        }

        String scanStatus = doc.getScanStatus() != null ? doc.getScanStatus().toUpperCase() : "UNSCANNED";
        if ("INFECTED".equals(scanStatus) || "QUARANTINED".equals(scanStatus) || "SCAN_FAILED".equals(scanStatus)) {
            log.warn("Blocked layout adaptation on document ID {} due to security scan status [{}]", doc.getId(), scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be adapted.");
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
