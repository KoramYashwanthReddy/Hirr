package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.CatalogPageResponse;
import com.hyrrapp.modules.integration.dto.CategoryCountDto;
import com.hyrrapp.modules.integration.dto.ChangeProviderStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateProviderRequest;
import com.hyrrapp.modules.integration.dto.IntegrationProviderDto;
import com.hyrrapp.modules.integration.dto.UpdateProviderRequest;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IntegrationProviderService {

    List<IntegrationProviderDto> listProviders(UserPrincipal principal, IntegrationCategory category, IntegrationScope scope);

    CatalogPageResponse<IntegrationProviderDto> getCatalog(
            UserPrincipal principal,
            String search,
            IntegrationCategory category,
            String providerType,
            ProviderLifecycleStatus status,
            IntegrationAuthType authType,
            String capability,
            IntegrationScope scope,
            Pageable pageable
    );

    IntegrationProviderDto getProviderByProviderId(String providerId);

    IntegrationProviderDto getProviderDetails(UserPrincipal principal, String providerKey);

    List<CategoryCountDto> getCategoriesWithCounts(UserPrincipal principal);

    IntegrationProviderDto createProvider(UserPrincipal principal, CreateProviderRequest request);

    IntegrationProviderDto updateProvider(UserPrincipal principal, String providerKey, UpdateProviderRequest request);

    IntegrationProviderDto changeProviderStatus(UserPrincipal principal, String providerKey, ChangeProviderStatusRequest request);

    void initializeDefaultProviders();
}
