package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CompanyOnboardingService {
    CompanyOnboardingDto startOnboarding(StartOnboardingRequest request, UserPrincipal principal);
    CompanyOnboardingDto getOnboarding(String onboardingId);
    CompanyOnboardingDto getOnboardingForCompany(Long companyId);
    Page<CompanyOnboardingDto> searchOnboardings(String query, String status, Long companyId, Long ownerId, Pageable pageable);
    CompanyOnboardingDto updateOnboardingStatus(String onboardingId, UpdateOnboardingStatusRequest request, UserPrincipal principal);
    CompanyOnboardingDto assignOnboardingOwner(String onboardingId, AssignOnboardingOwnerRequest request, UserPrincipal principal);
    List<CompanyOnboardingMilestoneDto> getMilestones(String onboardingId);
    CompanyOnboardingMilestoneDto updateMilestoneStatus(String milestoneId, UpdateMilestoneStatusRequest request, UserPrincipal principal);
    int calculateProgress(String onboardingId);
}

