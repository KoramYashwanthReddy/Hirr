package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CompanyOnboardingJsonStore {
    private static final List<String> KEYS = List.of("profile_completed", "verification_completed",
            "team_invited", "first_job_created", "workflow_configured", "notifications_configured",
            "progress_percentage", "created_at", "updated_at");

    private final CompanyRepository companies;
    private final UserJsonDocumentMapper mapper;

    public Optional<CompanyOnboarding> findByCompanyId(Long companyId) {
        return companies.findById(companyId).flatMap(company -> {
            if (!company.getOnboardingState().containsKey("profile_completed")) return Optional.empty();
            CompanyOnboarding onboarding = mapper.read(company.getOnboardingState(), CompanyOnboarding.class);
            onboarding.setCompany(company);
            onboarding.setId(company.getId());
            return Optional.of(onboarding);
        });
    }

    @Transactional
    public CompanyOnboarding save(CompanyOnboarding onboarding) {
        if (onboarding.getCompany() == null || onboarding.getCompany().getId() == null)
            throw new IllegalArgumentException("Company onboarding requires a persisted company");
        Company company = companies.findByIdForUpdate(onboarding.getCompany().getId()).orElseThrow();
        if (onboarding.getCreatedAt() == null) onboarding.setCreatedAt(java.time.LocalDateTime.now());
        onboarding.setUpdatedAt(java.time.LocalDateTime.now());
        onboarding.recalculateProgress();
        Map<String, Object> state = new HashMap<>(company.getOnboardingState());
        state.putAll(mapper.write(onboarding, "company"));
        company.setOnboardingState(state);
        companies.save(company);
        onboarding.setCompany(company);
        onboarding.setId(company.getId());
        return onboarding;
    }

    @Transactional
    public CompanyOnboarding saveAndFlush(CompanyOnboarding onboarding) {
        CompanyOnboarding saved = save(onboarding);
        companies.flush();
        return saved;
    }

    @Transactional
    public void delete(CompanyOnboarding onboarding) {
        if (onboarding.getCompany() == null || onboarding.getCompany().getId() == null) return;
        companies.findByIdForUpdate(onboarding.getCompany().getId()).ifPresent(company -> {
            Map<String, Object> state = new HashMap<>(company.getOnboardingState());
            KEYS.forEach(state::remove);
            company.setOnboardingState(state);
            companies.save(company);
        });
    }
}
