package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateActivationStepRequest {

    @NotNull(message = "Step index is required")
    @Min(value = 1, message = "Step must be between 1 and 4")
    @Max(value = 4, message = "Step must be between 1 and 4")
    private Integer step;

    // Common identity / professional fields
    private String firstName;
    private String lastName;
    private String phone;
    private String jobTitle;
    private String department;
    private String yearsOfExperience;
    private String linkedinUrl;

    // Role-specific fields payload map
    private Map<String, Object> roleSpecificData;
    
    private Boolean isDraft;
}
