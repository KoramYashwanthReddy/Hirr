package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService.DistributionSummary;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.PolicyConsumerDto;
import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerAckEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Administrative APIs for Policy Distribution & Consumer Revision Monitoring (Part X Section 351).
 */
@RestController
@RequestMapping("/api/v1/iam/policy-consumers")
@RequiredArgsConstructor
public class PolicyConsumerController {

    private final PolicyDistributionService distributionService;
    private final EnforcementDtoMapper mapper;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<PolicyConsumerDto>>> list() {
        List<PolicyConsumerDto> list = distributionService.listConsumers().stream().map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Policy consumers retrieved", list));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DistributionSummary>> summary() {
        return ResponseEntity.ok(ApiResponse.success("Policy distribution summary retrieved", distributionService.summary()));
    }

    @GetMapping("/{consumerId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyConsumerDto>> get(@PathVariable String consumerId) {
        return ResponseEntity.ok(ApiResponse.success("Policy consumer retrieved",
                mapper.toDto(distributionService.getConsumer(consumerId))));
    }

    @GetMapping("/acknowledgements")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<PolicyConsumerAckEntity>>> acknowledgements(
            @RequestParam(required = false) String consumerId) {
        return ResponseEntity.ok(ApiResponse.success("Consumer acknowledgements retrieved",
                distributionService.listAcknowledgements(consumerId)));
    }

    @PostMapping("/{consumerId}/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<PolicyConsumerDto>> reconcile(
            @PathVariable String consumerId,
            @RequestParam(required = false) Long tenantId) {
        return ResponseEntity.ok(ApiResponse.success("Consumer revision reconciled",
                mapper.toDto(distributionService.reconcileConsumer(consumerId, tenantId))));
    }
}
