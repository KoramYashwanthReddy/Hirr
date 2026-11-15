package com.hyrrapp.modules.support.ticket.history.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityTypeDefinitionDto {
    private String code;
    private String name;
    private String defaultVisibility;
    private String icon;
    private String description;
}

