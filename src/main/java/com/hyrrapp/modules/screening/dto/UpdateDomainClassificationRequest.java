package com.hyrrapp.modules.screening.dto;

import com.hyrrapp.modules.screening.model.DomainClassification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateDomainClassificationRequest {

    private DomainClassification classification;
    private Boolean active;
    private String notes;
}

