package com.hyrrapp.modules.jobs.form.repository;

import com.hyrrapp.modules.jobs.form.entity.JobFormVersion;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobFormVersionRepository extends JpaRepository<JobFormVersion, Long> {

    Optional<JobFormVersion> findByFormIdAndVersionNumber(Long formId, Integer versionNumber);

    Optional<JobFormVersion> findByFormIdAndStatus(Long formId, JobFormVersionStatus status);

    List<JobFormVersion> findByFormIdOrderByVersionNumberDesc(Long formId);

    long countByFormId(Long formId);
}
