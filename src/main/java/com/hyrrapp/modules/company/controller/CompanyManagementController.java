package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingJsonStore;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/company")
@RequiredArgsConstructor
public class CompanyManagementController {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.common.security.CompromisedPasswordChecker compromisedPasswordChecker;

    private final CompanyRepository companyRepository;
    private final CompanyTeamService companyTeamService;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyRegistrationService registrationService;
    private final CompanyApprovalService approvalService;
    private final CompanyInvitationService invitationService;
    private final CompanyAccessPolicyService accessPolicyService;
    private final CompanyOwnershipTransferService ownershipTransferService;
    private final CompanyOnboardingJsonStore onboardingRepository;
    private final CompanyDocumentService documentService;
    private final CompanyChangeRequestService changeRequestService;
    private final CompanyRolePermissionService rolePermissionService;
    private final CompanyActivityLogService activityLogService;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final CompanyProfileService companyProfileService;
    private final CompanyContextService companyContextService;

    @GetMapping("/owner-profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyOwnerProfileResponse>> getOwnerProfile(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CompanyOwnerProfileResponse response = companyTeamService.getOwnerProfile(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company Owner Profile retrieved successfully", response));
    }

    @PutMapping("/owner-profile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyOwnerProfileResponse>> updateOwnerProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateCompanyOwnerProfileRequest request) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CompanyOwnerProfileResponse response = companyTeamService.updateOwnerProfile(currentUser, request);
        return ResponseEntity.ok(ApiResponse.success("Company Owner Profile updated successfully", response));
    }

    @GetMapping("/my-memberships")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<TeamMemberResponse>>> getMyMemberships(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<TeamMemberResponse> responses = companyContextService.getMyMemberships(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company memberships retrieved successfully", responses));
    }

    @GetMapping("/active-context")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyActiveContextResponse>> getActiveContext(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        CompanyActiveContextResponse context = companyContextService.getActiveCompanyContext(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Active company context retrieved successfully", context));
    }

    @PutMapping("/active-context")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyActiveContextResponse>> switchActiveContext(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody SwitchCompanyContextRequest request) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        CompanyActiveContextResponse context = companyContextService.switchActiveCompanyContext(currentUser, request.getCompanyId());
        return ResponseEntity.ok(ApiResponse.success("Company context switched successfully", context));
    }

    @DeleteMapping("/active-context")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> clearActiveContext(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        companyContextService.clearActiveCompanyContext(currentUser);
        return ResponseEntity.ok(ApiResponse.success("Active company context cleared successfully", null));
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
        accessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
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
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable Long companyId,
            @PathVariable Long documentId) {
        com.hyrrapp.modules.company.entity.CompanyDocument doc = documentService.getDocumentById(companyId, documentId);
        byte[] data = doc.getFileData() != null ? doc.getFileData() : new byte[0];
        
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
        accessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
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
        accessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        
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
        accessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        List<CompanyChangeRequestResponse> requests = changeRequestService.getCompanyChangeRequests(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company change requests retrieved successfully", requests));
    }

    @GetMapping("/{companyId}/onboarding")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyOnboardingResponse>> getOnboardingProgress(
            @PathVariable Long companyId) {
        accessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER,
                com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER);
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
                request.getPersonalMessage(), request.getExpiresInDays(),
                request.getSendEmailNotification(), currentUser);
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
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        String password = body != null ? body.get("password") : null;
        String firstName = body != null ? body.get("firstName") : null;
        String lastName = body != null ? body.get("lastName") : null;

        if (password != null) {
            if (!com.hyrrapp.common.validation.StrongPasswordValidator.isAcceptable(password)) {
                throw new com.hyrrapp.common.exception.BadRequestException(
                        "Password must be between 15 and 256 characters and must not be commonly used.");
            }
        }
        if (password != null && compromisedPasswordChecker != null) {
            try {
                if (compromisedPasswordChecker.isCompromised(password)) {
                    throw new com.hyrrapp.common.exception.BadRequestException(
                            "Choose a password that has not appeared in known breach data.");
                }
            } catch (IllegalStateException unavailable) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                        "Password screening is temporarily unavailable.");
            }
        }

        Map<String, Object> response = invitationService.acceptInvitation(token, password, firstName, lastName, userPrincipal);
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

    @GetMapping("/{companyId}/invitations/{invitationId}/emails")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.company.dto.InvitationEmailLogResponse>>> getInvitationEmailLogs(
            @PathVariable Long companyId,
            @PathVariable Long invitationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<com.hyrrapp.modules.company.dto.InvitationEmailLogResponse> logs = invitationService.getInvitationEmailLogs(companyId, invitationId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Invitation email logs retrieved successfully", logs));
    }

    @PostMapping("/{companyId}/invitations/{invitationId}/emails/{emailId}/retry")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.email.dto.EmailResponse>> retryInvitationEmail(
            @PathVariable Long companyId,
            @PathVariable Long invitationId,
            @PathVariable Long emailId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        com.hyrrapp.modules.email.dto.EmailResponse response = invitationService.retryInvitationEmail(companyId, invitationId, emailId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Email retry initiated successfully", response));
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

    @PostMapping("/{companyId}/ownership-transfer/cancel")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER')")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> cancelOwnershipTransfer(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OwnershipTransferResponse response = ownershipTransferService.cancelTransfer(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer cancelled successfully", response));
    }

    @PostMapping("/ownership-transfer/reject")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> rejectOwnershipTransfer(
            @RequestParam String token,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OwnershipTransferResponse response = ownershipTransferService.rejectTransfer(token, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer declined successfully", response));
    }

    @GetMapping("/{companyId}/ownership-transfer/active")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> getActiveOwnershipTransfer(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        OwnershipTransferResponse response = ownershipTransferService.getActiveTransfer(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Active ownership transfer retrieved successfully", response));
    }

    @GetMapping("/ownership-transfer/details")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<OwnershipTransferResponse>> getOwnershipTransferDetails(
            @RequestParam String token) {
        OwnershipTransferResponse response = ownershipTransferService.getTransferDetails(token);
        return ResponseEntity.ok(ApiResponse.success("Ownership transfer details retrieved successfully", response));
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
            @RequestParam(value = "size", required = false, defaultValue = "50") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        List<CompanyActivityLogResponse> logs = activityLogService.getActivityLogs(companyId, page, size, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Team activity logs retrieved successfully", logs));
    }

    @GetMapping("/{companyId}/activity/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
    public ResponseEntity<ApiResponse<CompanyAuditStatsResponse>> getActivityStats(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CompanyAuditStatsResponse stats = activityLogService.getActivityStats(companyId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Company audit activity stats retrieved successfully", stats));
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

    @GetMapping("/{companyId}/activity/export-csv")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
    public ResponseEntity<byte[]> exportActivityLogsCsv(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        byte[] csvData = activityLogService.exportAuditLogsCsv(companyId, currentUser);
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"company-audit-log.csv\"")
                .header(org.springframework.http.HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .body(csvData);
    }

    @PostMapping("/{companyId}/team/{memberId}/security-reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> sendSecurityReset(
            @PathVariable Long companyId,
            @PathVariable Long memberId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        companyTeamService.sendSecurityReset(companyId, memberId, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Security check and MFA reset dispatched to team member successfully", null));
    }

    @GetMapping({"/my-company", "/current"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getMyCompanyProfile(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CompanyProfileResponse response = companyProfileService.getMyCompanyProfile(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", response));
    }

    @GetMapping({"/{companyId}/profile", "/{companyId}/canonical-profile"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyProfile(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CompanyProfileResponse profile = companyProfileService.getCompanyProfile(companyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", profile));
    }

    @PutMapping({"/{companyId}/profile", "/{companyId}/canonical-profile"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> updateCompanyProfile(
            @PathVariable Long companyId,
            @Valid @RequestBody UpdateCompanyProfileRequest req,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CompanyProfileResponse profile = companyProfileService.updateCompanyProfile(companyId, req, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Company profile updated successfully", profile));
    }

    @GetMapping({"/interviews", "/{companyId}/interviews"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<InterviewResponse>>> getCompanyInterviews(
            @PathVariable(required = false) String companyId,
            @RequestParam(required = false) Long queryCompanyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String cid = (companyId != null && !companyId.isBlank()) ? companyId : (queryCompanyId != null ? queryCompanyId.toString() : null);
        Long targetCompanyId = resolveCompanyId(userPrincipal, cid);
        PageRequest pageable = PageRequest.of(page, Math.max(1, size), Sort.by(Sort.Direction.DESC, "scheduledAt"));
        Page<Interview> pageResult = interviewRepository.findByApplicationCompanyId(targetCompanyId, pageable);

        List<InterviewResponse> dtoList = pageResult.getContent().stream()
                .map(InterviewResponse::fromEntity)
                .toList();
        Page<InterviewResponse> dtoPage = new PageImpl<>(dtoList, pageable, pageResult.getTotalElements());
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", PageResponse.of(dtoPage)));
    }

    @GetMapping({"/interviews/stats", "/{companyId}/interviews/stats"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCompanyInterviewStats(
            @PathVariable(required = false) String companyId,
            @RequestParam(required = false) Long queryCompanyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String cid = (companyId != null && !companyId.isBlank()) ? companyId : (queryCompanyId != null ? queryCompanyId.toString() : null);
        Long targetCompanyId = resolveCompanyId(userPrincipal, cid);
        long total = interviewRepository.countByCompanyId(targetCompanyId);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalInterviews", total);
        stats.put("companyId", targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Interview stats retrieved successfully", stats));
    }

    private Long resolveCompanyId(UserPrincipal userPrincipal, String explicitCompanyId) {
        if (userPrincipal == null || userPrincipal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to resolve company resources");
        }
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Authenticated user is not eligible for company resources");
        }

        List<CompanyMember> eligibleMemberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(this::isEligibleCompanyMembership)
                .toList();

        if (explicitCompanyId != null && !explicitCompanyId.isBlank()
                && !"null".equalsIgnoreCase(explicitCompanyId)
                && !"undefined".equalsIgnoreCase(explicitCompanyId)) {
            final long requestedCompanyId;
            try {
                requestedCompanyId = Long.parseLong(explicitCompanyId.trim());
            } catch (NumberFormatException ex) {
                throw new UnauthorizedException("Invalid company resource context");
            }
            if (requestedCompanyId <= 0 || eligibleMemberships.stream()
                    .noneMatch(member -> requestedCompanyId == member.getCompany().getId())) {
                throw new AccessDeniedException("Access denied: no eligible membership for the requested company resource");
            }
            return requestedCompanyId;
        }

        CompanyActiveContextResponse context = companyContextService.getActiveCompanyContext(user);
        if (context != null && context.getCompanyId() != null) {
            Long contextCompanyId = context.getCompanyId();
            if (eligibleMemberships.stream().anyMatch(member -> contextCompanyId.equals(member.getCompany().getId()))) {
                return contextCompanyId;
            }
            throw new UnauthorizedException("Active company context is no longer eligible");
        }
        if (eligibleMemberships.size() == 1) {
            return eligibleMemberships.get(0).getCompany().getId();
        }
        if (eligibleMemberships.isEmpty()) {
            throw new UnauthorizedException("No eligible company membership is available");
        }
        throw new UnauthorizedException("An active company context is required for multiple memberships");
    }

    private boolean isEligibleCompanyMembership(CompanyMember membership) {
        Company company = membership.getCompany();
        return membership.getStatus() == CompanyMemberStatus.ACTIVE
                && company != null
                && !Boolean.TRUE.equals(company.getDeleted())
                && ("ACTIVE".equalsIgnoreCase(company.getStatus())
                || "APPROVED".equalsIgnoreCase(company.getStatus()));
    }
}
