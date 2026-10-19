package com.hyrrapp.modules.integration.apikey.repository;

import com.hyrrapp.modules.integration.apikey.entity.PlatformApiKey;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformApiKeyRepository extends JpaRepository<PlatformApiKey, Long> {

    Optional<PlatformApiKey> findByKeyIdentifier(String keyIdentifier);

    Optional<PlatformApiKey> findByKeyHash(String keyHash);

    Page<PlatformApiKey> findByOwnershipScope(IntegrationScope scope, Pageable pageable);

    Page<PlatformApiKey> findByOwnershipScopeAndCompanyId(IntegrationScope scope, Long companyId, Pageable pageable);

    Page<PlatformApiKey> findByOwnershipScopeAndOwnerUserId(IntegrationScope scope, Long ownerUserId, Pageable pageable);

    @Query("SELECT k FROM PlatformApiKey k WHERE " +
           "(:scope IS NULL OR k.ownershipScope = :scope) AND " +
           "(:companyId IS NULL OR k.companyId = :companyId) AND " +
           "(:ownerUserId IS NULL OR k.ownerUserId = :ownerUserId) AND " +
           "(:status IS NULL OR k.status = :status) AND " +
           "(CAST(:search AS string) IS NULL OR LOWER(k.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) OR LOWER(k.keyIdentifier) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<PlatformApiKey> searchKeys(
            @Param("scope") IntegrationScope scope,
            @Param("companyId") Long companyId,
            @Param("ownerUserId") Long ownerUserId,
            @Param("status") ApiKeyStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    List<PlatformApiKey> findByStatusAndExpiresAtBefore(ApiKeyStatus status, LocalDateTime threshold);
}
