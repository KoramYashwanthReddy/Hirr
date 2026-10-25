package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobApplicationCreateRequest {

    @NotBlank(message = "Company name is required")
    @Size(max = 100, message = "Company name cannot exceed 100 characters")
    private String companyName;

    @NotBlank(message = "Job title is required")
    @Size(max = 100, message = "Job title cannot exceed 100 characters")
    private String jobTitle;

    @Size(max = 500, message = "Job URL cannot exceed 500 characters")
    @Pattern(regexp = "^(https?://.*)?$", message = "Job URL must start with http:// or https://")
    private String jobUrl;

    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    private EmploymentType employmentType;

    @PositiveOrZero(message = "Salary cannot be negative")
    private BigDecimal salary;

    @NotNull(message = "Applied date is required")
    @PastOrPresent(message = "Applied date cannot be in the future")
    private LocalDate appliedDate;

    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;

    private Long resumeDocumentId;
}
