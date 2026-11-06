package com.hyrrapp.modules.resumeintelligence.orchestration.enums;

import java.util.Collections;
import java.util.List;
import java.util.Set;

public enum ProcessingStageType {
    INGESTION_VALIDATION(1, "Ingestion & Validation", Set.of()),
    TEXT_EXTRACTION(2, "Deterministic Text Extraction", Set.of("INGESTION_VALIDATION")),
    LAYOUT_ADAPTATION(3, "Layout Adaptation & Block Extraction", Set.of("TEXT_EXTRACTION")),
    SECTION_RECOGNITION(4, "FSM Section Recognition", Set.of("TEXT_EXTRACTION")),
    CONTACT_EXTRACTION(5, "Contact & Personal Info Extraction", Set.of("SECTION_RECOGNITION")),
    EXPERIENCE_EXTRACTION(6, "Employment History Extraction", Set.of("SECTION_RECOGNITION")),
    QUALIFICATIONS_EXTRACTION(7, "Qualifications & Education Extraction", Set.of("SECTION_RECOGNITION")),
    SKILL_CANONICALIZATION(8, "Skill Taxonomy & Matching", Set.of("SECTION_RECOGNITION")),
    TIMELINE_INTELLIGENCE(9, "Employment Timeline & Duration", Set.of("EXPERIENCE_EXTRACTION")),
    QUALITY_ASSESSMENT(10, "Quality & Completeness Assessment", Set.of("CONTACT_EXTRACTION", "EXPERIENCE_EXTRACTION", "QUALIFICATIONS_EXTRACTION", "SKILL_CANONICALIZATION", "TIMELINE_INTELLIGENCE")),
    PROVENANCE_INTEGRATION(11, "Provenance & Evidence Integration", Set.of("QUALITY_ASSESSMENT")),
    FINALIZATION(12, "Pipeline Finalization & Status Publication", Set.of("PROVENANCE_INTEGRATION"));

    private final int sequenceOrder;
    private final String displayName;
    private final Set<String> prerequisites;

    ProcessingStageType(int sequenceOrder, String displayName, Set<String> prerequisites) {
        this.sequenceOrder = sequenceOrder;
        this.displayName = displayName;
        this.prerequisites = prerequisites;
    }

    public int getSequenceOrder() {
        return sequenceOrder;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<String> getPrerequisites() {
        return prerequisites;
    }
}

