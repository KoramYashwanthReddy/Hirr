package com.hyrrapp.modules.integration.docs.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExplorerExecutionRequest {
    @NotBlank(message = "HTTP Method is required")
    private String method;

    @NotBlank(message = "Path is required")
    private String path;

    private Map<String, String> queryParams;
    private Map<String, String> headers;
    private String body;
    private boolean confirmedMutation;
}
