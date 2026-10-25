package com.hyrrapp.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.company.dto.CompanyDtos.*;
import com.hyrrapp.company.entity.CompanyMember;
import com.hyrrapp.company.security.CompanyPrincipal;
import com.hyrrapp.company.service.CompanyInvitationService;
import com.hyrrapp.company.service.CompanyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/company", "/api/v1/company"})
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;
    private final CompanyInvitationService invitationService;

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyResponse>> createCompany(
            @Valid @RequestBody CreateCompanyRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        CompanyResponse response = companyService.createCompany(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company created successfully", response));
    }

    @GetMapping("/my-companies")
    public ResponseEntity<ApiResponse<List<CompanyResponse>>> getMyCompanies(
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        List<CompanyResponse> responses = companyService.getMyCompanies(userId);
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", responses));
    }

    @GetMapping("/{companyId}")
    public ResponseEntity<ApiResponse<CompanyResponse>> getCompany(
            @PathVariable Long companyId,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        CompanyResponse response = companyService.getCompany(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Company retrieved successfully", response));
    }

    @PutMapping("/{companyId}")
    public ResponseEntity<ApiResponse<CompanyResponse>> updateProfile(
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateCompanyProfileRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        CompanyResponse response = companyService.updateProfile(companyId, request, userId);
        return ResponseEntity.ok(ApiResponse.success("Company profile updated successfully", response));
    }

    @GetMapping("/{companyId}/members")
    public ResponseEntity<ApiResponse<List<CompanyMemberResponse>>> getMembers(
            @PathVariable Long companyId,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        List<CompanyMemberResponse> members = companyService.getMembers(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Members retrieved successfully", members));
    }

    @PostMapping("/{companyId}/ownership-transfer")
    public ResponseEntity<ApiResponse<CompanyMemberResponse>> transferOwnership(
            @PathVariable Long companyId,
            @Valid @RequestBody OwnershipTransferRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        CompanyMemberResponse response = companyService.transferOwnership(companyId, request.getNewOwnerUserId(), userId);
        return ResponseEntity.ok(ApiResponse.success("Ownership transferred successfully", response));
    }

    @PostMapping("/{companyId}/invitations")
    public ResponseEntity<ApiResponse<InvitationResponse>> inviteMember(
            @PathVariable Long companyId,
            @Valid @RequestBody InviteMemberRequest request,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        InvitationResponse response = invitationService.inviteMember(companyId, request, userId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Member invited successfully", response));
    }

    @PostMapping("/invitations/{token}/accept")
    public ResponseEntity<ApiResponse<CompanyMemberResponse>> acceptInvitation(
            @PathVariable String token,
            @AuthenticationPrincipal CompanyPrincipal principal
    ) {
        Long userId = principal != null ? principal.getUserId() : null;
        CompanyMember member = invitationService.acceptInvitation(token, userId);
        return ResponseEntity.ok(ApiResponse.success("Invitation accepted successfully", CompanyMemberResponse.fromEntity(member)));
    }
}
