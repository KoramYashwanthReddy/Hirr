package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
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
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequireRecruitmentEntitlement("OFFER_MANAGEMENT")
@RequiredArgsConstructor
public class RecruiterOfferDeliveryController {

    private final OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;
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
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage recruiter offer operations");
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

    @PostMapping("/{id}/deliver")
    public ResponseEntity<ApiResponse<OfferDeliveryAttemptDto>> deliverOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody OfferDeliveryRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        OfferDeliveryAttemptDto response = offerDeliveryAndNegotiationService.initiateDelivery(
                resolvedCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer delivered successfully", response));
    }

    @PostMapping("/{id}/resend")
    public ResponseEntity<ApiResponse<OfferDeliveryAttemptDto>> resendOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody OfferDeliveryRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        OfferDeliveryAttemptDto response = offerDeliveryAndNegotiationService.resendOffer(
                resolvedCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer resent successfully", response));
    }

    @GetMapping("/{id}/delivery-history")
    public ResponseEntity<ApiResponse<List<OfferDeliveryAttemptDto>>> getDeliveryHistory(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<OfferDeliveryAttemptDto> response = offerDeliveryAndNegotiationService.getDeliveryHistory(
                resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer delivery history retrieved", response));
    }

    @GetMapping("/{id}/negotiations")
    public ResponseEntity<ApiResponse<List<OfferNegotiationProposalDto>>> getOfferNegotiations(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<OfferNegotiationProposalDto> response = offerDeliveryAndNegotiationService.getNegotiationsForOffer(
                resolvedCompanyId, id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer negotiations retrieved", response));
    }

    @PostMapping("/negotiations/{proposalId}/respond")
    public ResponseEntity<ApiResponse<OfferNegotiationProposalDto>> respondToCounterproposal(
            @PathVariable Long proposalId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody EmployerNegotiationResponseRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        OfferNegotiationProposalDto response = offerDeliveryAndNegotiationService.respondToCounterproposal(
                resolvedCompanyId, proposalId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Negotiation response recorded", response));
    }

    @PostMapping("/{id}/extend-deadline")
    public ResponseEntity<ApiResponse<JobOfferDto>> extendDeadline(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody OfferDeadlineExtensionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto response = offerDeliveryAndNegotiationService.extendDeadline(
                resolvedCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer deadline extended successfully", response));
    }

    @PostMapping("/{id}/withdraw")
    public ResponseEntity<ApiResponse<JobOfferDto>> withdrawOffer(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody OfferWithdrawalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long resolvedCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        JobOfferDto response = offerDeliveryAndNegotiationService.withdrawOffer(
                resolvedCompanyId, id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer withdrawn successfully", response));
    }
}

