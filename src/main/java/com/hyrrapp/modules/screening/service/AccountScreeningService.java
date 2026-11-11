package com.hyrrapp.modules.screening.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.screening.dto.*;
import com.hyrrapp.modules.screening.entity.AccountScreeningCaseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AccountScreeningService {

    EmailDomainClassificationDto checkEmailDomain(EmailDomainCheckRequest request);

    AccountScreeningCaseDto screenAccount(UserPrincipal principal, Long accountId, AccountScreeningRequest request);

    AccountScreeningCaseDto screenCandidate(UserPrincipal principal, Long candidateId, Long companyId, String correlationId);

    Page<AccountScreeningCaseDto> getAccountScreenings(UserPrincipal principal, Long accountId, Pageable pageable);

    Page<AccountScreeningCaseDto> getCandidateScreenings(UserPrincipal principal, Long candidateId, Long companyId, Pageable pageable);

    ScreeningFindingDto getFindingById(UserPrincipal principal, Long findingId);

    CompanyScreeningOverviewDto getCompanyOverview(UserPrincipal principal, Long companyId);

    Page<EmailDomainClassificationDto> getDomainClassifications(UserPrincipal principal, String search, Pageable pageable);

    EmailDomainClassificationDto createDomainClassification(UserPrincipal principal, CreateDomainClassificationRequest request);

    EmailDomainClassificationDto updateDomainClassification(UserPrincipal principal, Long id, UpdateDomainClassificationRequest request);

    void deleteDomainClassification(UserPrincipal principal, Long id);

    AccountScreeningCaseEntity evaluateReferralParticipantScreening(Long referralId, Long companyId, String email, Long candidateUserId);
}

