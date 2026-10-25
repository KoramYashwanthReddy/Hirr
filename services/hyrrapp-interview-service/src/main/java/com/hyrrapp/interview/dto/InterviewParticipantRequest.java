package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.ParticipantRole;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewParticipantRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    private String name;

    private String email;

    @NotNull(message = "Participant role is required")
    private ParticipantRole role;
}
