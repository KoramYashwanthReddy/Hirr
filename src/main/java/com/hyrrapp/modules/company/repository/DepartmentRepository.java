package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.Department;
import com.hyrrapp.modules.company.entity.DepartmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.departmentHead LEFT JOIN FETCH d.secondaryHead WHERE d.company.id = :companyId ORDER BY d.name ASC")
    List<Department> findByCompanyId(@Param("companyId") Long companyId);

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.departmentHead LEFT JOIN FETCH d.secondaryHead WHERE d.company.id = :companyId AND d.status = :status ORDER BY d.name ASC")
    List<Department> findByCompanyIdAndStatus(@Param("companyId") Long companyId, @Param("status") DepartmentStatus status);

    @Query("SELECT d FROM Department d LEFT JOIN FETCH d.departmentHead LEFT JOIN FETCH d.secondaryHead WHERE d.id = :id AND d.company.id = :companyId")
    Optional<Department> findByIdAndCompanyId(@Param("id") Long id, @Param("companyId") Long companyId);

    boolean existsByCompanyIdAndCodeIgnoreCase(Long companyId, String code);

    boolean existsByCompanyIdAndCodeIgnoreCaseAndIdNot(Long companyId, String code, Long id);

    boolean existsByCompanyIdAndNameIgnoreCase(Long companyId, String name);

    boolean existsByCompanyIdAndNameIgnoreCaseAndIdNot(Long companyId, String name, Long id);

    long countByCompanyId(Long companyId);
}
