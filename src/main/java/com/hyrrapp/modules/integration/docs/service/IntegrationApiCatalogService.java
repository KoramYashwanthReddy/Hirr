package com.hyrrapp.modules.integration.docs.service;

import com.hyrrapp.modules.integration.docs.dto.ApiCodeExampleDto;
import com.hyrrapp.modules.integration.docs.dto.ApiDocsMetricsDto;
import com.hyrrapp.modules.integration.docs.dto.ApiDomainCatalogDto;
import com.hyrrapp.modules.integration.docs.dto.ApiEndpointDocDto;

import java.util.List;

public interface IntegrationApiCatalogService {
    List<ApiDomainCatalogDto> getCatalog();
    ApiEndpointDocDto getEndpointById(String id);
    String generateOpenApiSpecJson();
    ApiDocsMetricsDto getMetrics();
    List<ApiCodeExampleDto> getCodeExamples(String domain);
}
