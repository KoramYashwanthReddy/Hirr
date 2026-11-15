package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataOwnershipItemDto {
    private String entity;
    private String owningContext;
    private String authoritativeSystem;
    private String tenantScope;
    private String sensitivity;
}

