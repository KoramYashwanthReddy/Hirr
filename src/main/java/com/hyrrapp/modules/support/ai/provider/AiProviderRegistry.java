package com.hyrrapp.modules.support.ai.provider;

import com.hyrrapp.modules.support.ai.entity.AiProviderConfigEntity;
import com.hyrrapp.modules.support.ai.repository.AiProviderConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class AiProviderRegistry {

    private final Map<String, AiModelProvider> providerMap = new ConcurrentHashMap<>();
    private final AiProviderConfigRepository configRepository;

    public AiProviderRegistry(List<AiModelProvider> providers, AiProviderConfigRepository configRepository) {
        this.configRepository = configRepository;
        for (AiModelProvider provider : providers) {
            providerMap.put(provider.getProviderId().toUpperCase(), provider);
            log.info("Registered AI provider adapter: {}", provider.getProviderId());
        }
    }

    public Optional<AiModelProvider> getProvider(String providerId) {
        if (providerId == null) return Optional.empty();
        return Optional.ofNullable(providerMap.get(providerId.toUpperCase()));
    }

    public AiModelProvider resolveActiveProvider(String requestedProviderId) {
        // If specific provider requested, check enablement
        if (requestedProviderId != null && !requestedProviderId.trim().isEmpty()) {
            String pId = requestedProviderId.trim().toUpperCase();
            Optional<AiProviderConfigEntity> config = configRepository.findByProviderId(pId);
            if (config.isPresent() && Boolean.TRUE.equals(config.get().getIsEnabled())) {
                AiModelProvider provider = providerMap.get(pId);
                if (provider != null) {
                    return provider;
                }
            }
        }

        // Otherwise resolve primary enabled provider from database
        Optional<AiProviderConfigEntity> primaryConfig = configRepository.findFirstByIsPrimaryTrueAndIsEnabledTrue();
        if (primaryConfig.isPresent()) {
            AiModelProvider primaryProvider = providerMap.get(primaryConfig.get().getProviderId().toUpperCase());
            if (primaryProvider != null) {
                return primaryProvider;
            }
        }

        // Fallback to internal mock provider
        AiModelProvider fallback = providerMap.get("MOCK_INTERNAL");
        if (fallback != null) {
            return fallback;
        }

        throw new IllegalStateException("No AI provider is enabled or registered in the registry.");
    }

    public List<AiModelProvider> getAllProviders() {
        return List.copyOf(providerMap.values());
    }
}

