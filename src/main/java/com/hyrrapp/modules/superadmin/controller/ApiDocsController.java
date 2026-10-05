package com.hyrrapp.modules.superadmin.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.ApiDocsStatsDto;
import com.hyrrapp.modules.superadmin.dto.ApiEndpointDto;
import com.hyrrapp.modules.superadmin.dto.RecentApiActivityDto;
import com.hyrrapp.modules.superadmin.service.ApiDocsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/super-admin/docs", "/api/super-admin/api-docs"})
@RequiredArgsConstructor
public class ApiDocsController {

    private final ApiDocsService apiDocsService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ApiEndpointDto>>> getEndpoints(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String method,
            @RequestParam(required = false) String resource,
            @RequestParam(required = false) String auth) {
        PageResponse<ApiEndpointDto> response = apiDocsService.getEndpoints(page, size, query, method, resource, auth);
        return ResponseEntity.ok(ApiResponse.success("API endpoints retrieved successfully", response));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<ApiDocsStatsDto>> getStats() {
        ApiDocsStatsDto stats = apiDocsService.getStats();
        return ResponseEntity.ok(ApiResponse.success("API documentation stats retrieved successfully", stats));
    }

    @GetMapping("/activity")
    public ResponseEntity<ApiResponse<List<RecentApiActivityDto>>> getRecentActivity() {
        List<RecentApiActivityDto> activity = apiDocsService.getRecentActivity();
        return ResponseEntity.ok(ApiResponse.success("Recent API activity retrieved successfully", activity));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ApiEndpointDto>> getEndpointById(@PathVariable Long id) {
        ApiEndpointDto endpoint = apiDocsService.getEndpointById(id);
        return ResponseEntity.ok(ApiResponse.success("API endpoint retrieved successfully", endpoint));
    }

    @GetMapping("/openapi")
    public ResponseEntity<byte[]> downloadOpenApiSpec() {
        String specJson = apiDocsService.generateOpenApiSpec();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"openapi.json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(specJson.getBytes());
    }
}
