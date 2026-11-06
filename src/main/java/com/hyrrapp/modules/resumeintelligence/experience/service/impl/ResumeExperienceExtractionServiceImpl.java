package com.hyrrapp.modules.resumeintelligence.experience.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.engine.ResumeExperienceExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.experience.repository.ResumeExperienceExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeExperienceExtractionServiceImpl implements ResumeExperienceExtractionService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeExperienceExtractionRepository experienceExtractionRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeExperienceExtractionEngine extractionEngine;
    private final ResumeFormatCompatibilityService formatCompatibilityService;
    private final ResumeSectionRecognitionService sectionRecognitionService;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public ExtractedExperienceProfileDto extractExperience(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // 1. Get linearized adapted text from Module 05
        LayoutAdaptationResultDto layoutDto = formatCompatibilityService.getLayoutForDocument(principal, documentId);
        String adaptedText = layoutDto != null ? layoutDto.getAdaptedText() : null;

        // 2. Get recognized sections from Module 06
        List<RecognizedSection> recognizedSections = new ArrayList<>();
        try {
            SectionRecognitionResultDto sectionDto = sectionRecognitionService.getSectionsForDocument(principal, documentId);
            if (sectionDto != null && sectionDto.getSections() != null) {
                for (var s : sectionDto.getSections()) {
                    recognizedSections.add(RecognizedSection.builder()
                            .orderIndex(s.getOrderIndex())
                            .sectionType(s.getSectionType())
                            .originalHeading(s.getOriginalHeading())
                            .normalizedHeading(s.getNormalizedHeading())
                            .content(s.getContent())
                            .lineCount(s.getLineCount())
                            .startLine(s.getStartLine())
                            .endLine(s.getEndLine())
                            .matchType(s.getMatchType())
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Could not retrieve recognized sections for document {}: {}", documentId, ex.getMessage());
        }

        // 3. Execute deterministic employment history extraction
        ExtractedExperienceProfile profile = extractionEngine.extractExperience(
                version.getId(),
                doc.getId(),
                user.getId(),
                adaptedText,
                recognizedSections
        );

        // 4. Persist or update in resume_experience_extractions
        ResumeExperienceExtractionEntity entity = experienceExtractionRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeExperienceExtractionEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setRecordsCount(profile.getRecordsCount());
        entity.setCompleteRecordsCount(profile.getCompleteRecordsCount());
        entity.setMissingFieldsCount(profile.getMissingFieldsCount());
        entity.setAmbiguousDatesCount(profile.getAmbiguousDatesCount());
        entity.setRecordsJson(serializeJson(profile.getRecords()));
        entity.setWarnings(profile.getWarnings() != null && !profile.getWarnings().isEmpty()
                ? String.join(" | ", profile.getWarnings()) : null);
        entity.setDurationMs(profile.getDurationMs());
        entity.setExtractedAt(LocalDateTime.now());

        ResumeExperienceExtractionEntity saved = experienceExtractionRepository.save(entity);

        // 5. Synchronize with downstream resume_parsing_results contract
        syncWithParsingResult(version, user, saved);

        log.info("Persisted employment extraction for candidate [{}] document [{}] version [{}] with {} records",
                user.getId(), doc.getId(), version.getVersionNumber(), saved.getRecordsCount());

        return ExtractedExperienceProfileDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractedExperienceProfileDto getExperienceForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeExperienceExtractionEntity> existing = experienceExtractionRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return ExtractedExperienceProfileDto.fromEntity(existing.get());
        }

        return extractExperience(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractedExperienceProfileDto getExperienceForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeExperienceExtractionEntity entity = experienceExtractionRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Employment extraction has not yet been processed for version: " + versionNumber));

        return ExtractedExperienceProfileDto.fromEntity(entity);
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeExperienceExtractionEntity expEntity) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            parsing.setStatus(expEntity.getRecordsCount() > 0 ? ParsingStatus.PARSED : ParsingStatus.PENDING);
            parsing.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to synchronize parsing result with experience extraction for version {}: {}",
                    version.getId(), ex.getMessage());
        }
    }

    private String serializeJson(Object object) {
        if (object == null) return "[]";
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume employment extraction");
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

        String scanStatus = doc.getScanStatus() != null ? doc.getScanStatus().toUpperCase() : "UNSCANNED";
        if ("INFECTED".equals(scanStatus) || "QUARANTINED".equals(scanStatus) || "SCAN_FAILED".equals(scanStatus)) {
            log.warn("Blocked employment extraction on document ID {} due to security scan status [{}]", documentId, scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be processed.");
        }

        return doc;
    }
}

