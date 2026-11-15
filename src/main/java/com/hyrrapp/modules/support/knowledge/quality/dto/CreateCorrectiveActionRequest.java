package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCorrectiveActionRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 256, message = "Title must not exceed 256 characters")
    private String title;

    @NotBlank(message = "Description is required")
    private String description;

    @NotBlank(message = "Source type is required")
    @Size(max = 64, message = "Source type must not exceed 64 characters")
    private String sourceType; // AUDIT_FINDING, CONTENT_GAP, FEEDBACK_MODERATION

    private String sourceId;
    private String articleId;
    private String assignedOwner;

    @Builder.Default
    private String priority = "MEDIUM"; // LOW, MEDIUM, HIGH, URGENT

    private LocalDateTime dueDate;
}

