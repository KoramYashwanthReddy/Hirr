package com.hyrrapp.modules.recruitment.governance.repository;

import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentRetentionPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentRetentionPolicyRepository extends JpaRepository<RecruitmentRetentionPolicy, Long> {

    Optional<RecruitmentRetentionPolicy> findByDataCategory(String dataCategory);

    List<RecruitmentRetentionPolicy> findByIsActiveTrue();
}

