package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateOnboardingTemplateRequest;
import com.hyrrapp.modules.customersuccess.dto.OnboardingTemplateDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateOnboardingTemplateRequest;

import java.util.List;

public interface OnboardingTemplateService {
    List<OnboardingTemplateDto> listTemplates();
    OnboardingTemplateDto getTemplate(String templateId);
    OnboardingTemplateDto createTemplate(CreateOnboardingTemplateRequest request, UserPrincipal principal);
    OnboardingTemplateDto updateTemplate(String templateId, UpdateOnboardingTemplateRequest request, UserPrincipal principal);
    OnboardingTemplateDto publishTemplate(String templateId, UserPrincipal principal);
    OnboardingTemplateDto retireTemplate(String templateId, UserPrincipal principal);
    OnboardingTemplateDto selectTemplateForCompany(Long companyId);
}

