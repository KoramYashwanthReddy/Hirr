package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
import com.hyrrapp.modules.company.repository.VerificationWorkflowStageDefinitionRepository;
import com.hyrrapp.modules.company.validation.CompanyVerificationValidator;
import com.hyrrapp.modules.superadmin.entity.Company;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationDocumentService {

    private final VerificationDocumentRepository documentRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;
    private final CompanyWorkflowEngineService workflowEngine;
    private final VerificationWorkflowStageDefinitionRepository stageDefinitionRepository;
    private final CompanyVerificationValidator validator;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.company.repository.VerificationAuditEventRepository auditEventRepository;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB

    @Transactional
    public VerificationDocumentResponse uploadDocument(Long caseId, VerificationDocumentType docType, MultipartFile file, String currentUserEmail) {
        return uploadDocument(caseId, docType, file, null, currentUserEmail);
    }

    @Transactional
    public VerificationDocumentResponse uploadDocument(Long caseId, VerificationDocumentType docType, MultipartFile file,
                                                       String stageKey, String currentUserEmail) {
        User uploader = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        CompanyVerificationCase vCase = caseRepository.findByIdForUpdate(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        validateCompanyDocumentAccess(vCase, uploader, false);
        byte[] bytes = readAndValidateFile(file);

        String checksum;
        try {
            checksum = calculateSHA256(bytes);
        } catch (Exception e) {
            throw new BadRequestException("Could not validate uploaded document content");
        }

        VerificationStage docStage;
        if (stageKey != null && !stageKey.isBlank()) {
            Company stageCompany = vCase.getCompany();
            companyMemberRepository.findByCompanyIdAndUserId(stageCompany.getId(), uploader.getId())
                    .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE)
                    .filter(member -> member.getRole() == CompanyRole.COMPANY_OWNER || member.getRole() == CompanyRole.COMPANY_ADMIN)
                    .orElseThrow(() -> new UnauthorizedException("Active company owner or admin membership is required to attach stage evidence"));
            if (Boolean.TRUE.equals(stageCompany.getDeleted()) || "DELETED".equalsIgnoreCase(stageCompany.getStatus())
                    || "SUSPENDED".equalsIgnoreCase(stageCompany.getStatus())) {
                throw new UnauthorizedException("Access denied: company is not active");
            }
            VerificationStageType supportedStageType;
            try {
                supportedStageType = VerificationStageType.valueOf(stageKey.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BadRequestException("Evidence can only be attached to a supported verification stage.");
            }
            docStage = stageRepository.findByVerificationCaseIdAndStageKey(caseId, stageKey)
                    .orElseThrow(() -> new ResourceNotFoundException("Verification stage not found for this case"));
            if (docStage.getStageType() != supportedStageType) {
                throw new BadRequestException("The selected stage does not match a supported stage identity.");
            }
            if (!docStage.isApplicable() || (docStage.getStatus() != VerificationStageStatus.IN_PROGRESS
                    && docStage.getStatus() != VerificationStageStatus.ACTION_REQUIRED
                    && docStage.getStatus() != VerificationStageStatus.CHANGES_REQUESTED)) {
                throw new BadRequestException("Start an available stage before attaching evidence to it.");
            }
            validateConfiguredEvidenceType(vCase, docStage, docType);
        } else {
            // Preserve the legacy portal contract for uploads that are not stage-scoped.
            docStage = stageRepository.findByVerificationCaseIdAndStageType(caseId, VerificationStageType.DOCUMENT_VERIFICATION)
                    .orElse(null);
        }

        // Check if existing document of this type exists and update version history
        Optional<VerificationDocument> existingDocOpt = documentRepository.findTopByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(caseId, docType);
        int nextVersion = 1;
        Long parentDocId = null;

        if (existingDocOpt.isPresent()) {
            VerificationDocument existingDoc = existingDocOpt.get();
            nextVersion = (existingDoc.getVersionNumber() != null ? existingDoc.getVersionNumber() : 1) + 1;
            parentDocId = existingDoc.getParentDocumentId() != null ? existingDoc.getParentDocumentId() : existingDoc.getId();
        }

        String ext = getFileExtension(file.getOriginalFilename());
        String safeKey = String.format("evidence/company-%d/case-%d/%s-v%d-%s%s",
                vCase.getCompany().getId(),
                vCase.getId(),
                docType.name().toLowerCase(Locale.ROOT),
                nextVersion,
                UUID.randomUUID().toString().substring(0, 8),
                ext);

        VerificationDocument doc = VerificationDocument.builder()
                .verificationCase(vCase)
                .verificationStage(docStage)
                .documentType(docType)
                .evidenceCategory(formatCategoryName(docType))
                .storageReference(safeKey)
                .originalFileName(sanitizeFileName(file.getOriginalFilename()))
                .mimeType(normalizeMimeType(file.getContentType()))
                .fileSize(file.getSize())
                .checksum(checksum)
                .status(VerificationDocumentStatus.SUBMITTED)
                .validationStatus("VALID")
                .fileData(bytes)
                .uploadedBy(uploader)
                .uploadedAt(LocalDateTime.now())
                .versionNumber(nextVersion)
                .parentDocumentId(parentDocId)
                .build();

        doc = documentRepository.save(doc);

        String eventStage = docStage != null ? docStage.getStageKey() : "DOCUMENT_VERIFICATION";
        String action = nextVersion > 1 ? "DOCUMENT_REPLACED" : "DOCUMENT_UPLOADED";
        String correlationId = UUID.randomUUID().toString();
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .verificationStage(docStage)
                .actorEmail(uploader.getEmail())
                .actorId(uploader.getId())
                .actorType(uploader.getRole() != null ? uploader.getRole().name() : "USER")
                .action(action)
                .stage(eventStage)
                .details("Evidence recorded: documentId=" + doc.getId() + ", category=" + docType
                        + ", version=" + nextVersion + ", stageKey=" + eventStage + ", storageRef=" + safeKey)
                .correlationId(correlationId)
                .build());

        return mapToDocumentResponse(doc);
    }

    @Transactional(readOnly = true)
    public List<VerificationDocumentResponse> getDocumentsForCase(Long caseId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        validateCompanyDocumentAccess(vCase, user, true);

        return documentRepository.findByVerificationCaseIdOrderByUploadedAtDesc(caseId)
                .stream()
                .map(this::mapToDocumentResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VerificationDocument getDocumentForDownload(Long docId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        VerificationDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));

        validateCompanyDocumentAccess(doc.getVerificationCase(), user, true);

        return doc;
    }

    @Transactional
    public void deleteDocument(Long docId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        VerificationDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));

        validateCompanyDocumentAccess(doc.getVerificationCase(), user, false);

        if (doc.isArchived()) return;
        doc.setArchived(true);
        doc.setDeletedAt(LocalDateTime.now());
        documentRepository.save(doc);

        String stageKey = doc.getVerificationStage() != null ? doc.getVerificationStage().getStageKey() : "DOCUMENT_VERIFICATION";
        auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(doc.getVerificationCase())
                .verificationStage(doc.getVerificationStage())
                .actorEmail(user.getEmail())
                .actorId(user.getId())
                .actorType(user.getRole() != null ? user.getRole().name() : "USER")
                .action("DOCUMENT_ARCHIVED")
                .stage(stageKey)
                .details("Evidence archived: documentId=" + doc.getId() + ", category=" + doc.getDocumentType()
                        + ", version=" + doc.getVersionNumber())
                .correlationId(UUID.randomUUID().toString())
                .build());
    }

    @Transactional(readOnly = true)
    public VerificationDocumentResponse getDocumentMetadata(Long docId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        VerificationDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));

        validateCompanyDocumentAccess(doc.getVerificationCase(), user, true);
        boolean isReviewer = user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.MODERATOR;

        return mapToDocumentResponse(doc, isReviewer);
    }

    @Transactional(readOnly = true)
    public List<VerificationDocumentResponse> getDocumentVersions(Long caseId, VerificationDocumentType docType, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        validateCompanyDocumentAccess(vCase, user, true);
        boolean isReviewer = user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.MODERATOR;

        return documentRepository.findByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(caseId, docType)
                .stream()
                .map(doc -> mapToDocumentResponse(doc, isReviewer))
                .collect(Collectors.toList());
    }

    public void validateOwnershipOrAdmin(CompanyVerificationCase vCase, User user) {
        validateCompanyDocumentAccess(vCase, user, true);
    }

    private void validateCompanyDocumentAccess(CompanyVerificationCase vCase, User user, boolean allowReviewer) {
        if (user == null || !user.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (allowReviewer && (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.MODERATOR)) {
            return;
        }
        if (vCase == null || vCase.getCompany() == null) {
            throw new ResourceNotFoundException("Verification case or associated company not found");
        }

        Company company = vCase.getCompany();
        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new UnauthorizedException("Access denied: company is not active");
        }
        if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new UnauthorizedException("Access denied: company is suspended");
        }

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(company.getId(), user.getId());

        if (memberOpt.isPresent()) {
            CompanyMember member = memberOpt.get();
            if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new UnauthorizedException("Access denied: Your company membership is not active");
            }
            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new UnauthorizedException("Access denied: Only Company Owners and Admins may access verification documents");
            }
            return;
        }

        throw new UnauthorizedException("Access denied: an active Company Owner or Company Admin membership is required");
    }

    private byte[] readAndValidateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded document file cannot be empty");
        }
        validator.validateDocumentMetadata(file.getOriginalFilename(), file.getContentType(), file.getSize(), MAX_FILE_SIZE);
        try {
            byte[] bytes = file.getBytes();
            validateFileSignature(bytes, file.getContentType(), file.getOriginalFilename());
            return bytes;
        } catch (java.io.IOException e) {
            throw new BadRequestException("Could not read uploaded document");
        }
    }

    private void validateFileSignature(byte[] bytes, String declaredMimeType, String fileName) {
        String mime = normalizeMimeType(declaredMimeType);
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        boolean valid = switch (mime) {
            case "application/pdf" -> startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII))
                    && lowerName.endsWith(".pdf");
            case "image/jpeg" -> bytes.length >= 3 && (bytes[0] & 0xff) == 0xff
                    && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff
                    && (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"));
            case "image/png" -> startsWith(bytes, new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a})
                    && lowerName.endsWith(".png");
            default -> false;
        };
        if (!valid) {
            throw new BadRequestException("The uploaded file content does not match its supported file type.");
        }
    }

    private boolean startsWith(byte[] value, byte[] signature) {
        if (value.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if (value[i] != signature[i]) return false;
        }
        return true;
    }

    private String normalizeMimeType(String mimeType) {
        return "image/jpg".equalsIgnoreCase(mimeType) ? "image/jpeg" : mimeType.toLowerCase(Locale.ROOT);
    }

    private void validateConfiguredEvidenceType(CompanyVerificationCase vCase, VerificationStage stage, VerificationDocumentType docType) {
        if (vCase.getWorkflowVersionId() == null) {
            throw new BadRequestException("This case has no bound workflow version for stage evidence.");
        }
        VerificationWorkflowStageDefinition definition = stageDefinitionRepository
                .findByWorkflowVersionIdAndStageKey(vCase.getWorkflowVersionId(), stage.getStageKey())
                .orElseThrow(() -> new BadRequestException("The stage is not defined in this case's bound workflow version."));
        List<String> configuredTypes;
        try {
            configuredTypes = objectMapper.readValue(definition.getRequiredEvidenceTypesJson(), new TypeReference<>() {});
        } catch (Exception e) {
            throw new BadRequestException("The bound workflow has invalid evidence configuration for this stage.");
        }
        boolean isRegStage = "BUSINESS_REGISTRATION".equalsIgnoreCase(stage.getStageKey())
                || stage.getStageType() == VerificationStageType.BUSINESS_REGISTRATION;
        boolean matchesConfigured = configuredTypes != null && configuredTypes.stream().anyMatch(type -> docType.name().equalsIgnoreCase(type));
        boolean matchesRegAlternatives = isRegStage && isSupportedBusinessRegistrationType(docType);

        if (!matchesConfigured && !matchesRegAlternatives) {
            throw new BadRequestException("This evidence category is not configured for the selected stage.");
        }
    }

    public boolean isSupportedBusinessRegistrationType(VerificationDocumentType docType) {
        return docType == VerificationDocumentType.CERTIFICATE_OF_INCORPORATION
                || docType == VerificationDocumentType.BUSINESS_LICENSE
                || docType == VerificationDocumentType.PARTNERSHIP_DEED
                || docType == VerificationDocumentType.OTHER;
    }

    private String calculateSHA256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new BadRequestException("Could not calculate uploaded document checksum");
        }
    }

    private String sanitizeFileName(String fileName) {
        if (fileName == null) return "document.pdf";
        return fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public VerificationDocumentResponse mapToDocumentResponse(VerificationDocument doc) {
        return mapToDocumentResponse(doc, false);
    }

    public VerificationDocumentResponse mapToDocumentResponse(VerificationDocument doc, boolean isReviewer) {
        double sizeInMb = (double) doc.getFileSize() / (1024 * 1024);
        String sizeFormatted = String.format("%.2f MB", sizeInMb < 0.1 ? 0.1 : sizeInMb);

        String reviewerEmail = null;
        if (doc.getReviewedBy() != null) {
            reviewerEmail = isReviewer ? doc.getReviewedBy().getEmail() : "Hirr Compliance Team";
        }

        return VerificationDocumentResponse.builder()
                .id(doc.getId())
                .caseId(doc.getVerificationCase().getId())
                .companyId(doc.getVerificationCase().getCompany() != null ? doc.getVerificationCase().getCompany().getId() : null)
                .stageKey(doc.getVerificationStage() != null ? doc.getVerificationStage().getStageKey() : null)
                .documentType(doc.getDocumentType())
                .evidenceCategory(doc.getEvidenceCategory() != null ? doc.getEvidenceCategory() : formatCategoryName(doc.getDocumentType()))
                .storageReference(doc.getStorageReference())
                .originalFileName(doc.getOriginalFileName())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .fileSizeFormatted(sizeFormatted)
                .checksum(doc.getChecksum())
                .validationStatus(doc.getValidationStatus() != null ? doc.getValidationStatus() : (doc.getStatus() != null ? doc.getStatus().name() : "PENDING"))
                .status(doc.getStatus())
                .uploadedAt(doc.getUploadedAt())
                .uploadedByEmail(doc.getUploadedBy() != null ? doc.getUploadedBy().getEmail() : null)
                .reviewedAt(doc.getReviewedAt())
                .reviewedByEmail(reviewerEmail)
                .reviewNotes(isReviewer ? doc.getReviewNotes() : null)
                .versionNumber(doc.getVersionNumber() != null ? doc.getVersionNumber() : 1)
                .parentDocumentId(doc.getParentDocumentId())
                .archived(doc.isArchived())
                .downloadUrl("/api/company-verification/documents/" + doc.getId() + "/download")
                .build();
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) return ".pdf";
        int lastDot = filename.lastIndexOf('.');
        String ext = filename.substring(lastDot).toLowerCase(Locale.ROOT);
        return ext.matches("^\\.[a-z0-9]{1,10}$") ? ext : ".pdf";
    }

    private String formatCategoryName(VerificationDocumentType docType) {
        if (docType == null) return "Supporting Evidence";
        return switch (docType) {
            case CERTIFICATE_OF_INCORPORATION -> "Certificate of Incorporation or Registration";
            case BUSINESS_LICENSE -> "Business Registration Certificate";
            case PARTNERSHIP_DEED -> "Partnership or Organization Registration Evidence";
            case TAX_REGISTRATION -> "Tax Registration Document";
            case GST_DOCUMENT -> "GST Identification Document";
            case EIN_DOCUMENT -> "Federal Employer Identification Document";
            case PROOF_OF_BUSINESS_ADDRESS -> "Proof of Registered Business Address";
            case OTHER -> "Other Configured Legal Registration Evidence";
        };
    }
}
