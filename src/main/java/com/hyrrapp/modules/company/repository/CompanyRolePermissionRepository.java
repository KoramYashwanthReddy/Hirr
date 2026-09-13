package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyRolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRolePermissionRepository extends JpaRepository<CompanyRolePermission, Long> {

    List<CompanyRolePermission> findByCompanyId(Long companyId);

    Optional<CompanyRolePermission> findByCompanyIdAndRole(Long companyId, CompanyRole role);
}
