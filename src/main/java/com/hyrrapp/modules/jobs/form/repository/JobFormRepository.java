package com.hyrrapp.modules.jobs.form.repository;

import com.hyrrapp.modules.jobs.form.entity.JobForm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobFormRepository extends JpaRepository<JobForm, Long> {

    Optional<JobForm> findByCompanyIdAndJobId(Long companyId, Long jobId);

    Optional<JobForm> findByJobId(Long jobId);

    List<JobForm> findByCompanyId(Long companyId);

    List<JobForm> findByIsTemplateTrue();

    @Query("SELECT f FROM JobForm f WHERE f.isTemplate = true AND (f.companyId IS NULL OR f.companyId = :companyId)")
    List<JobForm> findAvailableTemplates(@Param("companyId") Long companyId);

    Optional<JobForm> findByIdAndCompanyId(Long id, Long companyId);
}
