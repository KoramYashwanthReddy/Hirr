package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.CoachingSessionEntity;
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
public interface CoachingSessionRepository extends JpaRepository<CoachingSessionEntity, Long> {

    Optional<CoachingSessionEntity> findBySessionId(String sessionId);

    List<CoachingSessionEntity> findByPlan_PlanIdOrderByScheduledStartTimeAsc(String planId);

    @Query("SELECT s FROM CoachingSessionEntity s WHERE " +
           "(:coachId IS NULL OR s.coachId = :coachId) AND " +
           "(:agentId IS NULL OR s.agentId = :agentId) AND " +
           "(:status IS NULL OR s.status = :status) " +
           "ORDER BY s.scheduledStartTime DESC")
    Page<CoachingSessionEntity> searchSessions(
            @Param("coachId") Long coachId,
            @Param("agentId") Long agentId,
            @Param("status") String status,
            Pageable pageable);

    @Query("SELECT COUNT(s) FROM CoachingSessionEntity s WHERE s.status = 'SCHEDULED' AND s.scheduledStartTime >= :now")
    long countUpcomingSessions(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(s) FROM CoachingSessionEntity s WHERE s.status = 'COMPLETED'")
    long countCompletedSessions();
}

