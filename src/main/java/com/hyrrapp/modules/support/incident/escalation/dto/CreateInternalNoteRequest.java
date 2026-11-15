package com.hyrrapp.modules.support.incident.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInternalNoteRequest {

    private Long escalationId;

    private Long complaintId;

    @Builder.Default
    private String noteType = "INTERNAL_REVIEW";

    @Builder.Default
    private boolean confidential = false;

    @NotBlank(message = "Note content is required")
    private String content;
}

