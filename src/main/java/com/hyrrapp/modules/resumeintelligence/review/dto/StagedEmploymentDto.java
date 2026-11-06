package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedEmploymentDto {
    private Long id;

    @Size(max = 100, message = "Company name cannot exceed 100 characters")
    private String companyName;

    @Size(max = 100, message = "Job title cannot exceed 100 characters")
    private String jobTitle;

    @Size(max = 50, message = "Employment type cannot exceed 50 characters")
    private String employmentType;

    @Size(max = 100, message = "Location cannot exceed 100 characters")
    private String location;

    private LocalDate startDate;
    private LocalDate endDate;

    @Builder.Default
    private Boolean current = false;

    public Boolean getIsCurrent() {
        return current;
    }

    public void setIsCurrent(Boolean current) {
        this.current = current;
    }

    @Size(max = 3000, message = "Description cannot exceed 3000 characters")
    private String description;

    @Size(max = 1500, message = "Achievements cannot exceed 1500 characters")
    private String achievements;

    private Integer displayOrder;
}

