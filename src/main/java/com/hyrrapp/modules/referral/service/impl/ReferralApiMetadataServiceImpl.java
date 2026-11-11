package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.ReferralErrorCode;
import com.hyrrapp.modules.referral.service.ReferralApiMetadataService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Implementation of ReferralApiMetadataService maintaining endpoint registries,
 * error code catalogues, payload validation tests, and diagnostic error simulation (Module 04).
 */
@Slf4j
@Service
public class ReferralApiMetadataServiceImpl implements ReferralApiMetadataService {

    private final List<ReferralEndpointContractDto> endpointContracts = buildEndpointContracts();

    @Override
    public ReferralApiOverviewDto getApiOverview() {
        return ReferralApiOverviewDto.builder()
                .architectureStatus("OPERATIONAL")
                .totalEndpoints(endpointContracts.size())
                .totalErrorCodes(ReferralErrorCode.values().length)
                .supportedVersions(List.of("v1"))
                .correlationHeader(CorrelationContext.HEADER_REQUEST_ID)
                .altCorrelationHeader(CorrelationContext.HEADER_CORRELATION_ID)
                .traceparentHeader(CorrelationContext.HEADER_TRACEPARENT)
                .responseWrapperPattern("ApiResponse<T> { success: true, message: String, data: T, timestamp: ISO-8601 }")
                .errorContractPattern("ErrorResponse { success: false, status: int, error: String, code: String, message: String, path: String, correlationId: String, fieldErrors: Map }")
                .correlationTracingActive(true)
                .centralizedExceptionHandlingActive(true)
                .auditTimestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public List<ReferralEndpointContractDto> getEndpointContracts() {
        return Collections.unmodifiableList(endpointContracts);
    }

    @Override
    public List<ReferralErrorCodeDto> getErrorCodeCatalog() {
        return Arrays.stream(ReferralErrorCode.values())
                .map(code -> ReferralErrorCodeDto.builder()
                        .code(code.name())
                        .httpStatus(code.getHttpStatus().value())
                        .statusName(code.getHttpStatus().getReasonPhrase())
                        .category(code.getCategory())
                        .description(code.getDefaultMessage())
                        .remediationAdvice(code.getRemediationAdvice())
                        .build())
                .toList();
    }

    @Override
    public ReferralPayloadValidationResultDto validateSamplePayload(ReferralPayloadValidationRequest request) {
        log.info("Validating sample referral payload for candidate: {}", request.getCandidateEmail());
        return ReferralPayloadValidationResultDto.builder()
                .valid(true)
                .evaluatedFieldCount(5)
                .validationOutcome("PASSED_ALL_CONSTRAINTS")
                .candidateEmail(request.getCandidateEmail())
                .attributionChannel(request.getAttributionChannel())
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public void simulateError(ReferralErrorSimulationRequest request) {
        String errorType = request.getErrorType().toUpperCase();
        String message = (request.getCustomMessage() != null && !request.getCustomMessage().isBlank())
                ? request.getCustomMessage()
                : "Simulated error condition: " + errorType;
        String field = (request.getTargetField() != null && !request.getTargetField().isBlank())
                ? request.getTargetField()
                : "candidateEmail";

        log.info("Executing diagnostic error simulation: type={}, field={}", errorType, field);

        switch (errorType) {
            case "VALIDATION_ERROR" -> throw new ReferralValidationException(
                    message,
                    Map.of(field, "Invalid format or constraint violation")
            );
            case "NOT_FOUND" -> throw new ReferralNotFoundException(
                    ReferralErrorCode.REFERRAL_RESOURCE_NOT_FOUND.name(),
                    message
            );
            case "CONFLICT" -> throw new ReferralConflictException(
                    "REF-DOM-011",
                    ReferralErrorCode.DUPLICATE_CANDIDATE_REFERRAL,
                    message
            );
            case "DOMAIN_VIOLATION" -> throw new ReferralDomainException(
                    "REF-DOM-010",
                    ReferralErrorCode.SELF_REFERRAL_PROHIBITED,
                    message
            );
            case "ACCESS_DENIED" -> throw new ReferralAccessDeniedException(
                    "REF-DOM-009",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED,
                    message
            );
            case "RATE_LIMIT" -> throw new ReferralRateLimitException(
                    message,
                    60
            );
            case "INTERNAL_ERROR" -> throw new ReferralDomainException(
                    null,
                    ReferralErrorCode.INTERNAL_REFERRAL_ERROR.name(),
                    message,
                    HttpStatus.INTERNAL_SERVER_ERROR
            );
            default -> throw new ReferralDomainException(
                    "REF-ERR-UNKNOWN",
                    "UNKNOWN_ERROR",
                    "Unrecognized simulation error type: " + errorType,
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private static List<ReferralEndpointContractDto> buildEndpointContracts() {
        List<ReferralEndpointContractDto> list = new ArrayList<>();

        // Module 01: Architecture Audit & Readiness
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/readiness")
                .method("GET")
                .summary("Architecture Readiness Summary")
                .description("Retrieves architecture audit readiness KPIs, verified existing components count, and 89-module status.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralReadinessSummaryDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/components")
                .method("GET")
                .summary("Integration Component Inventory")
                .description("Lists all 14 HirrApp components verified for referral subsystem integration.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralIntegrationComponentDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/components/{id}")
                .method("GET")
                .summary("Component Detail Inspection")
                .description("Inspects detailed metadata and integration safety attributes for a specific component.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralIntegrationComponentDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/modules")
                .method("GET")
                .summary("89-Module Dependency Roadmap")
                .description("Fetches the canonical 89-module implementation roadmap across all 10 architectural phases.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralModuleRoadmapDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/findings")
                .method("GET")
                .summary("Architecture Audit Findings")
                .description("Queries logged integration findings, risk ratings, and remediation statuses.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralAuditFindingDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/findings")
                .method("POST")
                .summary("Record Architecture Finding")
                .description("Logs a newly discovered architectural gap or integration risk.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("CreateReferralFindingRequest")
                .responseType("ApiResponse<ReferralAuditFindingDto>")
                .statusCodes(List.of(201, 400, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/findings/{id}")
                .method("PUT")
                .summary("Update Architecture Finding")
                .description("Updates severity, status, or description of an existing audit finding.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateReferralFindingRequest")
                .responseType("ApiResponse<ReferralAuditFindingDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/findings/{id}/remediate")
                .method("POST")
                .summary("Remediate Finding")
                .description("Attaches remediation notes and marks finding as REMEDIATED.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("RemediateFindingRequest")
                .responseType("ApiResponse<ReferralAuditFindingDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/findings/{id}/verify")
                .method("POST")
                .summary("Verify Remediated Finding")
                .description("Validates remediation efficacy and marks finding as VERIFIED.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("VerifyFindingRequest")
                .responseType("ApiResponse<ReferralAuditFindingDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/diagnostics")
                .method("GET")
                .summary("Operational Diagnostics")
                .description("Diagnostic health check of database connectivity, security context, and schema validation.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralArchitectureDiagnosticDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/verify")
                .method("POST")
                .summary("Trigger Readiness Sweep")
                .description("Executes automated architectural verification across all integration subsystems.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralReadinessVerificationResultDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-01")
                .build());

        // Module 02: Domain Model & Business Rules
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/overview")
                .method("GET")
                .summary("Domain Model Overview")
                .description("Retrieves core domain entities, aggregate boundaries, and operational summary.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .responseType("ApiResponse<ReferralDomainOverviewDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-02")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/concepts")
                .method("GET")
                .summary("Core Domain Concepts")
                .description("Lists the 8 foundational referral domain concepts and their role ownership.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .responseType("ApiResponse<List<ReferralDomainConceptDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-02")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/rules")
                .method("GET")
                .summary("Business Invariant Rules")
                .description("Fetches the 25 canonical referral business rules with optional category/layer filtering.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .responseType("ApiResponse<List<ReferralBusinessRuleDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-02")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/rules/{ruleId}")
                .method("GET")
                .summary("Business Rule Detail")
                .description("Inspects single business rule specification by canonical rule identifier.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .responseType("ApiResponse<ReferralBusinessRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-02")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/boundaries")
                .method("GET")
                .summary("Policy Boundaries")
                .description("Exposes tenant policy boundaries including default cooling-off periods and probation limits.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .responseType("ApiResponse<ReferralPolicyBoundaryDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-02")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/domain/validate")
                .method("POST")
                .summary("Validate Domain Invariants")
                .description("Simulates referral candidate admission against all 25 business invariants.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER"))
                .requestType("ReferralDomainValidationRequest")
                .responseType("ApiResponse<ReferralDomainValidationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 422))
                .moduleCode("MOD-02")
                .build());

        // Module 03: Database Schema & Migration Framework
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/schema/status")
                .method("GET")
                .summary("Schema Readiness Status")
                .description("Retrieves schema health, managed table counts, and migration ledger status.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<ReferralSchemaStatusDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-03")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/schema/tables")
                .method("GET")
                .summary("Managed Table Metadata")
                .description("Lists the 8 PostgreSQL referral tables with primary keys, FKs, and index statistics.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<List<ReferralTableMetadataDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-03")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/schema/migrations")
                .method("GET")
                .summary("Versioned Migration History")
                .description("Fetches migration history recorded in referral_schema_migrations ledger.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<List<ReferralMigrationHistoryDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-03")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/schema/validate")
                .method("POST")
                .summary("Trigger Schema Validation")
                .description("Executes live integrity sweep checking referential constraints and anti-self-referral checks.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<ReferralSchemaValidationResultDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-03")
                .build());

        // Module 04: API Architecture & Standardized Error Handling
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/overview")
                .method("GET")
                .summary("API Architecture Overview")
                .description("Retrieves referral API architecture summary, correlation tracing headers, and error model patterns.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<ReferralApiOverviewDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-04")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/endpoints")
                .method("GET")
                .summary("Endpoint Contracts Registry")
                .description("Returns metadata contracts for all registered referral API endpoints across all modules.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<List<ReferralEndpointContractDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-04")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/errors")
                .method("GET")
                .summary("Standardized Error Code Catalogue")
                .description("Lists canonical machine-readable error codes with HTTP status mappings and remediation guidance.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<List<ReferralErrorCodeDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-04")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/validate-payload")
                .method("POST")
                .summary("Diagnostic Payload Validation")
                .description("Validates a sample referral payload using Jakarta Bean Validation to test field error extraction.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .requestType("ReferralPayloadValidationRequest")
                .responseType("ApiResponse<ReferralPayloadValidationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-04")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/api/simulate-error")
                .method("POST")
                .summary("Simulate Error Condition")
                .description("Triggers a specific exception condition to test GlobalExceptionHandler response normalization and correlation ID injection.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("ReferralErrorSimulationRequest")
                .responseType("ErrorResponse")
                .statusCodes(List.of(400, 403, 404, 409, 422, 429, 500))
                .moduleCode("MOD-04")
                .build());

        // Module 05: Role-Based Access Control & Permission Matrix
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/permissions/overview")
                .method("GET")
                .summary("Permission Matrix Overview")
                .description("Retrieves RBAC matrix overview, permission counts by scope, and least-privilege principles.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralPermissionMatrixOverviewDto>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-05")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/permissions/definitions")
                .method("GET")
                .summary("Permission Definitions Catalogue")
                .description("Lists all 23 canonical REFERRAL_* permissions with category, scope, ownership, and role requirements.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralPermissionDefinitionDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-05")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/permissions/matrix")
                .method("GET")
                .summary("Role-to-Permission Matrix")
                .description("Returns complete role-to-permission mappings across all 4 platform roles and 5 company-scoped roles.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralRolePermissionMappingDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-05")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/permissions/effective")
                .method("GET")
                .summary("Resolve Effective User Permissions")
                .description("Resolves effective granted and denied referral permissions for the authenticated user and active company context.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralEffectivePermissionsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-05")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/permissions/evaluate")
                .method("POST")
                .summary("Evaluate Access & Privilege Escalation")
                .description("Evaluates a specific permission, company membership, and resource ownership boundary check.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .requestType("ReferralAccessEvaluationRequest")
                .responseType("ApiResponse<ReferralAccessEvaluationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-05")
                .build());

        // Module 06: Multi-Tenant Referral Isolation & Database Security Enforcement
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tenant-isolation/overview")
                .method("GET")
                .summary("Multi-Tenant Isolation Overview")
                .description("Retrieves multi-tenant isolation posture, table classification counts, composite FK counts, and RLS status.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralTenantIsolationOverviewDto>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-06")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tenant-isolation/ownership-matrix")
                .method("GET")
                .summary("Table Ownership & RLS Matrix")
                .description("Returns the 8 referral tables classified as TENANT_OWNED vs PLATFORM_SCOPED with composite FK and RLS details.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralTableOwnershipDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-06")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tenant-isolation/database-security")
                .method("GET")
                .summary("PostgreSQL Database Security & RLS Status")
                .description("Inspects runtime database role privileges, session variable binding, RLS policies, and composite foreign keys.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralDatabaseSecurityStatusDto>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-06")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tenant-isolation/verify-context")
                .method("POST")
                .summary("Verify Tenant Context & Membership")
                .description("Verifies active company membership, company status, and tenant context binding for a target companyId.")
                .roles(List.of("AUTHENTICATED"))
                .requestType("ReferralTenantContextVerificationRequest")
                .responseType("ApiResponse<ReferralTenantContextVerificationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-06")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tenant-isolation/simulate-boundary")
                .method("POST")
                .summary("Simulate Cross-Tenant Boundary Attack")
                .description("Simulates cross-tenant ID enumeration, update reassignment, cross-entity FK linking, bulk load, and event spoofing.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .requestType("ReferralTenantIsolationSimulationRequest")
                .responseType("ApiResponse<ReferralTenantIsolationSimulationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-06")
                .build());

        // Module 07: Referral Audit Logging & Administrative Action History
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/audit-history/overview")
                .method("GET")
                .summary("Referral Audit Architecture Overview")
                .description("Retrieves audit event counts by category and outcome, append-only immutability status, and redacted field rules.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralAuditOverviewDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-07")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/audit-history/catalogue")
                .method("GET")
                .summary("Canonical Audit Event Catalogue")
                .description("Lists the 16 canonical referral audit event types across 4 categories.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralAuditEventTypeDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-07")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/audit-history")
                .method("GET")
                .summary("Referral Chronological Audit History")
                .description("Retrieves paginated chronological audit history for a specific referral within authorized scope.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<Page<ReferralAuditEventDto>>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-07")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/audit-history/{auditId}")
                .method("GET")
                .summary("Single Referral Audit Event Detail")
                .description("Retrieves a single audit event belonging to the specified referral with before/after state snapshots.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralAuditEventDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-07")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/audit-history")
                .method("GET")
                .summary("Administrative Audit Explorer Search")
                .description("Searches referral audit events by company, referral, category, actor, outcome, and date range with pagination.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<Page<ReferralAuditEventDto>>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-07")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/audit-actions")
                .method("POST")
                .summary("Execute Audited Referral Action")
                .description("Executes an authorized status transition, withdrawal, admin review, or admin correction and records an immutable audit event.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"))
                .requestType("ReferralAdminActionRequest")
                .responseType("ApiResponse<ReferralAuditEventDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-07")
                .build());

        // Module 08: Referral Configuration Management & Feature Flag Framework
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/overview")
                .method("GET")
                .summary("Referral Configuration & Feature Flag Overview")
                .description("Retrieves configuration counts by category, feature flag counts, precedence order, and cache consistency policies.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralConfigurationOverviewDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/definitions")
                .method("GET")
                .summary("Referral Configuration Definitions Catalogue")
                .description("Lists all 17 canonical referral configuration settings and feature flags across 5 categories.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralConfigurationDefinitionDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/effective")
                .method("GET")
                .summary("Resolved Effective Referral Configurations")
                .description("Resolves effective referral settings applying mandatory platform restrictions, company overrides, platform defaults, and safe fallbacks.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralEffectiveConfigurationDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/values")
                .method("PUT")
                .summary("Update Referral Configuration or Feature Flag")
                .description("Validates and persists a platform or company configuration value with optimistic locking and Module 07 audit logging.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .requestType("ReferralConfigurationUpdateRequest")
                .responseType("ApiResponse<ReferralEffectiveConfigurationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 409))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/values/batch")
                .method("PUT")
                .summary("Atomic Batch Update Referral Configurations")
                .description("Atomically validates cross-setting constraints and updates multiple referral configurations.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .requestType("ReferralConfigurationBatchUpdateRequest")
                .responseType("ApiResponse<List<ReferralEffectiveConfigurationDto>>")
                .statusCodes(List.of(200, 400, 401, 403, 409))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/overrides/{configKey}")
                .method("DELETE")
                .summary("Reset Company Configuration Override")
                .description("Deletes a company-scoped configuration override so the company inherits the platform default.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<ReferralEffectiveConfigurationDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/feature-flags")
                .method("GET")
                .summary("Evaluate Referral Feature Flags")
                .description("Evaluates all referral feature flags with global state, company override state, and mandatory restriction status.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralFeatureFlagEvaluationDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-08")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/configuration/history")
                .method("GET")
                .summary("Referral Configuration Change History")
                .description("Retrieves paginated configuration and feature flag change history from Module 07's append-only audit trail.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<Page<ReferralAuditEventDto>>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-08")
                .build());

        // Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/integrity/overview")
                .method("GET")
                .summary("Referral Data Integrity Overview")
                .description("Retrieves referral data integrity posture, constraint inventories, temporal invariants, and quarantine counts.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralIntegrityOverviewDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-09")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/integrity/audit-sweep")
                .method("POST")
                .summary("Execute Data Integrity Audit Sweep")
                .description("Runs an active integrity verification sweep over referral submissions, checking formatting, temporal sequence, and tenant boundaries.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<ReferralIntegrityAuditResultDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-09")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/integrity/quarantine")
                .method("GET")
                .summary("Get Quarantined Referral Records")
                .description("Retrieves paginated quarantined referral records with defect details and payload snapshots.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<ReferralQuarantineRecordDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-09")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/integrity/quarantine/{quarantineUuid}")
                .method("GET")
                .summary("Get Quarantine Record Details")
                .description("Retrieves full details of a specific quarantined record by UUID.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<ReferralQuarantineRecordDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-09")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/integrity/quarantine/{quarantineUuid}/remediate")
                .method("PUT")
                .summary("Remediate Quarantined Record")
                .description("Applies an authorized administrative remediation action to a quarantined record, recording an immutable audit event.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_OWNER", "COMPANY_ADMIN"))
                .requestType("ReferralQuarantineRemediationRequest")
                .responseType("ApiResponse<ReferralQuarantineRecordDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-09")
                .build());

        // Module 10: Enterprise Referral Campaign Lifecycle Management
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns")
                .method("POST")
                .summary("Create Referral Campaign")
                .description("Creates a new tenant-scoped referral campaign in DRAFT lifecycle status.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .requestType("ReferralCampaignCreateRequest")
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(201, 400, 401, 403, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns")
                .method("GET")
                .summary("List Referral Campaigns")
                .description("Retrieves paginated referral campaigns scoped to company tenant with optional status and search filtering.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralCampaignDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}")
                .method("GET")
                .summary("Get Referral Campaign Details")
                .description("Retrieves detailed referral campaign metadata, status, dates, and allowed next transitions.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}")
                .method("PUT")
                .summary("Update Referral Campaign")
                .description("Updates permitted campaign attributes based on current lifecycle state.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .requestType("ReferralCampaignUpdateRequest")
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/activation-readiness")
                .method("GET")
                .summary("Evaluate Activation Readiness")
                .description("Evaluates activation preconditions and tenant quotas before transitioning to ACTIVE.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignActivationReadinessDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/transition")
                .method("POST")
                .summary("Transition Campaign State")
                .description("Applies an explicit finite state machine lifecycle transition.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .requestType("ReferralCampaignTransitionRequest")
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/activate")
                .method("POST")
                .summary("Activate Campaign")
                .description("Transitions a DRAFT or SCHEDULED campaign to ACTIVE status.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/pause")
                .method("POST")
                .summary("Pause Campaign")
                .description("Temporarily suspends an ACTIVE or SCHEDULED campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/resume")
                .method("POST")
                .summary("Resume Campaign")
                .description("Reactivates a PAUSED campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/close")
                .method("POST")
                .summary("Close Campaign")
                .description("Closes an ACTIVE or PAUSED campaign to new referral submissions.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/cancel")
                .method("POST")
                .summary("Cancel Campaign")
                .description("Cancels a campaign with mandatory justification.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/archive")
                .method("POST")
                .summary("Archive Campaign")
                .description("Moves a CLOSED or CANCELLED campaign to terminal ARCHIVED status.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/history")
                .method("GET")
                .summary("Get Campaign Lifecycle History")
                .description("Retrieves paginated durable lifecycle transition history for a campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralCampaignLifecycleHistoryDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-10")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/scheduler/sweep")
                .method("POST")
                .summary("Run Lifecycle Scheduler Sweep")
                .description("Triggers automated activation of due scheduled campaigns and closure of expired campaigns.")
                .roles(List.of("SUPER_ADMIN", "ADMIN"))
                .responseType("ApiResponse<ReferralCampaignSchedulerSweepResultDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-10")
                .build());

        // Module 11: Job-Specific Referral Campaign Configuration
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/jobs")
                .method("GET")
                .summary("List Associated Campaign Jobs")
                .description("Retrieves jobs associated with the specified referral campaign with optional status filtering.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralCampaignJobDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-11")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/jobs")
                .method("POST")
                .summary("Associate Job to Referral Campaign")
                .description("Associates an eligible company job posting with the referral campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignJobDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404, 409))
                .moduleCode("MOD-11")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/jobs/{jobId}")
                .method("PUT")
                .summary("Update Campaign Job Association")
                .description("Updates priority, status, or custom notes for an associated campaign job.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignJobDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-11")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/jobs/{jobId}")
                .method("DELETE")
                .summary("Remove Campaign Job Association")
                .description("Deactivates or soft-removes a job association from the referral campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralCampaignJobDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-11")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/available-jobs")
                .method("GET")
                .summary("Search Available Company Jobs")
                .description("Searches eligible company jobs for association with the referral campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<AvailableJobSummaryDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-11")
                .build());

        // Module 12: Referral Bounty Rules & Reward Eligibility Configuration
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/bounty-rules")
                .method("GET")
                .summary("List Campaign Bounty Rules")
                .description("Lists bounty and reward eligibility rules configured for a referral campaign.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralBountyRuleDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/bounty-rules")
                .method("POST")
                .summary("Create Campaign Bounty Rule")
                .description("Creates a new bounty rule with target milestone, fixed or staged reward, and optional job scope.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}")
                .method("GET")
                .summary("Get Bounty Rule Details")
                .description("Retrieves full configuration details of a specific referral bounty rule.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}")
                .method("PUT")
                .summary("Update Bounty Rule")
                .description("Updates bounty rule configuration. Automatically snapshots active rules to version history.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}/activate")
                .method("POST")
                .summary("Activate Bounty Rule")
                .description("Activates a bounty rule after verifying no conflicting active rules exist for the same scope.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}/deactivate")
                .method("POST")
                .summary("Deactivate Bounty Rule")
                .description("Deactivates an active bounty rule to halt evaluation without archiving.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}/archive")
                .method("POST")
                .summary("Archive Bounty Rule")
                .description("Permanently archives a bounty rule. Archived rules cannot be reactivated.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralBountyRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-rules/{ruleId}/versions")
                .method("GET")
                .summary("Get Bounty Rule Versions")
                .description("Retrieves immutable historical snapshot versions of a bounty rule.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralBountyRuleVersionDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-evaluations/evaluate")
                .method("POST")
                .summary("Evaluate Reward Eligibility")
                .description("Evaluates referral milestone progression against active bounty rules and logs deterministic result.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralRewardEvaluationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/bounty-evaluations/history")
                .method("GET")
                .summary("Get Referral Reward Evaluation History")
                .description("Retrieves all historical reward evaluation records for a candidate referral.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralRewardEvaluationResultDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-12")
                .build());

        // Module 13: Secure Referral Token Generation & Collision Prevention
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/tokens")
                .method("POST")
                .summary("Generate Referral Token")
                .description("Generates a cryptographically secure, 192-bit entropy referral token for a campaign or targeted job.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralTokenDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-13")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{id}/tokens")
                .method("GET")
                .summary("List Campaign Referral Tokens")
                .description("Lists generated referral tokens for a campaign with optional status filtering.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralTokenDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-13")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}")
                .method("GET")
                .summary("Get Referral Token Details")
                .description("Retrieves full metadata for a specific referral token record.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralTokenDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-13")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/resolve/{tokenValue}")
                .method("GET")
                .summary("Resolve Public Referral Token")
                .description("Public resolution endpoint that verifies a token and returns basic campaign/job context without exposing private data.")
                .roles(List.of("PUBLIC", "ANONYMOUS"))
                .responseType("ApiResponse<PublicReferralTokenResolutionDto>")
                .statusCodes(List.of(200, 400, 404))
                .moduleCode("MOD-13")
                .build());

        // Module 14: Referral Link Lifecycle, Expiration & Revocation Management
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}/revoke")
                .method("POST")
                .summary("Revoke Referral Token")
                .description("Authoritatively and permanently revokes a referral token with reason auditing.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralTokenDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-14")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}/expiration")
                .method("PUT")
                .summary("Extend Referral Token Expiration")
                .description("Extends or renews the expiration timestamp of an active or expired non-revoked referral token.")
                .roles(List.of("COMPANY_OWNER", "COMPANY_ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralTokenDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-14")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/sweep-expired")
                .method("POST")
                .summary("Sweep Expired Referral Tokens")
                .description("Administrator-triggered batch sweep to transition expired active tokens to EXPIRED status.")
                .roles(List.of("SUPER_ADMIN", "ADMIN"))
                .responseType("ApiResponse<Map<String, Object>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-14")
                .build());

        // Module 15: Multi-Channel Referral Link Distribution & Sharing Integration
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/shareable-links")
                .method("GET")
                .summary("List Shareable Referral Links")
                .description("Retrieves eligible shareable referral links for the authenticated user and company scope.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<List<ShareableReferralLinkDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-15")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}/sharing-payload")
                .method("GET")
                .summary("Generate Referral Sharing Payload")
                .description("Returns pre-encoded sharing links, subject, message, and canonical referral URL for multi-channel distribution.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<ReferralSharingPayloadDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-15")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}/share-interactions")
                .method("POST")
                .summary("Record Share Interaction")
                .description("Idempotently records observable user sharing interactions (copy, native share, channel handoff) for operational telemetry.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .requestType("RecordShareInteractionRequest")
                .responseType("ApiResponse<ReferralShareInteractionDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-15")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/tokens/{tokenId}/share-interactions/summary")
                .method("GET")
                .summary("Get Share Interaction Summary")
                .description("Retrieves aggregated interaction counts broken down by channel and observable outcome.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER"))
                .responseType("ApiResponse<ShareInteractionSummaryDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-15")
                .build());

        // Module 16: Referral Attribution Persistence & First-Touch Attribution Engine
        list.add(ReferralEndpointContractDto.builder()
                .path("/r/{token}")
                .method("GET")
                .summary("Public Referral Link Landing & Redirection")
                .description("Resolves referral token and routes visitor to canonical job/campaign application page, preserving referral context.")
                .roles(List.of("ANONYMOUS", "PUBLIC", "AUTHENTICATED"))
                .responseType("HTTP 302 Redirect / ApiResponse<PublicReferralTokenResolutionDto>")
                .statusCodes(List.of(302, 200, 404))
                .moduleCode("MOD-16")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions/establish")
                .method("POST")
                .summary("Establish First-Touch Attribution")
                .description("Atomically persists first-touch referral attribution for an eligible candidate within campaign or job scope.")
                .roles(List.of("ANONYMOUS", "PUBLIC", "AUTHENTICATED"))
                .requestType("EstablishAttributionRequest")
                .responseType("ApiResponse<AttributionEstablishmentResultDto>")
                .statusCodes(List.of(200, 400, 404))
                .moduleCode("MOD-16")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions/associate-application")
                .method("POST")
                .summary("Associate Application to Attribution")
                .description("Links established referral attribution to a newly submitted candidate job application.")
                .roles(List.of("AUTHENTICATED", "CANDIDATE", "USER"))
                .requestType("AssociateApplicationRequest")
                .responseType("ApiResponse<ReferralAttributionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-16")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions/me")
                .method("GET")
                .summary("Get My Referral Attributions")
                .description("Returns attribution history and credited referral links for the authenticated candidate.")
                .roles(List.of("AUTHENTICATED", "CANDIDATE", "USER"))
                .responseType("ApiResponse<List<CandidateAttributionSummaryDto>>")
                .statusCodes(List.of(200, 401))
                .moduleCode("MOD-16")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions")
                .method("GET")
                .summary("Search Company Referral Attributions")
                .description("Tenant-isolated retrieval of candidate referral attributions with filtering by campaign, job, and candidate.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralAttributionDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-16")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions/{id}")
                .method("GET")
                .summary("Get Referral Attribution by ID")
                .description("Retrieves a single referral attribution record by its primary key within the authorized company tenant.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralAttributionDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-16")
                .build());

        // Module 17: Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attribution-conflicts")
                .method("GET")
                .summary("List Attribution Conflicts")
                .description("Retrieves paged list of attribution conflicts for an authorized company tenant with filtering by status and classification.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<AttributionConflictDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-17")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attribution-conflicts/{conflictId}")
                .method("GET")
                .summary("Get Attribution Conflict Details")
                .description("Retrieves comprehensive conflict investigation context, original and competing claim details, and audit state.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<AttributionConflictDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-17")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attribution-conflicts/{conflictId}/resolve")
                .method("POST")
                .summary("Resolve Attribution Conflict")
                .description("Applies explicit resolution decision (PRESERVE_EXISTING, REASSIGN_TO_COMPETING, DISMISS_INVALID) with mandatory reason code.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("ResolveAttributionConflictRequest")
                .responseType("ApiResponse<AttributionConflictResolutionResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-17")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attributions/{id}/correct")
                .method("POST")
                .summary("Authorized Attribution Correction")
                .description("Authorized administrative correction of an established attribution with optimistic concurrency verification and audit history.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("AttributionCorrectionRequest")
                .responseType("ApiResponse<ReferralAttributionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-17")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/attribution-interactions")
                .method("GET")
                .summary("Search Referral Interactions")
                .description("Retrieves multi-click and referral interaction history and observable outcomes within an authorized company tenant.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralInteractionDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-17")
                .build());

        // Module 18: Referral Campaign Approval, Eligibility Policies & Policy Versioning
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{campaignId}/submit-approval")
                .method("POST")
                .summary("Submit Campaign for Approval")
                .description("Submits a draft or rejected campaign for policy review and administrative approval.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("SubmitCampaignForApprovalRequest")
                .responseType("ApiResponse<CampaignApprovalDto>")
                .statusCodes(List.of(202, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{campaignId}/approve")
                .method("POST")
                .summary("Approve Referral Campaign")
                .description("Approves a pending referral campaign, enforcing separation-of-duties review invariants.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("ApproveCampaignRequest")
                .responseType("ApiResponse<CampaignApprovalDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{campaignId}/reject")
                .method("POST")
                .summary("Reject Referral Campaign")
                .description("Rejects a pending referral campaign with mandatory rejection reason code and reviewer feedback.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("RejectCampaignRequest")
                .responseType("ApiResponse<CampaignApprovalDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{campaignId}/approval-history")
                .method("GET")
                .summary("Get Campaign Approval History")
                .description("Retrieves full auditable approval trail, decisions, notes, and reviewers for a campaign.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<CampaignApprovalDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/campaigns/{campaignId}/evaluate-policy")
                .method("GET")
                .summary("Evaluate Campaign Policy Eligibility")
                .description("Runs deterministic policy evaluation checking approval gate, duration, bounty cap, and job associations.")
                .roles(List.of("AUTHENTICATED", "RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<PolicyEvaluationResultDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies")
                .method("POST")
                .summary("Create Policy Version Draft")
                .description("Authors a new draft version of an eligibility governance policy with auto-incremented version number.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("CreatePolicyVersionRequest")
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(201, 400, 401, 403))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/{policyId}")
                .method("PUT")
                .summary("Update Draft Policy Version")
                .description("Modifies a draft policy version. Rejects edits if version has already been published or retired.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("UpdatePolicyVersionRequest")
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/{policyId}/publish")
                .method("POST")
                .summary("Publish Policy Version")
                .description("Publishes policy version, calculates SHA-256 checksum, and renders terms immutable.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/{policyId}/retire")
                .method("POST")
                .summary("Retire Policy Version")
                .description("Retires policy version, deprecating it for new campaign associations while preserving historical bindings.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/{policyId}")
                .method("GET")
                .summary("Get Policy Version Details")
                .description("Retrieves full configuration, checksum, and lifecycle state of a specific policy version.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies")
                .method("GET")
                .summary("List Policy Versions")
                .description("Lists all versioned policies for the company, optionally filtered by lifecycle status.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralPolicyVersionDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/active")
                .method("GET")
                .summary("Get Active Published Policy")
                .description("Retrieves the currently effective published policy version for campaign binding.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralPolicyVersionDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-18")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/policies/{policyId}/impact")
                .method("GET")
                .summary("Analyze Policy Revalidation Impact")
                .description("Evaluates total active, scheduled, and pending campaigns bound to this policy version.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<PolicyRevalidationImpactDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-18")
                .build());

        // =========================================================================
        // MODULE 19: REFERRAL RISK SCORING & EXPLAINABLE FRAUD ASSESSMENT ENGINE
        // =========================================================================

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/risk-assessments")
                .method("POST")
                .summary("Assess Referral Risk")
                .description("Executes a deterministic fraud risk assessment for a referral based on authoritative evidence and governance terms.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("AssessReferralRiskRequest")
                .responseType("ApiResponse<ReferralRiskAssessmentDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/risk-assessments/latest")
                .method("GET")
                .summary("Get Latest Risk Assessment")
                .description("Retrieves the latest completed risk score, category, and explainable findings for a referral.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralRiskAssessmentDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/risk-assessments")
                .method("GET")
                .summary("Get Referral Risk History")
                .description("Retrieves paginated history of risk assessments for a specific referral.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralRiskAssessmentDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral-risk-assessments/{assessmentId}")
                .method("GET")
                .summary("Get Risk Assessment Details")
                .description("Retrieves full risk assessment record, including matched findings and score breakdown.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralRiskAssessmentDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/companies/{companyId}/referral-risk/summary")
                .method("GET")
                .summary("Get Company Risk Telemetry Summary")
                .description("Retrieves aggregate risk telemetry, category distribution, and human-review queue counts for a company.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralRiskSummaryDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-risk/rules")
                .method("GET")
                .summary("List Risk Rules")
                .description("Lists configurable fraud risk rules, weights, and severities.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<ReferralRiskRuleDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-19")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-risk/rules/{ruleId}")
                .method("PUT")
                .summary("Update Risk Rule")
                .description("Modifies risk rule weight, severity, or active state with non-repudiable audit logging.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateRiskRuleRequest")
                .responseType("ApiResponse<ReferralRiskRuleDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-19")
                .build());

        // Module 20: Self-Referral Detection & Identity Relationship Validation
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/identity-evaluations")
                .method("POST")
                .summary("Evaluate Referral Identity Relationship")
                .description("Evaluates participant accounts for direct self-referrals and verified contact collisions.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("EvaluateIdentityRequest")
                .responseType("ApiResponse<ReferralIdentityEvaluationDto>")
                .statusCodes(List.of(201, 400, 401, 403, 404))
                .moduleCode("MOD-20")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/identity-evaluation")
                .method("GET")
                .summary("Get Latest Identity Evaluation")
                .description("Retrieves the latest identity evaluation, self-referral classification, and findings for a referral.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralIdentityEvaluationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-20")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/identity-findings")
                .method("GET")
                .summary("Get Referral Identity Findings")
                .description("Retrieves paginated atomic identity relationship findings and evidence metadata for a referral.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralIdentityFindingDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-20")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-identity/findings")
                .method("GET")
                .summary("Admin Search Identity Findings")
                .description("Administrative query of identity relationship findings across companies and relationship types.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<ReferralIdentityFindingDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-20")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/identity/summary")
                .method("GET")
                .summary("Get Company Identity Summary")
                .description("Retrieves company-level identity evaluation metrics, self-referral counts, and relationship distribution.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralIdentitySummaryDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-20")
                .build());

        // =========================================================================
        // MODULE 21: DUPLICATE CANDIDATE, APPLICATION & RESUME DETECTION
        // =========================================================================

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/candidates/{candidateId}/duplicate-checks")
                .method("POST")
                .summary("Evaluate Candidate Record Duplicates")
                .description("Evaluates a candidate profile against existing platform records for authoritative identity and contact overlap.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("CandidateDuplicateCheckRequest")
                .responseType("ApiResponse<DuplicateDetectionSummaryDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/candidates/{candidateId}/duplicate-checks")
                .method("GET")
                .summary("Get Candidate Duplicate Results")
                .description("Retrieves paginated historical duplicate cases and matching evidence for an authorized candidate record.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<DuplicateDetectionCaseDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/applications/duplicate-checks")
                .method("POST")
                .summary("Evaluate Application Duplicates")
                .description("Evaluates concurrent job application submissions to prevent duplicate active applications while respecting permitted reapplication cycles.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("ApplicationDuplicateCheckRequest")
                .responseType("ApiResponse<DuplicateDetectionSummaryDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/resumes/{resumeId}/duplicate-checks")
                .method("POST")
                .summary("Evaluate Resume Fingerprint & Similarity")
                .description("Evaluates resume cryptographic fingerprints (SHA-256) and text similarity (Jaccard) against other candidate resumes.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("ResumeDuplicateCheckRequest")
                .responseType("ApiResponse<DuplicateDetectionSummaryDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/duplicate-findings/{findingId}")
                .method("GET")
                .summary("Get Duplicate Finding Details")
                .description("Retrieves atomic matching signals, evidence references, and explainable rationale for a specific duplicate finding.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<DuplicateFindingDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/companies/{companyId}/duplicate-detections")
                .method("GET")
                .summary("Get Company Duplicate Overview")
                .description("Aggregated duplicate metrics, active application collisions, and recent review cases for company recruiters.")
                .roles(List.of("ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<CompanyDuplicateOverviewDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/{referralId}/duplicate-checks")
                .method("POST")
                .summary("Evaluate Referral Duplicate Signals")
                .description("Evaluates multi-signal duplicate candidate, application, and resume collisions for an active referral submission.")
                .roles(List.of("ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<DuplicateDetectionSummaryDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-21")
                .build());

        // =========================================================================
        // MODULE 22: DISPOSABLE EMAIL DETECTION & SUSPICIOUS ACCOUNT SCREENING
        // =========================================================================
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/security/email-domain-checks")
                .method("POST")
                .summary("Check Email Domain Intelligence")
                .description("Performs lightweight, deterministic check against approved disposable and privacy relay domain intelligence.")
                .roles(List.of("PUBLIC", "AUTHENTICATED"))
                .requestType("EmailDomainCheckRequest")
                .responseType("ApiResponse<EmailDomainClassificationDto>")
                .statusCodes(List.of(200, 400))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/accounts/{accountId}/screenings")
                .method("POST")
                .summary("Screen User Account")
                .description("Evaluates user account status, email verification, domain classification, and suspicious registration signals.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .requestType("AccountScreeningRequest")
                .responseType("ApiResponse<AccountScreeningCaseDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/accounts/{accountId}/screenings")
                .method("GET")
                .summary("Get Account Screening History")
                .description("Retrieves paginated historical screening cases and explainable findings for an authorized user account.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<AccountScreeningCaseDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/candidates/{candidateId}/screenings")
                .method("POST")
                .summary("Screen Candidate Account")
                .description("Evaluates candidate record for disposable email domain, unverified account state, and profile inconsistencies.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .requestType("AccountScreeningRequest")
                .responseType("ApiResponse<AccountScreeningCaseDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/candidates/{candidateId}/screenings")
                .method("GET")
                .summary("Get Candidate Screening History")
                .description("Retrieves paginated screening cases and findings for a company candidate.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<AccountScreeningCaseDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/screening-findings/{findingId}")
                .method("GET")
                .summary("Get Screening Finding Details")
                .description("Retrieves evidence references, confidence rating, and explanation for an individual screening finding.")
                .roles(List.of("AUTHENTICATED", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<ScreeningFindingDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/screening/company/{companyId}/overview")
                .method("GET")
                .summary("Get Company Screening Overview")
                .description("Aggregated screening metrics, disposable email frequencies, and review counts for company recruiters.")
                .roles(List.of("ADMIN", "COMPANY_ADMIN", "COMPANY_OWNER", "RECRUITER", "SUPER_ADMIN"))
                .responseType("ApiResponse<CompanyScreeningOverviewDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/email-domains")
                .method("GET")
                .summary("List Domain Classifications")
                .description("Retrieves paginated approved domain classifications, freshness metadata, and active statuses.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<EmailDomainClassificationDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/email-domains")
                .method("POST")
                .summary("Create Domain Classification")
                .description("Authorizes and adds a new domain classification entry to the domain intelligence database.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("CreateDomainClassificationRequest")
                .responseType("ApiResponse<EmailDomainClassificationDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/email-domains/{id}")
                .method("PUT")
                .summary("Update Domain Classification")
                .description("Updates classification value, active status, or notes on an approved domain intelligence entry.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateDomainClassificationRequest")
                .responseType("ApiResponse<EmailDomainClassificationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/email-domains/{id}")
                .method("DELETE")
                .summary("Delete Domain Classification")
                .description("Removes a domain classification entry from the domain intelligence database.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Void>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-22")
                .build());

        // Module 23: Referral Velocity Limiting & Automated Abuse Prevention
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/velocity/check")
                .method("POST")
                .summary("Evaluate Referral Velocity")
                .description("Evaluates atomic rate limits and temporary enforcement blocks across rolling activity windows.")
                .roles(List.of("USER", "RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .requestType("VelocityCheckRequest")
                .responseType("ApiResponse<VelocityDecisionDto>")
                .statusCodes(List.of(200, 400, 401, 429))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/policies")
                .method("GET")
                .summary("List Velocity Policies")
                .description("Retrieves paginated velocity rate limiting policies, scopes, thresholds, and enforcement actions.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralVelocityPolicyDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/policies/{policyId}")
                .method("GET")
                .summary("Get Velocity Policy Details")
                .description("Inspects configuration and operational thresholds for a specific velocity rate limit policy.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralVelocityPolicyDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/policies")
                .method("POST")
                .summary("Create Velocity Policy")
                .description("Creates a new velocity rate limit policy with custom thresholds, rolling window, and enforcement action.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("CreateVelocityPolicyRequest")
                .responseType("ApiResponse<ReferralVelocityPolicyDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/policies/{policyId}")
                .method("PUT")
                .summary("Update Velocity Policy")
                .description("Updates operations limit, rolling window, enforcement action, or mode for a velocity policy.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateVelocityPolicyRequest")
                .responseType("ApiResponse<ReferralVelocityPolicyDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/policies/{policyId}/status")
                .method("PATCH")
                .summary("Toggle Velocity Policy Status")
                .description("Enables or disables active velocity enforcement for a designated policy.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralVelocityPolicyDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/metrics")
                .method("GET")
                .summary("Velocity Abuse Prevention Metrics")
                .description("Retrieves aggregated telemetry on throttled events, temporary blocks, and activity distributions.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralVelocityMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/events")
                .method("GET")
                .summary("List Velocity Audit Events")
                .description("Retrieves paginated audit events and rate limiting telemetry records.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralVelocityEventEntity>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/enforcements")
                .method("GET")
                .summary("List Velocity Enforcements")
                .description("Retrieves active and historical temporary block enforcements across actors and activities.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralVelocityEnforcementDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-23")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-velocity/enforcements/{id}/release")
                .method("POST")
                .summary("Release Velocity Enforcement")
                .description("Manually releases an active temporary block enforcement on an actor.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("ReleaseEnforcementRequest")
                .responseType("ApiResponse<ReferralVelocityEnforcementDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-23")
                .build());

        // Module 24: Device, Network & Behavioral Anomaly Detection
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referrals/anomalies/evaluate")
                .method("POST")
                .summary("Evaluate Referral Context Anomaly")
                .description("Evaluates privacy-minimized device signals, trusted network context, and behavioral anomaly rules.")
                .roles(List.of("USER", "RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .requestType("AnomalyEvaluationRequest")
                .responseType("ApiResponse<AnomalyEvaluationResponse>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/rules")
                .method("GET")
                .summary("List Anomaly Detection Rules")
                .description("Retrieves paginated anomaly detection rules, categories, thresholds, and observation windows.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralAnomalyRuleDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/rules/{ruleId}")
                .method("GET")
                .summary("Get Anomaly Rule Details")
                .description("Inspects configuration and threshold values for a specific anomaly detection rule.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralAnomalyRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/rules")
                .method("POST")
                .summary("Create Anomaly Detection Rule")
                .description("Creates a new configurable anomaly rule specifying category, window, threshold, and severity.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("CreateAnomalyRuleRequest")
                .responseType("ApiResponse<ReferralAnomalyRuleDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/rules/{ruleId}")
                .method("PUT")
                .summary("Update Anomaly Detection Rule")
                .description("Updates threshold values, severity, observation window, or status for an anomaly rule.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateAnomalyRuleRequest")
                .responseType("ApiResponse<ReferralAnomalyRuleDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/rules/{ruleId}/status")
                .method("PATCH")
                .summary("Toggle Anomaly Rule Status")
                .description("Enables or disables active evaluation for an anomaly detection rule.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralAnomalyRuleDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/findings")
                .method("GET")
                .summary("List Anomaly Findings")
                .description("Retrieves paginated explainable anomaly findings, categories, severities, and evidence summaries.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralAnomalyFindingDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/findings/{findingId}")
                .method("GET")
                .summary("Get Anomaly Finding Details")
                .description("Inspects complete evidence summary and diagnostic details for an anomaly finding.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralAnomalyFindingDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/findings/{findingId}/review")
                .method("POST")
                .summary("Review Anomaly Finding")
                .description("Marks an anomaly detection finding as reviewed by an administrator.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Void>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/observations")
                .method("GET")
                .summary("List Context Observations")
                .description("Inspects pseudonymous context observations and retention tracking records.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<PageResponse<ReferralContextObservationDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-24")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-anomalies/metrics")
                .method("GET")
                .summary("Anomaly Detection Telemetry Metrics")
                .description("Aggregates anomaly findings by category, severity distribution, and recent observation volumes.")
                .roles(List.of("RECRUITER", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralAnomalyMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-24")
                .build());

        // Module 25: Coordinated Fraud Ring Detection & Referral Abuse Analysis
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/analyze")
                .method("POST")
                .summary("Trigger Fraud Ring Analysis")
                .description("Triggers a bounded relationship graph build and coordinated fraud ring pattern detection run.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("TriggerAnalysisRequest")
                .responseType("ApiResponse<FraudRingAnalysisRunDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/clusters")
                .method("GET")
                .summary("List Fraud Ring Clusters")
                .description("Retrieves paginated, filterable coordinated fraud ring clusters by severity, status, and pattern.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<FraudRingClusterDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/clusters/{id}")
                .method("GET")
                .summary("Get Fraud Ring Cluster Details")
                .description("Retrieves detailed cluster information including members, relationship evidence, and visual graph layout.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<FraudRingClusterDetailDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/clusters/{id}/status")
                .method("PATCH")
                .summary("Update Cluster Review Status")
                .description("Updates cluster lifecycle state (e.g., UNDER_INVESTIGATION, DISMISSED, CONFIRMED_VIOLATION) with audit logging.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("UpdateClusterStatusRequest")
                .responseType("ApiResponse<FraudRingClusterDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/runs")
                .method("GET")
                .summary("List Analysis Runs")
                .description("Returns paginated history of past fraud ring analysis runs.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<FraudRingAnalysisRunDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/runs/{runRef}")
                .method("GET")
                .summary("Get Analysis Run Status")
                .description("Returns status and metrics of a specific analysis run by reference.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<FraudRingAnalysisRunDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-25")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-rings/metrics")
                .method("GET")
                .summary("Fraud Ring Telemetry Metrics")
                .description("Aggregates cluster counts, high/critical severity distribution, and pattern statistics.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<FraudRingMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-25")
                .build());

        // =========================================================================
        // MODULE 26: FRAUD REVIEW QUEUE, FALSE-POSITIVE RESOLUTION & ENFORCEMENT
        // =========================================================================

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases")
                .method("POST")
                .summary("Create Fraud Investigation Case")
                .description("Initializes a new formal investigation case from aggregated risk alerts or manual triage.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("CreateCaseRequest")
                .responseType("ApiResponse<InvestigationCaseDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases")
                .method("GET")
                .summary("List Investigation Queue Cases")
                .description("Retrieves paginated fraud cases filtered by status, priority, and tenant company context.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<Page<InvestigationCaseDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}")
                .method("GET")
                .summary("Get Investigation Case Detail")
                .description("Retrieves full investigation dossier including ingested alerts, evidence notes, decisions, and enforcements.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<InvestigationCaseDetailDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}/assign")
                .method("POST")
                .summary("Assign Investigation Case")
                .description("Assigns a case to an investigator and transitions case lifecycle state.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("AssignCaseRequest")
                .responseType("ApiResponse<InvestigationCaseDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}/status")
                .method("PATCH")
                .summary("Update Case Status")
                .description("Updates case lifecycle status and priority with mandatory audit reason logging.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("UpdateCaseStatusRequest")
                .responseType("ApiResponse<InvestigationCaseDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}/notes")
                .method("POST")
                .summary("Add Investigation Note")
                .description("Appends analysis, evidence, or communication notes to an active investigation case.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .requestType("AddNoteRequest")
                .responseType("ApiResponse<CaseNoteDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}/decisions")
                .method("POST")
                .summary("Record Resolution Decision")
                .description("Records formal outcome (FALSE_POSITIVE, POLICY_VIOLATION_CONFIRMED, etc.) with evidence rationale.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("RecordDecisionRequest")
                .responseType("ApiResponse<CaseDecisionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/cases/{caseRef}/enforcements")
                .method("POST")
                .summary("Propose Enforcement Action")
                .description("Proposes a consequential or non-punitive enforcement action requiring secondary authorization.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("ProposeEnforcementRequest")
                .responseType("ApiResponse<EnforcementActionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/enforcements/{actionRef}/approve")
                .method("POST")
                .summary("Approve Enforcement Action (Dual-Control)")
                .description("Approves and optionally executes enforcement with strict dual-control separation of duties.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("ApproveEnforcementRequest")
                .responseType("ApiResponse<EnforcementActionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/enforcements/{actionRef}/reject")
                .method("POST")
                .summary("Reject Enforcement Action")
                .description("Rejects a proposed enforcement action with required rejection justification.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("RejectEnforcementRequest")
                .responseType("ApiResponse<EnforcementActionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/enforcements/{actionRef}/revoke")
                .method("POST")
                .summary("Revoke Enforcement Action")
                .description("Revokes an active or approved enforcement action with revocation audit justification.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("RevokeEnforcementRequest")
                .responseType("ApiResponse<EnforcementActionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/enforcements")
                .method("GET")
                .summary("List Enforcement Actions")
                .description("Retrieves paginated enforcement actions filtered by status and tenant context.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<EnforcementActionDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/metrics")
                .method("GET")
                .summary("Fraud Review Queue Metrics")
                .description("Aggregates queue telemetry, open case counts, and dual-control pending approvals.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<FraudQueueMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-26")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-queue/policies")
                .method("GET")
                .summary("List Queue & Dual-Control Policies")
                .description("Retrieves active queue policies, SLA settings, and dual-control requirements.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<List<FraudQueuePolicyDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-26")
                .build());

        // =========================================================================
        // MODULE 27: FRAUD RULE VERSIONING, CALIBRATION & MONITORING
        // =========================================================================

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules")
                .method("GET")
                .summary("List Governed Fraud Rules")
                .description("Returns paginated registry of governed fraud rules with active version metadata.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<FraudRuleDefinitionDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}")
                .method("GET")
                .summary("Get Fraud Rule Definition")
                .description("Retrieves metadata, active version ID, category, and lifecycle status for a fraud rule.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<FraudRuleDefinitionDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules")
                .method("POST")
                .summary("Create Fraud Rule Definition")
                .description("Registers a new fraud detection rule with initial active baseline version snapshot.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("CreateRuleRequest")
                .responseType("ApiResponse<FraudRuleDefinitionDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions")
                .method("POST")
                .summary("Create Draft Rule Version")
                .description("Creates an immutable draft configuration version for an existing rule.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("CreateRuleVersionRequest")
                .responseType("ApiResponse<FraudRuleVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions/{versionNumber}")
                .method("GET")
                .summary("Get Rule Version Dossier")
                .description("Retrieves version configuration, validation runs, approvals, and activations.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<FraudRuleVersionDetailDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/compare")
                .method("GET")
                .summary("Compare Two Rule Versions")
                .description("Computes field-by-field configuration differences between base and target versions.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<VersionDiffDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions/{versionNumber}/validate")
                .method("POST")
                .summary("Validate Rule Version / Dry-Run")
                .description("Executes structural, semantic, or bounded non-mutating dry-run validation.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("ValidateRuleVersionRequest")
                .responseType("ApiResponse<RuleValidationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions/{versionNumber}/submit")
                .method("POST")
                .summary("Submit Version for Approval")
                .description("Transitions draft rule version to VALIDATION_PENDING status for peer approval.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<FraudRuleVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions/{versionNumber}/approve")
                .method("POST")
                .summary("Approve Rule Version (Dual-Control)")
                .description("Approves or rejects a rule version with mandatory separation of duties.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("ApproveVersionRequest")
                .responseType("ApiResponse<FraudRuleVersionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/versions/{versionNumber}/activate")
                .method("POST")
                .summary("Atomically Activate Rule Version")
                .description("Atomically promotes approved version to ACTIVE, superseding prior active version.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("ActivateVersionRequest")
                .responseType("ApiResponse<FraudRuleDefinitionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/rollback")
                .method("POST")
                .summary("Rollback Rule Version")
                .description("Safely restores an earlier approved version as ACTIVE with auditable rollback reason.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("RollbackRuleRequest")
                .responseType("ApiResponse<FraudRuleDefinitionDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/rules/{ruleCode}/calibrate")
                .method("POST")
                .summary("Calibrate Risk Threshold")
                .description("Evaluates candidate threshold against historical cases and investigation outcomes.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("CalibrateThresholdRequest")
                .responseType("ApiResponse<ThresholdCalibrationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/effectiveness")
                .method("GET")
                .summary("Detection Effectiveness Analytics")
                .description("Returns alert volume, reviewed outcome distributions, FP rates, and sample coverage warnings.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<DetectionEffectivenessDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/monitoring-events")
                .method("GET")
                .summary("List Degradation & Monitoring Events")
                .description("Returns telemetry events regarding alert volume spikes, drops, or backlog expansion.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<MonitoringEventDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-27")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-fraud-governance/metrics")
                .method("GET")
                .summary("Governance Telemetry Metrics")
                .description("Aggregates rule counts, version states, activations, and pending approvals.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<GovernanceMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-27")
                .build());

        // =========================================================================
        // MODULE 28: RESUME INTELLIGENCE REFERRAL INTEGRATION
        // =========================================================================
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/status/{submissionId}")
                .method("GET")
                .summary("Referral Resume Processing Status")
                .description("Retrieves stage progress, pipeline state, and linkage metadata for a candidate referral submission.")
                .roles(List.of("CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN"))
                .responseType("ApiResponse<ResumeProcessingStatusDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-28")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/profile/{submissionId}")
                .method("GET")
                .summary("Extracted Resume Structured Profile")
                .description("Retrieves parsed contact, employment history, qualifications, and quality assessment diagnostics.")
                .roles(List.of("CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN"))
                .responseType("ApiResponse<ExtractedResumeProfileDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-28")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/skills/{submissionId}")
                .method("GET")
                .summary("Normalized Canonical Skills")
                .description("Retrieves canonical skills taxonomy, categories, synonyms, and complementary skills graph.")
                .roles(List.of("CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN"))
                .responseType("ApiResponse<List<NormalizedSkillDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-28")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/reprocess/{submissionId}")
                .method("POST")
                .summary("Reprocess Candidate Resume")
                .description("Triggers authorized re-extraction and pipeline reprocessing for a referral submission.")
                .roles(List.of("CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN"))
                .responseType("ApiResponse<ResumeProcessingStatusDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-28")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/link")
                .method("POST")
                .summary("Link Resume to Referral Submission")
                .description("Binds an uploaded candidate resume document to an active referral submission.")
                .roles(List.of("CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN"))
                .responseType("ApiResponse<ResumeProcessingStatusDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-28")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-intelligence/candidate/resumes")
                .method("GET")
                .summary("Candidate Resumes Intelligence List")
                .description("Retrieves all active candidate resume documents and their processing status.")
                .roles(List.of("CANDIDATE"))
                .responseType("ApiResponse<List<ResumeProcessingStatusDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-28")
                .build());

        // Module 29: Resume Completeness Validation & Referral Eligibility Gate
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/evaluate")
                .method("POST")
                .summary("Evaluate Candidate Document Completeness Pre-Flight")
                .description("Evaluates resume completeness and referral eligibility rules against candidate profile before submission.")
                .roles(List.of("AUTHENTICATED"))
                .requestType("EvaluateCompletenessRequest")
                .responseType("ApiResponse<ResumeCompletenessValidationDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/submissions/{submissionId}/evaluate")
                .method("POST")
                .summary("Evaluate Referral Submission Completeness")
                .description("Triggers completeness policy rule evaluation for a specific referral submission.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ResumeCompletenessValidationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/submissions/{submissionId}/current")
                .method("GET")
                .summary("Current Submission Completeness Validation")
                .description("Retrieves the latest current completeness validation result and rule breakdown.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ResumeCompletenessValidationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/submissions/{submissionId}/history")
                .method("GET")
                .summary("Submission Completeness History")
                .description("Retrieves immutable audit history of all prior completeness validations for a referral submission.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ResumeCompletenessValidationDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/submissions/{submissionId}/remediation")
                .method("GET")
                .summary("Completeness Remediation Guidance & Eligibility Gate")
                .description("Retrieves structured blocking issues, warnings, suggestions, and submission eligibility gate flag.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<CompletenessRemediationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/resume-completeness/validations/{reference}")
                .method("GET")
                .summary("Validation by Reference")
                .description("Retrieves immutable validation record snapshot by validation reference.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ResumeCompletenessValidationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies")
                .method("POST")
                .summary("Create Completeness Policy")
                .description("Creates a new completeness policy with hierarchical scope (COMPANY, JOB, CAMPAIGN, PLATFORM_DEFAULT).")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("CreateCompletenessPolicyRequest")
                .responseType("ApiResponse<CompletenessPolicyDto>")
                .statusCodes(List.of(200, 400, 401, 403))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/{policyId}")
                .method("PUT")
                .summary("Update Completeness Policy")
                .description("Updates completeness policy rules, automatically bumping version snapshot.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("UpdateCompletenessPolicyRequest")
                .responseType("ApiResponse<CompletenessPolicyDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/{policyId}")
                .method("GET")
                .summary("Get Completeness Policy by ID")
                .description("Retrieves completeness policy configuration by database ID.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<CompletenessPolicyDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/code/{policyCode}")
                .method("GET")
                .summary("Get Completeness Policy by Code")
                .description("Retrieves completeness policy configuration by unique policy code.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<CompletenessPolicyDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/company/{companyId}")
                .method("GET")
                .summary("List Company Completeness Policies")
                .description("Retrieves all completeness policies configured for a company.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<List<CompletenessPolicyDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/{policyId}/versions")
                .method("GET")
                .summary("List Policy Version Snapshots")
                .description("Retrieves immutable history of versioned rule snapshots for a policy.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<List<CompletenessPolicyVersionDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-29")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-resume-completeness-policies/effective")
                .method("GET")
                .summary("Resolve Effective Policy")
                .description("Resolves effective completeness policy using hierarchical precedence (JOB > CAMPAIGN > COMPANY > PLATFORM_DEFAULT).")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<CompletenessPolicyDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-29")
                .build());

        // Module 30: Candidate Application Attribution & Recruitment Record Linking
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/application-linking/validate")
                .method("POST")
                .summary("Validate Referral Application Linkage Invariants")
                .description("Validates proposed referral-to-application link against candidate, job, company, and eligibility gate invariants.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<LinkageValidationResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/application-linking/link")
                .method("POST")
                .summary("Link Referral to Job Application")
                .description("Authoritatively links an eligible referral submission to a recruitment job application with conflict protection.")
                .roles(List.of("AUTHENTICATED"))
                .requestType("LinkReferralApplicationRequest")
                .responseType("ApiResponse<ReferralApplicationLinkageDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/application-linking/applications/{applicationId}")
                .method("GET")
                .summary("Get Application Referral Attribution Summary")
                .description("Retrieves authoritative referral attribution, source provenance, and pending conflict state for an application.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ApplicationAttributionSummaryDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/application-linking/submissions/{submissionId}")
                .method("GET")
                .summary("Get Applications Linked to Referral Submission")
                .description("Retrieves all recruitment job applications linked to a referral submission.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<ReferralApplicationLinkageDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/application-linking/validations/{linkageReference}")
                .method("GET")
                .summary("Get Linkage by Reference")
                .description("Retrieves immutable linkage record snapshot by unique reference.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralApplicationLinkageDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-application-linking/conflicts/company/{companyId}")
                .method("GET")
                .summary("List Pending Attribution Conflicts")
                .description("Retrieves pending attribution conflicts for recruiter or administrator review queue.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<List<LinkageConflictDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-application-linking/conflicts/{conflictId}/resolve")
                .method("POST")
                .summary("Resolve Attribution Conflict Authoritatively")
                .description("Resolves an attribution conflict (PRESERVE_EXISTING, REASSIGN_TO_COMPETING, REJECT_BOTH) with audit trail.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .requestType("ResolveLinkageConflictRequest")
                .responseType("ApiResponse<ReferralApplicationLinkageDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-application-linking/history/{linkageId}")
                .method("GET")
                .summary("Get Linkage Audit History")
                .description("Retrieves chronological audit trail and corrections for a referral-application linkage.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<List<LinkageHistoryDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-30")
                .build());

        // --- Module 31: Referral Lifecycle State Machine & Transition Validation ---
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/lifecycle/{submissionId}")
                .method("GET")
                .summary("Get Referral Lifecycle State")
                .description("Retrieves the current referral lifecycle state, terminal status, version, and permitted transitions.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<ReferralLifecycleStateDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-31")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/lifecycle/{submissionId}/available-transitions")
                .method("GET")
                .summary("Get Permitted Transitions")
                .description("Retrieves advisory list of transitions permitted for the authenticated actor from the current state.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<List<AvailableTransitionDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-31")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/lifecycle/{submissionId}/transition")
                .method("POST")
                .summary("Execute Lifecycle Transition")
                .description("Executes a validated lifecycle transition with prerequisite checks, optimistic locking, and audit recording.")
                .roles(List.of("AUTHENTICATED"))
                .requestType("ExecuteTransitionRequest")
                .responseType("ApiResponse<ReferralTransitionResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-31")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/lifecycle/{submissionId}/history")
                .method("GET")
                .summary("Get Lifecycle Transition History")
                .description("Retrieves paginated immutable audit history of all transitions for a referral submission.")
                .roles(List.of("AUTHENTICATED"))
                .responseType("ApiResponse<Page<ReferralLifecycleHistoryDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-31")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral-lifecycle/{submissionId}/override")
                .method("POST")
                .summary("Administrative Lifecycle Override")
                .description("Privileged administrative state correction or terminal-state reopening with mandatory justification.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("AdminLifecycleOverrideRequest")
                .responseType("ApiResponse<ReferralTransitionResultDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404, 409))
                .moduleCode("MOD-31")
                .build());

        // Module 32: Recruitment Event Integration & Reliable Processing
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/recruitment-events/metrics")
                .method("GET")
                .summary("Get Recruitment Event Metrics")
                .description("Retrieves aggregated event processing, outbox status, and queue health telemetry.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<RecruitmentEventMetricsDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-32")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/recruitment-events/failures")
                .method("GET")
                .summary("List Event Failures")
                .description("Retrieves paginated dead-letter and quarantined recruitment event failure records.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<RecruitmentEventFailureDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-32")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/recruitment-events/failures/{id}")
                .method("GET")
                .summary("Get Failure Details")
                .description("Retrieves full diagnostic failure metadata, stack trace, and event payload snapshot.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<RecruitmentEventFailureDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-32")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/recruitment-events/failures/{id}/retry")
                .method("POST")
                .summary("Retry Failed Event")
                .description("Executes an authorized manual retry for a quarantined dead-letter recruitment event.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .requestType("RetryEventRequest")
                .responseType("ApiResponse<RetryEventResponseDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-32")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/recruitment-events/dispatch-pending")
                .method("POST")
                .summary("Manual Outbox Dispatch")
                .description("Triggers an on-demand batch drain and dispatch of pending recruitment outbox events.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ManualDispatchResponseDto>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-32")
                .build());

        // --- MODULE 33: INTERVIEW SCHEDULING EVENTS & CONDITIONAL MICRO-REWARD ELIGIBILITY ---
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/interview/{interviewId}")
                .method("GET")
                .summary("Get Interview Reward Eligibility for Interview")
                .description("Retrieves the referral interview micro-reward eligibility record for a specific interview.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<InterviewRewardEligibilityDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/application/{applicationId}")
                .method("GET")
                .summary("Get Interview Reward Eligibilities for Application")
                .description("Retrieves all referral interview micro-reward eligibility records linked to a job application.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<List<InterviewRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/referral/{referralSubmissionId}")
                .method("GET")
                .summary("Get Interview Reward Eligibilities for Referral")
                .description("Retrieves all referral interview micro-reward eligibility records associated with a referral submission.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<List<InterviewRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/{eligibilityId}")
                .method("GET")
                .summary("Get Interview Reward Eligibility by ID")
                .description("Retrieves an interview micro-reward eligibility record by its unique identifier.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<InterviewRewardEligibilityDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/{eligibilityId}/explanation")
                .method("GET")
                .summary("Get Interview Reward Decision Explanation")
                .description("Provides an explainable, transparent checklist and evaluation details for an interview reward eligibility determination.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<InterviewRewardDecisionExplanationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/interview-rewards/{eligibilityId}/re-evaluate")
                .method("POST")
                .summary("Re-evaluate Interview Reward Eligibility")
                .description("Forces a re-evaluation of an interview reward eligibility determination following an interview or attribution correction.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER"))
                .responseType("ApiResponse<InterviewRewardEligibilityDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/interview-rewards/pending-review")
                .method("GET")
                .summary("List Pending Interview Reward Reviews")
                .description("Retrieves a paginated list of interview reward eligibility records currently flagged for administrative manual review.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<InterviewRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-33")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/interview-rewards/{eligibilityId}/resolve")
                .method("POST")
                .summary("Resolve Pending Interview Reward Case")
                .description("Allows an administrator to manually approve (ELIGIBLE) or reject (INELIGIBLE) a flagged interview reward eligibility record.")
                .roles(List.of("ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<InterviewRewardEligibilityDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-33")
                .build());

        // ─── MODULE 34: VERIFIED HIRING, OFFER ACCEPTANCE & JOINING CONFIRMATION ───

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/application/{applicationId}/verify")
                .method("POST")
                .summary("Verify Candidate Hiring Outcome")
                .description("Verifies that a valid, authoritative referral candidate's employment offer has been accepted and evaluates downstream OFFER_ACCEPTED reward.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<HiringVerificationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/application/{applicationId}/confirm-joining")
                .method("POST")
                .summary("Confirm Candidate Employment Joining")
                .description("Confirms Day 1 employment joining, transitions referral lifecycle to COMPLETED, and evaluates CANDIDATE_HIRED reward eligibility.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<JoiningConfirmationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/joining/{confirmationId}/revoke")
                .method("POST")
                .summary("Revoke Joining Confirmation")
                .description("Revokes an erroneous or no-show joining confirmation and revokes downstream CANDIDATE_HIRED reward eligibilities.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<JoiningConfirmationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/application/{applicationId}/verification")
                .method("GET")
                .summary("Get Hiring Verification for Application")
                .description("Retrieves the latest verified hiring record for a candidate job application.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<HiringVerificationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/application/{applicationId}/joining")
                .method("GET")
                .summary("Get Joining Confirmation for Application")
                .description("Retrieves the latest Day 1 joining confirmation record for a candidate job application.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .responseType("ApiResponse<JoiningConfirmationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/application/{applicationId}/rewards")
                .method("GET")
                .summary("Get Hiring Rewards for Application")
                .description("Retrieves all hiring reward eligibility decisions associated with an application.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<List<HiringRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/submission/{referralSubmissionId}/rewards")
                .method("GET")
                .summary("Get Hiring Rewards for Referral Submission")
                .description("Retrieves all hiring reward eligibility decisions associated with a referral submission.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<List<HiringRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/hiring/reward/{eligibilityId}/explanation")
                .method("GET")
                .summary("Get Hiring Decision Explanation")
                .description("Returns an auditable explanation checklist detailing why a candidate qualified or was disqualified for a hiring reward.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "REFERRER"))
                .responseType("ApiResponse<HiringDecisionExplanationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/hiring/pending-review")
                .method("GET")
                .summary("List Pending Hiring Reward Reviews")
                .description("Retrieves a paginated list of hiring reward eligibility records currently flagged for administrative manual review.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<HiringRewardEligibilityDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-34")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/hiring/reward/{eligibilityId}/resolve")
                .method("POST")
                .summary("Resolve Pending Hiring Reward Case")
                .description("Allows an administrator to manually approve (ELIGIBLE) or reject (INELIGIBLE) a flagged hiring reward eligibility record.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<HiringRewardEligibilityDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-34")
                .build());

        // ─── MODULE 35: CANDIDATE REJECTION, WITHDRAWAL, CANCELLATION & EARLY TERMINATION HANDLING ───
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}/reject")
                .method("POST")
                .summary("Reject Candidate Application")
                .description("Executes structured candidate rejection with reason taxonomy, referral impact coordination, and optional notification.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .requestType("RejectApplicationOutcomeRequest")
                .responseType("ApiResponse<RecruitmentOutcomeDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}/withdraw")
                .method("POST")
                .summary("Withdraw Candidate Application")
                .description("Handles authenticated candidate withdrawal or administrative withdrawal on behalf of the applicant.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN", "CANDIDATE", "USER"))
                .requestType("WithdrawApplicationOutcomeRequest")
                .responseType("ApiResponse<RecruitmentOutcomeDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}/interview/cancel")
                .method("POST")
                .summary("Cancel Recruitment Interview")
                .description("Records structured interview cancellation while preserving unaffected referral lifecycle progress.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN", "CANDIDATE", "USER"))
                .requestType("CancelInterviewOutcomeRequest")
                .responseType("ApiResponse<RecruitmentOutcomeDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}/interview/no-show")
                .method("POST")
                .summary("Record Interview No-Show")
                .description("Records confirmed interview no-show and triggers review of pending conditional interview micro-rewards.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .requestType("RecordInterviewNoShowRequest")
                .responseType("ApiResponse<RecruitmentOutcomeDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}/offer/withdraw")
                .method("POST")
                .summary("Withdraw Job Offer")
                .description("Records employer job offer withdrawal, revoking offer-accepted rewards while preserving audit history.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .requestType("WithdrawOfferOutcomeRequest")
                .responseType("ApiResponse<RecruitmentOutcomeDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/job/{jobId}/cancel")
                .method("POST")
                .summary("Cancel Recruitment Job / Position Closure")
                .description("Coordinates company-wide position cancellation across active candidate applications in bounded batches.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN"))
                .requestType("CancelRecruitmentJobRequest")
                .responseType("ApiResponse<List<RecruitmentOutcomeDto>>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/early-termination")
                .method("POST")
                .summary("Record Employment Early Termination")
                .description("Records employment departure after joining confirmation and verifies if retention period criteria were met.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("RecordEarlyTerminationRequest")
                .responseType("ApiResponse<EarlyTerminationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/application/{applicationId}")
                .method("GET")
                .summary("Get Outcomes by Application")
                .description("Retrieves chronological recruitment outcome records for a candidate job application.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN", "CANDIDATE", "USER"))
                .responseType("ApiResponse<List<RecruitmentOutcomeDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/submission/{referralSubmissionId}")
                .method("GET")
                .summary("Get Outcomes by Referral Submission")
                .description("Retrieves chronological recruitment outcome records associated with a referral submission.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN", "USER"))
                .responseType("ApiResponse<List<RecruitmentOutcomeDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/outcomes/{outcomeId}/explanation")
                .method("GET")
                .summary("Get Referral Outcome Policy Explanation")
                .description("Returns an auditable explanation checklist detailing why and how an outcome impacted referral eligibility.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "RECRUITER", "COMPANY_ADMIN", "USER"))
                .responseType("ApiResponse<ReferralOutcomePolicyExplanationDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/outcomes/early-termination/pending-review")
                .method("GET")
                .summary("List Pending Early Termination Reviews")
                .description("Retrieves paginated early terminations where departure occurred before retention threshold and requires compliance review.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .responseType("ApiResponse<Page<EarlyTerminationDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-35")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/outcomes/early-termination/{earlyTerminationId}/resolve")
                .method("POST")
                .summary("Resolve Early Termination Review")
                .description("Resolves flagged early termination review with compliance decision without automatic financial debit.")
                .roles(List.of("ADMIN", "SUPER_ADMIN", "COMPANY_ADMIN"))
                .requestType("ResolveEarlyTerminationRequest")
                .responseType("ApiResponse<EarlyTerminationDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-35")
                .build());

        // --- Module 36: Candidate Consent, Referral Disclosure & Employment Verification Evidence ---
        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/capture")
                .method("POST")
                .summary("Capture Candidate Consent")
                .description("Captures purpose-specific, versioned affirmative candidate consent with immutable snapshot and audit trail.")
                .roles(List.of("USER", "CANDIDATE", "ADMIN", "SUPER_ADMIN"))
                .requestType("CaptureConsentRequest")
                .responseType("ApiResponse<CandidateConsentDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/{consentId}/withdraw")
                .method("POST")
                .summary("Withdraw Candidate Consent")
                .description("Handles authenticated consent withdrawal with historical record preservation.")
                .roles(List.of("USER", "CANDIDATE", "ADMIN", "SUPER_ADMIN"))
                .requestType("WithdrawConsentRequest")
                .responseType("ApiResponse<CandidateConsentDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/{consentId}")
                .method("GET")
                .summary("Get Candidate Consent by ID")
                .description("Retrieves a candidate consent record with access validation.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<CandidateConsentDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/candidate/{candidateUserId}")
                .method("GET")
                .summary("List Candidate Consents")
                .description("Lists all active and historical consents for a candidate.")
                .roles(List.of("USER", "CANDIDATE", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<CandidateConsentDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/application/{applicationId}")
                .method("GET")
                .summary("List Consents for Job Application")
                .description("Lists candidate consents associated with a specific job application.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<CandidateConsentDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/disclosure/acknowledge")
                .method("POST")
                .summary("Acknowledge Referral Disclosure")
                .description("Records affirmative candidate acknowledgment of referral disclosure without conflating with legal consent.")
                .roles(List.of("USER", "CANDIDATE", "ADMIN", "SUPER_ADMIN"))
                .requestType("AcknowledgeDisclosureRequest")
                .responseType("ApiResponse<ReferralDisclosureDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/consent/disclosure/application/{applicationId}")
                .method("GET")
                .summary("Get Referral Disclosure for Application")
                .description("Retrieves the referral disclosure notice and acknowledgment status for a job application.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ReferralDisclosureDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/evidence/submit")
                .method("POST")
                .summary("Submit Verification Evidence")
                .description("Uploads or registers employment verification evidence document references in PENDING_REVIEW status.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .requestType("SubmitEvidenceRequest")
                .responseType("ApiResponse<VerificationEvidenceDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/evidence/{evidenceId}/review")
                .method("POST")
                .summary("Review Verification Evidence")
                .description("Renders verification review decision (ACCEPTED, REJECTED, ADDITIONAL_EVIDENCE_REQUESTED) with audit logging.")
                .roles(List.of("RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .requestType("ReviewEvidenceRequest")
                .responseType("ApiResponse<VerificationEvidenceDto>")
                .statusCodes(List.of(200, 400, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/evidence/{evidenceId}")
                .method("GET")
                .summary("Get Verification Evidence by ID")
                .description("Retrieves verification evidence details and records immutable access audit row.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<VerificationEvidenceDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/evidence/application/{applicationId}")
                .method("GET")
                .summary("List Verification Evidence for Application")
                .description("Lists all verification evidence documents associated with a job application.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<VerificationEvidenceDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/referral/evidence/application/{applicationId}/compliance-summary")
                .method("GET")
                .summary("Get Consent and Evidence Compliance Summary")
                .description("Provides comprehensive compliance status across consent, disclosure, and verification evidence for an application.")
                .roles(List.of("USER", "CANDIDATE", "RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<ConsentVerificationComplianceSummaryDto>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/evidence/pending-review")
                .method("GET")
                .summary("List Pending Verification Reviews")
                .description("Retrieves paginated verification evidence documents awaiting recruiter evaluation.")
                .roles(List.of("RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<Page<VerificationEvidenceDto>>")
                .statusCodes(List.of(200, 401, 403))
                .moduleCode("MOD-36")
                .build());

        list.add(ReferralEndpointContractDto.builder()
                .path("/api/v1/admin/referral/evidence/{evidenceId}/audit-trail")
                .method("GET")
                .summary("Get Evidence Access Audit Trail")
                .description("Retrieves full access and review audit trail for a specific verification evidence document.")
                .roles(List.of("RECRUITER", "COMPANY_ADMIN", "ADMIN", "SUPER_ADMIN"))
                .responseType("ApiResponse<List<EvidenceAccessAuditDto>>")
                .statusCodes(List.of(200, 401, 403, 404))
                .moduleCode("MOD-36")
                .build());

        return Collections.unmodifiableList(list);
    }
}

