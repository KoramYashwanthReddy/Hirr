package com.hyrrapp.modules.support.team.repository;

import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import com.hyrrapp.modules.support.team.entity.SupportTeamEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTeamRepository extends JpaRepository<SupportTeamEntity, Long> {

    Optional<SupportTeamEntity> findByTeamId(String teamId);

    boolean existsByTeamId(String teamId);

    List<SupportTeamEntity> findByScopeType(SupportScopeType scopeType);

    List<SupportTeamEntity> findByScopeTypeAndScopeId(SupportScopeType scopeType, String scopeId);

    List<SupportTeamEntity> findByStatus(String status);

    Optional<SupportTeamEntity> findByNameAndScopeTypeAndScopeId(String name, SupportScopeType scopeType, String scopeId);
}

