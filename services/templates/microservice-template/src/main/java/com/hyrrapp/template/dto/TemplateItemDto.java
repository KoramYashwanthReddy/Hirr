package com.hyrrapp.template.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplateItemDto {

    private String id;
    private Long tenantId;
    private String name;
    private String description;
    private String status;
    private LocalDateTime createdAt;
}

