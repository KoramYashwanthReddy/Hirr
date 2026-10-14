package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.ApiDocsStatsDto;
import com.hyrrapp.modules.superadmin.dto.ApiEndpointDto;
import com.hyrrapp.modules.superadmin.dto.PathParamDto;
import com.hyrrapp.modules.superadmin.dto.RecentApiActivityDto;
import com.hyrrapp.modules.superadmin.service.ApiDocsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ApiDocsServiceImpl implements ApiDocsService {

    private final List<ApiEndpointDto> endpoints = new ArrayList<>();

    public ApiDocsServiceImpl() {
        initEndpoints();
    }

    private void initEndpoints() {
        endpoints.add(ApiEndpointDto.builder()
                .id(1L)
                .method("GET")
                .path("/api/super-admin/dashboard")
                .desc("Fetch overall super admin platform metrics.")
                .auth("Required (Bearer Token)")
                .resource("Dashboard")
                .rateLimit("120 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Dashboard metrics retrieved successfully\",\n  \"data\": {\n    \"totalUsers\": 14250,\n    \"activeCompanies\": 380,\n    \"activeJobs\": 1240,\n    \"systemHealth\": \"OPTIMAL\"\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(2L)
                .method("GET")
                .path("/api/super-admin/admins")
                .desc("List platform administrators.")
                .auth("Required (Bearer Token)")
                .resource("Admins")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 1, \"name\": \"System Super Admin\", \"email\": \"superadmin@hyrrapp.com\", \"role\": \"SUPER_ADMIN\", \"status\": \"ACTIVE\" }\n    ],\n    \"totalElements\": 1\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(3L)
                .method("POST")
                .path("/api/super-admin/admins")
                .desc("Create new administrator.")
                .auth("Required (Bearer Token)")
                .resource("Admins")
                .rateLimit("50 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody("{\n  \"name\": \"Jane Doe\",\n  \"email\": \"jane@hyrrapp.com\",\n  \"role\": \"PLATFORM_ADMIN\",\n  \"permissions\": [\"READ_USERS\", \"MANAGE_COMPANIES\"]\n}")
                .resStatus("Created Response (201)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Administrator created successfully\",\n  \"data\": { \"id\": 15, \"name\": \"Jane Doe\", \"email\": \"jane@hyrrapp.com\" }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(4L)
                .method("GET")
                .path("/api/super-admin/companies")
                .desc("List all registered platform companies.")
                .auth("Required (Bearer Token)")
                .resource("Companies")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 1, \"name\": \"Acme Corp\", \"industry\": \"Technology\", \"verificationStatus\": \"VERIFIED\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(5L)
                .method("POST")
                .path("/api/super-admin/verifications/{id}/action")
                .desc("Approve, reject, or request changes on company verification.")
                .auth("Required (Bearer Token)")
                .resource("Verifications")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("string").required("Yes").desc("Verification ID").build()
                ))
                .reqBody("{\n  \"action\": \"approve\",\n  \"notes\": \"All documents verified successfully\",\n  \"notifyCompany\": true\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Verification updated successfully\",\n  \"data\": {\n    \"id\": \"ver_123\",\n    \"status\": \"approved\",\n    \"updatedAt\": \"2026-09-22T10:45:00Z\"\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(6L)
                .method("GET")
                .path("/api/super-admin/audit-logs")
                .desc("Query platform security audit logs.")
                .auth("Required (Bearer Token)")
                .resource("Audit Logs")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 135, \"action\": \"MOVE_COMPANY_TO_DELETED_POOL\", \"actorEmail\": \"superadmin@hyrrapp.com\", \"ipAddress\": \"192.168.1.10\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(7L)
                .method("GET")
                .path("/api/super-admin/analytics/overview")
                .desc("Fetch user growth & conversion analytics.")
                .auth("Required (Bearer Token)")
                .resource("Analytics")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"monthlyActiveUsers\": 45200,\n    \"conversionRate\": 68.4,\n    \"totalApplications\": 89200\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(8L)
                .method("GET")
                .path("/api/super-admin/integrations")
                .desc("List configured integrations.")
                .auth("Required (Bearer Token)")
                .resource("Integrations")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"id\": 1, \"name\": \"Google OAuth 2.0\", \"status\": \"Connected\", \"environment\": \"Production\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(9L)
                .method("PATCH")
                .path("/api/super-admin/integrations/{id}")
                .desc("Update integration configuration.")
                .auth("Required (Bearer Token)")
                .resource("Integrations")
                .rateLimit("60 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("integer").required("Yes").desc("Integration ID").build()
                ))
                .reqBody("{\n  \"status\": \"Connected\",\n  \"environment\": \"Production\"\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Integration updated successfully\"\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(10L)
                .method("GET")
                .path("/api/super-admin/system/health")
                .desc("Fetch system health status.")
                .auth("Required (Bearer Token)")
                .resource("System")
                .rateLimit("150 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": { \"status\": \"UP\", \"uptime\": \"99.98%\", \"latency\": \"24ms\" }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(11L)
                .method("GET")
                .path("/api/super-admin/reports")
                .desc("List available reports.")
                .auth("Required (Bearer Token)")
                .resource("Reports")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [{ \"id\": 1, \"title\": \"Monthly Tenant Revenue Report\", \"format\": \"CSV\" }]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(12L)
                .method("DELETE")
                .path("/api/super-admin/admins/{id}")
                .desc("Deactivate an administrator.")
                .auth("Required (Bearer Token)")
                .resource("Admins")
                .rateLimit("30 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("integer").required("Yes").desc("Admin User ID").build()
                ))
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Administrator deactivated successfully\"\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(13L)
                .method("GET")
                .path("/api/super-admin/users")
                .desc("List all candidate & recruiter user accounts.")
                .auth("Required (Bearer Token)")
                .resource("Users")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 1, \"email\": \"user@hyrr.io\", \"name\": \"Charanya Koram\", \"status\": \"ACTIVE\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(14L)
                .method("GET")
                .path("/api/super-admin/users/suspended")
                .desc("List suspended user accounts queue.")
                .auth("Required (Bearer Token)")
                .resource("Users")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 88, \"email\": \"suspended@hyrr.io\", \"status\": \"SUSPENDED\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(15L)
                .method("GET")
                .path("/api/super-admin/jobs")
                .desc("List all platform job postings.")
                .auth("Required (Bearer Token)")
                .resource("Jobs")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 101, \"title\": \"Senior Java Developer\", \"company\": \"TechCorp\", \"status\": \"ACTIVE\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(16L)
                .method("GET")
                .path("/api/super-admin/applications")
                .desc("List candidate job applications.")
                .auth("Required (Bearer Token)")
                .resource("Applications")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"content\": [\n      { \"id\": 442, \"candidateName\": \"Charanya Koram\", \"jobTitle\": \"Java Lead\", \"stage\": \"INTERVIEW\" }\n    ]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(17L)
                .method("GET")
                .path("/api/super-admin/moderation/reports")
                .desc("List moderation report queue.")
                .auth("Required (Bearer Token)")
                .resource("Moderation")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"id\": 12, \"targetType\": \"JOB_POSTING\", \"reason\": \"SPAM\", \"status\": \"PENDING\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(18L)
                .method("GET")
                .path("/api/super-admin/automation/rules")
                .desc("List active platform automation rules.")
                .auth("Required (Bearer Token)")
                .resource("Automation")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"id\": 1, \"name\": \"Auto-Archive Expired Jobs\", \"trigger\": \"CRON\", \"status\": \"ENABLED\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(19L)
                .method("POST")
                .path("/api/super-admin/reports/export")
                .desc("Export platform telemetry report file.")
                .auth("Required (Bearer Token)")
                .resource("Reports")
                .rateLimit("30 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody("{\n  \"type\": \"USERS\",\n  \"format\": \"CSV\",\n  \"startDate\": \"2026-09-01\",\n  \"endDate\": \"2026-09-30\"\n}")
                .resStatus("Success Response (200)")
                .resBody("Binary CSV File Stream")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(20L)
                .method("GET")
                .path("/api/super-admin/settings")
                .desc("Fetch global platform settings.")
                .auth("Required (Bearer Token)")
                .resource("Settings")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"siteName\": \"Hyrr Platform\",\n    \"maintenanceMode\": false,\n    \"allowRegistration\": true\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(21L)
                .method("PUT")
                .path("/api/super-admin/settings")
                .desc("Update global platform control settings.")
                .auth("Required (Bearer Token)")
                .resource("Settings")
                .rateLimit("30 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody("{\n  \"siteName\": \"Hyrr Enterprise Platform\",\n  \"maintenanceMode\": false\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Platform settings updated successfully\"\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(22L)
                .method("GET")
                .path("/api/super-admin/email-templates")
                .desc("List automated email notification templates.")
                .auth("Required (Bearer Token)")
                .resource("Settings")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"id\": 1, \"name\": \"Company Welcome Email\", \"subject\": \"Welcome to Hyrr\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(23L)
                .method("GET")
                .path("/api/super-admin/diagnostics")
                .desc("Fetch real-time JVM & system diagnostics.")
                .auth("Required (Bearer Token)")
                .resource("System")
                .rateLimit("150 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": { \"cpuUsage\": 18.4, \"memoryUsedMb\": 420, \"totalMemoryMb\": 2048 }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(24L)
                .method("PATCH")
                .path("/api/super-admin/users/{id}/status")
                .desc("Update user account activation or suspension status.")
                .auth("Required (Bearer Token)")
                .resource("Users")
                .rateLimit("60 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("integer").required("Yes").desc("User Account ID").build()
                ))
                .reqBody("{\n  \"status\": \"SUSPENDED\",\n  \"reason\": \"Policy violation\"\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"User status updated successfully\"\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(25L)
                .method("DELETE")
                .path("/api/super-admin/companies/{id}")
                .desc("Move company profile to deleted pool.")
                .auth("Required (Bearer Token)")
                .resource("Companies")
                .rateLimit("30 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("integer").required("Yes").desc("Company ID").build()
                ))
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Company moved to deleted pool\"\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(26L)
                .method("GET")
                .path("/api/super-admin/verifications")
                .desc("List pending company verification queue.")
                .auth("Required (Bearer Token)")
                .resource("Verifications")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"id\": \"ver_123\", \"company\": \"TechSphere\", \"status\": \"PENDING\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(27L)
                .method("GET")
                .path("/api/super-admin/audit-logs/stats")
                .desc("Fetch security audit log metrics.")
                .auth("Required (Bearer Token)")
                .resource("Audit Logs")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": { \"totalLogs\": 1842, \"criticalEvents\": 24, \"failedActions\": 86 }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(28L)
                .method("DELETE")
                .path("/api/super-admin/users/{id}/permanent")
                .desc("Permanently purge user account & GDPR records.")
                .auth("Required (Bearer Token)")
                .resource("Users")
                .rateLimit("10 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("id").type("integer").required("Yes").desc("User Account ID").build()
                ))
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"User account permanently deleted\"\n}")
                .build());

        // Module 4: Verification API Contracts & Validation Architecture
        endpoints.add(ApiEndpointDto.builder()
                .id(29L)
                .method("GET")
                .path("/api/v1/company-verification/overview")
                .desc("Retrieve authenticated company's full verification overview, stages, and progress.")
                .auth("Required (Bearer Token)")
                .resource("Verification")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Verification overview retrieved successfully\",\n  \"data\": {\n    \"caseNumber\": \"VER-2026-ABCD\",\n    \"status\": \"IN_PROGRESS\",\n    \"completionPercentage\": 45,\n    \"isFullyApproved\": false\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(30L)
                .method("GET")
                .path("/api/v1/company-verification/stages/{stageKey}/requirements")
                .desc("Fetch stage prerequisite rules, mandatory fields, and evidence validation requirements.")
                .auth("Required (Bearer Token)")
                .resource("Verification")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("stageKey").type("string").required("Yes").desc("Verification Stage Key (e.g., COMPANY_INFORMATION, REGISTRATION_DOCUMENTS)").build()
                ))
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": {\n    \"stageKey\": \"COMPANY_INFORMATION\",\n    \"prerequisitesMet\": true,\n    \"requiredFields\": [\"legalName\", \"businessRegistrationNumber\", \"country\"]\n  }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(31L)
                .method("PUT")
                .path("/api/v1/company-verification/company-info")
                .desc("Update and validate legal company details, country-specific registration numbers, and tax identifiers.")
                .auth("Required (Bearer Token)")
                .resource("Verification")
                .rateLimit("60 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody("{\n  \"legalName\": \"Acme Technologies Private Limited\",\n  \"businessRegistrationNumber\": \"U72200KA2020PTC134567\",\n  \"country\": \"India\",\n  \"taxId\": \"29AAAAA0000A1Z5\",\n  \"contactEmail\": \"compliance@acme.com\"\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Company verification information updated successfully\",\n  \"data\": { \"legalName\": \"Acme Technologies Private Limited\" }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(32L)
                .method("POST")
                .path("/api/v1/company-verification/stages/{stageKey}/submit")
                .desc("Submit verification stage with truthfulness declaration, evidence checks, and prerequisite validation.")
                .auth("Required (Bearer Token)")
                .resource("Verification")
                .rateLimit("30 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("stageKey").type("string").required("Yes").desc("Stage identifier to submit").build()
                ))
                .reqBody("{\n  \"stageKey\": \"COMPANY_INFORMATION\",\n  \"declarationAccepted\": true,\n  \"submissionNotes\": \"All business documents attached\"\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Verification stage submitted successfully\",\n  \"data\": { \"status\": \"SUBMITTED\", \"stageKey\": \"COMPANY_INFORMATION\" }\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(33L)
                .method("GET")
                .path("/api/v1/company-verification/corrections")
                .desc("List outstanding clarification and correction directives issued by verification reviewers.")
                .auth("Required (Bearer Token)")
                .resource("Verification")
                .rateLimit("100 requests per minute")
                .contentType("application/json")
                .pathParams(Collections.emptyList())
                .reqBody(null)
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"data\": [\n    { \"category\": \"DOCUMENT_QUALITY\", \"reason\": \"GST certificate copy is blurred\", \"status\": \"PENDING\" }\n  ]\n}")
                .build());

        endpoints.add(ApiEndpointDto.builder()
                .id(34L)
                .method("POST")
                .path("/api/v1/company-verification/review/cases/{caseId}/stages/{stageKey}/decision")
                .desc("Record reviewer verification decision (APPROVE_STAGE, REQUEST_CORRECTIONS, REJECT_STAGE) with audit trail.")
                .auth("Required (Role: ADMIN / SUPER_ADMIN)")
                .resource("Verification Review")
                .rateLimit("60 requests per minute")
                .contentType("application/json")
                .pathParams(List.of(
                        PathParamDto.builder().name("caseId").type("integer").required("Yes").desc("Verification Case ID").build(),
                        PathParamDto.builder().name("stageKey").type("string").required("Yes").desc("Stage key under review").build()
                ))
                .reqBody("{\n  \"decision\": \"APPROVE_STAGE\",\n  \"reviewerReason\": \"All documents and CIN records verified against regulatory registry\",\n  \"internalNotes\": \"Registry check passed at 11:30 AM\"\n}")
                .resStatus("Success Response (200)")
                .resBody("{\n  \"success\": true,\n  \"message\": \"Reviewer decision recorded successfully\"\n}")
                .build());
    }

    @Override
    public PageResponse<ApiEndpointDto> getEndpoints(int page, int size, String query, String method, String resource, String auth) {
        List<ApiEndpointDto> filtered = endpoints.stream().filter(item -> {
            boolean matchesQuery = query == null || query.trim().isEmpty() ||
                    item.getPath().toLowerCase().contains(query.trim().toLowerCase()) ||
                    item.getDesc().toLowerCase().contains(query.trim().toLowerCase());

            boolean matchesMethod = method == null || method.trim().isEmpty() || "ALL".equalsIgnoreCase(method.trim()) ||
                    item.getMethod().equalsIgnoreCase(method.trim());

            boolean matchesResource = resource == null || resource.trim().isEmpty() || "ALL".equalsIgnoreCase(resource.trim()) ||
                    item.getResource().equalsIgnoreCase(resource.trim());

            boolean matchesAuth = auth == null || auth.trim().isEmpty() || "ALL".equalsIgnoreCase(auth.trim()) ||
                    ("Required".equalsIgnoreCase(auth.trim()) && item.getAuth().contains("Required")) ||
                    ("Public".equalsIgnoreCase(auth.trim()) && !item.getAuth().contains("Required"));

            return matchesQuery && matchesMethod && matchesResource && matchesAuth;
        }).collect(Collectors.toList());

        int total = filtered.size();
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);
        List<ApiEndpointDto> pageContent = filtered.subList(fromIndex, toIndex);

        int totalPages = (int) Math.ceil((double) total / size);
        if (totalPages == 0) totalPages = 1;

        return PageResponse.<ApiEndpointDto>builder()
                .content(pageContent)
                .page(page)
                .size(size)
                .totalElements(total)
                .totalPages(totalPages)
                .first(page == 0)
                .last(page >= totalPages - 1)
                .build();
    }

    @Override
    public ApiDocsStatsDto getStats() {
        long total = endpoints.size();
        long getCount = endpoints.stream().filter(e -> "GET".equalsIgnoreCase(e.getMethod())).count();
        long postCount = endpoints.stream().filter(e -> "POST".equalsIgnoreCase(e.getMethod())).count();
        long protectedCount = endpoints.stream().filter(e -> e.getAuth() != null && e.getAuth().contains("Required")).count();

        double getPct = total > 0 ? (getCount * 100.0) / total : 0;
        double postPct = total > 0 ? (postCount * 100.0) / total : 0;
        double protectedPct = total > 0 ? (protectedCount * 100.0) / total : 0;

        return ApiDocsStatsDto.builder()
                .totalEndpoints(total)
                .getEndpoints(getCount)
                .postEndpoints(postCount)
                .protectedEndpoints(protectedCount)
                .getPercentage(Math.round(getPct * 10.0) / 10.0)
                .postPercentage(Math.round(postPct * 10.0) / 10.0)
                .protectedPercentage(Math.round(protectedPct * 10.0) / 10.0)
                .build();
    }

    @Override
    public List<RecentApiActivityDto> getRecentActivity() {
        List<RecentApiActivityDto> activityList = new ArrayList<>();
        activityList.add(RecentApiActivityDto.builder().timestamp("22/09/2026, 10:45 PM").endpoint("/verifications/123/action").statusCode(200).latency("320ms").result("Success").build());
        activityList.add(RecentApiActivityDto.builder().timestamp("22/09/2026, 10:42 PM").endpoint("/admins").statusCode(201).latency("480ms").result("Success").build());
        activityList.add(RecentApiActivityDto.builder().timestamp("22/09/2026, 10:38 PM").endpoint("/integrations").statusCode(200).latency("210ms").result("Success").build());
        activityList.add(RecentApiActivityDto.builder().timestamp("22/09/2026, 10:31 PM").endpoint("/system/health").statusCode(200).latency("95ms").result("Success").build());
        activityList.add(RecentApiActivityDto.builder().timestamp("22/09/2026, 10:28 PM").endpoint("/audit-logs").statusCode(200).latency("410ms").result("Success").build());
        return activityList;
    }

    @Override
    public ApiEndpointDto getEndpointById(Long id) {
        return endpoints.stream()
                .filter(e -> e.getId().equals(id))
                .findFirst()
                .orElse(endpoints.isEmpty() ? null : endpoints.get(0));
    }

    @Override
    public String generateOpenApiSpec() {
        return "{\n  \"openapi\": \"3.0.1\",\n  \"info\": {\n    \"title\": \"Hyrr Super Admin API Documentation\",\n    \"version\": \"1.0.0\"\n  }\n}";
    }
}
