package com.hyrrapp.search.document;

import com.hyrrapp.search.model.CompanySearchProjection;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class CompanySearchDocumentMapper implements SearchDocumentMapper<CompanySearchProjection> {

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.COMPANY;
    }

    @Override
    public SearchDocumentEnvelope toDocument(CompanySearchProjection company) {
        Objects.requireNonNull(company, "CompanySearchProjection must not be null");
        Objects.requireNonNull(company.getId(), "Company id must not be null");

        String docId = SearchDocumentId.of(SearchEntityType.COMPANY, company.getId()).getValue();

        StringBuilder contentBuilder = new StringBuilder();
        if (company.getName() != null) contentBuilder.append(company.getName()).append(" ");
        if (company.getIndustry() != null) contentBuilder.append(company.getIndustry()).append(" ");
        if (company.getLocation() != null) contentBuilder.append(company.getLocation()).append(" ");
        if (company.getDescription() != null) contentBuilder.append(company.getDescription());

        String status = company.getStatus() != null && !company.getStatus().isBlank() 
                ? company.getStatus().trim().toUpperCase() 
                : "ACTIVE";
        boolean verified = Boolean.TRUE.equals(company.getVerified());
        SearchVisibility visibility = resolveVisibility(status, verified);

        SearchDocumentEnvelope envelope = SearchDocumentEnvelope.builder()
                .id(docId)
                .entityType(SearchEntityType.COMPANY)
                .sourceId(company.getId())
                .companyId(company.getId()) // For companies, owning organization is itself
                .schemaVersion(SearchDocumentEnvelope.CURRENT_SCHEMA_VERSION)
                .title(company.getName() != null && !company.getName().isBlank() ? company.getName().trim() : "Unnamed Organization")
                .content(contentBuilder.toString().trim())
                .visibility(visibility)
                .sourceUpdatedAt(company.getUpdatedAt())
                .build();

        envelope.addAttribute("industry", company.getIndustry() != null ? company.getIndustry().trim() : "");
        envelope.addAttribute("location", company.getLocation() != null ? company.getLocation().trim() : "");
        envelope.addAttribute("website", company.getWebsite() != null ? company.getWebsite().trim() : "");
        envelope.addAttribute("sizeRange", company.getSizeRange() != null ? company.getSizeRange().trim() : "");
        envelope.addAttribute("logoUrl", company.getLogoUrl() != null ? company.getLogoUrl().trim() : "");
        envelope.addAttribute("activeJobsCount", company.getActiveJobsCount() != null ? company.getActiveJobsCount() : 0);
        envelope.addAttribute("verified", verified);
        envelope.addAttribute("status", status);

        envelope.validate();
        return envelope;
    }

    private SearchVisibility resolveVisibility(String status, boolean verified) {
        if ("DELETED".equals(status) || "ARCHIVED".equals(status)) {
            return SearchVisibility.DELETED;
        }
        if (verified && "ACTIVE".equals(status)) {
            return SearchVisibility.PUBLIC;
        }
        return SearchVisibility.COMPANY_INTERNAL;
    }
}

