package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("OFFER_MANAGEMENT")
@RequiredArgsConstructor
public class JobOfferController {

    private final JobOfferService jobOfferService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot view or manage recruiter job offers");
        }

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) return explicitCompanyId;
            return companyRepository.findAll().stream().map(Company::getId).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new UnauthorizedException("Access denied: no active company membership found");
        }
        if (explicitCompanyId != null) {
            boolean belongs = memberships.stream()
                    .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(explicitCompanyId));
            if (!belongs) {
                throw new UnauthorizedException("Access denied: you do not have membership in company " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        return memberships.get(0).getCompany().getId();
    }

    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<CompensationValidationResult>> validateCompensation(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CompensationValidationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        CompensationValidationResult result = jobOfferService.validateCompensation(targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Compensation validation completed successfully", result));
    }

    @PostMapping("/draft")
    public ResponseEntity<ApiResponse<JobOfferDto>> saveDraft(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody JobOfferCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.createOfferDraft(targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer draft saved successfully", result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<JobOfferDto>> submitOffer(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody JobOfferCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.submitOffer(targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer submitted successfully", result));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobOfferDto>> approveOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody JobOfferApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.approveOffer(targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer approved successfully", result));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobOfferDto>> rejectOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = body != null ? body.get("reason") : "Offer rejected by review authority";
        JobOfferDto result = jobOfferService.rejectOffer(targetCompanyId, id, reason, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer rejected successfully", result));
    }

    @PostMapping("/{id}/return")
    @PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<JobOfferDto>> returnForRevision(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = body != null ? body.get("reason") : "Returned for compensation revision";
        JobOfferDto result = jobOfferService.returnForRevision(targetCompanyId, id, reason, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer returned for revision successfully", result));
    }

    @PostMapping("/{id}/supersede")
    public ResponseEntity<ApiResponse<JobOfferDto>> supersedeOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody JobOfferCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.supersedeOffer(targetCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer superseded successfully", result));
    }

    @PostMapping("/{id}/document")
    public ResponseEntity<ApiResponse<JobOfferDto>> generateOfferDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.generateOfferDocument(targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer document generated successfully", result));
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<byte[]> downloadOfferDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        byte[] pdfBytes = jobOfferService.downloadOfferDocument(targetCompanyId, id, userPrincipal.getUsername());
        JobOfferDto offer = jobOfferService.getOfferById(targetCompanyId, id, userPrincipal.getUsername());

        String safeCandidateName = offer.getCandidateName() != null
                ? offer.getCandidateName().replaceAll("[^a-zA-Z0-9.-]", "_")
                : "Candidate";
        String filename = "Employment_Offer_" + safeCandidateName + "_" + id + ".pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(pdfBytes.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(pdfBytes);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<JobOfferDto>> getOfferById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.getOfferById(targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer retrieved successfully", result));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<ApiResponse<List<JobOfferActionDto>>> getOfferHistory(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<JobOfferActionDto> history = jobOfferService.getOfferHistory(targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offer action history retrieved successfully", history));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<JobOfferDto>> getActiveOfferForApplication(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto result = jobOfferService.getActiveOfferByApplication(targetCompanyId, applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Active job offer retrieved successfully", result));
    }

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<PageResponse<JobOfferDto>>> getPendingApprovals(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobOfferDto> result = jobOfferService.getPendingApprovals(targetCompanyId, pageable, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Pending job offers retrieved successfully", result));
    }

    @GetMapping("/{id}/delivery-eligibility")
    public ResponseEntity<ApiResponse<OfferDeliveryEligibilityResponse>> getDeliveryEligibility(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        OfferDeliveryEligibilityResponse response = jobOfferService.getDeliveryEligibility(
                targetCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer delivery eligibility evaluated successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobOfferDto>>> getOffers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) OfferStatus status,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobOfferDto> result = jobOfferService.getOffers(targetCompanyId, status, pageable, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Job offers retrieved successfully", result));
    }
}
