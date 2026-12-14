package com.hyrrapp.modules.company.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.user.service.UserJsonDocumentMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyOnboardingJsonStoreTest {
    @Mock private CompanyRepository companies;

    @Test
    void writesOnboardingStateWithoutErasingOtherCompanyState() {
        Company company = Company.builder().id(7L).name("Acme").build();
        company.setOnboardingState(new HashMap<>(Map.of("other", "keep")));
        when(companies.findById(7L)).thenReturn(Optional.of(company));
        when(companies.findByIdForUpdate(7L)).thenReturn(Optional.of(company));
        when(companies.save(any(Company.class))).thenAnswer(call -> call.getArgument(0));
        CompanyOnboardingJsonStore store = new CompanyOnboardingJsonStore(companies,
                new UserJsonDocumentMapper(new ObjectMapper().findAndRegisterModules()));

        store.save(CompanyOnboarding.builder().company(company).profileCompleted(true).teamInvited(true).build());

        assertThat(company.getOnboardingState()).containsEntry("other", "keep");
        assertThat(store.findByCompanyId(7L).orElseThrow().isTeamInvited()).isTrue();
    }
}
