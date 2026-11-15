package com.hyrrapp.common.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAssessmentRequest {
    private String title;
    private String assessmentName; // alias for title
    private String releaseVersion;
    private String targetRelease; // alias for releaseVersion
    private String environment;
    private String notes;
    private String scopeDescription; // alias for notes

    public String resolveTitle() {
        if (title != null && !title.isBlank()) return title;
        if (assessmentName != null && !assessmentName.isBlank()) return assessmentName;
        return "Production Readiness Assessment";
    }

    public String resolveReleaseVersion() {
        if (releaseVersion != null && !releaseVersion.isBlank()) return releaseVersion;
        if (targetRelease != null && !targetRelease.isBlank()) return targetRelease;
        return "1.0.0-PROD";
    }

    public String resolveNotes() {
        if (notes != null && !notes.isBlank()) return notes;
        return scopeDescription;
    }
}
