package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.FeedbackInvitationEntity;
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
public interface FeedbackInvitationRepository extends JpaRepository<FeedbackInvitationEntity, Long> {

    Optional<FeedbackInvitationEntity> findByInvitationId(String invitationId);
    Optional<FeedbackInvitationEntity> findByInvitationReference(String invitationReference);
    Optional<FeedbackInvitationEntity> findByInvitationTokenHash(String invitationTokenHash);

    boolean existsByTicketReferenceAndSurveyIdAndSurveyVersion(String ticketReference, String surveyId, Integer surveyVersion);

    List<FeedbackInvitationEntity> findByTicketReference(String ticketReference);

    @Query("SELECT COUNT(i) FROM FeedbackInvitationEntity i WHERE i.customerId = :customerId AND i.createdAt >= :since")
    long countInvitationsForCustomerSince(@Param("customerId") Long customerId, @Param("since") LocalDateTime since);

    @Query("SELECT i FROM FeedbackInvitationEntity i WHERE " +
           "(:status IS NULL OR i.status = :status) AND " +
           "(:companyId IS NULL OR i.companyId = :companyId) AND " +
           "(:customerId IS NULL OR i.customerId = :customerId) " +
           "ORDER BY i.createdAt DESC")
    Page<FeedbackInvitationEntity> searchInvitations(
            @Param("status") String status,
            @Param("companyId") String companyId,
            @Param("customerId") Long customerId,
            Pageable pageable);

    @Query("SELECT COUNT(i) FROM FeedbackInvitationEntity i WHERE " +
           "(:companyId IS NULL OR i.companyId = :companyId) AND " +
           "i.createdAt BETWEEN :start AND :end")
    long countEligibleSentInvitations(
            @Param("companyId") String companyId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}

