package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobOfferService {

    CompensationValidationResult validateCompensation(Long companyId, CompensationValidationRequest request, String username);

    JobOfferDto createOfferDraft(Long companyId, JobOfferCreateRequest request, String username);

    JobOfferDto submitOffer(Long companyId, JobOfferCreateRequest request, String username);

    JobOfferDto approveOffer(Long companyId, Long offerId, JobOfferApprovalRequest request, String username);

    JobOfferDto rejectOffer(Long companyId, Long offerId, String reason, String username);

    JobOfferDto returnForRevision(Long companyId, Long offerId, String reason, String username);

    JobOfferDto supersedeOffer(Long companyId, Long offerId, JobOfferCreateRequest request, String username);

    JobOfferDto generateOfferDocument(Long companyId, Long offerId, String username);

    byte[] downloadOfferDocument(Long companyId, Long offerId, String username);

    JobOfferDto getOfferById(Long companyId, Long offerId, String username);

    JobOfferDto getActiveOfferByApplication(Long companyId, Long applicationId, String username);

    List<JobOfferActionDto> getOfferHistory(Long companyId, Long offerId, String username);

    PageResponse<JobOfferDto> getOffers(Long companyId, OfferStatus status, Pageable pageable, String username);

    PageResponse<JobOfferDto> getPendingApprovals(Long companyId, Pageable pageable, String username);

    OfferDeliveryEligibilityResponse getDeliveryEligibility(Long companyId, Long offerId, String username);
}

