package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiEndpointDto {
    private Long id;
    private String method;
    private String path;
    private String desc;
    private String auth;
    private String resource;
    private String rateLimit;
    private String contentType;
    private List<PathParamDto> pathParams;
    private String reqBody;
    private String resStatus;
    private String resBody;
}
