package com.hyrrapp.modules.candidate.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.config.ResumeIngestionProperties;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.dto.ResumeIngestionConfigDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.candidate.service.ResumeDocumentValidator;
import com.hyrrapp.modules.candidate.service.ValidatedResumeFile;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.company.scanner.DocumentMalwareScanner;
import com.hyrrapp.modules.company.scanner.ScanResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CandidateResumeServiceImpl implements CandidateResumeService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L; // 10MB
    private static final int MAX_ACTIVE_RESUMES = 10;
    private static final List<String> ALLOWED_EXTENSIONS = List.of(".pdf", ".docx");

    private final UserRepository userRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ProfileDocumentStorageService documentStorageService;
    private final JobApplicationRepository jobApplicationRepository;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectProvider<CacheManager> cacheManagerProvider;
    private final ObjectProvider<DocumentMalwareScanner> malwareScannerProvider;
    private final ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider;

    @Autowired(required = false)
    private ResumeDocumentValidator resumeDocumentValidator;

    @Autowired(required = false)
    private ResumeIngestionProperties ingestionProperties;

    @Autowired
    private com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization applicationRecruiterAuthorization;

    @Autowired
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Autowired
    private com.hyrrapp.modules.company.service.CompanyAccessPolicyService companyAccessPolicyService;

    public void setResumeDocumentValidator(ResumeDocumentValidator resumeDocumentValidator) {
        this.resumeDocumentValidator = resumeDocumentValidator;
    }

    public void setIngestionProperties(ResumeIngestionProperties ingestionProperties) {
        this.ingestionProperties = ingestionProperties;
    }

    private ResumeDocumentValidator getValidator() {
        if (resumeDocumentValidator == null) {
            resumeDocumentValidator = new ResumeDocumentValidator(getIngestionProperties());
        }
        return resumeDocumentValidator;
    }

    private ResumeIngestionProperties getIngestionProperties() {
        if (ingestionProperties == null) {
            ingestionProperties = new ResumeIngestionProperties();
        }
        return ingestionProperties;
    }

    @Autowired(required = false)
    private com.hyrrapp.modules.interview.repository.InterviewRepository interviewRepository;

    @Autowired
    private com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService;

    @Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService;

    public void setResumeVersionService(com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService) {
        this.resumeVersionService = resumeVersionService;
    }

    public void setFairHiringService(com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService) {
        this.fairHiringService = fairHiringService;
    }

    private record SharedResumeRecord(Long resumeId, Long userId, Instant expiresAt) {}
    private final Map<String, SharedResumeRecord> activeShares = new ConcurrentHashMap<>();

    @Autowired
    public CandidateResumeServiceImpl(
            UserRepository userRepository,
            UserDocumentRepository userDocumentRepository,
            ProfileDocumentStorageService documentStorageService,
            JobApplicationRepository jobApplicationRepository,
            ObjectProvider<TransactionalOutboxService> outboxServiceProvider,
            ObjectProvider<CacheManager> cacheManagerProvider,
            ObjectProvider<DocumentMalwareScanner> malwareScannerProvider,
            ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider
    ) {
        this.userRepository = userRepository;
        this.userDocumentRepository = userDocumentRepository;
        this.documentStorageService = documentStorageService;
        this.jobApplicationRepository = jobApplicationRepository;
        this.outboxServiceProvider = outboxServiceProvider;
        this.cacheManagerProvider = cacheManagerProvider;
        this.malwareScannerProvider = malwareScannerProvider;
        this.auditLogServiceProvider = auditLogServiceProvider;
    }

    public CandidateResumeServiceImpl(
            UserRepository userRepository,
            UserDocumentRepository userDocumentRepository,
            ProfileDocumentStorageService documentStorageService,
            JobApplicationRepository jobApplicationRepository,
            ObjectProvider<TransactionalOutboxService> outboxServiceProvider,
            ObjectProvider<CacheManager> cacheManagerProvider,
            ObjectProvider<DocumentMalwareScanner> malwareScannerProvider
    ) {
        this(userRepository, userDocumentRepository, documentStorageService, jobApplicationRepository, outboxServiceProvider, cacheManagerProvider, malwareScannerProvider, null);
    }

    public CandidateResumeServiceImpl(
            UserRepository userRepository,
            UserDocumentRepository userDocumentRepository,
            ProfileDocumentStorageService documentStorageService,
            JobApplicationRepository jobApplicationRepository,
            ObjectProvider<TransactionalOutboxService> outboxServiceProvider,
            ObjectProvider<CacheManager> cacheManagerProvider
    ) {
        this(userRepository, userDocumentRepository, documentStorageService, jobApplicationRepository, outboxServiceProvider, cacheManagerProvider, null, null);
    }

    @Override
    public ResumeIngestionConfigDto getIngestionConfig() {
        ResumeIngestionProperties props = getIngestionProperties();
        DocumentMalwareScanner scanner = malwareScannerProvider != null ? malwareScannerProvider.getIfAvailable() : null;
        boolean scannerEnabled = scanner != null && scanner.isAvailable();

        return ResumeIngestionConfigDto.builder()
                .allowedExtensions(props.getAllowedExtensions())
                .allowedMimeTypes(props.getAllowedMimeTypes())
                .supportedFormats(List.of("PDF (.pdf)", "Microsoft Word (.docx)", "Plain Text (.txt)"))
                .maxFileSizeBytes(props.getMaxFileSizeBytes())
                .maxFilenameLength(props.getMaxFilenameLength())
                .maxActiveResumes(props.getMaxActiveResumes())
                .duplicateDetectionEnabled(props.isDuplicateDetectionEnabled())
                .malwareScanningEnabled(scannerEnabled)
                .failClosedPolicy(props.isFailClosedScanning())
                .build();
    }

    @Override
    @Transactional
    public CandidateResumeDto uploadResume(UserPrincipal principal, MultipartFile file, String description, Boolean isPrimary) {
        User user = resolveUser(principal);

        long activeCount = userDocumentRepository.countByUserIdAndActiveTrueAndCategory(user.getId(), "RESUME");
        if (activeCount >= MAX_ACTIVE_RESUMES) {
            throw new BadRequestException("Maximum active resume quota (10) reached. Please delete an older resume before uploading a new one.");
        }

        ValidatedResumeFile vf = validateAndReadResumeFile(file);

        // Content hashing duplicate upload protection
        if (getIngestionProperties().isDuplicateDetectionEnabled() && vf.checksum() != null) {
            Optional<UserDocument> existingDoc = userDocumentRepository
                    .findByUserIdAndCategoryAndFileChecksumAndActiveTrue(user.getId(), "RESUME", vf.checksum());
            if (existingDoc.isPresent()) {
                log.info("Duplicate resume detected with checksum [{}] for candidate user {}; returning existing active resume ID {}",
                        vf.checksum(), user.getId(), existingDoc.get().getId());
                if (resumeVersionService != null) {
                    try {
                        resumeVersionService.recordDuplicateUpload(user, existingDoc.get().getId(), vf.checksum());
                    } catch (Exception ex) {
                        log.warn("Failed to record duplicate upload audit: {}", ex.getMessage());
                    }
                }
                return mapToDto(existingDoc.get());
            }
        }

        // Perform inline malware & active content inspection
        String scanStatus = "UNSCANNED";
        DocumentMalwareScanner scanner = malwareScannerProvider != null ? malwareScannerProvider.getIfAvailable() : null;
        if (scanner != null && scanner.isAvailable()) {
            ScanResult scanResult = scanner.scan(vf.bytes(), vf.rawFilename(), vf.mimeType());
            if (scanResult.status() == ScanResult.ScanStatus.INFECTED) {
                log.warn("ALERT: Malware signature [{}] detected during resume upload for user {}", scanResult.threatName(), user.getId());
                throw new BadRequestException("Malware or malicious active payload detected in uploaded document: " + scanResult.threatName());
            } else if (scanResult.status() == ScanResult.ScanStatus.CLEAN) {
                scanStatus = "CLEAN";
            } else if (scanResult.status() == ScanResult.ScanStatus.PENDING) {
                scanStatus = "PENDING_SCAN";
            } else {
                boolean failClosed = getIngestionProperties().isFailClosedScanning();
                if (failClosed) {
                    log.error("Malware scanner returned failure status [{}] for user {} under fail-closed policy: {}",
                            scanResult.status(), user.getId(), scanResult.details());
                    throw new com.hyrrapp.common.exception.ServiceUnavailableException(
                            "Document malware verification failed or timed out: " + (scanResult.details() != null ? scanResult.details() : "Scanner unavailable"));
                }
                scanStatus = "SCAN_FAILED";
            }
        }

        // Store file bytes using storage abstraction
        String storageRef = documentStorageService.storeDocument(user.getId(), vf.rawFilename(), vf.bytes());

        // Handle primary flag
        boolean shouldBePrimary = Boolean.TRUE.equals(isPrimary) || !userDocumentRepository.existsByUserIdAndPrimaryTrue(user.getId());
        if (shouldBePrimary) {
            unsetExistingPrimary(user.getId());
        }

        UserDocument doc = UserDocument.builder()
                .user(user)
                .originalFilename(vf.rawFilename())
                .storageReference(storageRef)
                .category("RESUME")
                .mimeType(vf.mimeType())
                .fileSize(file.getSize())
                .fileChecksum(vf.checksum())
                .primary(shouldBePrimary)
                .version(1)
                .active(true)
                .scanStatus(scanStatus)
                .description(description != null ? description.trim() : null)
                .build();

        UserDocument saved = userDocumentRepository.save(doc);
        if (resumeVersionService != null) {
            try {
                resumeVersionService.createInitialVersion(user, saved, vf.checksum(), description);
            } catch (Exception ex) {
                log.warn("Failed to create initial ResumeVersion on upload: {}", ex.getMessage());
            }
        }
        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.resume.uploaded", user.getId(), Map.of(
                "candidateId", user.getId(),
                "resumeId", saved.getId(),
                "filename", saved.getOriginalFilename(),
                "version", saved.getVersion(),
                "isPrimary", saved.getPrimary()
        ));

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CandidateResumeDto uploadResumeVersion(UserPrincipal principal, Long parentResumeId, MultipartFile file, String description) {
        User user = resolveUser(principal);
        if (parentResumeId == null) {
            throw new BadRequestException("Parent resume ID is required to create a new version");
        }

        UserDocument parentDoc = userDocumentRepository.findById(parentResumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Parent resume not found with ID: " + parentResumeId));

        if (!parentDoc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume");
        }

        ValidatedResumeFile vf = validateAndReadResumeFile(file);

        // Content hashing duplicate upload protection
        if (getIngestionProperties().isDuplicateDetectionEnabled() && vf.checksum() != null) {
            Optional<UserDocument> existingDoc = userDocumentRepository
                    .findByUserIdAndCategoryAndFileChecksumAndActiveTrue(user.getId(), "RESUME", vf.checksum());
            if (existingDoc.isPresent()) {
                log.info("Duplicate resume version detected with checksum [{}] for candidate user {}; returning existing resume ID {}",
                        vf.checksum(), user.getId(), existingDoc.get().getId());
                if (resumeVersionService != null) {
                    try {
                        resumeVersionService.recordDuplicateUpload(user, parentDoc.getId(), vf.checksum());
                    } catch (Exception ex) {
                        log.warn("Failed to record duplicate upload audit: {}", ex.getMessage());
                    }
                }
                return mapToDto(existingDoc.get());
            }
        }

        // Perform inline malware & active content inspection
        String scanStatus = "UNSCANNED";
        DocumentMalwareScanner scanner = malwareScannerProvider != null ? malwareScannerProvider.getIfAvailable() : null;
        if (scanner != null && scanner.isAvailable()) {
            ScanResult scanResult = scanner.scan(vf.bytes(), vf.rawFilename(), vf.mimeType());
            if (scanResult.status() == ScanResult.ScanStatus.INFECTED) {
                log.warn("ALERT: Malware signature [{}] detected during resume version upload for user {}", scanResult.threatName(), user.getId());
                throw new BadRequestException("Malware or malicious active payload detected in uploaded document: " + scanResult.threatName());
            } else if (scanResult.status() == ScanResult.ScanStatus.CLEAN) {
                scanStatus = "CLEAN";
            } else if (scanResult.status() == ScanResult.ScanStatus.PENDING) {
                scanStatus = "PENDING_SCAN";
            } else {
                boolean failClosed = getIngestionProperties().isFailClosedScanning();
                if (failClosed) {
                    log.error("Malware scanner returned failure status [{}] for version upload user {} under fail-closed policy: {}",
                            scanResult.status(), user.getId(), scanResult.details());
                    throw new com.hyrrapp.common.exception.ServiceUnavailableException(
                            "Document malware verification failed or timed out: " + (scanResult.details() != null ? scanResult.details() : "Scanner unavailable"));
                }
                scanStatus = "SCAN_FAILED";
            }
        }

        String storageRef = documentStorageService.storeDocument(user.getId(), vf.rawFilename(), vf.bytes());

        int nextVersion = (parentDoc.getVersion() != null ? parentDoc.getVersion() : 1) + 1;
        boolean wasPrimary = Boolean.TRUE.equals(parentDoc.getPrimary());

        // Unset primary on parent if this version will be primary
        if (wasPrimary) {
            parentDoc.setPrimary(false);
            userDocumentRepository.save(parentDoc);
        }

        UserDocument newVersion = UserDocument.builder()
                .user(user)
                .originalFilename(vf.rawFilename())
                .storageReference(storageRef)
                .category("RESUME")
                .mimeType(vf.mimeType())
                .fileSize(file.getSize())
                .fileChecksum(vf.checksum())
                .primary(wasPrimary)
                .version(nextVersion)
                .active(true)
                .scanStatus(scanStatus)
                .parentDocumentId(parentDoc.getId())
                .description(description != null ? description.trim() : parentDoc.getDescription())
                .build();

        UserDocument saved = userDocumentRepository.save(newVersion);
        if (resumeVersionService != null) {
            try {
                resumeVersionService.createNextVersion(user, parentDoc.getId(), saved, vf.checksum(), description,
                        com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType.VERSION_UPLOAD);
            } catch (Exception ex) {
                log.warn("Failed to create next ResumeVersion on version upload: {}", ex.getMessage());
            }
        }
        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.resume.version_created", user.getId(), Map.of(
                "candidateId", user.getId(),
                "resumeId", saved.getId(),
                "parentResumeId", parentDoc.getId(),
                "version", saved.getVersion()
        ));

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateResumeDto> listResumes(UserPrincipal principal) {
        User user = resolveUser(principal);
        return userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(user.getId()).stream()
                .filter(d -> "RESUME".equalsIgnoreCase(d.getCategory()))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateResumeDto getResume(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));
        return mapToDto(doc);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateResumeDto getResumeMetadata(UserPrincipal principal, Long resumeId) {
        return getResume(principal, resumeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateResumeDto> getResumeVersions(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume");
        }

        Long rootId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();
        return userDocumentRepository.findByParentDocumentIdOrIdOrderByVersionAsc(rootId, rootId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void setDefaultResume(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Active resume not found with ID: " + resumeId));

        unsetExistingPrimary(user.getId());
        doc.setPrimary(true);
        userDocumentRepository.save(doc);

        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.resume.default_changed", user.getId(), Map.of(
                "candidateId", user.getId(),
                "defaultResumeId", doc.getId()
        ));
    }

    @Override
    @Transactional
    public void deactivateOrDeleteResume(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume");
        }

        // Soft-deactivate to ensure historical job application references remain preserved!
        doc.setActive(false);
        boolean wasPrimary = Boolean.TRUE.equals(doc.getPrimary());
        doc.setPrimary(false);
        userDocumentRepository.save(doc);

        // If this was primary, promote the most recent active resume to primary
        if (wasPrimary) {
            userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(user.getId()).stream()
                    .filter(d -> "RESUME".equalsIgnoreCase(d.getCategory()))
                    .findFirst()
                    .ifPresent(nextPrimary -> {
                        nextPrimary.setPrimary(true);
                        userDocumentRepository.save(nextPrimary);
                    });
        }

        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.resume.deleted", user.getId(), Map.of(
                "candidateId", user.getId(),
                "resumeId", doc.getId()
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadResume(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to download this resume");
        }

        if ("INFECTED".equalsIgnoreCase(doc.getScanStatus()) || "QUARANTINED".equalsIgnoreCase(doc.getScanStatus()) || "SCAN_FAILED".equalsIgnoreCase(doc.getScanStatus())) {
            throw new AccessDeniedException("This document is quarantined due to detected security risks or failed security verification and cannot be accessed.");
        }

        byte[] content = documentStorageService.retrieveDocument(doc.getStorageReference());

        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                auditLogServiceProvider.getIfAvailable().logAction(
                        user.getId(),
                        user.getEmail(),
                        doc.getId(),
                        user.getEmail(),
                        "RESUME_DOWNLOADED",
                        "Candidate downloaded own resume document #" + doc.getId(),
                        "DATA_ACCESS",
                        com.hyrrapp.modules.superadmin.entity.AuditSeverity.LOW,
                        "SUCCESS",
                        null,
                        "{\"resumeId\":" + doc.getId() + ",\"action\":\"download\"}"
                );
            } catch (Exception e) {
                log.warn("Failed to record audit log for candidate resume download: {}", e.getMessage());
            }
        }

        return content;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadApplicationResume(UserPrincipal recruiterPrincipal, Long applicationId, Long resumeId) {
        if (recruiterPrincipal == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication required");
        }
        User actor = resolveUser(recruiterPrincipal);
        if (!actor.isEnabled() || !Objects.equals(actor.getId(), recruiterPrincipal.getId())) {
            throw new AccessDeniedException("Authenticated account is not allowed to download resumes");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        // Enforce application resume link
        if (application.getResumeDocumentId() == null || !application.getResumeDocumentId().equals(resumeId)) {
            throw new BadRequestException("Requested resume ID is not bound to application ID: " + applicationId);
        }

        boolean isSuperAdmin = actor.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN
                || actor.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN;
        boolean isRecruiter = recruiterPrincipal.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_RECRUITER") || a.getAuthority().equals("ROLE_HIRING_MANAGER") ||
                a.getAuthority().equals("ROLE_COMPANY_OWNER") || a.getAuthority().equals("ROLE_COMPANY_ADMIN")
        );
        boolean isInterviewer = recruiterPrincipal.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_INTERVIEWER")
        );
        boolean isAssignedToInterview = isInterviewer && interviewRepository != null &&
                interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId).stream()
                        .anyMatch(iv -> iv.getInterviewer() != null && iv.getInterviewer().getId().equals(recruiterPrincipal.getId()));

        if (!isSuperAdmin) {
            if (isRecruiter) {
                if (applicationRecruiterAuthorization == null) {
                    throw new AccessDeniedException("Application authorization is unavailable");
                }
                applicationRecruiterAuthorization.authorizeApplication(application, recruiterPrincipal.getUsername(), "VIEW_APPLICATIONS");
            } else {
                if (!isAssignedToInterview || applicationRecruiterAuthorization == null
                        || companyMemberRepository == null || companyAccessPolicyService == null) {
                    throw new AccessDeniedException("Only authorized recruiters, hiring managers, and assigned interviewers can access candidate application resumes");
                }
                Long companyId = applicationRecruiterAuthorization.resolveCompanyId(application);
                Long selectedTenant = com.hyrrapp.common.tenant.TenantContextHolder.getTenantId();
                if (selectedTenant != null && !selectedTenant.equals(companyId)) {
                    throw new AccessDeniedException("Application is outside the selected company");
                }
                companyAccessPolicyService.enforceRecruitmentAccess(companyId);
                var member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                        .orElseThrow(() -> new AccessDeniedException("Active interviewer membership is required"));
                if (member.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE
                        || member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.INTERVIEWER) {
                    throw new AccessDeniedException("Active interviewer membership is required");
                }
            }
        }

        if (fairHiringService == null || !fairHiringService.isResumeDownloadAllowed(application, recruiterPrincipal.getUsername(), recruiterPrincipal.getAuthorities())) {
            throw new AccessDeniedException("Resume download is restricted during blind screening to prevent candidate identity exposure. Candidate details must be revealed before downloading raw resumes.");
        }

        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        if (application.getUserId() == null || !application.getUserId().equals(doc.getUserId())
                || !"RESUME".equalsIgnoreCase(doc.getCategory())) {
            throw new AccessDeniedException("Resume does not belong to the application candidate");
        }

        if ("INFECTED".equalsIgnoreCase(doc.getScanStatus()) || "QUARANTINED".equalsIgnoreCase(doc.getScanStatus()) || "SCAN_FAILED".equalsIgnoreCase(doc.getScanStatus())) {
            throw new AccessDeniedException("This document is quarantined due to detected security risks or failed security verification and cannot be accessed.");
        }

        byte[] content = documentStorageService.retrieveDocument(doc.getStorageReference());

        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                Long tenantId = application.getCompanyId();
                String targetEmail = application.getCandidateEmailSnapshot() != null ? application.getCandidateEmailSnapshot() : (application.getUser() != null ? application.getUser().getEmail() : null);
                auditLogServiceProvider.getIfAvailable().logAction(
                        recruiterPrincipal.getId(),
                        recruiterPrincipal.getUsername(),
                        doc.getId(),
                        targetEmail,
                        "APPLICATION_RESUME_DOWNLOADED",
                        "Recruiter downloaded resume #" + doc.getId() + " for application #" + applicationId,
                        "DATA_ACCESS",
                        com.hyrrapp.modules.superadmin.entity.AuditSeverity.MEDIUM,
                        "SUCCESS",
                        tenantId,
                        "{\"applicationId\":" + applicationId + ",\"resumeId\":" + doc.getId() + ",\"action\":\"recruiter_download\"}"
                );
            } catch (Exception e) {
                log.warn("Failed to record audit log for recruiter resume download: {}", e.getMessage());
            }
        }

        return content;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] previewResume(UserPrincipal principal, Long resumeId) {
        return downloadResume(principal, resumeId);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] previewApplicationResume(UserPrincipal recruiterPrincipal, Long applicationId, Long resumeId) {
        return downloadApplicationResume(recruiterPrincipal, applicationId, resumeId);
    }

    @Override
    @Transactional
    public CandidateResumeDto updateResumeMetadata(UserPrincipal principal, Long resumeId, String originalFilename, String description) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Active resume not found with ID: " + resumeId));

        if (originalFilename != null && !originalFilename.isBlank()) {
            String safeName = originalFilename.trim();
            if (safeName.contains("..") || safeName.contains("/") || safeName.contains("\\") || safeName.contains("\0")) {
                throw new BadRequestException("Invalid or unsafe filename characters");
            }
            doc.setOriginalFilename(safeName);
        }

        if (description != null) {
            doc.setDescription(description.trim());
        }

        UserDocument saved = userDocumentRepository.save(doc);
        evictProfileCaches(user.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public String generateShareToken(UserPrincipal principal, Long resumeId, int durationMinutes) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Active resume not found with ID: " + resumeId));

        if ("INFECTED".equalsIgnoreCase(doc.getScanStatus()) || "QUARANTINED".equalsIgnoreCase(doc.getScanStatus()) || "SCAN_FAILED".equalsIgnoreCase(doc.getScanStatus())) {
            throw new AccessDeniedException("Quarantined documents or documents that failed security verification cannot be shared");
        }

        int clampedDuration = Math.max(1, Math.min(durationMinutes, 1440)); // 1 min to 24 hours
        String token = UUID.randomUUID().toString().replace("-", "");
        activeShares.put(token, new SharedResumeRecord(doc.getId(), user.getId(), Instant.now().plus(clampedDuration, ChronoUnit.MINUTES)));
        return token;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] getSharedResumeContent(String token) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException("Share token must not be blank");
        }
        SharedResumeRecord record = activeShares.get(token);
        if (record == null) {
            throw new ResourceNotFoundException("Share link not found or has been revoked");
        }
        if (record.expiresAt().isBefore(Instant.now())) {
            activeShares.remove(token);
            throw new BadRequestException("Share link has expired");
        }

        UserDocument doc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(record.resumeId(), record.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Shared resume document is no longer available"));

        if ("INFECTED".equalsIgnoreCase(doc.getScanStatus()) || "QUARANTINED".equalsIgnoreCase(doc.getScanStatus()) || "SCAN_FAILED".equalsIgnoreCase(doc.getScanStatus())) {
            throw new AccessDeniedException("Shared document is quarantined or failed security verification and cannot be downloaded");
        }

        return documentStorageService.retrieveDocument(doc.getStorageReference());
    }

    @Override
    public void revokeShareToken(UserPrincipal principal, Long resumeId, String token) {
        User user = resolveUser(principal);
        SharedResumeRecord record = activeShares.get(token);
        if (record != null && record.userId().equals(user.getId()) && record.resumeId().equals(resumeId)) {
            activeShares.remove(token);
        }
    }

    // ==========================================
    // VALIDATION & HELPERS
    // ==========================================
    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getUsername() == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication required");
        }
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found"));
    }

    private void unsetExistingPrimary(Long userId) {
        userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(userId).ifPresent(p -> {
            p.setPrimary(false);
            userDocumentRepository.save(p);
        });
    }

    private ValidatedResumeFile validateAndReadResumeFile(MultipartFile file) {
        return getValidator().validateAndRead(file);
    }

    private CandidateResumeDto mapToDto(UserDocument doc) {
        return CandidateResumeDto.builder()
                .id(doc.getId())
                .candidateId(doc.getUser().getId())
                .originalFilename(doc.getOriginalFilename())
                .category(doc.getCategory())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .fileChecksum(doc.getFileChecksum())
                .primary(Boolean.TRUE.equals(doc.getPrimary()))
                .version(doc.getVersion() != null ? doc.getVersion() : 1)
                .active(Boolean.TRUE.equals(doc.getActive()))
                .scanStatus(doc.getScanStatus() != null ? doc.getScanStatus() : "UNSCANNED")
                .parentDocumentId(doc.getParentDocumentId())
                .description(doc.getDescription())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .downloadUri("/api/v1/candidates/me/resumes/" + doc.getId() + "/download")
                .previewUri("/api/v1/candidates/me/resumes/" + doc.getId() + "/preview")
                .build();
    }

    private void evictProfileCaches(Long userId) {
        try {
            CacheManager cacheManager = cacheManagerProvider.getIfAvailable();
            if (cacheManager != null) {
                var candidatesCache = cacheManager.getCache("hirr_candidates");
                if (candidatesCache != null) candidatesCache.evict(userId);
                var dashboardCache = cacheManager.getCache("hirr_dashboard");
                if (dashboardCache != null) dashboardCache.evict(userId);
            }
        } catch (Exception ex) {
            log.warn("Failed to evict candidate resume caches for userId {}: {}", userId, ex.getMessage());
        }
    }

    private void publishCandidateEvent(String eventType, Long candidateId, Map<String, Object> payload) {
        try {
            TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
            if (outboxService != null) {
                EventEnvelope envelope = EventEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .aggregateType("CANDIDATE_RESUME")
                        .aggregateId(String.valueOf(candidateId))
                        .tenantId(null)
                        .correlationId(UUID.randomUUID().toString())
                        .payload(payload)
                        .occurredAt(Instant.now())
                        .build();
                outboxService.recordEnvelope(envelope);
            }
        } catch (Exception ex) {
            log.warn("Failed to publish outbox event {}: {}", eventType, ex.getMessage());
        }
    }
}
