package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateBlockerRequest;
import com.hyrrapp.modules.customersuccess.dto.OnboardingBlockerDto;
import com.hyrrapp.modules.customersuccess.dto.ResolveBlockerRequest;

import java.util.List;

public interface OnboardingBlockerService {
    OnboardingBlockerDto createBlocker(String onboardingId, CreateBlockerRequest request, UserPrincipal principal);
    List<OnboardingBlockerDto> getBlockers(String onboardingId);
    OnboardingBlockerDto getBlocker(String blockerId);
    OnboardingBlockerDto resolveBlocker(String blockerId, ResolveBlockerRequest request, UserPrincipal principal);
}

