package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddReviewParticipantRequest {

    @NotBlank(message = "User ID is required")
    private String userId;

    @NotBlank(message = "Participant name is required")
    private String participantName;

    private String participantEmail;

    @NotBlank(message = "Role name is required")
    private String roleName;

    private String department;

    private String contributionNotes;
}

