package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, Long> {
    List<Workspace> findAllByCompanyId(Long companyId);
    Optional<Workspace> findByIdAndCompanyId(Long id, Long companyId);
    Optional<Workspace> findByCompanyIdAndIsDefaultTrue(Long companyId);
    boolean existsByCompanyIdAndSlug(Long companyId, String slug);
}
