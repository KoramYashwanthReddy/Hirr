package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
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

import java.util.Map;

@RestController
@RequestMapping({"/api/candidate/offers", "/api/v1/candidate/offers"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class CandidateOfferController {

    private final OfferDeliveryAndNegotiationService offerDeliveryAndNegotiationService;
    private final JobOfferService jobOfferService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CandidateOfferDetailDto>>> getCandidateOffers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PageResponse<CandidateOfferDetailDto> response = offerDeliveryAndNegotiationService.getCandidateOffers(
                userPrincipal.getUsername(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.success("Candidate offers retrieved", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CandidateOfferDetailDto>> getCandidateOffer(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateOfferDetailDto response = offerDeliveryAndNegotiationService.getCandidateOffer(
                id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer details retrieved", response));
    }

    @PostMapping("/{id}/viewed")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recordCandidateOfferView(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        offerDeliveryAndNegotiationService.recordCandidateOfferView(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer view timestamp recorded", Map.of("offerId", id, "status", "RECORDED")));
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<byte[]> downloadOfferDocument(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        byte[] pdfBytes = jobOfferService.downloadOfferDocument(null, id, userPrincipal.getUsername());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDispositionFormData("attachment", "Offer-Letter-" + id + ".pdf");
        headers.setContentLength(pdfBytes.length);

        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }

    @PostMapping("/{id}/counterproposal")
    public ResponseEntity<ApiResponse<OfferNegotiationProposalDto>> submitCounterproposal(
            @PathVariable Long id,
            @Valid @RequestBody CandidateCounterproposalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        OfferNegotiationProposalDto response = offerDeliveryAndNegotiationService.submitCounterproposal(
                id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Counterproposal submitted successfully", response));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<CandidateOfferDetailDto>> acceptOffer(
            @PathVariable Long id,
            @Valid @RequestBody CandidateOfferResponseRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateOfferDetailDto response = offerDeliveryAndNegotiationService.acceptOffer(
                id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer accepted successfully! Congratulations.", response));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<ApiResponse<CandidateOfferDetailDto>> declineOffer(
            @PathVariable Long id,
            @Valid @RequestBody CandidateOfferResponseRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        CandidateOfferDetailDto response = offerDeliveryAndNegotiationService.declineOffer(
                id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Offer declined", response));
    }
}

