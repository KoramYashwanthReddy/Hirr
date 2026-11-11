package com.hyrrapp.modules.duplicate.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeDuplicateCheckRequest {

    private Long companyId;
    private String correlationId;
}

