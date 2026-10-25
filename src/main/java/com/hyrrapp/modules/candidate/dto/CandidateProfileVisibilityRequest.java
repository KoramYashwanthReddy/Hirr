package com.hyrrapp.modules.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateProfileVisibilityRequest {

    /**
     * Allowed modes:
     * - PUBLIC: Discoverable by all users and public searches
     * - REGISTERED_USERS_ONLY: Visible to logged-in users
     * - RECRUITERS_ONLY: Visible only to verified recruiters and hiring teams
     * - PRIVATE: Only visible to the candidate themselves
     */
    @NotBlank(message = "Visibility mode is required")
    private String visibilityMode;
}
