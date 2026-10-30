package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPool;
import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TalentPoolRepository extends JpaRepository<TalentPool, Long> {

    List<TalentPool> findByCompanyIdAndStatusOrderByUpdatedAtDesc(Long companyId, TalentPoolStatus status);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, TalentPoolStatus status);

    Optional<TalentPool> findByCompanyIdAndNameIgnoreCaseAndStatus(Long companyId, String name, TalentPoolStatus status);

    Optional<TalentPool> findByIdAndCompanyId(Long id, Long companyId);
}

