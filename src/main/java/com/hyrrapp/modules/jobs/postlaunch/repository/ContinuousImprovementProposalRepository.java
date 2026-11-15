package com.hyrrapp.modules.jobs.postlaunch.repository;

import com.hyrrapp.modules.jobs.postlaunch.entity.ContinuousImprovementProposalEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContinuousImprovementProposalRepository extends JpaRepository<ContinuousImprovementProposalEntity, Long> {

    Optional<ContinuousImprovementProposalEntity> findByProposalRef(String proposalRef);

    Page<ContinuousImprovementProposalEntity> findByStatus(ProposalStatus status, Pageable pageable);

    Page<ContinuousImprovementProposalEntity> findByAuthorEmail(String authorEmail, Pageable pageable);

    long countByStatus(ProposalStatus status);
}

