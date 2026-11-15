package com.hyrrapp.modules.support.workload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class VerifySkillRequest {

    @NotBlank(message = "Verification status is required")
    @Pattern(regexp = "^(VERIFIED|REJECTED)$", message = "Verification status must be VERIFIED or REJECTED")
    private String verificationStatus;

    private String verificationNotes;

    public VerifySkillRequest() {}

    public VerifySkillRequest(String verificationStatus, String verificationNotes) {
        this.verificationStatus = verificationStatus;
        this.verificationNotes = verificationNotes;
    }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public String getVerificationNotes() { return verificationNotes; }
    public void setVerificationNotes(String verificationNotes) { this.verificationNotes = verificationNotes; }
}

