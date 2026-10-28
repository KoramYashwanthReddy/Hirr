package com.hyrrapp.modules.jobs.syndication.repository;

import com.hyrrapp.modules.jobs.syndication.entity.JobSyndicationPublication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobSyndicationPublicationRepository extends JpaRepository<JobSyndicationPublication, Long> {

    List<JobSyndicationPublication> findByJobId(Long jobId);

    Optional<JobSyndicationPublication> findByJobIdAndProvider(Long jobId, String provider);

    List<JobSyndicationPublication> findByCompanyId(Long companyId);

    List<JobSyndicationPublication> findByProviderAndStatus(String provider, String status);
}
