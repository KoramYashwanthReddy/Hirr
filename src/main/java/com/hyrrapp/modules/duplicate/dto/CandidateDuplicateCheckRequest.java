package com.hyrrapp.modules.duplicate.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateDuplicateCheckRequest {

    private Long companyId;
    private String correlationId;
}

