package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadinessCheckDto {
    private String checkName;
    private String category;
    private boolean passed;
    private String details;
}

