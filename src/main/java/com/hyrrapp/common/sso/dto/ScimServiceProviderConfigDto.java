package com.hyrrapp.common.sso.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ScimServiceProviderConfigDto {
    @Builder.Default
    private List<String> schemas = List.of("urn:ietf:params:scim:schemas:core:2.0:ServiceProviderConfig");

    private String documentationUri;
    private Map<String, Object> patch;
    private Map<String, Object> bulk;
    private Map<String, Object> filter;
    private Map<String, Object> changePassword;
    private Map<String, Object> sort;
    private Map<String, Object> etag;
    private List<Map<String, Object>> authenticationSchemes;
}

