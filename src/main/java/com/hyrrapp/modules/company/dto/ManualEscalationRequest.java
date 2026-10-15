package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ManualEscalationRequest {

    @NotBlank(message = "Escalation justification reason is mandatory")
    private String reason;

    private Long targetReviewerUserId;

    private String escalationAction;
}
