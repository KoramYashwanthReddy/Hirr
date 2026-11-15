package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.RepeatContactEntity;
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
public interface RepeatContactRepository extends JpaRepository<RepeatContactEntity, Long> {

    Optional<RepeatContactEntity> findByRepeatId(String repeatId);

    Optional<RepeatContactEntity> findBySubsequentTicketReference(String subsequentTicketReference);

    boolean existsBySubsequentTicketReference(String subsequentTicketReference);

    List<RepeatContactEntity> findByCustomerIdOrderByDetectionTimestampDesc(Long customerId);

    @Query("SELECT rc FROM RepeatContactEntity rc WHERE " +
           "(:status IS NULL OR rc.status = :status) AND " +
           "(:companyId IS NULL OR rc.companyId = :companyId) AND " +
           "(:matchingMethod IS NULL OR rc.matchingMethod = :matchingMethod) AND " +
           "(rc.detectionTimestamp BETWEEN :start AND :end) " +
           "ORDER BY rc.detectionTimestamp DESC")
    Page<RepeatContactEntity> searchRepeatContacts(
            @Param("status") String status,
            @Param("companyId") String companyId,
            @Param("matchingMethod") String matchingMethod,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable);

    @Query("SELECT COUNT(rc) FROM RepeatContactEntity rc WHERE " +
           "(:companyId IS NULL OR rc.companyId = :companyId) AND " +
           "rc.status != 'DISMISSED' AND " +
           "(rc.detectionTimestamp BETWEEN :start AND :end)")
    long countRepeatContacts(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("SELECT rc FROM RepeatContactEntity rc WHERE " +
           "(:companyId IS NULL OR rc.companyId = :companyId) AND " +
           "rc.detectionTimestamp BETWEEN :start AND :end")
    List<RepeatContactEntity> findRepeatContactsForPeriod(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}

