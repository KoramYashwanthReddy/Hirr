package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyWorkProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateMemberWorkProfileAdminRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.service.CompanyWorkProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CompanyWorkProfileController {

    private final CompanyWorkProfileService workProfileService;
    private final UserRepository userRepository;

    @GetMapping("/api/company/{companyId}/work-profile/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> getMyWorkProfile(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.getMyWorkProfile(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Work profile retrieved successfully", response));
    }

    @PutMapping("/api/company/{companyId}/work-profile/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> updateMyWorkProfile(
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateMyCompanyWorkProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.updateMyWorkProfile(companyId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Work profile updated successfully", response));
    }

    @GetMapping("/api/company/{companyId}/members/{memberId}/work-profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> getMemberWorkProfile(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.getMemberWorkProfile(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Member work profile retrieved successfully", response));
    }

    @PutMapping("/api/company/{companyId}/members/{memberId}/work-profile")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> updateMemberWorkProfileByAdmin(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @Valid @RequestBody UpdateMemberWorkProfileAdminRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.updateMemberWorkProfileByAdmin(companyId, memberId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Member work profile updated successfully", response));
    }

    @GetMapping("/api/company/work-profiles/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanyWorkProfileResponse>>> getAllMyWorkProfiles(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        List<CompanyWorkProfileResponse> list = workProfileService.getAllMyWorkProfiles(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company work profiles retrieved successfully", list));
    }

    @GetMapping("/api/recruiter/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> getRecruiterProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.getRecruiterDefaultWorkProfile(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Recruiter profile retrieved successfully", response));
    }

    @PutMapping("/api/recruiter/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> updateRecruiterProfile(
            @Valid @RequestBody UpdateMyCompanyWorkProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse defaultProfile = workProfileService.getRecruiterDefaultWorkProfile(currentUser);
        CompanyWorkProfileResponse response = workProfileService.updateMyWorkProfile(defaultProfile.getCompanyId(), request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Recruiter profile updated successfully", response));
    }

    @GetMapping("/api/interviewer/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> getInterviewerProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.getInterviewerDefaultWorkProfile(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Interviewer profile retrieved successfully", response));
    }

    @PutMapping("/api/interviewer/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> updateInterviewerProfile(
            @Valid @RequestBody UpdateMyCompanyWorkProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse defaultProfile = workProfileService.getInterviewerDefaultWorkProfile(currentUser);
        CompanyWorkProfileResponse response = workProfileService.updateMyWorkProfile(defaultProfile.getCompanyId(), request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Interviewer profile updated successfully", response));
    }

    @GetMapping("/api/hiring-manager/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> getHiringManagerProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse response = workProfileService.getHiringManagerDefaultWorkProfile(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Hiring Manager profile retrieved successfully", response));
    }

    @PutMapping("/api/hiring-manager/profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyWorkProfileResponse>> updateHiringManagerProfile(
            @Valid @RequestBody UpdateMyCompanyWorkProfileRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = getCurrentUser(userPrincipal);
        CompanyWorkProfileResponse defaultProfile = workProfileService.getHiringManagerDefaultWorkProfile(currentUser);
        CompanyWorkProfileResponse response = workProfileService.updateMyWorkProfile(defaultProfile.getCompanyId(), request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Hiring Manager profile updated successfully", response));
    }

    private User getCurrentUser(UserPrincipal userPrincipal) {
        return userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userPrincipal.getId()));
    }
}
