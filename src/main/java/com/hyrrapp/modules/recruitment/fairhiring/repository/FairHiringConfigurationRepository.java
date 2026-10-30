package com.hyrrapp.modules.recruitment.fairhiring.repository;

import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FairHiringConfigurationRepository extends JpaRepository<FairHiringConfiguration, Long> {

    Optional<FairHiringConfiguration> findByJobId(Long jobId);

    Optional<FairHiringConfiguration> findByCompanyIdAndJobIdIsNull(Long companyId);

    Optional<FairHiringConfiguration> findByCompanyIdAndJobId(Long companyId, Long jobId);

    List<FairHiringConfiguration> findAllByCompanyId(Long companyId);
}
