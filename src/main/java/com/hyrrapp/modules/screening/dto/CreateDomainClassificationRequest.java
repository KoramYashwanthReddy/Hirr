package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.DomainClassification;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateDomainClassificationRequest {

    @NotBlank(message = "Domain name cannot be blank")
    @Size(max = 253, message = "Domain must not exceed 253 characters")
    private String domain;

    @NotNull(message = "Classification must be specified")
    private DomainClassification classification;

    private String notes;
}

