package com.hyrrapp.modules.support.team.repository;

import com.hyrrapp.modules.support.team.entity.SupportTeamAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTeamAuditLogRepository extends JpaRepository<SupportTeamAuditLogEntity, Long> {

    List<SupportTeamAuditLogEntity> findByTeamIdOrderByTimestampDesc(String teamId);
}

