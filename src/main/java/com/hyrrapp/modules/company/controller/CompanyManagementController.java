package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/company")
@RequiredArgsConstructor
public class CompanyManagementController {

    private final CompanyRepository companyRepository;
    private final CompanyTeamService companyTeamService;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyRegistrationService registrationService;
    private final CompanyApprovalService approvalService;
    private final CompanyInvitationService invitationService;
    private final CompanyOwnershipTransferService ownershipTransferService;
    private final CompanyOnboardingRepository onboardingRepository;
    private final CompanyDocumentService documentService;
    private final CompanyChangeRequestService changeRequestService;
    private final CompanyRolePermissionService rolePermissionService;
    private final CompanyActivityLogService activityLogService;

    @GetMapping("/my-memberships")
    @PreAuthorize("isAuthenticated()")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> getMyMemberships(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId());
        if (memberships.isEmpty()) {
            Company defaultCompany = companyRepository.findById(1L).orElseGet(() -> {
                Company newComp = Company.builder()
                        .name("HirrApp Workspace")
                        .legalRegisteredName("HirrApp Technologies Inc.")
                        .domain("hirrapp.com")
                        .email("support@hirrapp.com")
                        .status("ACTIVE")
                        .membersCount(1)
                        .jobsCount(0)
                        .build();
                return companyRepository.save(newComp);
            });

            CompanyMember ownerMember = CompanyMember.builder()
                    .company(defaultCompany)
                    .user(currentUser)
                    .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                    .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .department("Management")
                    .title("Company Owner")
                    .accessType("FULL")
                    .joinedAt(java.time.LocalDateTime.now())
                    .lastActive(java.time.LocalDateTime.now())
                    .build();
            companyMemberRepository.save(ownerMember);
            memberships = List.of(ownerMember);
        }

        List<TeamMemberResponse> responses = memberships.stream()
                .map(m -> TeamMemberResponse.builder()
                        .id(m.getId())
                        .userId(m.getUser().getId())
                        .name(m.getUser().getName())
                        .email(m.getUser().getEmail())
                        .companyId(m.getCompany().getId())
                        .companyName(m.getCompany().getName())
                        .role(m.getRole())
                        .status(m.getStatus())
                        .joinedAt(m.getJoinedAt())
                        .createdAt(m.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Company memberships retrieved successfully", responses));
    }

    @GetMapping("/{companyId}/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboard(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Map<String, Object> stats = companyTeamService.getCompanyDashboardStats(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/{companyId}/verification")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyVerificationResponse>> getVerificationStatus(
            @PathVariable Long companyId) {
        CompanyVerificationResponse response = registrationService.getVerificationStatus(companyId);
        return ResponseEntity.ok(ApiResponse.success("Verification status retrieved successfully", response));
    }

    @GetMapping("/{companyId}/verification/full")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyVerificationFullResponse>> getFullVerificationData(
            @PathVariable Long companyId) {
        CompanyVerificationFullResponse response = documentService.getFullVerificationData(companyId);
        return ResponseEntity.ok(ApiResponse.success("Full verification data retrieved successfully", response));
    }

    @GetMapping("/{companyId}/documents")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CompanyVerificationFullResponse.DocumentItemDto>>> getCompanyDocuments(
            @PathVariable Long companyId) {
        List<CompanyVerificationFullResponse.DocumentItemDto> docs = documentService.getCompanyDocuments(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company documents retrieved successfully", docs));
    }

    @PostMapping(value = "/{companyId}/documents/upload", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyVerificationFullResponse.DocumentItemDto>> uploadDocument(
            @PathVariable Long companyId,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestParam(value = "docType", required = false, defaultValue = "OTHER") String docType) throws java.io.IOException {
        com.hyrrapp.modules.company.entity.CompanyDocument doc = documentService.uploadDocument(companyId, docType, file);
        CompanyVerificationFullResponse.DocumentItemDto dto = CompanyVerificationFullResponse.DocumentItemDto.builder()
                .id(doc.getId())
                .fileName(doc.getFileName())
                .fileSize(doc.getFileSize())
                .uploadedAtFormatted("Uploaded on Just Now")
                .status(doc.getStatus())
                .badgeClass("pill-badge-green")
                .downloadUrl("/api/company/" + companyId + "/documents/" + doc.getId() + "/download")
                .build();
        return ResponseEntity.ok(ApiResponse.success("Document uploaded successfully", dto));
    }

    @GetMapping("/{companyId}/documents/{documentId}/download")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable Long companyId,
            @PathVariable Long documentId) {
        com.hyrrapp.modules.company.entity.CompanyDocument doc = documentService.getDocumentById(documentId);
        byte[] data = doc.getFileData() != null ? doc.getFileData() : ("Sample verified content for " + doc.getFileName()).getBytes();
        
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + doc.getFileName() + "\"")
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
                .body(data);
    }

    @PostMapping("/{companyId}/verification/resubmit")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyVerificationResponse>> resubmitRequestedInformation(
            @PathVariable Long companyId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String details = body.getOrDefault("details", "Requested information provided by owner.");
        CompanyVerificationResponse response = approvalService.resubmitRequestedInformation(companyId, details, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Requested information resubmitted successfully", response));
    }

    @PostMapping(value = "/{companyId}/verification/change-request", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyChangeRequestResponse>> submitChangeRequest(
            @PathVariable Long companyId,
            @RequestParam("section") String section,
            @RequestParam("targetField") String targetField,
            @RequestParam(value = "currentValue", required = false) String currentValue,
            @RequestParam("requestedValue") String requestedValue,
            @RequestParam("reason") String reason,
            @RequestParam(value = "proofFile", required = false) org.springframework.web.multipart.MultipartFile proofFile) {
        
        CompanyChangeRequestDto dto = CompanyChangeRequestDto.builder()
                .section(section)
                .targetField(targetField)
                .currentValue(currentValue)
                .requestedValue(requestedValue)
                .reason(reason)
                .build();

        CompanyChangeRequestResponse response = changeRequestService.createChangeRequest(companyId, dto, proofFile);
        return ResponseEntity.ok(ApiResponse.success("Information change request submitted successfully", response));
    }

    @GetMapping("/{companyId}/verification/change-requests")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<CompanyChangeRequestResponse>>> getCompanyChangeRequests(
            @PathVariable Long companyId) {
        List<CompanyChangeRequestResponse> requests = changeRequestService.getCompanyChangeRequests(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company change requests retrieved successfully", requests));
    }

    @GetMapping("/{companyId}/onboarding")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyOnboardingResponse>> getOnboardingProgress(
            @PathVariable Long companyId) {
        CompanyOnboarding onboarding = onboardingRepository.findByCompanyId(companyId)
                .orElse(CompanyOnboarding.builder()
                        .profileCompleted(true)
                        .verificationCompleted(true)
                        .progressPercentage(100)
                        .build());

        CompanyOnboardingResponse response = CompanyOnboardingResponse.builder()
                .companyId(companyId)
                .profileCompleted(onboarding.isProfileCompleted())
                .verificationCompleted(onboarding.isVerificationCompleted())
                .teamInvited(onboarding.isTeamInvited())
                .firstJobCreated(onboarding.isFirstJobCreated())
                .workflowConfigured(onboarding.isWorkflowConfigured())
                .notificationsConfigured(onboarding.isNotificationsConfigured())
                .progressPercentage(onboarding.getProgressPercentage())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Onboarding progress retrieved successfully", response));
    }

    @GetMapping("/{companyId}/team")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> getTeamMembers(
            @PathVariable Long companyId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "role", required = false) com.hyrrapp.modules.company.entity.CompanyRole role,
            @RequestParam(value = "department", required = false) String department,
            @RequestParam(value = "status", required = false) com.hyrrapp.modules.company.entity.CompanyMemberStatus status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<TeamMemberResponse> members = companyTeamService.getTeamMembers(companyId, search, role, department, status, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team members retrieved successfully", members));
    }

    @GetMapping("/{companyId}/team/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TeamSectionStatsResponse>> getTeamStats(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TeamSectionStatsResponse stats = companyTeamService.getTeamStats(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team section statistics retrieved successfully", stats));
    }

    @GetMapping("/{companyId}/team/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<TeamMemberDetailResponse>> getTeamMemberDetail(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TeamMemberDetailResponse response = companyTeamService.getTeamMemberDetail(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team member details retrieved successfully", response));
    }

    @PostMapping("/{companyId}/team/invite")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<InvitationResponse>> inviteMember(
            @PathVariable Long companyId,
            @Valid @RequestBody InviteMemberRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        InvitationResponse response = invitationService.createInvitation(
                companyId, request.getEmail(), request.getRole(),
                request.getFullName(), request.getDepartment(),
                request.getAccessType(), request.getPermissions(),
                request.getPersonalMessage(), currentUser);
        return ResponseEntity.ok(ApiResponse.success("Invitation sent successfully", response));
    }

    @GetMapping("/{companyId}/invitations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<InvitationResponse>>> getInvitations(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<InvitationResponse> list = invitationService.getCompanyInvitations(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Invitations retrieved successfully", list));
    }

    @PostMapping("/invitations/accept")
    public ResponseEntity<ApiResponse<Map<String, Object>>> acceptInvitation(
            @RequestParam String token,
            @RequestBody(required = false) Map<String, String> body) {
        String password = body != null ? body.get("password") : null;
        String firstName = body != null ? body.get("firstName") : null;
        String lastName = body != null ? body.get("lastName") : null;

        Map<String, Object> response = invitationService.acceptInvitation(token, password, firstName, lastName);
        return ResponseEntity.ok(ApiResponse.success("Invitation accepted successfully", response));
    }

    @DeleteMapping("/{companyId}/invitations/{invitationId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> revokeInvitation(
            @PathVariable Long companyId,
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        invitationService.revokeInvitation(companyId, invitationId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Invitation revoked successfully", null));
    }

    @PostMapping("/{companyId}/invitations/{invitationId}/resend")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<InvitationResponse>> resendInvitation(
            @PathVariable Long companyId,
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        InvitationResponse response = invitationService.resendInvitation(companyId, invitationId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Invitation resent successfully", response));
    }

    @PostMapping("/{companyId}/ownership-transfer")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> initiateOwnershipTransfer(
            @PathVariable Long companyId,
            @Valid @RequestBody OwnershipTransferRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OwnershipTransferResponse response = ownershipTransferService.initiateTransfer(companyId, request.getProposedOwnerUserId(), currentUser);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer initiated successfully", response));
    }

    @PostMapping("/ownership-transfer/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> acceptOwnershipTransfer(
            @RequestParam String token,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OwnershipTransferResponse response = ownershipTransferService.acceptTransfer(token, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer accepted successfully", response));
    }

    @PutMapping("/{companyId}/team/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TeamMemberResponse>> updateMemberRole(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @Valid @RequestBody UpdateMemberRoleRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TeamMemberResponse response = companyTeamService.updateMemberRole(companyId, memberId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team member role updated successfully", response));
    }

    @DeleteMapping("/{companyId}/team/{memberId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        companyTeamService.removeMember(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team member moved to deleted pool successfully", null));
    }

    @GetMapping("/{companyId}/team/deleted")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> getDeletedMembers(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<TeamMemberResponse> deletedMembers = companyTeamService.getDeletedMembers(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Deleted pool team members retrieved successfully", deletedMembers));
    }

    @PostMapping("/{companyId}/team/{memberId}/restore")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<TeamMemberResponse>> restoreMember(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        TeamMemberResponse response = companyTeamService.restoreMember(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team member restored to active status successfully", response));
    }

    @DeleteMapping("/{companyId}/team/{memberId}/permanent")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> permanentlyDeleteMember(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        companyTeamService.permanentlyDeleteMember(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team member permanently deleted successfully", null));
    }


    @GetMapping("/invitations/verify")
    public ResponseEntity<ApiResponse<InvitationResponse>> verifyInvitationToken(
            @RequestParam String token) {
        InvitationResponse response = invitationService.verifyInvitationToken(token);
        return ResponseEntity.ok(ApiResponse.success("Invitation token verified successfully", response));
    }

    @GetMapping("/{companyId}/roles")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<RolePermissionConfigResponse>>> getCompanyRoles(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<RolePermissionConfigResponse> list = rolePermissionService.getCompanyRoleConfigs(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company role configurations retrieved successfully", list));
    }

    @GetMapping("/{companyId}/roles/{role}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<RolePermissionConfigResponse>> getRoleConfig(
            @PathVariable Long companyId,
            @PathVariable com.hyrrapp.modules.company.entity.CompanyRole role,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RolePermissionConfigResponse response = rolePermissionService.getRoleConfig(companyId, role, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role configuration retrieved successfully", response));
    }

    @PutMapping("/{companyId}/roles/{role}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<RolePermissionConfigResponse>> updateRoleConfig(
            @PathVariable Long companyId,
            @PathVariable com.hyrrapp.modules.company.entity.CompanyRole role,
            @Valid @RequestBody UpdateRolePermissionsRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        RolePermissionConfigResponse response = rolePermissionService.updateRoleConfig(companyId, role, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Role permissions updated successfully", response));
    }

    @GetMapping("/{companyId}/activity")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<List<CompanyActivityLogResponse>>> getActivityLogs(
            @PathVariable Long companyId,
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<CompanyActivityLogResponse> logs = activityLogService.getActivityLogs(companyId, page, size, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team activity logs retrieved successfully", logs));
    }

    @PostMapping("/{companyId}/team/{memberId}/message")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> sendMemberMessage(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @Valid @RequestBody SendMemberMessageRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        companyTeamService.sendMemberMessage(companyId, memberId, request, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Message dispatched to team member successfully", null));
    }
}
