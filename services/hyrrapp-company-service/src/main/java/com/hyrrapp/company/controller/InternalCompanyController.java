package com.hyrrapp.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.company.entity.Company;
import com.hyrrapp.company.entity.CompanyMember;
import com.hyrrapp.company.entity.Workspace;
import com.hyrrapp.company.repository.CompanyMemberRepository;
import com.hyrrapp.company.repository.CompanyRepository;
import com.hyrrapp.company.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/internal/v1/company")
@RequiredArgsConstructor
public class InternalCompanyController {

    private final CompanyRepository companyRepository;
    private final WorkspaceRepository workspaceRepository;
    private final CompanyMemberRepository memberRepository;

    @GetMapping("/{companyId}/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateCompany(@PathVariable Long companyId) {
        Company company = companyRepository.findByIdAndDeletedFalse(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found: " + companyId));

        Map<String, Object> details = Map.of(
                "companyId", company.getId(),
                "name", company.getName(),
                "domain", company.getDomain(),
                "status", company.getStatus(),
                "verificationStatus", company.getVerificationStatus(),
                "valid", "ACTIVE".equalsIgnoreCase(company.getStatus())
        );

        return ResponseEntity.ok(ApiResponse.success("Company validated successfully", details));
    }

    @GetMapping("/{companyId}/workspaces/{workspaceId}/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateWorkspace(
            @PathVariable Long companyId,
            @PathVariable Long workspaceId
    ) {
        Workspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Workspace " + workspaceId + " not found in Company " + companyId));

        Map<String, Object> details = Map.of(
                "workspaceId", workspace.getId(),
                "companyId", workspace.getCompanyId(),
                "name", workspace.getName(),
                "slug", workspace.getSlug(),
                "status", workspace.getStatus(),
                "isDefault", workspace.getIsDefault(),
                "valid", "ACTIVE".equalsIgnoreCase(workspace.getStatus())
        );

        return ResponseEntity.ok(ApiResponse.success("Workspace validated successfully", details));
    }

    @GetMapping("/{companyId}/members/{userId}/role")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMemberRole(
            @PathVariable Long companyId,
            @PathVariable Long userId
    ) {
        CompanyMember member = memberRepository.findByCompanyIdAndUserId(companyId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " is not a member of Company " + companyId));

        Map<String, Object> details = Map.of(
                "userId", member.getUserId(),
                "companyId", member.getCompanyId(),
                "role", member.getRole().name(),
                "status", member.getStatus(),
                "active", "ACTIVE".equalsIgnoreCase(member.getStatus())
        );

        return ResponseEntity.ok(ApiResponse.success("Member role retrieved successfully", details));
    }
}
