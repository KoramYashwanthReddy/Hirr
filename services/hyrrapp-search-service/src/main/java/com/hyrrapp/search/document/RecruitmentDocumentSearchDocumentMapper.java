package com.hyrrapp.search.document;

import com.hyrrapp.search.model.RecruitmentDocumentSearchProjection;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class RecruitmentDocumentSearchDocumentMapper implements SearchDocumentMapper<RecruitmentDocumentSearchProjection> {

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.DOCUMENT;
    }

    @Override
    public SearchDocumentEnvelope toDocument(RecruitmentDocumentSearchProjection doc) {
        Objects.requireNonNull(doc, "RecruitmentDocumentSearchProjection must not be null");
        Objects.requireNonNull(doc.getId(), "Document id must not be null");

        String docId = SearchDocumentId.of(SearchEntityType.DOCUMENT, doc.getId()).getValue();

        String title = doc.getTitle() != null && !doc.getTitle().isBlank()
                ? doc.getTitle().trim()
                : (doc.getOriginalFilename() != null && !doc.getOriginalFilename().isBlank()
                ? doc.getOriginalFilename().trim()
                : "Untitled Document");

        String category = doc.getDocumentCategory() != null && !doc.getDocumentCategory().isBlank()
                ? doc.getDocumentCategory().trim().toUpperCase()
                : "OTHER";

        StringBuilder contentBuilder = new StringBuilder();
        contentBuilder.append(title).append(" ");
        contentBuilder.append(category).append(" ");
        if (doc.getOriginalFilename() != null) {
            contentBuilder.append(doc.getOriginalFilename()).append(" ");
        }
        if (doc.getContentSummary() != null && !doc.getContentSummary().isBlank()) {
            contentBuilder.append(doc.getContentSummary());
        }

        boolean active = !Boolean.FALSE.equals(doc.getIsActive());
        boolean isPublic = Boolean.TRUE.equals(doc.getIsPublic());
        String verificationStatus = doc.getVerificationStatus() != null && !doc.getVerificationStatus().isBlank()
                ? doc.getVerificationStatus().trim().toUpperCase()
                : "UNVERIFIED";

        SearchVisibility visibility = resolveVisibility(active, isPublic, verificationStatus);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id(docId)
                .entityType(SearchEntityType.DOCUMENT)
                .sourceId(doc.getId())
                .companyId(doc.getCompanyId())
                .schemaVersion(SearchDocumentEnvelope.CURRENT_SCHEMA_VERSION)
                .title(title)
                .content(contentBuilder.toString().trim())
                .visibility(visibility)
                .sourceUpdatedAt(doc.getUpdatedAt())
                .build();

        envelope.addAttribute("documentCategory", category);
        envelope.addAttribute("originalFilename", doc.getOriginalFilename() != null ? doc.getOriginalFilename().trim() : "");
        envelope.addAttribute("mimeType", doc.getMimeType() != null ? doc.getMimeType().trim().toLowerCase() : "application/octet-stream");
        envelope.addAttribute("fileSize", doc.getFileSize() != null ? doc.getFileSize() : 0L);
        envelope.addAttribute("fileChecksum", doc.getFileChecksum() != null ? doc.getFileChecksum().trim() : "");
        envelope.addAttribute("verificationStatus", verificationStatus);
        envelope.addAttribute("candidateId", doc.getCandidateId());
        envelope.addAttribute("applicationId", doc.getApplicationId());
        envelope.addAttribute("ownerId", doc.getOwnerId());
        envelope.addAttribute("isActive", active);
        envelope.addAttribute("isPublic", isPublic);

        envelope.validate();
        return envelope;
    }

    private SearchVisibility resolveVisibility(boolean active, boolean isPublic, String verificationStatus) {
        if (!active) {
            return SearchVisibility.DELETED;
        }
        if (isPublic && "VERIFIED".equals(verificationStatus)) {
            return SearchVisibility.PUBLIC;
        }
        return SearchVisibility.COMPANY_INTERNAL;
    }
}

