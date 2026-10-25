package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {
    Optional<Company> findByDomainIgnoreCaseAndDeletedFalse(String domain);
    Optional<Company> findByIdAndDeletedFalse(Long id);
    boolean existsByDomainIgnoreCaseAndDeletedFalse(String domain);
    List<Company> findAllByDeletedFalse();
}
