package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateContentGapRequest {

    @NotBlank(message = "Gap category is required")
    @Size(max = 64, message = "Category must not exceed 64 characters")
    private String gapCategory;

    @NotBlank(message = "Topic title is required")
    @Size(max = 256, message = "Title must not exceed 256 characters")
    private String topicTitle;

    private String contextId;
    private String issueType;
    private String relatedArticleId;
    private String relatedFlowId;

    @NotBlank(message = "Evidence summary is required")
    private String evidenceSummary;

    @Builder.Default
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    private String assignedOwner;
}

