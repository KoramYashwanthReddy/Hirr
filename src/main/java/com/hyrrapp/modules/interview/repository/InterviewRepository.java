package com.hyrrapp.modules.interview.repository;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long>, JpaSpecificationExecutor<Interview> {

    List<Interview> findByApplicationIdOrderByScheduledAtAsc(Long applicationId);

    Optional<Interview> findByIdAndApplicationUserId(Long id, Long userId);

    List<Interview> findByApplicationUserIdAndStatusIn(Long userId, Collection<InterviewStatus> statuses);

    List<Interview> findAllByOrderByScheduledAtDesc();

    long countByStatus(InterviewStatus status);

    long countByApplicationUserId(Long userId);

    long countByApplicationUserIdAndStatus(Long userId, InterviewStatus status);

    long countByApplicationUserIdAndStatusIn(Long userId, Collection<InterviewStatus> statuses);

    long countByApplicationUserIdAndStatusInAndScheduledAtAfter(Long userId, Collection<InterviewStatus> statuses, java.time.LocalDateTime now);

    long countByApplicationUserIdAndCreatedAtAfter(Long userId, java.time.LocalDateTime after);

    @org.springframework.data.jpa.repository.Query("SELECT i.status AS status, COUNT(i) AS count FROM Interview i WHERE i.application.user.id = :userId GROUP BY i.status")
    List<com.hyrrapp.modules.dashboard.projection.InterviewStatusCountProjection> countInterviewsByStatusGrouped(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT i FROM Interview i JOIN FETCH i.application WHERE i.application.user.id = :userId AND i.status IN :statuses AND i.scheduledAt >= :now ORDER BY i.scheduledAt ASC")
    List<Interview> findUpcomingInterviews(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("statuses") Collection<InterviewStatus> statuses, @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now, org.springframework.data.domain.Pageable pageable);

    List<Interview> findByApplicationUserIdOrderByCreatedAtDesc(Long userId, org.springframework.data.domain.Pageable pageable);
}
