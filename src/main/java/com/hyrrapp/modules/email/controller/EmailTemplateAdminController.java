package com.hyrrapp.modules.email.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.template.EmailTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping({"/api/admin/email-templates", "/api/app/admin/email-templates"})
@RequiredArgsConstructor
public class EmailTemplateAdminController {

    private final EmailTemplateService emailTemplateService;

    @GetMapping("/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<String> previewTemplate(
            @RequestParam("type") EmailType emailType,
            @RequestParam(value = "format", defaultValue = "html") String format) {

        Map<String, Object> sampleVars = getSampleVariables(emailType);
        String renderedHtml = emailTemplateService.render(emailType, sampleVars);

        if ("json".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(renderedHtml);
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                .body(renderedHtml);
    }

    private Map<String, Object> getSampleVariables(EmailType emailType) {
        Map<String, Object> vars = new HashMap<>();
        vars.put("companyName", "Acme Enterprise Solutions");
        vars.put("recipientName", "Jane Doe");
        vars.put("userName", "Jane Doe");
        vars.put("firstName", "Jane");
        vars.put("inviterName", "Alex Morgan (VP of Talent)");
        vars.put("role", "Senior Hiring Manager");
        vars.put("targetRole", "Senior Hiring Manager");
        vars.put("department", "Engineering & Product");
        vars.put("expirationDate", "Sep 29, 2026");
        vars.put("expiresAt", "Sep 29, 2026 23:59");
        vars.put("expiredAt", "Sep 22, 2026 18:00");
        vars.put("acceptUrl", "http://localhost:8080/auth/invitation/index.html?token=sample-token-12345");
        vars.put("requestNewUrl", "http://localhost:8080/auth/invitation-expired");
        vars.put("resumeUrl", "http://localhost:8080/app/onboarding/activate?profileId=101");
        vars.put("activationUrl", "http://localhost:8080/app/onboarding/activate?profileId=101");
        vars.put("dashboardUrl", "http://localhost:8080/app/company-owner/dashboard/dashboard.html");
        vars.put("hoursRemaining", 24);
        vars.put("currentStep", 2);
        vars.put("completionPercentage", 50);
        vars.put("currentYear", 2026);
        return vars;
    }
}
