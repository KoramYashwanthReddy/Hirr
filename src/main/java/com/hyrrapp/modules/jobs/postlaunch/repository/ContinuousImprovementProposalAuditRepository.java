package com.hyrrapp.modules.jobs.postlaunch.repository;

import com.hyrrapp.modules.jobs.postlaunch.entity.ContinuousImprovementProposalAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContinuousImprovementProposalAuditRepository extends JpaRepository<ContinuousImprovementProposalAuditEntity, Long> {

    List<ContinuousImprovementProposalAuditEntity> findByProposalIdOrderByCreatedAtDesc(Long proposalId);
}

