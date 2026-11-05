package com.hyrrapp.search.document;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Enumeration of canonical entity types supported by Hirr Unified Search Platform (HUSP).
 */
@Getter
@RequiredArgsConstructor
public enum SearchEntityType {

    JOB("job", "jobs", "Job Requisitions & Opportunities", true),
    CANDIDATE("candidate", "candidates", "Professional Profiles & Resumes", false),
    COMPANY("company", "companies", "Employers & Organizations", false),
    DOCUMENT("document", "documents", "Recruitment Documents & Attachments", true),
    RECRUITMENT_CONTENT("content", "recruitment_content", "Hiring Templates & Recruitment Guides", false);

    private final String code;
    private final String collectionName;
    private final String description;
    private final boolean tenantScoped;

    public static SearchEntityType fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Entity type code must not be null or blank");
        }
        for (SearchEntityType type : values()) {
            if (type.code.equalsIgnoreCase(code.trim()) || type.name().equalsIgnoreCase(code.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported search entity type code: " + code);
    }
}

