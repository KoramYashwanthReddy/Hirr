package com.hyrrapp.modules.support.ai.repository;

import com.hyrrapp.modules.support.ai.entity.AiProviderConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiProviderConfigRepository extends JpaRepository<AiProviderConfigEntity, Long> {
    Optional<AiProviderConfigEntity> findByProviderId(String providerId);
    Optional<AiProviderConfigEntity> findFirstByIsPrimaryTrueAndIsEnabledTrue();
    List<AiProviderConfigEntity> findByIsEnabledTrue();
    long countByIsEnabledTrue();
}

