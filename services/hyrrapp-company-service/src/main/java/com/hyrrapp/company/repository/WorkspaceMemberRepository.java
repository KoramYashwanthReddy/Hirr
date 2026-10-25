package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.WorkspaceMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, Long> {
    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(Long workspaceId, Long userId);
    List<WorkspaceMember> findAllByWorkspaceId(Long workspaceId);
    List<WorkspaceMember> findAllByCompanyIdAndUserId(Long companyId, Long userId);
    boolean existsByWorkspaceIdAndUserId(Long workspaceId, Long userId);
}
