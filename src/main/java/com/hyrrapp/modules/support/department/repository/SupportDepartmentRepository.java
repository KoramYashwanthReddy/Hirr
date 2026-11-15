package com.hyrrapp.modules.support.department.repository;

import com.hyrrapp.modules.support.department.entity.SupportDepartmentEntity;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDepartmentRepository extends JpaRepository<SupportDepartmentEntity, Long> {

    Optional<SupportDepartmentEntity> findByDepartmentId(String departmentId);

    Optional<SupportDepartmentEntity> findByCode(String code);

    List<SupportDepartmentEntity> findByStatus(String status);

    boolean existsByCode(String code);

    boolean existsByNameAndScopeTypeAndScopeId(String name, SupportScopeType scopeType, String scopeId);
}

