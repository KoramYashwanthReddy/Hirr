package com.hyrrapp.modules.resumeintelligence.qualifications.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.engine.ResumeQualificationsExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.qualifications.repository.ResumeQualificationExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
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
public class ResumeQualificationsExtractionServiceImpl implements ResumeQualificationsExtractionService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeQualificationExtractionRepository qualificationExtractionRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeQualificationsExtractionEngine extractionEngine;
    private final ResumeFormatCompatibilityService formatCompatibilityService;
    private final ResumeSectionRecognitionService sectionRecognitionService;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public ExtractedQualificationsProfileDto extractQualifications(UserPrincipal principal, Long documentId) {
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

        // 3. Execute deterministic qualification extraction
        ExtractedQualificationsProfile profile = extractionEngine.extractQualifications(
                version.getId(),
                doc.getId(),
                user.getId(),
                adaptedText,
                recognizedSections
        );

        // 4. Persist or update in resume_qualification_extractions
        ResumeQualificationExtractionEntity entity = qualificationExtractionRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeQualificationExtractionEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setStatusDisplay(profile.getStatusDisplay());
        entity.setEducationCount(profile.getEducationCount());
        entity.setCertificationsCount(profile.getCertificationsCount());
        entity.setProjectsCount(profile.getProjectsCount());
        entity.setLanguagesCount(profile.getLanguagesCount());
        entity.setEducationJson(serializeJson(profile.getEducationRecords()));
        entity.setCertificationsJson(serializeJson(profile.getCertifications()));
        entity.setProjectsJson(serializeJson(profile.getProjects()));
        entity.setLanguagesJson(serializeJson(profile.getLanguages()));
        entity.setWarnings(profile.getWarnings() != null && !profile.getWarnings().isEmpty()
                ? String.join(" | ", profile.getWarnings()) : null);
        entity.setDurationMs(profile.getDurationMs());
        entity.setExtractedAt(LocalDateTime.now());

        ResumeQualificationExtractionEntity saved = qualificationExtractionRepository.save(entity);

        // 5. Synchronize with downstream resume_parsing_results contract
        syncWithParsingResult(version, user, saved);

        log.info("Persisted qualifications extraction for candidate [{}] document [{}] version [{}] with {} edu, {} certs, {} projs, {} langs",
                user.getId(), doc.getId(), version.getVersionNumber(),
                saved.getEducationCount(), saved.getCertificationsCount(), saved.getProjectsCount(), saved.getLanguagesCount());

        return ExtractedQualificationsProfileDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ExtractedQualificationsProfileDto getQualificationsForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeQualificationExtractionEntity> existing = qualificationExtractionRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            ResumeQualificationExtractionEntity entity = existing.get();
            if (entity.getProjectsCount() == 0) {
                return extractQualifications(principal, documentId);
            }
            return ExtractedQualificationsProfileDto.fromEntity(entity);
        }

        // Lazy trigger if not extracted yet
        return extractQualifications(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractedQualificationsProfileDto getQualificationsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        findAuthorizedDocument(user, documentId);

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(documentId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version not found: v" + versionNumber));

        Optional<ResumeQualificationExtractionEntity> existing = qualificationExtractionRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return ExtractedQualificationsProfileDto.fromEntity(existing.get());
        }

        return ExtractedQualificationsProfileDto.builder()
                .resumeVersionId(version.getId())
                .documentId(documentId)
                .candidateId(user.getId())
                .status(com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus.NOT_FOUND)
                .statusDisplay("No qualification records extracted for version v" + versionNumber)
                .educationCount(0)
                .certificationsCount(0)
                .projectsCount(0)
                .languagesCount(0)
                .build();
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeQualificationExtractionEntity qualEntity) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            int total = qualEntity.getEducationCount() + qualEntity.getCertificationsCount()
                    + qualEntity.getProjectsCount() + qualEntity.getLanguagesCount();
            if (total > 0 && parsing.getStatus() == ParsingStatus.PENDING) {
                parsing.setStatus(ParsingStatus.PARSED);
            }
            parsing.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to synchronize parsing result with qualifications extraction for version {}: {}",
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
            throw new AccessDeniedException("Authentication required to access resume qualifications extraction");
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
            log.warn("Blocked qualifications extraction on document ID {} due to security scan status [{}]", documentId, scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be processed.");
        }

        return doc;
    }
}
