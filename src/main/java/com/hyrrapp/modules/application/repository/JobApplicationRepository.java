package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.JobApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long>, JpaSpecificationExecutor<JobApplication> {

    Page<JobApplication> findByUserId(Long userId, Pageable pageable);

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);

    void deleteByIdAndUserId(Long id, Long userId);

    java.util.List<JobApplication> findByUserIdOrderByCreatedAtDesc(Long userId);

    java.util.List<JobApplication> findByUserIdOrderByCreatedAtDesc(Long userId, org.springframework.data.domain.Pageable pageable);

    java.util.List<JobApplication> findAllByOrderByCreatedAtDesc();

    long countByUserId(Long userId);

    long countByCompanyName(String companyName);

    long countByCompanyNameIgnoreCase(String companyName);

    Page<JobApplication> findByCompanyNameIgnoreCase(String companyName, Pageable pageable);

    Page<JobApplication> findByCompanyNameIgnoreCaseAndStatus(String companyName, com.hyrrapp.modules.application.entity.ApplicationStatus status, Pageable pageable);

    long countByCompanyNameIgnoreCaseAndStatus(String companyName, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByStatus(com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByUserIdAndStatus(Long userId, com.hyrrapp.modules.application.entity.ApplicationStatus status);

    long countByUserIdAndStatusIn(Long userId, java.util.Collection<com.hyrrapp.modules.application.entity.ApplicationStatus> statuses);

    long countByUserIdAndCreatedAtAfter(Long userId, java.time.LocalDateTime after);

    Page<JobApplication> findByJobTitleIgnoreCaseAndCompanyNameIgnoreCase(String jobTitle, String companyName, Pageable pageable);

    Page<JobApplication> findByJobTitleIgnoreCase(String jobTitle, Pageable pageable);

    long countByJobTitleIgnoreCase(String jobTitle);

    long countByJobTitleIgnoreCaseAndCompanyNameIgnoreCase(String jobTitle, String companyName);

    @org.springframework.data.jpa.repository.Query("SELECT j.status AS status, COUNT(j) AS count FROM JobApplication j WHERE j.user.id = :userId GROUP BY j.status")
    java.util.List<com.hyrrapp.modules.dashboard.projection.ApplicationStatusCountProjection> countApplicationsByStatusGrouped(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT j.createdAt FROM JobApplication j WHERE j.user.id = :userId AND j.createdAt >= :since ORDER BY j.createdAt ASC")
    java.util.List<java.time.LocalDateTime> findApplicationCreationTimestampsSince(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("since") java.time.LocalDateTime since);

    @org.springframework.data.jpa.repository.Query("SELECT j.jobTitle AS role, COUNT(j) AS count FROM JobApplication j GROUP BY j.jobTitle ORDER BY COUNT(j) DESC")
    java.util.List<Object[]> countByJobTitleGrouped();

    long countByCreatedAtBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM JobApplication a WHERE a.user.id IN :userIds ORDER BY a.createdAt DESC")
    java.util.List<JobApplication> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);
}

