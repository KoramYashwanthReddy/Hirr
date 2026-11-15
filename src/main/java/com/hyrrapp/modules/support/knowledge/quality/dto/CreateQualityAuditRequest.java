package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateQualityAuditRequest {

    @NotBlank(message = "Article ID is required")
    @Size(max = 64, message = "Article ID must not exceed 64 characters")
    private String articleId;

    private Integer revisionNumber;

    @Size(max = 64, message = "Audit type must not exceed 64 characters")
    private String auditType; // PERIODIC_REVIEW, AD_HOC, POST_INCIDENT, ACCURACY_CHECK

    @Builder.Default
    private List<AuditChecklistItemDto> checklist = new ArrayList<>();

    @Size(max = 2000, message = "Conclusion notes must not exceed 2000 characters")
    private String conclusionNotes;

    private boolean submitImmediately;
}

