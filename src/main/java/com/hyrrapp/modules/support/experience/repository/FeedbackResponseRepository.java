package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.FeedbackResponseEntity;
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
public interface FeedbackResponseRepository extends JpaRepository<FeedbackResponseEntity, Long> {

    Optional<FeedbackResponseEntity> findByResponseId(String responseId);

    Optional<FeedbackResponseEntity> findByTicketReference(String ticketReference);

    boolean existsByTicketReference(String ticketReference);

    @Query("SELECT r FROM FeedbackResponseEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "(:surveyId IS NULL OR r.surveyId = :surveyId) AND " +
           "(:sentiment IS NULL OR r.sentiment = :sentiment) AND " +
           "(r.submittedAt BETWEEN :start AND :end) " +
           "ORDER BY r.submittedAt DESC")
    Page<FeedbackResponseEntity> searchResponses(
            @Param("companyId") String companyId,
            @Param("surveyId") String surveyId,
            @Param("sentiment") String sentiment,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable);

    @Query("SELECT r FROM FeedbackResponseEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "r.submittedAt BETWEEN :start AND :end")
    List<FeedbackResponseEntity> findResponsesForPeriod(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(r) FROM FeedbackResponseEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "r.submittedAt BETWEEN :start AND :end")
    long countCompletedResponses(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("SELECT AVG(r.normalizedCsatScore) FROM FeedbackResponseEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "r.submittedAt BETWEEN :start AND :end AND r.normalizedCsatScore IS NOT NULL")
    Double calculateAverageNormalizedCsat(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("SELECT AVG(r.normalizedCesScore) FROM FeedbackResponseEntity r WHERE " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "r.submittedAt BETWEEN :start AND :end AND r.normalizedCesScore IS NOT NULL")
    Double calculateAverageNormalizedCes(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}

