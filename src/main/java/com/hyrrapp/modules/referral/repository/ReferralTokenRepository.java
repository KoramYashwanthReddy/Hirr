package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralTokenEntity;
import com.hyrrapp.modules.referral.model.TokenStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralTokenRepository extends JpaRepository<ReferralTokenEntity, Long> {

    Optional<ReferralTokenEntity> findByTokenValue(String tokenValue);

    Optional<ReferralTokenEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralTokenEntity> findByIdempotencyKeyAndCompanyId(String idempotencyKey, Long companyId);

    List<ReferralTokenEntity> findByCompanyId(Long companyId);

    List<ReferralTokenEntity> findByCompanyIdAndCampaignId(Long companyId, Long campaignId);

    List<ReferralTokenEntity> findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(Long companyId, Long campaignId);

    List<ReferralTokenEntity> findByCompanyIdAndCampaignIdAndStatusOrderByCreatedAtDesc(
            Long companyId, Long campaignId, TokenStatus status);

    Optional<ReferralTokenEntity> findFirstByCompanyIdAndCampaignIdAndJobIdAndStatus(
            Long companyId, Long campaignId, Long jobId, TokenStatus status);

    Optional<ReferralTokenEntity> findFirstByCompanyIdAndCampaignIdAndJobIdIsNullAndStatus(
            Long companyId, Long campaignId, TokenStatus status);

    boolean existsByTokenValue(String tokenValue);

    // Module 14: Lifecycle & Expiration Queries
    List<ReferralTokenEntity> findByStatusAndExpiresAtLessThanEqual(
            TokenStatus status, LocalDateTime now, Pageable pageable);

    @Modifying
    @Query("UPDATE ReferralTokenEntity t SET t.status = :newStatus, t.updatedAt = :now " +
           "WHERE t.status = :activeStatus AND t.expiresAt IS NOT NULL AND t.expiresAt <= :now")
    int markExpiredTokens(
            @Param("activeStatus") TokenStatus activeStatus,
            @Param("newStatus") TokenStatus newStatus,
            @Param("now") LocalDateTime now);
}
