package com.hyrrapp.modules.billing.cache;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CacheGenerationRepository extends JpaRepository<CacheGenerationEntity, Long> {
    Optional<CacheGenerationEntity> findByCacheCategory(CacheCategory cacheCategory);
}
