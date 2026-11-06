package com.hyrrapp.modules.resumeintelligence.quota.repository;

import com.hyrrapp.modules.resumeintelligence.quota.entity.ResumeParsingQuotaLedgerEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeParsingQuotaLedgerRepository extends JpaRepository<ResumeParsingQuotaLedgerEntity, Long> {

    @Query("SELECT l FROM ResumeParsingQuotaLedgerEntity l WHERE l.user.id = :userId AND l.periodStart <= :now AND l.periodEnd > :now AND l.active = true")
    Optional<ResumeParsingQuotaLedgerEntity> findCurrentLedgerForUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM ResumeParsingQuotaLedgerEntity l WHERE l.user.id = :userId AND l.periodStart <= :now AND l.periodEnd > :now AND l.active = true")
    Optional<ResumeParsingQuotaLedgerEntity> findCurrentLedgerForUserForUpdate(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    Optional<ResumeParsingQuotaLedgerEntity> findTopByUserIdOrderByPeriodEndDesc(Long userId);

    List<ResumeParsingQuotaLedgerEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT l FROM ResumeParsingQuotaLedgerEntity l WHERE l.subscription.id = :subscriptionId")
    List<ResumeParsingQuotaLedgerEntity> findBySubscriptionId(@Param("subscriptionId") Long subscriptionId);
}

