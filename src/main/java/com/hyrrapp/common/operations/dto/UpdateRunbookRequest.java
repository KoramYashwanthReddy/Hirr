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
public class UpdateRunbookRequest {
    private String title;
    private String category;
    private String severity;
    private String status;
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
    private String changeSummary;

    public String resolveSymptoms() {
        if (symptoms != null && !symptoms.isBlank()) return symptoms;
        return symptomsList != null ? String.join("\n", symptomsList) : null;
    }

    public String resolveDiagnosticSteps() {
        if (diagnosticSteps != null && !diagnosticSteps.isBlank()) return diagnosticSteps;
        return diagnosticStepsList != null ? String.join("\n", diagnosticStepsList) : null;
    }

    public String resolveRemediationSteps() {
        if (remediationSteps != null && !remediationSteps.isBlank()) return remediationSteps;
        return remediationStepsList != null ? String.join("\n", remediationStepsList) : null;
    }

    public String resolveRollbackSteps() {
        if (rollbackSteps != null && !rollbackSteps.isBlank()) return rollbackSteps;
        return rollbackStepsList != null ? String.join("\n", rollbackStepsList) : null;
    }

    public String resolveVerificationSteps() {
        if (verificationSteps != null && !verificationSteps.isBlank()) return verificationSteps;
        return verificationStepsList != null ? String.join("\n", verificationStepsList) : null;
    }

    public String resolveEscalationCriteria() {
        if (escalationCriteria != null && !escalationCriteria.isBlank()) return escalationCriteria;
        return escalationPath != null ? String.join("\n", escalationPath) : null;
    }
}
