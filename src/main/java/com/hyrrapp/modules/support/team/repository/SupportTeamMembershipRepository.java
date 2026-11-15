package com.hyrrapp.modules.support.team.repository;

import com.hyrrapp.modules.support.team.entity.SupportTeamMembershipEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTeamMembershipRepository extends JpaRepository<SupportTeamMembershipEntity, Long> {

    Optional<SupportTeamMembershipEntity> findByMembershipId(String membershipId);

    List<SupportTeamMembershipEntity> findByTeamId(String teamId);

    List<SupportTeamMembershipEntity> findByUserId(Long userId);

    List<SupportTeamMembershipEntity> findByUserIdAndStatus(Long userId, String status);

    Optional<SupportTeamMembershipEntity> findByTeamIdAndUserId(String teamId, Long userId);

    boolean existsByTeamIdAndUserIdAndStatus(String teamId, Long userId, String status);
}

