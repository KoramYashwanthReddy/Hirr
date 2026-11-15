package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRunbookRequest {
    private String runbookId;
    private String runbookCode; // alias
    private String title;
    private String category;
    private String severity;
    private String symptoms;
    private List<String> symptomsList; // alias
    private String diagnosticSteps;
    private List<String> diagnosticStepsList; // alias
    private String remediationSteps;
    private List<String> remediationStepsList; // alias
    private String rollbackSteps;
    private List<String> rollbackStepsList; // alias
    private String verificationSteps;
    private List<String> verificationStepsList; // alias
    private String escalationCriteria;
    private List<String> escalationPath; // alias
    private String ownerRole;
    private String relatedAlertRule;
    private String relatedIncidentCategory;

    public String resolveRunbookId() {
        if (runbookId != null && !runbookId.isBlank()) return runbookId;
        return runbookCode;
    }

    public String resolveSymptoms() {
        if (symptoms != null && !symptoms.isBlank()) return symptoms;
        return symptomsList != null ? String.join("\n", symptomsList) : "";
    }

    public String resolveDiagnosticSteps() {
        if (diagnosticSteps != null && !diagnosticSteps.isBlank()) return diagnosticSteps;
        return diagnosticStepsList != null ? String.join("\n", diagnosticStepsList) : "";
    }

    public String resolveRemediationSteps() {
        if (remediationSteps != null && !remediationSteps.isBlank()) return remediationSteps;
        return remediationStepsList != null ? String.join("\n", remediationStepsList) : "";
    }

    public String resolveRollbackSteps() {
        if (rollbackSteps != null && !rollbackSteps.isBlank()) return rollbackSteps;
        return rollbackStepsList != null ? String.join("\n", rollbackStepsList) : "";
    }

    public String resolveVerificationSteps() {
        if (verificationSteps != null && !verificationSteps.isBlank()) return verificationSteps;
        return verificationStepsList != null ? String.join("\n", verificationStepsList) : "";
    }

    public String resolveEscalationCriteria() {
        if (escalationCriteria != null && !escalationCriteria.isBlank()) return escalationCriteria;
        return escalationPath != null ? String.join("\n", escalationPath) : "";
    }
}
