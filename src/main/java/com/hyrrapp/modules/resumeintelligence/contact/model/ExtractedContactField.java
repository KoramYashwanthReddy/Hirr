package com.hyrrapp.modules.resumeintelligence.contact.model;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Immutable atomic extracted contact field with source evidence and confidence reason.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedContactField {
    private ContactFieldType fieldType;
    private String rawValue;
    private String normalizedValue;
    private ContactFieldStatus status;
    private String sourceSection;
    private int startLine;
    private int endLine;
    private String ruleId;
    private String confidenceReason;
    private boolean isAmbiguous;
    private boolean requiresConfirmation;
}

