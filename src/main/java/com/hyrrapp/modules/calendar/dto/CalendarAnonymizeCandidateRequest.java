package com.hyrrapp.modules.calendar.dto;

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
public class CalendarAnonymizeCandidateRequest {

    @NotBlank(message = "Candidate email is required")
    @Email(message = "Invalid candidate email format")
    private String candidateEmail;

    private Long companyId;

    private String reason;
}
