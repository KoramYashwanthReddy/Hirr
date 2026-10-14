package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.featureflag.dto.FeatureAuditEventResponse;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/company/feature-audit")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CompanyFeatureAuditController {

    private final FeatureAuditService featureAuditService;
    private final CompanyMemberRepository companyMemberRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<FeatureAuditEventResponse>>> getCompanyAuditEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            @RequestParam(required = false) String featureKey,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        Long companyId = resolveAuthenticatedCompanyId(currentUser);

        PageResponse<FeatureAuditEventResponse> response = featureAuditService.getAuditEvents(
                page, size, featureKey, null, action, null, null, null, null, null, companyId, from, to
        );

        return ResponseEntity.ok(ApiResponse.success("Company feature audit history retrieved successfully", response));
    }

    private Long resolveAuthenticatedCompanyId(UserPrincipal currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            throw new UnauthorizedException("Authentication required to access company feature audit history");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId());
        if (memberships.isEmpty() || memberships.get(0).getCompany() == null) {
            throw new UnauthorizedException("User is not associated with an authorized company");
        }

        return memberships.get(0).getCompany().getId();
    }
}
