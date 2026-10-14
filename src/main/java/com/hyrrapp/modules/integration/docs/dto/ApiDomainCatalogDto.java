package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDomainCatalogDto {
    private String id;
    private String name;
    private String description;
    private String tag;
    private int endpointCount;
    private List<ApiEndpointDocDto> endpoints;
}
