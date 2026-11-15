package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitItemResultRequest {
    private String outcome;
    private String evaluationStatus; // alias
    private String evidenceReference;
    private String evidenceDetails; // alias
    private String evidenceHash;
    private String evidenceArtifactHash; // alias
    private String notes;
    private String evaluationNotes; // alias
    private String justification;

    public String resolveOutcome() {
        if (outcome != null && !outcome.isBlank()) return outcome.toUpperCase();
        if (evaluationStatus != null && !evaluationStatus.isBlank()) return evaluationStatus.toUpperCase();
        return "PASS";
    }

    public String resolveEvidenceReference() {
        if (evidenceReference != null && !evidenceReference.isBlank()) return evidenceReference;
        return evidenceDetails;
    }

    public String resolveEvidenceHash() {
        if (evidenceHash != null && !evidenceHash.isBlank()) return evidenceHash;
        return evidenceArtifactHash;
    }

    public String resolveNotes() {
        if (notes != null && !notes.isBlank()) return notes;
        return evaluationNotes;
    }
}
