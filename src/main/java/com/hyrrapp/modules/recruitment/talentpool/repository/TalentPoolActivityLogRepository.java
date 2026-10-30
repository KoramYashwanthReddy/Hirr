package com.hyrrapp.modules.recruitment.talentpool.repository;

import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TalentPoolActivityLogRepository extends JpaRepository<TalentPoolActivityLog, Long> {

    List<TalentPoolActivityLog> findByPoolIdOrderByCreatedAtDesc(Long poolId);

    List<TalentPoolActivityLog> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}

