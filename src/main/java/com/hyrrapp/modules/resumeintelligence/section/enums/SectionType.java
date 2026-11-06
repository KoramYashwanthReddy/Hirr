package com.hyrrapp.modules.resumeintelligence.section.enums;

/**
 * Canonical resume section types recognized by the Finite-State-Machine section engine.
 */
public enum SectionType {
    CONTACT("Contact Information", "Candidate contact details, phone, email, address, and links"),
    SUMMARY("Professional Summary", "Executive summary, professional profile, or career overview"),
    OBJECTIVE("Career Objective", "Target role objective or career statement"),
    SKILLS("Skills", "Technical proficiencies, competencies, tools, and technologies"),
    EXPERIENCE("Work Experience", "Professional employment history, job positions, and achievements"),
    EDUCATION("Education", "Academic degrees, universities, credentials, and coursework"),
    CERTIFICATIONS("Certifications", "Professional certifications, licenses, and accreditations"),
    PROJECTS("Projects", "Key technical, personal, or academic project deliverables"),
    LANGUAGES("Languages", "Spoken and written language proficiencies"),
    ACHIEVEMENTS("Achievements", "Notable achievements, milestones, and accomplishments"),
    AWARDS("Awards & Honors", "Formal awards, recognitions, and competitive honors"),
    PUBLICATIONS("Publications", "Authored papers, research articles, and patent filings"),
    VOLUNTEER("Volunteer Experience", "Community service, volunteering, and nonprofit work"),
    MEMBERSHIPS("Professional Memberships", "Industry associations, societies, and affiliations"),
    REFERENCES("References", "Professional references or availability statements"),
    ADDITIONAL("Additional Information", "Interests, hobbies, activities, and miscellaneous notes"),
    PREAMBLE("Preamble / Header", "Candidate name, unclassified top banner, or initial text before first section"),
    UNKNOWN("Unknown / Unclassified", "Unclassified resume content that does not map to a standard section");

    private final String displayName;
    private final String description;

    SectionType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}

