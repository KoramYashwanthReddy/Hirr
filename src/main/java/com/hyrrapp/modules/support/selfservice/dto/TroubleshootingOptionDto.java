package com.hyrrapp.modules.support.selfservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingOptionDto {
    private String optionKey;
    private String label;
    private String description;
    private String targetNodeId;
}

