package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Grounded, ethical suggestions for improving resume clarity or profile evidence.
 * Does not encourage fabrication; strictly guides candidate on documenting real capabilities.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImprovementGuidanceDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String category; // e.g. "SKILLS", "EXPERIENCE", "QUALIFICATIONS"
    private String title;
    private String suggestion;
    private String targetRequirement;
}

