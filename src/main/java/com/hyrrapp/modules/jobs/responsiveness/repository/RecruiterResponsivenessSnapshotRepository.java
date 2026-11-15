package com.hyrrapp.modules.jobs.responsiveness.repository;

import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponsivenessSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RecruiterResponsivenessSnapshotRepository extends JpaRepository<RecruiterResponsivenessSnapshot, Long> {

    @Query("SELECT s FROM RecruiterResponsivenessSnapshot s " +
            "WHERE s.jobId = :jobId " +
            "AND s.observationWindowDays = :windowDays " +
            "AND s.expiresAt > :now " +
            "ORDER BY s.calculatedAt DESC")
    Optional<RecruiterResponsivenessSnapshot> findValidSnapshotForJob(
            @Param("jobId") Long jobId,
            @Param("windowDays") Integer windowDays,
            @Param("now") LocalDateTime now);

    @Query("SELECT s FROM RecruiterResponsivenessSnapshot s " +
            "WHERE s.companyId = :companyId " +
            "AND s.jobId IS NULL " +
            "AND s.observationWindowDays = :windowDays " +
            "AND s.expiresAt > :now " +
            "ORDER BY s.calculatedAt DESC")
    Optional<RecruiterResponsivenessSnapshot> findValidSnapshotForCompany(
            @Param("companyId") Long companyId,
            @Param("windowDays") Integer windowDays,
            @Param("now") LocalDateTime now);
}

