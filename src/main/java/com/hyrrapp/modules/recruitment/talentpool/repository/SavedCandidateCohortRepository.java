package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.SavedCandidateCohort;
import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedCandidateCohortRepository extends JpaRepository<SavedCandidateCohort, Long> {

    List<SavedCandidateCohort> findByCompanyIdAndStatusOrderByUpdatedAtDesc(Long companyId, TalentPoolStatus status);

    long countByCompanyIdAndStatus(Long companyId, TalentPoolStatus status);

    Optional<SavedCandidateCohort> findByIdAndCompanyId(Long id, Long companyId);
}

