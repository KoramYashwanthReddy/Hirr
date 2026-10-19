package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarParticipantRequest {

    private Long userId;

    @NotBlank(message = "Participant email is required")
    @Email(message = "Valid email is required")
    private String email;

    private String name;

    private CalendarParticipantRole role;
}
