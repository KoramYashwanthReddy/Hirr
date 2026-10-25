package com.hyrrapp.interview.repository;

import com.hyrrapp.interview.entity.Interview;
import com.hyrrapp.interview.entity.InterviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long> {

    Optional<Interview> findByIdAndCompanyId(Long id, Long companyId);

    List<Interview> findByCompanyId(Long companyId);

    List<Interview> findByApplicationId(Long applicationId);

    List<Interview> findByCandidateId(Long candidateId);

    List<Interview> findByCompanyIdAndStatus(Long companyId, InterviewStatus status);

    @Query("SELECT i FROM Interview i WHERE i.companyId = :companyId " +
           "AND (:status IS NULL OR i.status = :status) " +
           "AND (:candidateId IS NULL OR i.candidateId = :candidateId) " +
           "AND (:applicationId IS NULL OR i.applicationId = :applicationId) " +
           "AND (:from IS NULL OR i.scheduledAt >= :from) " +
           "AND (:to IS NULL OR i.scheduledAt <= :to)")
    Page<Interview> searchInterviews(
            @Param("companyId") Long companyId,
            @Param("status") InterviewStatus status,
            @Param("candidateId") Long candidateId,
            @Param("applicationId") Long applicationId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT DISTINCT i FROM Interview i JOIN i.participants p WHERE p.userId = :userId " +
           "AND (:status IS NULL OR i.status = :status) " +
           "AND (:from IS NULL OR i.scheduledAt >= :from) " +
           "AND (:to IS NULL OR i.scheduledAt <= :to)")
    Page<Interview> findInterviewsForInterviewer(
            @Param("userId") Long userId,
            @Param("status") InterviewStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            Pageable pageable);

    @Query("SELECT i FROM Interview i WHERE i.companyId = :companyId " +
           "AND i.status IN :statuses AND i.scheduledAt BETWEEN :start AND :end")
    List<Interview> findScheduledInterviewsBetween(
            @Param("companyId") Long companyId,
            @Param("statuses") Collection<InterviewStatus> statuses,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    long countByCompanyIdAndStatus(Long companyId, InterviewStatus status);
}
