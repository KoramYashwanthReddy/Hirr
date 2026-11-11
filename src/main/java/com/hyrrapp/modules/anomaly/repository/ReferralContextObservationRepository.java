package com.hyrrapp.modules.anomaly.repository;

import com.hyrrapp.modules.anomaly.entity.ReferralContextObservationEntity;
import org.springframework.data.domain.Page;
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
public interface ReferralContextObservationRepository extends JpaRepository<ReferralContextObservationEntity, Long> {

    Optional<ReferralContextObservationEntity> findByObservationReference(String observationReference);

    List<ReferralContextObservationEntity> findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(
            String subjectId,
            LocalDateTime after
    );

    List<ReferralContextObservationEntity> findByCompanyIdOrderByObservedAtDesc(Long companyId);

    @Query("SELECT COUNT(o) FROM ReferralContextObservationEntity o WHERE o.networkHmac = :networkHmac AND o.observedAt >= :after")
    long countObservationsByNetworkHmacSince(
            @Param("networkHmac") String networkHmac,
            @Param("after") LocalDateTime after
    );

    @Query("SELECT COUNT(DISTINCT o.subjectId) FROM ReferralContextObservationEntity o WHERE o.networkHmac = :networkHmac AND o.observedAt >= :after")
    long countDistinctSubjectsByNetworkHmacSince(
            @Param("networkHmac") String networkHmac,
            @Param("after") LocalDateTime after
    );

    @Query("SELECT COUNT(DISTINCT o.subjectId) FROM ReferralContextObservationEntity o WHERE o.clientIdHmac = :clientIdHmac AND o.observedAt >= :after")
    long countDistinctSubjectsByClientIdHmacSince(
            @Param("clientIdHmac") String clientIdHmac,
            @Param("after") LocalDateTime after
    );

    @Query("SELECT DISTINCT o.networkPrefix FROM ReferralContextObservationEntity o WHERE o.subjectId = :subjectId AND o.observedAt >= :after")
    List<String> findDistinctNetworkPrefixesForSubjectSince(
            @Param("subjectId") String subjectId,
            @Param("after") LocalDateTime after
    );

    @Query("SELECT o FROM ReferralContextObservationEntity o WHERE (:companyId IS NULL OR o.companyId IS NULL OR o.companyId = :companyId) " +
           "AND (:subjectId IS NULL OR o.subjectId = :subjectId)")
    Page<ReferralContextObservationEntity> searchObservations(
            @Param("companyId") Long companyId,
            @Param("subjectId") String subjectId,
            Pageable pageable
    );

    @Modifying
    @Query("DELETE FROM ReferralContextObservationEntity o WHERE o.retentionUntil < :now")
    int deleteExpiredObservations(@Param("now") LocalDateTime now);
}

