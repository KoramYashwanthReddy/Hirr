package com.hyrrapp.modules.resumeintelligence.contact.dto;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedContactFieldDto {
    private ContactFieldType fieldType;
    private String fieldTypeDisplay;
    private String rawValue;
    private String normalizedValue;
    private ContactFieldStatus status;
    private String statusDisplay;
    private String sourceSection;
    private int startLine;
    private int endLine;
    private String ruleId;
    private String confidenceReason;
    private boolean isAmbiguous;
    private boolean requiresConfirmation;

    public static ExtractedContactFieldDto fromModel(ExtractedContactField model) {
        if (model == null) return null;
        return ExtractedContactFieldDto.builder()
                .fieldType(model.getFieldType())
                .fieldTypeDisplay(model.getFieldType() != null ? model.getFieldType().getDisplayName() : null)
                .rawValue(model.getRawValue())
                .normalizedValue(model.getNormalizedValue())
                .status(model.getStatus())
                .statusDisplay(model.getStatus() != null ? model.getStatus().getDescription() : null)
                .sourceSection(model.getSourceSection())
                .startLine(model.getStartLine())
                .endLine(model.getEndLine())
                .ruleId(model.getRuleId())
                .confidenceReason(model.getConfidenceReason())
                .isAmbiguous(model.isAmbiguous())
                .requiresConfirmation(model.isRequiresConfirmation())
                .build();
    }
}

