package com.hyrrapp.modules.company.service;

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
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
    private final CompanyWorkflowEngineService workflowEngine;

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/jpg",
            "image/png"
    );

    @Transactional
    public VerificationDocumentResponse uploadDocument(Long caseId, VerificationDocumentType docType, MultipartFile file, String currentUserEmail) {
        User uploader = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        validateOwnershipOrAdmin(vCase, uploader);
        validateFile(file);

        byte[] bytes;
        String checksum;
        try {
            bytes = file.getBytes();
            checksum = calculateSHA256(bytes);
        } catch (Exception e) {
            log.error("Failed to read file bytes: {}", e.getMessage());
            throw new BadRequestException("Could not read uploaded document");
        }

        // Link stage if available
        VerificationStage docStage = stageRepository.findByVerificationCaseIdAndStageType(caseId, VerificationStageType.DOCUMENT_VERIFICATION)
                .orElse(null);

        // Check if existing document of this type exists and update version history
        Optional<VerificationDocument> existingDocOpt = documentRepository.findTopByVerificationCaseIdAndDocumentTypeOrderByUploadedAtDesc(caseId, docType);
        int nextVersion = 1;
        Long parentDocId = null;

        if (existingDocOpt.isPresent()) {
            VerificationDocument existingDoc = existingDocOpt.get();
            nextVersion = (existingDoc.getVersionNumber() != null ? existingDoc.getVersionNumber() : 1) + 1;
            parentDocId = existingDoc.getParentDocumentId() != null ? existingDoc.getParentDocumentId() : existingDoc.getId();

            if (existingDoc.getStatus() == VerificationDocumentStatus.SUBMITTED || existingDoc.getStatus() == VerificationDocumentStatus.CHANGES_REQUESTED) {
                existingDoc.setStatus(VerificationDocumentStatus.EXPIRED);
                documentRepository.save(existingDoc);
            }
        }

        VerificationDocument doc = VerificationDocument.builder()
                .verificationCase(vCase)
                .verificationStage(docStage)
                .documentType(docType)
                .originalFileName(sanitizeFileName(file.getOriginalFilename()))
                .mimeType(file.getContentType())
                .fileSize(file.getSize())
                .checksum(checksum)
                .status(VerificationDocumentStatus.SUBMITTED)
                .fileData(bytes)
                .uploadedBy(uploader)
                .uploadedAt(LocalDateTime.now())
                .versionNumber(nextVersion)
                .parentDocumentId(parentDocId)
                .build();

        doc = documentRepository.save(doc);

        // Update stage status to RESUBMITTED or SUBMITTED if stage is currently CHANGES_REQUESTED
        if (docStage != null && docStage.getStatus() == VerificationStageStatus.CHANGES_REQUESTED) {
            docStage.setStatus(VerificationStageStatus.RESUBMITTED);
            docStage.setSubmittedAt(LocalDateTime.now());
            stageRepository.save(docStage);

            vCase.setStatus(VerificationCaseStatus.UNDER_REVIEW);
            vCase.setCurrentStage(VerificationStageType.DOCUMENT_VERIFICATION);
            caseRepository.save(vCase);
        }

        workflowEngine.logAuditEvent(vCase, uploader.getEmail(), "DOCUMENT_UPLOADED", "DOCUMENT_VERIFICATION",
                "Uploaded verification document " + doc.getOriginalFileName() + " (" + docType + ")");

        return mapToDocumentResponse(doc);
    }

    @Transactional(readOnly = true)
    public List<VerificationDocumentResponse> getDocumentsForCase(Long caseId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        validateOwnershipOrAdmin(vCase, user);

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

        validateOwnershipOrAdmin(doc.getVerificationCase(), user);

        return doc;
    }

    @Transactional
    public void deleteDocument(Long docId, String currentUserEmail) {
        User user = userRepository.findByEmail(currentUserEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + currentUserEmail));

        VerificationDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + docId));

        validateOwnershipOrAdmin(doc.getVerificationCase(), user);

        documentRepository.delete(doc);

        workflowEngine.logAuditEvent(doc.getVerificationCase(), user.getEmail(), "DOCUMENT_DELETED", "DOCUMENT_VERIFICATION",
                "Deleted verification document " + doc.getOriginalFileName());
    }

    public void validateOwnershipOrAdmin(CompanyVerificationCase vCase, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.MODERATOR) {
            return;
        }
        if (!vCase.getOwnerUser().getId().equals(user.getId())) {
            throw new UnauthorizedException("Access denied: You do not have permission to view or manage documents for this company");
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded document file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("File size exceeds maximum allowed limit of 10MB");
        }

        String mimeType = file.getContentType();
        if (mimeType == null || !ALLOWED_MIME_TYPES.contains(mimeType.toLowerCase())) {
            throw new BadRequestException("Invalid file format. Only PDF, JPG, and PNG documents are allowed.");
        }

        String fileName = file.getOriginalFilename();
        if (fileName != null) {
            String lower = fileName.toLowerCase();
            if (lower.endsWith(".exe") || lower.endsWith(".sh") || lower.endsWith(".bat") || lower.endsWith(".js") || lower.endsWith(".html")) {
                throw new BadRequestException("Executable and script files are not allowed.");
            }
        }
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
            return null;
        }
    }

    private String sanitizeFileName(String fileName) {
        if (fileName == null) return "document.pdf";
        return fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    public VerificationDocumentResponse mapToDocumentResponse(VerificationDocument doc) {
        double sizeInMb = (double) doc.getFileSize() / (1024 * 1024);
        String sizeFormatted = String.format("%.2f MB", sizeInMb < 0.1 ? 0.1 : sizeInMb);

        return VerificationDocumentResponse.builder()
                .id(doc.getId())
                .documentType(doc.getDocumentType())
                .originalFileName(doc.getOriginalFileName())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .fileSizeFormatted(sizeFormatted)
                .checksum(doc.getChecksum())
                .status(doc.getStatus())
                .uploadedAt(doc.getUploadedAt())
                .uploadedByEmail(doc.getUploadedBy() != null ? doc.getUploadedBy().getEmail() : null)
                .reviewedAt(doc.getReviewedAt())
                .reviewedByEmail(doc.getReviewedBy() != null ? doc.getReviewedBy().getEmail() : null)
                .reviewNotes(doc.getReviewNotes())
                .versionNumber(doc.getVersionNumber() != null ? doc.getVersionNumber() : 1)
                .parentDocumentId(doc.getParentDocumentId())
                .downloadUrl("/api/company-verification/documents/" + doc.getId() + "/download")
                .build();
    }
}
