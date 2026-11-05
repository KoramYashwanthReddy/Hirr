package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.email.EmailDesignTokens;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine.TemplateContractSpec;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 18: Administrative & Diagnostic Read-Only Email Design System & Preview Controller.
 * Exposes design tokens, verified WCAG contrast ratios, template contracts, and zero-side-effect
 * rendering previews for authorized administrators and internal services.
 */
@RestController
@RequestMapping({"/api/admin/email-design-system", "/api/v1/admin/email-design-system"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class EmailDesignSystemController {

    private final EmailTemplateRenderingEngine renderingEngine;

    @GetMapping("/tokens")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDesignTokens() {
        return ResponseEntity.ok(ApiResponse.success(
                "Email design system tokens and WCAG contrast ratios retrieved",
                EmailDesignTokens.toCatalogMap()
        ));
    }

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTemplateCatalog() {
        Map<String, Object> catalog = new LinkedHashMap<>();
        Map<String, TemplateContractSpec> specs = renderingEngine.getTemplateRegistry();
        catalog.put("templateCount", specs.size());
        catalog.put("supportedLocales", renderingEngine.getSupportedLocales());
        catalog.put("defaultLocale", EmailTemplateRenderingEngine.DEFAULT_LOCALE);
        catalog.put("templates", specs.values());
        return ResponseEntity.ok(ApiResponse.success(
                "Email template contracts and localization catalog retrieved",
                catalog
        ));
    }

    @PostMapping("/preview")
    public ResponseEntity<ApiResponse<EmailRenderResult>> renderPreview(
            @RequestBody EmailRenderRequest request) {
        EmailRenderResult result = renderingEngine.render(request);
        return ResponseEntity.ok(ApiResponse.success(
                "Email template preview rendered without delivery side effects",
                result
        ));
    }
}

