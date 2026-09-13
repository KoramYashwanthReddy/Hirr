package com.hyrrapp.modules.superadmin.dto;

import lombok.Data;

@Data
public class UpdateRestApiConfigRequest {
    private String baseUrl;
    private String rateLimit;
}
