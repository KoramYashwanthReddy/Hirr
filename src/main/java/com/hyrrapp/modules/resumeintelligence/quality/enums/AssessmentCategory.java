package com.hyrrapp.modules.resumeintelligence.quality.enums;

import lombok.Getter;

/**
 * Functional category evaluated by the resume quality and completeness assessment engine.
 */
@Getter
public enum AssessmentCategory {
    CONTACT_INFORMATION("Contact Information", 20, true),
    PROFESSIONAL_SUMMARY("Professional Summary", 0, false),
    SKILLS("Skills & Competencies", 20, true),
    EMPLOYMENT_HISTORY("Employment History", 30, true),
    EDUCATION("Education & Academics", 15, true),
    CERTIFICATIONS("Certifications", 0, false),
    PROJECTS("Projects", 0, false),
    LANGUAGES("Languages", 0, false),
    DOCUMENT_STRUCTURE("Document Structure", 15, true);

    private final String displayName;
    private final int weight;
    private final boolean coreCategory;

    AssessmentCategory(String displayName, int weight, boolean coreCategory) {
        this.displayName = displayName;
        this.weight = weight;
        this.coreCategory = coreCategory;
    }
}

