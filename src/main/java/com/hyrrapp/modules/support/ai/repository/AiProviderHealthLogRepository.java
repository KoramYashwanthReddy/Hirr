package com.hyrrapp.modules.support.ai.repository;

import com.hyrrapp.modules.support.ai.entity.AiProviderHealthLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiProviderHealthLogRepository extends JpaRepository<AiProviderHealthLogEntity, Long> {
    List<AiProviderHealthLogEntity> findTop20ByOrderByCheckedAtDesc();
    List<AiProviderHealthLogEntity> findTop10ByProviderIdOrderByCheckedAtDesc(String providerId);
    Page<AiProviderHealthLogEntity> findByProviderId(String providerId, Pageable pageable);
}

