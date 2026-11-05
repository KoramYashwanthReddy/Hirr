package com.hyrrapp.template.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.template.dto.CreateTemplateItemRequest;
import com.hyrrapp.template.dto.TemplateItemDto;
import com.hyrrapp.template.security.TemplatePrincipal;
import com.hyrrapp.template.service.TemplateItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/template-items")
@RequiredArgsConstructor
public class TemplateItemController {

    private final TemplateItemService itemService;

    @PostMapping
    public ResponseEntity<ApiResponse<TemplateItemDto>> createItem(
            Authentication authentication,
            @Valid @RequestBody CreateTemplateItemRequest request
    ) {
        Long tenantId = resolveTenantId(authentication);
        TemplateItemDto created = itemService.createItem(tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Template item created successfully", created));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TemplateItemDto>> getItem(
            Authentication authentication,
            @PathVariable String id
    ) {
        Long tenantId = resolveTenantId(authentication);
        TemplateItemDto item = itemService.getItemById(tenantId, id);
        return ResponseEntity.ok(ApiResponse.success("Template item retrieved successfully", item));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<TemplateItemDto>>> listItems(
            Authentication authentication
    ) {
        Long tenantId = resolveTenantId(authentication);
        List<TemplateItemDto> items = itemService.listItems(tenantId);
        return ResponseEntity.ok(ApiResponse.success("Template items retrieved successfully", items));
    }

    private Long resolveTenantId(Authentication authentication) {
        Long tenantId = InternalTenantContext.getCompanyId();
        if (tenantId != null) {
            return tenantId;
        }
        if (authentication != null && authentication.getPrincipal() instanceof TemplatePrincipal principal) {
            return principal.getTenantId();
        }
        return 0L;
    }
}
