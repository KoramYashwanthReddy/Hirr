package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.recruitment.dto.ApplicationDocumentDto;
import com.hyrrapp.modules.recruitment.dto.RejectDocumentRequest;
import com.hyrrapp.modules.recruitment.dto.VerifyDocumentRequest;
import com.hyrrapp.modules.recruitment.entity.ApplicationDocument;
import com.hyrrapp.modules.recruitment.enums.DocumentVerificationStatus;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import com.hyrrapp.modules.recruitment.repository.ApplicationDocumentRepository;
import com.hyrrapp.modules.recruitment.service.FileContentValidator;
import com.hyrrapp.modules.recruitment.service.RecruitmentDocumentService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentDocumentServiceImpl implements RecruitmentDocumentService {

    private final ApplicationDocumentRepository documentRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ProfileDocumentStorageService storageService;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final FileContentValidator fileValidator;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
    }

    @Override
    @Transactional
    public ApplicationDocumentDto uploadApplicationDocument(
            Long applicationId,
            MultipartFile file,
            RecruitmentDocumentCategory category,
            String notes,
            String username) {

        User user = getAuthenticatedUser(username);

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        boolean isCandidateOwner = application.getUserId() != null && application.getUserId().equals(user.getId());
        boolean isCompanyRecruiter = false;

        if (!isCandidateOwner) {
            try {
                companyAccessPolicyService.enforceRecruitmentAccess(application.getCompanyId(), username, "UPDATE_JOB");
                isCompanyRecruiter = true;
            } catch (Exception e) {
                throw new UnauthorizedException("Access denied: you are neither the candidate nor an authorized recruiter for this application");
            }
        }

        RecruitmentDocumentCategory effectiveCategory = category != null ? category : RecruitmentDocumentCategory.APPLICATION_ATTACHMENT;

        FileContentValidator.ValidatedFilePayload payload = fileValidator.validateAndRead(file);

        String storageRef = storageService.storeDocument(user.getId(), payload.sanitizedFilename(), payload.bytes());

        DocumentVerificationStatus initialStatus = (isCompanyRecruiter && effectiveCategory == RecruitmentDocumentCategory.OFFER_DOCUMENT)
                ? DocumentVerificationStatus.VERIFIED
                : DocumentVerificationStatus.UNVERIFIED;

        ApplicationDocument doc = ApplicationDocument.builder()
                .applicationId(application.getId())
                .companyId(application.getCompanyId())
                .candidateId(application.getUserId() != null ? application.getUserId() : user.getId())
                .documentCategory(effectiveCategory)
                .originalFilename(payload.originalFilename())
                .storageReference(storageRef)
                .mimeType(payload.mimeType())
                .fileSize(payload.size())
                .fileChecksum(payload.checksum())
                .verificationStatus(initialStatus)
                .verificationNotes(notes)
                .isActive(true)
                .build();

        ApplicationDocument saved = documentRepository.save(doc);

        recordAuditLog("UPLOAD_APPLICATION_DOCUMENT", application.getCompanyId(), "APPLICATION_DOCUMENT", saved.getId(), user,
                "Uploaded document: category=" + effectiveCategory + ", filename=" + payload.originalFilename());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ApplicationDocumentDto attachExistingCandidateDocument(
            Long applicationId,
            Long userDocumentId,
            RecruitmentDocumentCategory category,
            String username) {

        User user = getAuthenticatedUser(username);

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (application.getUserId() == null || !application.getUserId().equals(user.getId())) {
            throw new UnauthorizedException("Access denied: you can only attach documents to your own applications");
        }

        UserDocument userDoc = userDocumentRepository.findByIdAndUserIdAndActiveTrue(userDocumentId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate document not found with id: " + userDocumentId));

        RecruitmentDocumentCategory effectiveCategory = category != null ? category : RecruitmentDocumentCategory.RESUME;

        ApplicationDocument doc = ApplicationDocument.builder()
                .applicationId(application.getId())
                .companyId(application.getCompanyId())
                .candidateId(user.getId())
                .userDocumentId(userDoc.getId())
                .documentCategory(effectiveCategory)
                .originalFilename(userDoc.getOriginalFilename())
                .storageReference(userDoc.getStorageReference())
                .mimeType(userDoc.getMimeType())
                .fileSize(userDoc.getFileSize())
                .fileChecksum(userDoc.getFileChecksum())
                .verificationStatus(DocumentVerificationStatus.UNVERIFIED)
                .verificationNotes(userDoc.getDescription())
                .isActive(true)
                .build();

        ApplicationDocument saved = documentRepository.save(doc);

        if (effectiveCategory == RecruitmentDocumentCategory.RESUME) {
            application.setResumeDocumentId(userDoc.getId());
            jobApplicationRepository.save(application);
        }

        recordAuditLog("ATTACH_CANDIDATE_DOCUMENT", application.getCompanyId(), "APPLICATION_DOCUMENT", saved.getId(), user,
                "Attached candidate document #" + userDoc.getId() + " to application #" + application.getId());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationDocumentDto> getApplicationDocuments(Long applicationId, Long companyId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        return documentRepository.findByApplicationIdAndIsActiveTrue(applicationId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationDocumentDto> getCandidateApplicationDocuments(Long applicationId, String username) {
        User user = getAuthenticatedUser(username);

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (application.getUserId() == null || !application.getUserId().equals(user.getId())) {
            throw new UnauthorizedException("Access denied: application does not belong to you");
        }

        return documentRepository.findByApplicationIdAndIsActiveTrue(applicationId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationDocumentDto getDocumentMetadata(Long documentId, Long companyId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        ApplicationDocument doc = documentRepository.findByIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        return mapToDto(doc);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadDocument(Long documentId, Long companyId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_JOBS");

        ApplicationDocument doc = documentRepository.findByIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        if (!Boolean.TRUE.equals(doc.getIsActive())) {
            throw new BadRequestException("Requested document is inactive or has been revoked");
        }

        return storageService.retrieveDocument(doc.getStorageReference());
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadCandidateDocument(Long documentId, String username) {
        User user = getAuthenticatedUser(username);

        ApplicationDocument doc = documentRepository.findByIdAndCandidateId(documentId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        if (!Boolean.TRUE.equals(doc.getIsActive())) {
            throw new BadRequestException("Requested document is inactive or has been revoked");
        }

        return storageService.retrieveDocument(doc.getStorageReference());
    }

    @Override
    @Transactional
    public ApplicationDocumentDto verifyDocument(Long documentId, Long companyId, VerifyDocumentRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        ApplicationDocument doc = documentRepository.findByIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        doc.setVerificationStatus(DocumentVerificationStatus.VERIFIED);
        doc.setVerifiedByUserId(user.getId());
        doc.setVerifiedAt(LocalDateTime.now());
        if (request != null && request.getNotes() != null && !request.getNotes().isBlank()) {
            doc.setVerificationNotes(request.getNotes().trim());
        }

        ApplicationDocument saved = documentRepository.save(doc);

        recordAuditLog("VERIFY_APPLICATION_DOCUMENT", companyId, "APPLICATION_DOCUMENT", doc.getId(), user,
                "Verified document id=" + doc.getId() + " category=" + doc.getDocumentCategory());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ApplicationDocumentDto rejectDocument(Long documentId, Long companyId, RejectDocumentRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        ApplicationDocument doc = documentRepository.findByIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        doc.setVerificationStatus(DocumentVerificationStatus.REJECTED);
        doc.setVerifiedByUserId(user.getId());
        doc.setVerifiedAt(LocalDateTime.now());
        doc.setVerificationNotes("[REJECTED]: " + request.getReason().trim());

        ApplicationDocument saved = documentRepository.save(doc);

        recordAuditLog("REJECT_APPLICATION_DOCUMENT", companyId, "APPLICATION_DOCUMENT", doc.getId(), user,
                "Rejected document id=" + doc.getId() + " reason=" + request.getReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deactivateDocument(Long documentId, Long companyId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        ApplicationDocument doc = documentRepository.findByIdAndCompanyId(documentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with id: " + documentId));

        doc.setIsActive(false);
        documentRepository.save(doc);

        recordAuditLog("DEACTIVATE_APPLICATION_DOCUMENT", companyId, "APPLICATION_DOCUMENT", doc.getId(), user,
                "Deactivated document id=" + doc.getId());
    }

    private ApplicationDocumentDto mapToDto(ApplicationDocument doc) {
        return ApplicationDocumentDto.builder()
                .id(doc.getId())
                .applicationId(doc.getApplicationId())
                .companyId(doc.getCompanyId())
                .candidateId(doc.getCandidateId())
                .userDocumentId(doc.getUserDocumentId())
                .documentCategory(doc.getDocumentCategory())
                .originalFilename(doc.getOriginalFilename())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .fileChecksum(doc.getFileChecksum())
                .verificationStatus(doc.getVerificationStatus())
                .verifiedByUserId(doc.getVerifiedByUserId())
                .verifiedAt(doc.getVerifiedAt())
                .verificationNotes(doc.getVerificationNotes())
                .isActive(doc.getIsActive())
                .downloadUrl("/api/recruitment/documents/" + doc.getId() + "/download")
                .previewUrl("/api/recruitment/documents/" + doc.getId() + "/preview")
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .build();
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist document audit log: {}", e.getMessage());
            }
        }
    }
}

