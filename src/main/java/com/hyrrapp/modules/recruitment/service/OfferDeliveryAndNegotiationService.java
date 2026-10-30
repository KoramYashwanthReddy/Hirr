package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface OfferDeliveryAndNegotiationService {

    OfferDeliveryAttemptDto initiateDelivery(Long companyId, Long offerId, OfferDeliveryRequest request, String username);

    OfferDeliveryAttemptDto resendOffer(Long companyId, Long offerId, OfferDeliveryRequest request, String username);

    List<OfferDeliveryAttemptDto> getDeliveryHistory(Long companyId, Long offerId, String username);

    PageResponse<CandidateOfferDetailDto> getCandidateOffers(String candidateEmail, Pageable pageable);

    CandidateOfferDetailDto getCandidateOffer(Long offerId, String candidateEmail);

    void recordCandidateOfferView(Long offerId, String candidateEmail);

    OfferNegotiationProposalDto submitCounterproposal(Long offerId, CandidateCounterproposalRequest request, String candidateEmail);

    List<OfferNegotiationProposalDto> getNegotiationsForOffer(Long companyId, Long offerId, String username);

    OfferNegotiationProposalDto respondToCounterproposal(Long companyId, Long proposalId, EmployerNegotiationResponseRequest request, String username);

    CandidateOfferDetailDto acceptOffer(Long offerId, CandidateOfferResponseRequest request, String candidateEmail);

    CandidateOfferDetailDto declineOffer(Long offerId, CandidateOfferResponseRequest request, String candidateEmail);

    JobOfferDto withdrawOffer(Long companyId, Long offerId, OfferWithdrawalRequest request, String username);

    JobOfferDto extendDeadline(Long companyId, Long offerId, OfferDeadlineExtensionRequest request, String username);

    int processExpiredOffers();
}

